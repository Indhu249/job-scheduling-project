package com.jobscheduler.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobscheduler.config.AsyncExecutorConfig;
import com.jobscheduler.config.SchedulerProperties;
import com.jobscheduler.job.JobContext;
import com.jobscheduler.job.JobHandler;
import com.jobscheduler.job.JobHandlerRegistry;
import com.jobscheduler.model.DeadLetterJob;
import com.jobscheduler.model.ExecutionStatus;
import com.jobscheduler.model.JobDefinition;
import com.jobscheduler.model.JobExecutionLog;
import com.jobscheduler.model.JobState;
import com.jobscheduler.model.dto.DeadLetterJobResponse;
import com.jobscheduler.model.dto.ExecutionLogResponse;
import com.jobscheduler.repository.DeadLetterJobRepository;
import com.jobscheduler.repository.JobDefinitionRepository;
import com.jobscheduler.repository.JobExecutionLogRepository;
import com.jobscheduler.scheduler.DistributedLockManager;
import com.jobscheduler.scheduler.QuartzSchedulerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;

@Service
public class JobExecutionService {

    private static final Logger log = LoggerFactory.getLogger(JobExecutionService.class);
    private static final int MAX_ERROR_MESSAGE_LENGTH = 1950;
    private static final int MAX_STACK_TRACE_LENGTH = 16000;

    private final JobDefinitionRepository jobRepository;
    private final JobExecutionLogRepository executionLogRepository;
    private final DeadLetterJobRepository deadLetterJobRepository;
    private final JobHandlerRegistry handlerRegistry;
    private final DistributedLockManager lockManager;
    private final QuartzSchedulerService quartzSchedulerService;
    private final JobCacheService jobCacheService;
    private final SchedulerProperties properties;
    private final ObjectMapper objectMapper;
    private final Executor jobWorkerExecutor;

    public JobExecutionService(JobDefinitionRepository jobRepository,
                               JobExecutionLogRepository executionLogRepository,
                               DeadLetterJobRepository deadLetterJobRepository,
                               JobHandlerRegistry handlerRegistry,
                               DistributedLockManager lockManager,
                               QuartzSchedulerService quartzSchedulerService,
                               JobCacheService jobCacheService,
                               SchedulerProperties properties,
                               ObjectMapper objectMapper,
                               @Qualifier(AsyncExecutorConfig.JOB_WORKER_EXECUTOR) Executor jobWorkerExecutor) {
        this.jobRepository = jobRepository;
        this.executionLogRepository = executionLogRepository;
        this.deadLetterJobRepository = deadLetterJobRepository;
        this.handlerRegistry = handlerRegistry;
        this.lockManager = lockManager;
        this.quartzSchedulerService = quartzSchedulerService;
        this.jobCacheService = jobCacheService;
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.jobWorkerExecutor = jobWorkerExecutor;
    }

    public JobExecutionLog createPendingLog(JobDefinition job, int attemptCount) {
        JobExecutionLog entry = new JobExecutionLog();
        entry.setJobId(job.getId());
        entry.setJobType(job.getJobType());
        entry.setNodeId(properties.getNodeId());
        entry.setStatus(ExecutionStatus.PENDING);
        entry.setAttemptCount(attemptCount);
        return executionLogRepository.save(entry);
    }

    public void deleteExecutionLog(String executionLogId) {
        executionLogRepository.deleteById(executionLogId);
    }

    public void dispatchAsync(String jobId,
                              int attemptCount,
                              String existingLogId,
                              String fireInstanceId,
                              Instant scheduledTime) {
        jobWorkerExecutor.execute(() ->
                executeInternal(jobId, attemptCount, existingLogId, fireInstanceId, scheduledTime));
    }

