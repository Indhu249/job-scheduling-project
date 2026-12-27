package com.jobscheduler.scheduler;

import com.jobscheduler.model.JobDefinition;
import com.jobscheduler.model.ScheduleType;
import com.jobscheduler.service.InvalidJobRequestException;
import com.jobscheduler.service.JobSchedulingException;
import org.quartz.CronExpression;
import org.quartz.CronScheduleBuilder;
import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.SimpleScheduleBuilder;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.quartz.TriggerKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Date;
import java.util.TimeZone;
import java.util.UUID;

@Service
public class QuartzSchedulerService {

    private static final Logger log = LoggerFactory.getLogger(QuartzSchedulerService.class);
    private static final String PRIMARY_TRIGGER_PREFIX = "trigger-";
    private static final String RETRY_TRIGGER_PREFIX = "retry-";
    private static final String IMMEDIATE_TRIGGER_PREFIX = "now-";

    private final Scheduler scheduler;

    public QuartzSchedulerService(Scheduler scheduler) {
        this.scheduler = scheduler;
    }

    public Instant scheduleJob(JobDefinition job, String initialExecutionLogId) {
        try {
            JobKey jobKey = jobKey(job);
            JobDetail jobDetail = JobBuilder.newJob(QuartzJobWrapper.class)
                    .withIdentity(jobKey)
                    .withDescription(job.getDescription())
                    .storeDurably(true)
                    .usingJobData(QuartzJobWrapper.DATA_JOB_ID, job.getId())
                    .build();

            Trigger trigger = buildPrimaryTrigger(job, jobDetail, initialExecutionLogId);

            if (scheduler.checkExists(jobKey)) {
                scheduler.deleteJob(jobKey);
            }
            Date firstFire = scheduler.scheduleJob(jobDetail, trigger);
            Instant nextFire = firstFire != null ? firstFire.toInstant() : null;
            log.info("Scheduled Quartz job id={} group={} type={} nextFireTime={}",
                    job.getId(), job.getJobGroup(), job.getScheduleType(), nextFire);
            return nextFire;
        } catch (SchedulerException ex) {
            throw new JobSchedulingException("Failed to schedule job " + job.getId() + ": " + ex.getMessage(), ex);
        }
    }

    public Instant rescheduleJob(JobDefinition job) {
        try {
            JobKey jobKey = jobKey(job);
            if (!scheduler.checkExists(jobKey)) {
                return scheduleJob(job, null);
            }
            JobDetail jobDetail = scheduler.getJobDetail(jobKey);
            TriggerKey primaryKey = primaryTriggerKey(job);
            Trigger newTrigger = buildPrimaryTrigger(job, jobDetail, null);

            Date nextFire;
            if (scheduler.checkExists(primaryKey)) {
                nextFire = scheduler.rescheduleJob(primaryKey, newTrigger);
            } else {
                nextFire = scheduler.scheduleJob(newTrigger);
            }
            Instant result = nextFire != null ? nextFire.toInstant() : null;
            log.info("Rescheduled Quartz job id={} type={} nextFireTime={}",
                    job.getId(), job.getScheduleType(), result);
            return result;
        } catch (SchedulerException ex) {
            throw new JobSchedulingException("Failed to reschedule job " + job.getId() + ": " + ex.getMessage(), ex);
        }
    }

