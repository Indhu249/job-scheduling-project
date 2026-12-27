package com.jobscheduler.model.dto;

import com.jobscheduler.model.ExecutionStatus;
import com.jobscheduler.model.JobExecutionLog;

import java.time.Instant;

public class ExecutionLogResponse {

    private String id;
    private String jobId;
    private String jobType;
    private String quartzFireInstanceId;
    private String nodeId;
    private ExecutionStatus status;
    private Instant startTime;
    private Instant endTime;
    private Long durationMs;
    private int attemptCount;
    private Instant nextRetryAt;
    private String resultPayload;
    private String errorMessage;
    private String stackTrace;
    private Instant createdAt;

    public static ExecutionLogResponse fromEntity(JobExecutionLog log) {
        ExecutionLogResponse r = new ExecutionLogResponse();
        r.setId(log.getId());
        r.setJobId(log.getJobId());
        r.setJobType(log.getJobType());
        r.setQuartzFireInstanceId(log.getQuartzFireInstanceId());
        r.setNodeId(log.getNodeId());
        r.setStatus(log.getStatus());
        r.setStartTime(log.getStartTime());
        r.setEndTime(log.getEndTime());
        r.setDurationMs(log.getDurationMs());
        r.setAttemptCount(log.getAttemptCount());
        r.setNextRetryAt(log.getNextRetryAt());
        r.setResultPayload(log.getResultPayload());
        r.setErrorMessage(log.getErrorMessage());
        r.setStackTrace(log.getStackTrace());
        r.setCreatedAt(log.getCreatedAt());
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

    public String getQuartzFireInstanceId() {
        return quartzFireInstanceId;
    }

    public void setQuartzFireInstanceId(String quartzFireInstanceId) {
        this.quartzFireInstanceId = quartzFireInstanceId;
    }

    public String getNodeId() {
        return nodeId;
    }

    public void setNodeId(String nodeId) {
        this.nodeId = nodeId;
    }

    public ExecutionStatus getStatus() {
        return status;
    }

    public void setStatus(ExecutionStatus status) {
        this.status = status;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public void setStartTime(Instant startTime) {
        this.startTime = startTime;
    }

    public Instant getEndTime() {
        return endTime;
    }

    public void setEndTime(Instant endTime) {
        this.endTime = endTime;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(Long durationMs) {
        this.durationMs = durationMs;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public void setAttemptCount(int attemptCount) {
        this.attemptCount = attemptCount;
    }

    public Instant getNextRetryAt() {
        return nextRetryAt;
    }

    public void setNextRetryAt(Instant nextRetryAt) {
        this.nextRetryAt = nextRetryAt;
    }

    public String getResultPayload() {
        return resultPayload;
    }

    public void setResultPayload(String resultPayload) {
        this.resultPayload = resultPayload;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public String getStackTrace() {
        return stackTrace;
    }

    public void setStackTrace(String stackTrace) {
        this.stackTrace = stackTrace;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
