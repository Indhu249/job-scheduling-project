package com.jobscheduler.service;
import com.jobscheduler.model.*;
import com.jobscheduler.model.dto.CreateJobRequest;
import com.jobscheduler.repository.JobRepository;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;
@Service
public class JobService {
    private final JobRepository repository;
    public JobService(JobRepository repository){this.repository=repository;}
    public JobDefinition create(CreateJobRequest request){
        validate(request);
        JobDefinition job=new JobDefinition();
        job.setName(request.getName()); job.setDescription(request.getDescription());
        job.setScheduleType(request.getScheduleType()); job.setRunAt(request.getRunAt());
        job.setIntervalSeconds(request.getIntervalSeconds());
        job.setNextRunAt(request.getScheduleType()==ScheduleType.ONE_TIME
            ? request.getRunAt() : LocalDateTime.now().plusSeconds(request.getIntervalSeconds()));
        job.setStatus(JobStatus.SCHEDULED);
        return repository.save(job);
    }
    public List<JobDefinition> findAll(){return repository.findAll();}
    public JobDefinition findById(String id){return getJob(id);}
    public JobDefinition pause(String id){JobDefinition job=getJob(id); job.setStatus(JobStatus.PAUSED); return repository.save(job);}
    public JobDefinition resume(String id){
        JobDefinition job=getJob(id);
        if(job.getStatus()!=JobStatus.PAUSED) throw new IllegalStateException("Only paused jobs can be resumed");
        job.setStatus(JobStatus.SCHEDULED);
        if(job.getNextRunAt()==null || !job.getNextRunAt().isAfter(LocalDateTime.now())){
            job.setNextRunAt(job.getScheduleType()==ScheduleType.ONE_TIME
                ? LocalDateTime.now() : LocalDateTime.now().plusSeconds(job.getIntervalSeconds()));
        }
        return repository.save(job);
    }
    public JobDefinition runNow(String id){
        JobDefinition job=getJob(id); execute(job); return repository.save(job);
    }
    public void delete(String id){repository.delete(getJob(id));}
    private JobDefinition getJob(String id){return repository.findById(id).orElseThrow(()->new IllegalArgumentException("Job not found: "+id));}
    private void validate(CreateJobRequest request){
        if(request.getScheduleType()==ScheduleType.ONE_TIME && request.getRunAt()==null)
            throw new IllegalArgumentException("runAt is required for ONE_TIME jobs");
        if(request.getScheduleType()==ScheduleType.FIXED_INTERVAL &&
            (request.getIntervalSeconds()==null || request.getIntervalSeconds()<1))
            throw new IllegalArgumentException("intervalSeconds must be at least 1");
        if(request.getScheduleType()==ScheduleType.ONE_TIME && request.getRunAt().isBefore(LocalDateTime.now()))
            throw new IllegalArgumentException("runAt must be in the future");
    }
    public void executeDueJobs(){
        List<JobDefinition> jobs=repository.findByStatusAndNextRunAtLessThanEqual(JobStatus.SCHEDULED,LocalDateTime.now());
        for(JobDefinition job:jobs){execute(job); repository.save(job);}
    }
    private void execute(JobDefinition job){
        job.setStatus(JobStatus.RUNNING); job.setLastRunAt(LocalDateTime.now());
        job.setLastMessage("Sample job executed successfully.");
        if(job.getScheduleType()==ScheduleType.ONE_TIME){job.setStatus(JobStatus.COMPLETED); job.setNextRunAt(null);}
        else {job.setStatus(JobStatus.SCHEDULED); job.setNextRunAt(LocalDateTime.now().plusSeconds(job.getIntervalSeconds()));}
    }
}