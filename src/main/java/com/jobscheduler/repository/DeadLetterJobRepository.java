package com.jobscheduler.repository;

import com.jobscheduler.model.DeadLetterJob;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DeadLetterJobRepository extends JpaRepository<DeadLetterJob, String> {

    Page<DeadLetterJob> findByReplayedOrderByFailedAtDesc(boolean replayed, Pageable pageable);

    List<DeadLetterJob> findByJobIdOrderByFailedAtDesc(String jobId);
}
