package com.jobscheduler.controller;

import com.jobscheduler.model.JobState;
import com.jobscheduler.model.dto.CreateJobRequest;
import com.jobscheduler.model.dto.JobResponse;
import com.jobscheduler.model.dto.JobTypeInfo;
import com.jobscheduler.model.dto.UpdateJobScheduleRequest;
import com.jobscheduler.service.JobService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/jobs")
public class JobController {

    private final JobService jobService;

    public JobController(JobService jobService) {
        this.jobService = jobService;
    }

    @PostMapping
    public ResponseEntity<JobResponse> create(@Valid @RequestBody CreateJobRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(jobService.createJob(body));
    }

    @GetMapping
    public Page<JobResponse> findAll(
            @RequestParam(required = false) JobState state,
            @RequestParam(required = false) String jobType,
            @RequestParam(required = false) String jobGroup,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable paging) {
        return jobService.listJobs(state, jobType, jobGroup, paging);
    }

    @GetMapping("/types")
    public List<JobTypeInfo> supportedTypes() {
        return jobService.listJobTypes();
    }

    @GetMapping("/{jobId}")
    public JobResponse findOne(@PathVariable String jobId) {
        return jobService.getJob(jobId);
    }

    @PutMapping("/{jobId}")
    public JobResponse reschedule(@PathVariable String jobId,
                                  @Valid @RequestBody UpdateJobScheduleRequest body) {
        return jobService.updateSchedule(jobId, body);
    }

    @PostMapping("/{jobId}/pause")
    public JobResponse pause(@PathVariable String jobId) {
        return jobService.pauseJob(jobId);
    }

    @PostMapping("/{jobId}/resume")
    public JobResponse resume(@PathVariable String jobId) {
        return jobService.resumeJob(jobId);
    }

    @PostMapping("/{jobId}/trigger")
    public ResponseEntity<JobResponse> trigger(@PathVariable String jobId) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(jobService.triggerJobNow(jobId));
    }

    @DeleteMapping("/{jobId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable String jobId) {
        jobService.deleteJob(jobId);
    }
}
