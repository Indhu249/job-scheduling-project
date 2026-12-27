package com.jobscheduler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobscheduler.model.DeadLetterJob;
import com.jobscheduler.model.ExecutionStatus;
import com.jobscheduler.model.JobDefinition;
import com.jobscheduler.model.JobExecutionLog;
import com.jobscheduler.model.JobState;
import com.jobscheduler.repository.DeadLetterJobRepository;
import com.jobscheduler.repository.JobDefinitionRepository;
import com.jobscheduler.repository.JobExecutionLogRepository;
import com.jobscheduler.scheduler.DistributedLockManager;
import com.jobscheduler.service.JobExecutionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestLockConfig.class)
class JobSchedulerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JobDefinitionRepository jobRepository;

    @Autowired
    private JobExecutionLogRepository executionLogRepository;

    @Autowired
    private DeadLetterJobRepository deadLetterJobRepository;

    @Autowired
    private DistributedLockManager lockManager;

    @Autowired
    private JobExecutionService executionService;

    @Test
    void listsRegisteredSampleJobTypes() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/types"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.jobType == 'EMAIL_NOTIFICATION')]").exists())
                .andExpect(jsonPath("$[?(@.jobType == 'DATA_CLEANUP')]").exists())
                .andExpect(jsonPath("$[?(@.jobType == 'WEBHOOK_TRIGGER')]").exists());
    }

    @Test
    void schedulesAndExecutesImmediateEmailJobWithAuditLog() throws Exception {
        String body = """
                {
                  "name": "Welcome Email",
                  "jobType": "EMAIL_NOTIFICATION",
                  "scheduleType": "IMMEDIATE",
                  "payload": {
                    "to": "alice@example.com",
                    "subject": "Hello",
                    "body": "Welcome aboard!"
                  }
                }
                """;

        MvcResult created = mockMvc.perform(post("/api/v1/jobs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.jobType").value("EMAIL_NOTIFICATION"))
                .andExpect(jsonPath("$.state").value("SCHEDULED"))
                .andReturn();

        String jobId = extractId(created);

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            JobDefinition job = jobRepository.findById(jobId).orElseThrow();
            assertThat(job.getState()).isEqualTo(JobState.COMPLETED);
            assertThat(job.getLastExecutionStatus()).isEqualTo(ExecutionStatus.SUCCESS);
            assertThat(job.getTotalExecutions()).isEqualTo(1);
        });

        List<JobExecutionLog> logs = executionLogRepository.findByJobIdOrderByAttemptCountAscCreatedAtAsc(jobId);
        assertThat(logs).hasSize(1);
        JobExecutionLog logEntry = logs.get(0);
        assertThat(logEntry.getStatus()).isEqualTo(ExecutionStatus.SUCCESS);
        assertThat(logEntry.getStartTime()).isNotNull();
        assertThat(logEntry.getEndTime()).isNotNull();
        assertThat(logEntry.getAttemptCount()).isEqualTo(1);
        assertThat(logEntry.getResultPayload()).contains("alice@example.com");

        mockMvc.perform(get("/api/v1/jobs/{id}/executions", jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("SUCCESS"));
    }

    @Test
    void retriesTransientFailureWithBackoffAndEventuallySucceeds() throws Exception {
        String body = """
                {
                  "name": "Flaky Webhook",
                  "jobType": "WEBHOOK_TRIGGER",
                  "scheduleType": "IMMEDIATE",
                  "maxRetries": 2,
                  "retryBackoffSeconds": 1,
                  "retryBackoffMultiplier": 2.0,
                  "payload": {
                    "url": "https://example.com/hook",
                    "method": "POST",
                    "failUntilAttempt": 1
                  }
                }
                """;

        MvcResult created = mockMvc.perform(post("/api/v1/jobs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        String jobId = extractId(created);

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            JobDefinition job = jobRepository.findById(jobId).orElseThrow();
            assertThat(job.getState()).isEqualTo(JobState.COMPLETED);
            assertThat(job.getLastExecutionStatus()).isEqualTo(ExecutionStatus.SUCCESS);
            assertThat(job.getTotalExecutions()).isEqualTo(2);
            assertThat(job.getFailedExecutions()).isEqualTo(1);
        });

        List<JobExecutionLog> logs = executionLogRepository.findByJobIdOrderByAttemptCountAscCreatedAtAsc(jobId);
        assertThat(logs).hasSize(2);
        assertThat(logs.get(0).getAttemptCount()).isEqualTo(1);
        assertThat(logs.get(0).getStatus()).isEqualTo(ExecutionStatus.RETRYING);
        assertThat(logs.get(0).getErrorMessage()).contains("attempt 1");
        assertThat(logs.get(0).getStackTrace()).isNotBlank();
        assertThat(logs.get(0).getNextRetryAt()).isNotNull();

        assertThat(logs.get(1).getAttemptCount()).isEqualTo(2);
        assertThat(logs.get(1).getStatus()).isEqualTo(ExecutionStatus.SUCCESS);

        assertThat(deadLetterJobRepository.findByJobIdOrderByFailedAtDesc(jobId)).isEmpty();
    }

    @Test
    void movesPermanentlyFailingJobToDeadLetterQueueAndSupportsReplay() throws Exception {
        String body = """
                {
                  "name": "Permanent Fail Email",
                  "jobType": "EMAIL_NOTIFICATION",
                  "scheduleType": "IMMEDIATE",
                  "maxRetries": 1,
                  "retryBackoffSeconds": 1,
                  "retryBackoffMultiplier": 1.0,
                  "payload": {
                    "to": "ops@example.com",
                    "subject": "Alert",
                    "simulateFailure": true
                  }
                }
                """;

        MvcResult created = mockMvc.perform(post("/api/v1/jobs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        String jobId = extractId(created);

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            JobDefinition job = jobRepository.findById(jobId).orElseThrow();
            assertThat(job.getState()).isEqualTo(JobState.DEAD_LETTER);
            assertThat(job.getLastExecutionStatus()).isEqualTo(ExecutionStatus.FAILED);
        });

        List<DeadLetterJob> dlqEntries = deadLetterJobRepository.findByJobIdOrderByFailedAtDesc(jobId);
        assertThat(dlqEntries).hasSize(1);
        DeadLetterJob dlq = dlqEntries.get(0);
        assertThat(dlq.getTotalAttempts()).isEqualTo(2);
        assertThat(dlq.getFinalErrorMessage()).contains("Simulated SMTP delivery failure");
        assertThat(dlq.isReplayed()).isFalse();

        // Update payload so replay succeeds
        String fixPayload = """
                {
                  "payload": {
                    "to": "ops@example.com",
                    "subject": "Alert Resolved",
                    "simulateFailure": false
                  }
                }
                """;
        mockMvc.perform(put("/api/v1/jobs/{id}", jobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fixPayload))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/dlq/{dlqId}/replay", dlq.getId()))
                .andExpect(status().isAccepted());

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            JobDefinition job = jobRepository.findById(jobId).orElseThrow();
            assertThat(job.getState()).isEqualTo(JobState.COMPLETED);
            DeadLetterJob updated = deadLetterJobRepository.findById(dlq.getId()).orElseThrow();
            assertThat(updated.isReplayed()).isTrue();
            assertThat(updated.getReplayedAt()).isNotNull();
        });
    }

    @Test
    void supportsRecurringJobPauseResumeUpdateAndDelete() throws Exception {
        String createCron = """
                {
                  "name": "Nightly Cleanup",
                  "jobType": "DATA_CLEANUP",
                  "scheduleType": "CRON",
                  "cronExpression": "0 0 2 * * ?",
                  "payload": {
                    "targetTable": "audit_temp",
                    "retentionDays": 14
                  }
                }
                """;

        MvcResult created = mockMvc.perform(post("/api/v1/jobs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createCron))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scheduleType").value("CRON"))
                .andExpect(jsonPath("$.state").value("SCHEDULED"))
                .andReturn();

        String jobId = extractId(created);

        mockMvc.perform(post("/api/v1/jobs/{id}/pause", jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("PAUSED"));

        mockMvc.perform(post("/api/v1/jobs/{id}/resume", jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("SCHEDULED"));

        String updateToInterval = """
                {
                  "scheduleType": "FIXED_INTERVAL",
                  "intervalSeconds": 60
                }
                """;
        mockMvc.perform(put("/api/v1/jobs/{id}", jobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateToInterval))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scheduleType").value("FIXED_INTERVAL"))
                .andExpect(jsonPath("$.intervalSeconds").value(60));

        mockMvc.perform(delete("/api/v1/jobs/{id}", jobId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/jobs/{id}", jobId))
                .andExpect(status().isNotFound());
    }

    @Test
    void distributedLockPreventsDuplicateConcurrentExecution() {
        JobDefinition job = new JobDefinition();
        job.setName("Locked Job");
        job.setJobType("DATA_CLEANUP");
        job.setScheduleType(com.jobscheduler.model.ScheduleType.ONE_TIME_DELAYED);
        job.setRunAt(Instant.now().plusSeconds(300));
        job.setPayload("{\"targetTable\":\"sessions\",\"retentionDays\":7}");
        job.setState(JobState.SCHEDULED);
        job = jobRepository.save(job);

        Optional<String> heldToken = lockManager.tryAcquireLock(job.getId(), Duration.ofSeconds(30));
        assertThat(heldToken).isPresent();

        try {
            executionService.executeInternal(job.getId(), 1, null, "fire-locked-1", Instant.now());
            assertThat(executionLogRepository.findByJobIdOrderByAttemptCountAscCreatedAtAsc(job.getId())).isEmpty();
        } finally {
            lockManager.releaseLock(job.getId(), heldToken.get());
        }

        // First real run executes
        executionService.executeInternal(job.getId(), 1, null, "fire-unique-1", Instant.now());
        // Duplicate fireInstanceId is skipped by idempotency check
        executionService.executeInternal(job.getId(), 1, null, "fire-unique-1", Instant.now());

        List<JobExecutionLog> logs = executionLogRepository.findByJobIdOrderByAttemptCountAscCreatedAtAsc(job.getId());
        assertThat(logs).hasSize(1);
        assertThat(logs.get(0).getStatus()).isEqualTo(ExecutionStatus.SUCCESS);
    }

    @Test
    void rejectsInvalidJobTypeAndInvalidCron() throws Exception {
        String unknownType = """
                {
                  "name": "Bad Job",
                  "jobType": "NON_EXISTENT",
                  "scheduleType": "IMMEDIATE"
                }
                """;
        mockMvc.perform(post("/api/v1/jobs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unknownType))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());

        String badCron = """
                {
                  "name": "Bad Cron",
                  "jobType": "DATA_CLEANUP",
                  "scheduleType": "CRON",
                  "cronExpression": "NOT_A_CRON"
                }
                """;
        mockMvc.perform(post("/api/v1/jobs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badCron))
                .andExpect(status().isBadRequest());
    }

    private String extractId(MvcResult result) throws Exception {
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asText();
    }
}
