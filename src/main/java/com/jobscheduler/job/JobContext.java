package com.jobscheduler.job;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Instant;

public class JobContext {

    private final String jobId;
    private final String executionId;
    private final String jobType;
    private final String payloadJson;
    private final int attemptCount;
    private final int maxRetries;
    private final Instant scheduledTime;
    private final ObjectMapper objectMapper;

    public JobContext(String jobId,
                      String executionId,
                      String jobType,
                      String payloadJson,
                      int attemptCount,
                      int maxRetries,
                      Instant scheduledTime,
                      ObjectMapper objectMapper) {
        this.jobId = jobId;
        this.executionId = executionId;
        this.jobType = jobType;
        this.payloadJson = payloadJson;
        this.attemptCount = attemptCount;
        this.maxRetries = maxRetries;
        this.scheduledTime = scheduledTime;
        this.objectMapper = objectMapper;
    }

    public JsonNode payloadAsJson() {
        if (payloadJson == null || payloadJson.isBlank()) {
            return objectMapper.createObjectNode();
        }
        try {
            return objectMapper.readTree(payloadJson);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid JSON payload for job " + jobId + ": " + ex.getMessage(), ex);
        }
    }

    public String getJobId() {
        return jobId;
    }

    public String getExecutionId() {
        return executionId;
    }

    public String getJobType() {
        return jobType;
    }

    public String getPayloadJson() {
        return payloadJson;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public Instant getScheduledTime() {
        return scheduledTime;
    }
}