    public void scheduleRetry(JobDefinition job, int nextAttempt, Instant runAt, String executionLogId) {
        try {
            JobKey jobKey = jobKey(job);
            if (!scheduler.checkExists(jobKey)) {
                JobDetail jobDetail = JobBuilder.newJob(QuartzJobWrapper.class)
                        .withIdentity(jobKey)
                        .storeDurably(true)
                        .usingJobData(QuartzJobWrapper.DATA_JOB_ID, job.getId())
                        .build();
                scheduler.addJob(jobDetail, true);
            }

            String triggerName = RETRY_TRIGGER_PREFIX + job.getId() + "-a" + nextAttempt + "-"
                    + UUID.randomUUID().toString().substring(0, 8);
            Trigger retryTrigger = TriggerBuilder.newTrigger()
                    .withIdentity(triggerName, job.getJobGroup())
                    .forJob(jobKey)
                    .usingJobData(QuartzJobWrapper.DATA_JOB_ID, job.getId())
                    .usingJobData(QuartzJobWrapper.DATA_ATTEMPT_COUNT, nextAttempt)
                    .usingJobData(QuartzJobWrapper.DATA_EXECUTION_LOG_ID, executionLogId)
                    .usingJobData(QuartzJobWrapper.DATA_IS_RETRY, true)
                    .startAt(Date.from(runAt))
                    .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                            .withMisfireHandlingInstructionFireNow())
                    .build();

            scheduler.scheduleJob(retryTrigger);
            log.info("Scheduled retry trigger={} for jobId={} attempt={} at={}",
                    triggerName, job.getId(), nextAttempt, runAt);
        } catch (SchedulerException ex) {
            throw new JobSchedulingException("Failed to schedule retry for job " + job.getId(), ex);
        }
    }

    public void triggerNow(JobDefinition job, String executionLogId) {
        try {
            JobKey jobKey = jobKey(job);
            if (!scheduler.checkExists(jobKey)) {
                JobDetail jobDetail = JobBuilder.newJob(QuartzJobWrapper.class)
                        .withIdentity(jobKey)
                        .storeDurably(true)
                        .usingJobData(QuartzJobWrapper.DATA_JOB_ID, job.getId())
                        .build();
                scheduler.addJob(jobDetail, true);
            }

            String triggerName = IMMEDIATE_TRIGGER_PREFIX + job.getId() + "-"
                    + UUID.randomUUID().toString().substring(0, 8);
            TriggerBuilder<Trigger> builder = TriggerBuilder.newTrigger()
                    .withIdentity(triggerName, job.getJobGroup())
                    .forJob(jobKey)
                    .usingJobData(QuartzJobWrapper.DATA_JOB_ID, job.getId())
                    .usingJobData(QuartzJobWrapper.DATA_ATTEMPT_COUNT, 1)
                    .startNow();

            if (executionLogId != null) {
                builder.usingJobData(QuartzJobWrapper.DATA_EXECUTION_LOG_ID, executionLogId);
            }

            scheduler.scheduleJob(builder.build());
            log.info("Triggered immediate execution for jobId={} trigger={}", job.getId(), triggerName);
        } catch (SchedulerException ex) {
            throw new JobSchedulingException("Failed to trigger job " + job.getId(), ex);
        }
    }

    public void pauseJob(JobDefinition job) {
        try {
            JobKey jobKey = jobKey(job);
            if (scheduler.checkExists(jobKey)) {
                scheduler.pauseJob(jobKey);
                log.info("Paused Quartz job id={} group={}", job.getId(), job.getJobGroup());
            }
        } catch (SchedulerException ex) {
            throw new JobSchedulingException("Failed to pause job " + job.getId(), ex);
        }
    }

    public Instant resumeJob(JobDefinition job) {
        try {
            JobKey jobKey = jobKey(job);
            if (scheduler.checkExists(jobKey)) {
                scheduler.resumeJob(jobKey);
                log.info("Resumed Quartz job id={} group={}", job.getId(), job.getJobGroup());
                return getNextFireTime(job);
            }
            return null;
        } catch (SchedulerException ex) {
            throw new JobSchedulingException("Failed to resume job " + job.getId(), ex);
        }
    }

    public void deleteJob(JobDefinition job) {
        try {
            JobKey jobKey = jobKey(job);
            if (scheduler.checkExists(jobKey)) {
                scheduler.deleteJob(jobKey);
                log.info("Deleted Quartz job id={} group={}", job.getId(), job.getJobGroup());
            }
        } catch (SchedulerException ex) {
            throw new JobSchedulingException("Failed to delete job " + job.getId(), ex);
        }
    }

    public Instant getNextFireTime(JobDefinition job) {
        try {
            Trigger trigger = scheduler.getTrigger(primaryTriggerKey(job));
            if (trigger != null && trigger.getNextFireTime() != null) {
                return trigger.getNextFireTime().toInstant();
            }
            return null;
        } catch (SchedulerException ex) {
            return null;
        }
    }

    public void validateCronExpression(String cronExpression) {
        if (cronExpression == null || cronExpression.isBlank() || !CronExpression.isValidExpression(cronExpression)) {
            throw new InvalidJobRequestException("Invalid Quartz cron expression: " + cronExpression);
        }
    }

    private Trigger buildPrimaryTrigger(JobDefinition job, JobDetail jobDetail, String executionLogId) {
        TriggerBuilder<Trigger> builder = TriggerBuilder.newTrigger()
                .withIdentity(primaryTriggerKey(job))
                .forJob(jobDetail)
                .usingJobData(QuartzJobWrapper.DATA_JOB_ID, job.getId())
                .usingJobData(QuartzJobWrapper.DATA_ATTEMPT_COUNT, 1);

        if (executionLogId != null) {
            builder.usingJobData(QuartzJobWrapper.DATA_EXECUTION_LOG_ID, executionLogId);
        }

        ScheduleType scheduleType = job.getScheduleType();
        return switch (scheduleType) {
            case IMMEDIATE -> builder
                    .startNow()
                    .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                            .withMisfireHandlingInstructionFireNow())
                    .build();
            case ONE_TIME_DELAYED -> builder
                    .startAt(Date.from(job.getRunAt()))
                    .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                            .withMisfireHandlingInstructionFireNow())
                    .build();
            case CRON -> {
                validateCronExpression(job.getCronExpression());
                TimeZone tz = TimeZone.getTimeZone(job.getTimeZone() != null ? job.getTimeZone() : "UTC");
                yield builder
                        .withSchedule(CronScheduleBuilder.cronSchedule(job.getCronExpression())
                                .inTimeZone(tz)
                                .withMisfireHandlingInstructionFireAndProceed())
                        .build();
            }
            case FIXED_INTERVAL -> builder
                    .startAt(job.getRunAt() != null ? Date.from(job.getRunAt()) : new Date())
                    .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                            .withIntervalInSeconds(Math.toIntExact(job.getIntervalSeconds()))
                            .repeatForever()
                            .withMisfireHandlingInstructionNextWithExistingCount())
                    .build();
        };
    }

    private JobKey jobKey(JobDefinition job) {
        return JobKey.jobKey(job.getId(), job.getJobGroup());
    }

    private TriggerKey primaryTriggerKey(JobDefinition job) {
        return TriggerKey.triggerKey(PRIMARY_TRIGGER_PREFIX + job.getId(), job.getJobGroup());
    }
}
