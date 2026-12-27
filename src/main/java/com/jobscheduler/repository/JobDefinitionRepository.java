package com.jobscheduler.repository;

import com.jobscheduler.model.JobDefinition;
import com.jobscheduler.model.JobState;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface JobDefinitionRepository extends JpaRepository<JobDefinition, String> {

    @Query("""
            SELECT j FROM JobDefinition j
            WHERE (:state IS NULL OR j.state = :state)
              AND (:jobType IS NULL OR j.jobType = :jobType)
              AND (:jobGroup IS NULL OR j.jobGroup = :jobGroup)
            """)
    Page<JobDefinition> search(
            @Param("state") JobState state,
            @Param("jobType") String jobType,
            @Param("jobGroup") String jobGroup,
            Pageable pageable
    );

    @Modifying
    @Query("UPDATE JobDefinition j SET j.nextFireTime = :nextFireTime WHERE j.id = :id AND j.state = :expectedState")
    int updateNextFireTimeIfState(
            @Param("id") String id,
            @Param("nextFireTime") Instant nextFireTime,
            @Param("expectedState") JobState expectedState
    );
}
