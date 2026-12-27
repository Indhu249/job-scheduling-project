package com.jobscheduler.job;

/**
 * Strategy interface for background job handlers.
 * Any Spring bean implementing this interface is automatically discovered
 * and registered in {@link JobHandlerRegistry}.
 */
public interface JobHandler {

    /**
     * Unique job type identifier (e.g., EMAIL_NOTIFICATION).
     */
    String getJobType();

    /**
     * Human-readable description of what this job handler performs.
     */
    String getDescription();

    /**
     * Executes the job logic and optionally returns a JSON or text summary result.
     */
    String execute(JobContext context) throws Exception;
}
