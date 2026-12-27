package com.jobscheduler.model.dto;
import com.jobscheduler.model.ScheduleType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
public class CreateJobRequest {
    @NotBlank private String name;
    private String description;
    @NotNull private ScheduleType scheduleType;
    private LocalDateTime runAt;
    @Min(1) private Long intervalSeconds;
    public String getName(){return name;} public void setName(String v){name=v;}
    public String getDescription(){return description;} public void setDescription(String v){description=v;}
    public ScheduleType getScheduleType(){return scheduleType;} public void setScheduleType(ScheduleType v){scheduleType=v;}
    public LocalDateTime getRunAt(){return runAt;} public void setRunAt(LocalDateTime v){runAt=v;}
    public Long getIntervalSeconds(){return intervalSeconds;} public void setIntervalSeconds(Long v){intervalSeconds=v;}
}