    public void executeInternal(String jobId,
                                int attemptCount,
                                String existingLogId,
                                String fireInstanceId,
                                Instant scheduledTime) {
        Duration lockTtl = Duration.ofSeconds(properties.getLock().getTtlSeconds());
        Optional<String> lockTokenOpt = lockManager.tryAcquireLock(jobId, lockTtl);
        if (lockTokenOpt.isEmpty()) {
            log.info("Skipping execution for jobId={} fireInstanceId={} because lock is already held by another worker",
                    jobId, fireInstanceId);
            return;
        }
        String lockToken = lockTokenOpt.get();

        try {
            if (fireInstanceId != null && !fireInstanceId.isBlank()) {
                String idempotencyKey = jobId + ":" + fireInstanceId;
                Duration idempotencyTtl = Duration.ofSeconds(properties.getLock().getIdempotencyTtlSeconds());
                if (!lockManager.registerIdempotencyKey(idempotencyKey, idempotencyTtl)) {
                    log.info("Skipping duplicate fireInstanceId={} for jobId={}", fireInstanceId, jobId);
                    return;
                }
            }

            Optional<JobDefinition> jobOpt = jobRepository.findById(jobId);
            if (jobOpt.isEmpty()) {
                log.warn("Job definition not found for jobId={} during execution", jobId);
                return;
            }
            JobDefinition job = jobOpt.get();
            if (job.getState() == JobState.PAUSED) {
                log.info("Skipping execution for paused jobId={}", jobId);
                return;
            }

            JobExecutionLog execLog = resolveOrCreateLog(job, existingLogId, attemptCount, fireInstanceId);
            Instant startTime = Instant.now();
            execLog.setStatus(ExecutionStatus.RUNNING);
            execLog.setStartTime(startTime);
            execLog.setAttemptCount(attemptCount);
            execLog.setNodeId(properties.getNodeId());
            if (fireInstanceId != null) {
                execLog.setQuartzFireInstanceId(fireInstanceId);
            }
            executionLogRepository.save(execLog);

            job.setState(JobState.RUNNING);
            job.setLastExecutionStatus(ExecutionStatus.RUNNING);
            jobRepository.save(job);
            jobCacheService.evict(jobId);

            try {
                JobHandler handler = handlerRegistry.getRequiredHandler(job.getJobType());
                JobContext context = new JobContext(
                        job.getId(),
                        execLog.getId(),
                        job.getJobType(),
                        job.getPayload(),
                        attemptCount,
                        job.getMaxRetries(),
                        scheduledTime,
                        objectMapper
                );

                String result = handler.execute(context);
                handleSuccess(job, execLog, startTime, result);
            } catch (Exception ex) {
                handleFailure(job, execLog, startTime, attemptCount, ex);
            }
        } finally {
            lockManager.releaseLock(jobId, lockToken);
        }
    }

    public long calculateBackoffSeconds(int failedAttempt, long baseSeconds, double multiplier) {
        double rawDelay = baseSeconds * Math.pow(multiplier, Math.max(0, failedAttempt - 1));
        long maxBackoff = properties.getRetry().getMaxBackoffSeconds();
        return Math.max(1L, Math.min(Math.round(rawDelay), maxBackoff));
    }

    public Page<ExecutionLogResponse> listExecutions(ExecutionStatus status, Pageable pageable) {
        Page<JobExecutionLog> page = status != null
                ? executionLogRepository.findByStatusOrderByCreatedAtDesc(status, pageable)
                : executionLogRepository.findAll(pageable);
        return page.map(ExecutionLogResponse::fromEntity);
    }

    public Page<ExecutionLogResponse> listJobExecutions(String jobId, Pageable pageable) {
        ensureJobExists(jobId);
        return executionLogRepository.findByJobIdOrderByCreatedAtDesc(jobId, pageable)
                .map(ExecutionLogResponse::fromEntity);
    }

    public ExecutionLogResponse getExecutionLog(String executionId) {
        JobExecutionLog logEntry = executionLogRepository.findById(executionId)
                .orElseThrow(() -> new ResourceNotFoundException("Execution log not found: " + executionId));
        return ExecutionLogResponse.fromEntity(logEntry);
    }

    public Page<DeadLetterJobResponse> listDeadLetterJobs(Boolean replayed, Pageable pageable) {
        Page<DeadLetterJob> page = replayed != null
                ? deadLetterJobRepository.findByReplayedOrderByFailedAtDesc(replayed, pageable)
                : deadLetterJobRepository.findAll(pageable);
        return page.map(dlq -> DeadLetterJobResponse.fromEntity(dlq, objectMapper));
    }

    public List<DeadLetterJobResponse> listDeadLetterJobsForJob(String jobId) {
        ensureJobExists(jobId);
        return deadLetterJobRepository.findByJobIdOrderByFailedAtDesc(jobId).stream()
                .map(dlq -> DeadLetterJobResponse.fromEntity(dlq, objectMapper))
                .toList();
    }

    public ExecutionLogResponse replayDeadLetterJob(String dlqId) {
        DeadLetterJob dlq = deadLetterJobRepository.findById(dlqId)
                .orElseThrow(() -> new ResourceNotFoundException("Dead letter job not found: " + dlqId));
        JobDefinition job = jobRepository.findById(dlq.getJobId())
                .orElseThrow(() -> new ResourceNotFoundException("Job definition not found: " + dlq.getJobId()));

        dlq.setReplayed(true);
        dlq.setReplayedAt(Instant.now());
        deadLetterJobRepository.save(dlq);

        JobExecutionLog pendingLog = createPendingLog(job, 1);
        job.setState(JobState.SCHEDULED);
        job.setLastExecutionStatus(ExecutionStatus.PENDING);
        jobRepository.save(job);
        jobCacheService.evict(job.getId());

        quartzSchedulerService.triggerNow(job, pendingLog.getId());
        return ExecutionLogResponse.fromEntity(pendingLog);
    }

