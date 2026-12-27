package com.jobscheduler.controller;
import com.jobscheduler.model.JobDefinition;
import com.jobscheduler.model.dto.CreateJobRequest;
import com.jobscheduler.service.JobService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController
@RequestMapping("/api/jobs")
public class JobController {
    private final JobService jobService;
    public JobController(JobService jobService){this.jobService=jobService;}
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public JobDefinition create(@Valid @RequestBody CreateJobRequest request){return jobService.create(request);}
    @GetMapping public List<JobDefinition> findAll(){return jobService.findAll();}
    @GetMapping("/{id}") public JobDefinition findOne(@PathVariable String id){return jobService.findById(id);}
    @PostMapping("/{id}/pause") public JobDefinition pause(@PathVariable String id){return jobService.pause(id);}
    @PostMapping("/{id}/resume") public JobDefinition resume(@PathVariable String id){return jobService.resume(id);}
    @PostMapping("/{id}/run") public JobDefinition runNow(@PathVariable String id){return jobService.runNow(id);}
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id){jobService.delete(id);}
}