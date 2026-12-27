package com.jobscheduler.repository;
import com.jobscheduler.model.JobDefinition;
import com.jobscheduler.model.JobStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;
public interface JobRepository extends JpaRepository<JobDefinition,String> {
    List<JobDefinition> findByStatusAndNextRunAtLessThanEqual(JobStatus status, LocalDateTime time);
}