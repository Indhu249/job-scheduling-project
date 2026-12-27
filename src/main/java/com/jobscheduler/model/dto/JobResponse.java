package com.jobscheduler.model.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobscheduler.model.ExecutionStatus;
import com.jobscheduler.model.JobDefinition;
import com.jobscheduler.model.JobState;
import com.jobscheduler.model.ScheduleType;

import java.io.Serializable;
import java.time.Instant;

public class JobResponse implements Serializable {

    private String id;
    private String name;
    private String jobType;
    private String jobGroup;
    private String description;
    private JsonNode payload;
    private ScheduleType scheduleType;
    private String cronExpression;
    private Long intervalSeconds;
    private Instant runAt;
    private String timeZone;
    private JobState state;
    private int maxRetries;
    private long retryBackoffSeconds;
    private double retryBackoffMultiplier;
    private long totalExecutions;
    private long failedExecutions;
    private ExecutionStatus lastExecutionStatus;
    private Instant lastExecutedAt;
    private Instant nextFireTime;
    private Instant createdAt;
    private Instant updatedAt;

    public static JobResponse fromEntity(JobDefinition entity, ObjectMapper objectMapper) {
        JobResponse r = new JobResponse();
        r.setId(entity.getId());
        r.setName(entity.getName());
        r.setJobType(entity.getJobType());
        r.setJobGroup(entity.getJobGroup());
        r.setDescription(entity.getDescription());
        if (entity.getPayload() != null && !entity.getPayload().isBlank()) {
            try {
                r.setPayload(objectMapper.readTree(entity.getPayload()));
            } catch (Exception ignored) {
                r.setPayload(objectMapper.getNodeFactory().textNode(entity.getPayload()));
            }
        }
        r.setScheduleType(entity.getScheduleType());
        r.setCronExpression(entity.getCronExpression());
        r.setIntervalSeconds(entity.getIntervalSeconds());
        r.setRunAt(entity.getRunAt());
        r.setTimeZone(entity.getTimeZone());
        r.setState(entity.getState());
        r.setMaxRetries(entity.getMaxRetries());
        r.setRetryBackoffSeconds(entity.getRetryBackoffSeconds());
        r.setRetryBackoffMultiplier(entity.getRetryBackoffMultiplier());
        r.setTotalExecutions(entity.getTotalExecutions());
        r.setFailedExecutions(entity.getFailedExecutions());
        r.setLastExecutionStatus(entity.getLastExecutionStatus());
        r.setLastExecutedAt(entity.getLastExecutedAt());
        r.setNextFireTime(entity.getNextFireTime());
        r.setCreatedAt(entity.getCreatedAt());
        r.setUpdatedAt(entity.getUpdatedAt());
        return r;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getJobType() {
        return jobType;
    }

    public void setJobType(String jobType) {
        this.jobType = jobType;
    }

    public String getJobGroup() {
        return jobGroup;
    }

    public void setJobGroup(String jobGroup) {
        this.jobGroup = jobGroup;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public JsonNode getPayload() {
        return payload;
    }

    public void setPayload(JsonNode payload) {
        this.payload = payload;
    }

    public ScheduleType getScheduleType() {
        return scheduleType;
    }

    public void setScheduleType(ScheduleType scheduleType) {
        this.scheduleType = scheduleType;
    }

    public String getCronExpression() {
        return cronExpression;
    }

    public void setCronExpression(String cronExpression) {
        this.cronExpression = cronExpression;
    }

    public Long getIntervalSeconds() {
        return intervalSeconds;
    }

    public void setIntervalSeconds(Long intervalSeconds) {
        this.intervalSeconds = intervalSeconds;
    }

    public Instant getRunAt() {
        return runAt;
    }

    public void setRunAt(Instant runAt) {
        this.runAt = runAt;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }

    public JobState getState() {
        return state;
    }

    public void setState(JobState state) {
        this.state = state;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public void setMaxRetries(int maxRetries) {
        this.maxRetries = maxRetries;
    }

    public long getRetryBackoffSeconds() {
        return retryBackoffSeconds;
    }

    public void setRetryBackoffSeconds(long retryBackoffSeconds) {
        this.retryBackoffSeconds = retryBackoffSeconds;
    }

    public double getRetryBackoffMultiplier() {
        return retryBackoffMultiplier;
    }

    public void setRetryBackoffMultiplier(double retryBackoffMultiplier) {
        this.retryBackoffMultiplier = retryBackoffMultiplier;
    }

    public long getTotalExecutions() {
        return totalExecutions;
    }

    public void setTotalExecutions(long totalExecutions) {
        this.totalExecutions = totalExecutions;
    }

    public long getFailedExecutions() {
        return failedExecutions;
    }

    public void setFailedExecutions(long failedExecutions) {
        this.failedExecutions = failedExecutions;
    }

    public ExecutionStatus getLastExecutionStatus() {
        return lastExecutionStatus;
    }

    public void setLastExecutionStatus(ExecutionStatus lastExecutionStatus) {
        this.lastExecutionStatus = lastExecutionStatus;
    }

    public Instant getLastExecutedAt() {
        return lastExecutedAt;
    }

    public void setLastExecutedAt(Instant lastExecutedAt) {
        this.lastExecutedAt = lastExecutedAt;
    }

    public Instant getNextFireTime() {
        return nextFireTime;
    }

    public void setNextFireTime(Instant nextFireTime) {
        this.nextFireTime = nextFireTime;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
