package com.jobscheduler.repository;

import com.jobscheduler.model.ExecutionStatus;
import com.jobscheduler.model.JobExecutionLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobExecutionLogRepository extends JpaRepository<JobExecutionLog, String> {

    Page<JobExecutionLog> findByJobIdOrderByCreatedAtDesc(String jobId, Pageable pageable);

    List<JobExecutionLog> findByJobIdOrderByAttemptCountAscCreatedAtAsc(String jobId);

    Page<JobExecutionLog> findByStatusOrderByCreatedAtDesc(ExecutionStatus status, Pageable pageable);

    Optional<JobExecutionLog> findTopByJobIdOrderByCreatedAtDesc(String jobId);
}
