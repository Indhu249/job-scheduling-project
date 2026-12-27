package com.jobscheduler.model.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobscheduler.model.DeadLetterJob;

import java.time.Instant;

public class DeadLetterJobResponse {

    private String id;
    private String jobId;
    private String jobType;
    private JsonNode payload;
    private String finalErrorMessage;
    private String stackTrace;
    private int totalAttempts;
    private Instant failedAt;
    private boolean replayed;
    private Instant replayedAt;

    public static DeadLetterJobResponse fromEntity(DeadLetterJob entity, ObjectMapper objectMapper) {
        DeadLetterJobResponse r = new DeadLetterJobResponse();
        r.setId(entity.getId());
        r.setJobId(entity.getJobId());
        r.setJobType(entity.getJobType());
        if (entity.getPayload() != null && !entity.getPayload().isBlank()) {
            try {
                r.setPayload(objectMapper.readTree(entity.getPayload()));
            } catch (Exception ignored) {
                r.setPayload(objectMapper.getNodeFactory().textNode(entity.getPayload()));
            }
        }
        r.setFinalErrorMessage(entity.getFinalErrorMessage());
        r.setStackTrace(entity.getStackTrace());
        r.setTotalAttempts(entity.getTotalAttempts());
        r.setFailedAt(entity.getFailedAt());
        r.setReplayed(entity.isReplayed());
        r.setReplayedAt(entity.getReplayedAt());
        return r;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getJobId() {
        return jobId;
    }

    public void setJobId(String jobId) {
        this.jobId = jobId;
    }

    public String getJobType() {
        return jobType;
    }

    public void setJobType(String jobType) {
        this.jobType = jobType;
    }

    public JsonNode getPayload() {
        return payload;
    }

    public void setPayload(JsonNode payload) {
        this.payload = payload;
    }

    public String getFinalErrorMessage() {
        return finalErrorMessage;
    }

    public void setFinalErrorMessage(String finalErrorMessage) {
        this.finalErrorMessage = finalErrorMessage;
    }

    public String getStackTrace() {
        return stackTrace;
    }

    public void setStackTrace(String stackTrace) {
        this.stackTrace = stackTrace;
    }

    public int getTotalAttempts() {
        return totalAttempts;
    }

    public void setTotalAttempts(int totalAttempts) {
        this.totalAttempts = totalAttempts;
    }

    public Instant getFailedAt() {
        return failedAt;
    }

    public void setFailedAt(Instant failedAt) {
        this.failedAt = failedAt;
    }

    public boolean isReplayed() {
        return replayed;
    }

    public void setReplayed(boolean replayed) {
        this.replayed = replayed;
    }

    public Instant getReplayedAt() {
        return replayedAt;
    }

    public void setReplayedAt(Instant replayedAt) {
        this.replayedAt = replayedAt;
    }
}
