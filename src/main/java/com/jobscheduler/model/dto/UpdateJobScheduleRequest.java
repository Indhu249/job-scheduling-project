package com.jobscheduler.model.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.jobscheduler.model.ScheduleType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public class UpdateJobScheduleRequest {

    @Size(max = 150, message = "name must not exceed 150 characters")
    private String name;

    @Size(max = 500, message = "description must not exceed 500 characters")
    private String description;

    private JsonNode payload;

    private ScheduleType scheduleType;

    private String cronExpression;

    @Min(value = 1, message = "intervalSeconds must be at least 1")
    private Long intervalSeconds;

    private Instant runAt;

    @Size(max = 64, message = "timeZone must not exceed 64 characters")
    private String timeZone;

    @Min(value = 0, message = "maxRetries must be >= 0")
    private Integer maxRetries;

    @Min(value = 1, message = "retryBackoffSeconds must be >= 1")
    private Long retryBackoffSeconds;

    @DecimalMin(value = "1.0", message = "retryBackoffMultiplier must be >= 1.0")
    private Double retryBackoffMultiplier;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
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

    public Integer getMaxRetries() {
        return maxRetries;
    }

    public void setMaxRetries(Integer maxRetries) {
        this.maxRetries = maxRetries;
    }

    public Long getRetryBackoffSeconds() {
        return retryBackoffSeconds;
    }

    public void setRetryBackoffSeconds(Long retryBackoffSeconds) {
        this.retryBackoffSeconds = retryBackoffSeconds;
    }

    public Double getRetryBackoffMultiplier() {
        return retryBackoffMultiplier;
    }

    public void setRetryBackoffMultiplier(Double retryBackoffMultiplier) {
        this.retryBackoffMultiplier = retryBackoffMultiplier;
    }
}
