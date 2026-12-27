package com.jobscheduler.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobscheduler.config.SchedulerProperties;
import com.jobscheduler.job.JobHandlerRegistry;
import com.jobscheduler.model.ExecutionStatus;
import com.jobscheduler.model.JobDefinition;
import com.jobscheduler.model.JobExecutionLog;
import com.jobscheduler.model.JobState;
import com.jobscheduler.model.ScheduleType;
import com.jobscheduler.model.dto.CreateJobRequest;
import com.jobscheduler.model.dto.JobResponse;
import com.jobscheduler.model.dto.JobTypeInfo;
import com.jobscheduler.model.dto.UpdateJobScheduleRequest;
import com.jobscheduler.repository.JobDefinitionRepository;
import com.jobscheduler.scheduler.QuartzSchedulerService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

@Service
public class JobService {

    private final JobDefinitionRepository jobRepository;
    private final JobHandlerRegistry handlerRegistry;
    private final QuartzSchedulerService quartzSchedulerService;
    private final JobExecutionService executionService;
    private final JobCacheService cacheService;
    private final SchedulerProperties properties;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    public JobService(JobDefinitionRepository jobRepository,
                      JobHandlerRegistry handlerRegistry,
                      QuartzSchedulerService quartzSchedulerService,
                      JobExecutionService executionService,
                      JobCacheService cacheService,
                      SchedulerProperties properties,
                      ObjectMapper objectMapper,
                      PlatformTransactionManager transactionManager) {
        this.jobRepository = jobRepository;
        this.handlerRegistry = handlerRegistry;
        this.quartzSchedulerService = quartzSchedulerService;
        this.executionService = executionService;
        this.cacheService = cacheService;
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public JobResponse createJob(CreateJobRequest request) {
        String normalizedType = request.getJobType().trim().toUpperCase();
        if (!handlerRegistry.supports(normalizedType)) {
            throw new InvalidJobRequestException(
                    "Unsupported jobType '" + request.getJobType() + "'. Available types: "
                            + handlerRegistry.getRegisteredTypes());
        }

        String timeZone = request.getTimeZone() != null && !request.getTimeZone().isBlank()
                ? request.getTimeZone()
                : "UTC";
        validateTimeZone(timeZone);

        Instant resolvedRunAt = resolveAndValidateSchedule(
                request.getScheduleType(),
                request.getCronExpression(),
                request.getIntervalSeconds(),
                request.getRunAt(),
                request.getDelaySeconds()
        );

        String serializedPayload = serializePayload(request.getPayload());

        record CreatedJob(JobDefinition job, JobExecutionLog pendingLog) {}
        CreatedJob created = transactionTemplate.execute(status -> {
            JobDefinition job = new JobDefinition();
            job.setName(request.getName().trim());
            job.setJobType(normalizedType);
            job.setJobGroup(request.getJobGroup() != null && !request.getJobGroup().isBlank()
                    ? request.getJobGroup().trim().toUpperCase()
                    : "DEFAULT");
            job.setDescription(request.getDescription());
            job.setPayload(serializedPayload);
            job.setScheduleType(request.getScheduleType());
            job.setCronExpression(request.getCronExpression());
            job.setIntervalSeconds(request.getIntervalSeconds());
            job.setRunAt(resolvedRunAt);
            job.setTimeZone(timeZone);
            job.setState(JobState.SCHEDULED);
            job.setMaxRetries(request.getMaxRetries() != null
                    ? request.getMaxRetries()
                    : properties.getRetry().getDefaultMaxRetries());
            job.setRetryBackoffSeconds(request.getRetryBackoffSeconds() != null
                    ? request.getRetryBackoffSeconds()
                    : properties.getRetry().getDefaultBackoffSeconds());
            job.setRetryBackoffMultiplier(request.getRetryBackoffMultiplier() != null
                    ? request.getRetryBackoffMultiplier()
                    : properties.getRetry().getDefaultBackoffMultiplier());
            job.setLastExecutionStatus(ExecutionStatus.PENDING);

            JobDefinition saved = jobRepository.save(job);
            JobExecutionLog pendingLog = executionService.createPendingLog(saved, 1);
            return new CreatedJob(saved, pendingLog);
        });

        JobDefinition saved = created.job();
        JobExecutionLog pendingLog = created.pendingLog();

        // Schedule in Quartz outside the DB transaction so Quartz's signalSchedulingChange()
        // wakes up the scheduler thread after job_definitions and pending log rows are committed.
        Instant nextFire;
        try {
            nextFire = quartzSchedulerService.scheduleJob(saved, pendingLog.getId());
        } catch (RuntimeException ex) {
            transactionTemplate.executeWithoutResult(status -> {
                executionService.deleteExecutionLog(pendingLog.getId());
                jobRepository.deleteById(saved.getId());
            });
            throw ex;
        }

        Integer updatedRows = transactionTemplate.execute(status ->
                jobRepository.updateNextFireTimeIfState(saved.getId(), nextFire, JobState.SCHEDULED));
        saved.setNextFireTime(nextFire);

        JobResponse response = JobResponse.fromEntity(saved, objectMapper);
        if (updatedRows != null && updatedRows > 0) {
            cacheService.put(response);
        }
        return response;
    }

    @Transactional(readOnly = true)
    public JobResponse getJob(String jobId) {
        Optional<JobResponse> cached = cacheService.get(jobId);
        if (cached.isPresent()) {
            return cached.get();
        }
        JobDefinition job = findJobOrThrow(jobId);
        JobResponse response = JobResponse.fromEntity(job, objectMapper);
        cacheService.put(response);
        return response;
    }

    @Transactional(readOnly = true)
    public Page<JobResponse> listJobs(JobState state, String jobType, String jobGroup, Pageable pageable) {
        String normalizedType = jobType != null && !jobType.isBlank() ? jobType.trim().toUpperCase() : null;
        String normalizedGroup = jobGroup != null && !jobGroup.isBlank() ? jobGroup.trim().toUpperCase() : null;
        return jobRepository.search(state, normalizedType, normalizedGroup, pageable)
                .map(job -> JobResponse.fromEntity(job, objectMapper));
    }

    public JobResponse updateSchedule(String jobId, UpdateJobScheduleRequest request) {
        record UpdatedJob(JobDefinition job, boolean scheduleChanged) {}
        UpdatedJob updated = transactionTemplate.execute(status -> {
            JobDefinition job = findJobOrThrow(jobId);

            if (request.getName() != null && !request.getName().isBlank()) {
                job.setName(request.getName().trim());
            }
            if (request.getDescription() != null) {
                job.setDescription(request.getDescription());
            }
            if (request.getPayload() != null) {
                job.setPayload(serializePayload(request.getPayload()));
            }
            if (request.getTimeZone() != null && !request.getTimeZone().isBlank()) {
                validateTimeZone(request.getTimeZone());
                job.setTimeZone(request.getTimeZone());
            }
            if (request.getMaxRetries() != null) {
                job.setMaxRetries(request.getMaxRetries());
            }
            if (request.getRetryBackoffSeconds() != null) {
                job.setRetryBackoffSeconds(request.getRetryBackoffSeconds());
            }
            if (request.getRetryBackoffMultiplier() != null) {
                job.setRetryBackoffMultiplier(request.getRetryBackoffMultiplier());
            }

            boolean scheduleChanged = request.getScheduleType() != null
                    || request.getCronExpression() != null
                    || request.getIntervalSeconds() != null
                    || request.getRunAt() != null
                    || request.getTimeZone() != null;

            if (scheduleChanged) {
                ScheduleType targetType = request.getScheduleType() != null
                        ? request.getScheduleType()
                        : job.getScheduleType();
                String targetCron = request.getCronExpression() != null
                        ? request.getCronExpression()
                        : job.getCronExpression();
                Long targetInterval = request.getIntervalSeconds() != null
                        ? request.getIntervalSeconds()
                        : job.getIntervalSeconds();
                Instant targetRunAt = request.getRunAt() != null
                        ? request.getRunAt()
                        : job.getRunAt();

                Instant resolvedRunAt = resolveAndValidateSchedule(
                        targetType, targetCron, targetInterval, targetRunAt, null);

                job.setScheduleType(targetType);
                job.setCronExpression(targetCron);
                job.setIntervalSeconds(targetInterval);
                job.setRunAt(resolvedRunAt);
                if (job.getState() != JobState.PAUSED) {
                    job.setState(JobState.SCHEDULED);
                }
            }

            JobDefinition saved = jobRepository.save(job);
            cacheService.evict(saved.getId());
            return new UpdatedJob(saved, scheduleChanged);
        });

        JobDefinition saved = updated.job();
        if (updated.scheduleChanged()) {
            Instant nextFire = quartzSchedulerService.rescheduleJob(saved);
            if (saved.getState() == JobState.PAUSED) {
                quartzSchedulerService.pauseJob(saved);
                saved.setNextFireTime(null);
                transactionTemplate.executeWithoutResult(status ->
                        jobRepository.updateNextFireTimeIfState(saved.getId(), null, JobState.PAUSED));
            } else {
                saved.setNextFireTime(nextFire);
                transactionTemplate.executeWithoutResult(status ->
                        jobRepository.updateNextFireTimeIfState(saved.getId(), nextFire, JobState.SCHEDULED));
            }
            cacheService.evict(saved.getId());
        }

        JobResponse response = JobResponse.fromEntity(saved, objectMapper);
        if (!updated.scheduleChanged() || saved.getState() == JobState.PAUSED) {
            cacheService.put(response);
        }
        return response;
    }

    @Transactional
    public JobResponse pauseJob(String jobId) {
        JobDefinition job = findJobOrThrow(jobId);
        quartzSchedulerService.pauseJob(job);
        job.setState(JobState.PAUSED);
        job.setNextFireTime(null);
        JobDefinition saved = jobRepository.save(job);
        cacheService.evict(saved.getId());
        return JobResponse.fromEntity(saved, objectMapper);
    }

    @Transactional
    public JobResponse resumeJob(String jobId) {
        JobDefinition job = findJobOrThrow(jobId);
        if (job.getState() != JobState.PAUSED) {
            throw new InvalidJobRequestException("Job " + jobId + " is not paused (current state: " + job.getState() + ")");
        }
        Instant nextFire = quartzSchedulerService.resumeJob(job);
        job.setState(JobState.SCHEDULED);
        job.setNextFireTime(nextFire);
        JobDefinition saved = jobRepository.save(job);
        cacheService.evict(saved.getId());
        return JobResponse.fromEntity(saved, objectMapper);
    }

    public JobResponse triggerJobNow(String jobId) {
        record TriggeredJob(JobDefinition job, JobExecutionLog pendingLog) {}
        TriggeredJob triggered = transactionTemplate.execute(status -> {
            JobDefinition job = findJobOrThrow(jobId);
            JobExecutionLog pendingLog = executionService.createPendingLog(job, 1);
            job.setLastExecutionStatus(ExecutionStatus.PENDING);
            JobDefinition saved = jobRepository.save(job);
            cacheService.evict(saved.getId());
            return new TriggeredJob(saved, pendingLog);
        });

        JobDefinition saved = triggered.job();
        quartzSchedulerService.triggerNow(saved, triggered.pendingLog().getId());
        return JobResponse.fromEntity(saved, objectMapper);
    }

    @Transactional
    public void deleteJob(String jobId) {
        JobDefinition job = findJobOrThrow(jobId);
        quartzSchedulerService.deleteJob(job);
        jobRepository.delete(job);
        cacheService.evict(jobId);
    }

    public List<JobTypeInfo> listJobTypes() {
        return handlerRegistry.listJobTypes();
    }

    private JobDefinition findJobOrThrow(String jobId) {
        return jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found: " + jobId));
    }

    private Instant resolveAndValidateSchedule(ScheduleType scheduleType,
                                               String cronExpression,
                                               Long intervalSeconds,
                                               Instant runAt,
                                               Long delaySeconds) {
        return switch (scheduleType) {
            case IMMEDIATE -> Instant.now();
            case ONE_TIME_DELAYED -> {
                if (runAt != null) {
                    if (runAt.isBefore(Instant.now().minusSeconds(1))) {
                        throw new InvalidJobRequestException("runAt must be in the future for ONE_TIME_DELAYED jobs");
                    }
                    yield runAt;
                }
                if (delaySeconds != null && delaySeconds > 0) {
                    yield Instant.now().plusSeconds(delaySeconds);
                }
                throw new InvalidJobRequestException(
                        "ONE_TIME_DELAYED job requires either 'runAt' (ISO-8601 instant) or positive 'delaySeconds'");
            }
            case CRON -> {
                quartzSchedulerService.validateCronExpression(cronExpression);
                yield null;
            }
            case FIXED_INTERVAL -> {
                if (intervalSeconds == null || intervalSeconds < 1) {
                    throw new InvalidJobRequestException("FIXED_INTERVAL job requires intervalSeconds >= 1");
                }
                yield runAt;
            }
        };
    }

    private void validateTimeZone(String timeZone) {
        try {
            ZoneId.of(timeZone);
        } catch (Exception ex) {
            throw new InvalidJobRequestException("Invalid timeZone: " + timeZone);
        }
    }

    private String serializePayload(JsonNode payload) {
        if (payload == null || payload.isNull()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new InvalidJobRequestException("Invalid JSON payload: " + ex.getMessage());
        }
    }
}
