package com.jobscheduler.scheduler;
import com.jobscheduler.service.JobService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
@Component
public class JobScheduler {
    private final JobService jobService;
    public JobScheduler(JobService jobService){this.jobService=jobService;}
    @Scheduled(fixedDelayString="${scheduler.poll-interval-ms:5000}")
    public void checkForDueJobs(){jobService.executeDueJobs();}
}