    private JobExecutionLog resolveOrCreateLog(JobDefinition job,
                                               String existingLogId,
                                               int attemptCount,
                                               String fireInstanceId) {
        if (existingLogId != null && !existingLogId.isBlank()) {
            Optional<JobExecutionLog> existing = executionLogRepository.findById(existingLogId);
            if (existing.isPresent()) {
                return existing.get();
            }
        }
        JobExecutionLog created = new JobExecutionLog();
        created.setJobId(job.getId());
        created.setJobType(job.getJobType());
        created.setNodeId(properties.getNodeId());
        created.setStatus(ExecutionStatus.PENDING);
        created.setAttemptCount(attemptCount);
        created.setQuartzFireInstanceId(fireInstanceId);
        return executionLogRepository.save(created);
    }

    private void handleSuccess(JobDefinition job, JobExecutionLog execLog, Instant startTime, String result) {
        Instant endTime = Instant.now();
        execLog.setStatus(ExecutionStatus.SUCCESS);
        execLog.setEndTime(endTime);
        execLog.setDurationMs(Duration.between(startTime, endTime).toMillis());
        execLog.setResultPayload(result);
        executionLogRepository.save(execLog);

        job.setTotalExecutions(job.getTotalExecutions() + 1);
        job.setLastExecutionStatus(ExecutionStatus.SUCCESS);
        job.setLastExecutedAt(endTime);
        if (job.isRecurring()) {
            job.setState(JobState.SCHEDULED);
            job.setNextFireTime(quartzSchedulerService.getNextFireTime(job));
        } else {
            job.setState(JobState.COMPLETED);
            job.setNextFireTime(null);
        }
        jobRepository.save(job);
        jobCacheService.evict(job.getId());

        log.info("Job succeeded jobId={} attempt={} durationMs={}",
                job.getId(), execLog.getAttemptCount(), execLog.getDurationMs());
    }

    private void handleFailure(JobDefinition job,
                               JobExecutionLog execLog,
                               Instant startTime,
                               int attemptCount,
                               Exception ex) {
        Instant endTime = Instant.now();
        String errorMessage = truncate(ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName(),
                MAX_ERROR_MESSAGE_LENGTH);
        String stackTrace = truncate(extractStackTrace(ex), MAX_STACK_TRACE_LENGTH);

        execLog.setEndTime(endTime);
        execLog.setDurationMs(Duration.between(startTime, endTime).toMillis());
        execLog.setErrorMessage(errorMessage);
        execLog.setStackTrace(stackTrace);

        job.setTotalExecutions(job.getTotalExecutions() + 1);
        job.setFailedExecutions(job.getFailedExecutions() + 1);
        job.setLastExecutedAt(endTime);

        if (attemptCount <= job.getMaxRetries()) {
            long delaySeconds = calculateBackoffSeconds(
                    attemptCount, job.getRetryBackoffSeconds(), job.getRetryBackoffMultiplier());
            Instant retryAt = endTime.plusSeconds(delaySeconds);

            execLog.setStatus(ExecutionStatus.RETRYING);
            execLog.setNextRetryAt(retryAt);
            executionLogRepository.save(execLog);

            JobExecutionLog nextPending = createPendingLog(job, attemptCount + 1);
            job.setLastExecutionStatus(ExecutionStatus.RETRYING);
            job.setState(JobState.SCHEDULED);
            job.setNextFireTime(retryAt);
            jobRepository.save(job);
            jobCacheService.evict(job.getId());

            quartzSchedulerService.scheduleRetry(job, attemptCount + 1, retryAt, nextPending.getId());
            log.warn("Job failed jobId={} attempt={}/{} — scheduled retry in {}s at {}",
                    job.getId(), attemptCount, job.getMaxRetries() + 1, delaySeconds, retryAt);
        } else {
            execLog.setStatus(ExecutionStatus.FAILED);
            executionLogRepository.save(execLog);

            DeadLetterJob dlq = new DeadLetterJob();
            dlq.setJobId(job.getId());
            dlq.setJobType(job.getJobType());
            dlq.setPayload(job.getPayload());
            dlq.setFinalErrorMessage(errorMessage);
            dlq.setStackTrace(stackTrace);
            dlq.setTotalAttempts(attemptCount);
            dlq.setFailedAt(endTime);
            deadLetterJobRepository.save(dlq);

            job.setLastExecutionStatus(ExecutionStatus.FAILED);
            if (job.isRecurring()) {
                job.setState(JobState.SCHEDULED);
                job.setNextFireTime(quartzSchedulerService.getNextFireTime(job));
            } else {
                job.setState(JobState.DEAD_LETTER);
                job.setNextFireTime(null);
            }
            jobRepository.save(job);
            jobCacheService.evict(job.getId());

            log.error("Job exhausted retries jobId={} totalAttempts={} — moved to DLQ id={}",
                    job.getId(), attemptCount, dlq.getId());
        }
    }

    private void ensureJobExists(String jobId) {
        if (!jobRepository.existsById(jobId)) {
            throw new ResourceNotFoundException("Job not found: " + jobId);
        }
    }

    private String extractStackTrace(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        return sw.toString();
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
