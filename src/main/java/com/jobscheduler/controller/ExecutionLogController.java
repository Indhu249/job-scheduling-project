package com.jobscheduler.controller;

import com.jobscheduler.model.ExecutionStatus;
import com.jobscheduler.model.dto.DeadLetterJobResponse;
import com.jobscheduler.model.dto.ExecutionLogResponse;
import com.jobscheduler.service.JobExecutionService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class ExecutionLogController {

    private final JobExecutionService executionService;

    public ExecutionLogController(JobExecutionService executionService) {
        this.executionService = executionService;
    }

    @GetMapping("/executions")
    public Page<ExecutionLogResponse> allRuns(
            @RequestParam(required = false) ExecutionStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable paging) {
        return executionService.listExecutions(status, paging);
    }

    @GetMapping("/executions/{executionId}")
    public ExecutionLogResponse singleRun(@PathVariable String executionId) {
        return executionService.getExecutionLog(executionId);
    }

    @GetMapping("/jobs/{jobId}/executions")
    public Page<ExecutionLogResponse> runsForJob(
            @PathVariable String jobId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable paging) {
        return executionService.listJobExecutions(jobId, paging);
    }

    @GetMapping("/dlq")
    public Page<DeadLetterJobResponse> dlqItems(
            @RequestParam(required = false) Boolean replayed,
            @PageableDefault(size = 20, sort = "failedAt", direction = Sort.Direction.DESC) Pageable paging) {
        return executionService.listDeadLetterJobs(replayed, paging);
    }

    @GetMapping("/jobs/{jobId}/dlq")
    public List<DeadLetterJobResponse> dlqForJob(@PathVariable String jobId) {
        return executionService.listDeadLetterJobsForJob(jobId);
    }

    @PostMapping("/dlq/{dlqId}/replay")
    public ResponseEntity<ExecutionLogResponse> replay(@PathVariable String dlqId) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(executionService.replayDeadLetterJob(dlqId));
    }
}
