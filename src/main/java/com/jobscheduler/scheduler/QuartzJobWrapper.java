package com.jobscheduler.scheduler;

import com.jobscheduler.service.JobExecutionService;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.Job;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.Date;

/**
 * Quartz Job wrapper that runs inside the clustered Quartz scheduler.
 * Annotated with {@link DisallowConcurrentExecution} to combine Quartz-level
 * cluster coordination with Redis distributed locking in {@link JobExecutionService}.
 * Immediately hands work off to the async worker pool so Quartz scheduler threads stay free.
 */
@DisallowConcurrentExecution
public class QuartzJobWrapper implements Job {

    public static final String DATA_JOB_ID = "jobId";
    public static final String DATA_ATTEMPT_COUNT = "attemptCount";
    public static final String DATA_EXECUTION_LOG_ID = "executionLogId";
    public static final String DATA_IS_RETRY = "isRetry";

    private static final Logger log = LoggerFactory.getLogger(QuartzJobWrapper.class);

    @Autowired
    private JobExecutionService jobExecutionService;

    @Override
    public void execute(JobExecutionContext context) throws JobExecutionException {
        JobDataMap mergedData = context.getMergedJobDataMap();
        String jobId = mergedData.getString(DATA_JOB_ID);
        int attemptCount = mergedData.containsKey(DATA_ATTEMPT_COUNT)
                ? mergedData.getInt(DATA_ATTEMPT_COUNT)
                : 1;
        String executionLogId = mergedData.getString(DATA_EXECUTION_LOG_ID);
        String fireInstanceId = context.getFireInstanceId();
        Date scheduledFireTime = context.getScheduledFireTime();
        Instant scheduledInstant = scheduledFireTime != null ? scheduledFireTime.toInstant() : Instant.now();

        if (jobId == null || jobId.isBlank()) {
            throw new JobExecutionException("Missing required jobId in Quartz JobDataMap");
        }

        log.info("Quartz fired jobId={} attempt={} fireInstanceId={} trigger={}",
                jobId, attemptCount, fireInstanceId, context.getTrigger().getKey());

        jobExecutionService.dispatchAsync(jobId, attemptCount, executionLogId, fireInstanceId, scheduledInstant);
    }
}
