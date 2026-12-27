package com.jobscheduler.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;
@Entity
@Table(name = "jobs")
public class JobDefinition {
    @Id private String id;
    @Column(nullable=false) private String name;
    private String description;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private ScheduleType scheduleType;
    private LocalDateTime runAt;
    private Long intervalSeconds;
    private LocalDateTime nextRunAt;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private JobStatus status = JobStatus.SCHEDULED;
    private LocalDateTime lastRunAt;
    @Column(length=1000) private String lastMessage;
    private LocalDateTime createdAt;
    @PrePersist void beforeSave() {
        if (id == null) id = UUID.randomUUID().toString();
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (status == null) status = JobStatus.SCHEDULED;
    }
    public String getId(){return id;} public void setId(String v){id=v;}
    public String getName(){return name;} public void setName(String v){name=v;}
    public String getDescription(){return description;} public void setDescription(String v){description=v;}
    public ScheduleType getScheduleType(){return scheduleType;} public void setScheduleType(ScheduleType v){scheduleType=v;}
    public LocalDateTime getRunAt(){return runAt;} public void setRunAt(LocalDateTime v){runAt=v;}
    public Long getIntervalSeconds(){return intervalSeconds;} public void setIntervalSeconds(Long v){intervalSeconds=v;}
    public LocalDateTime getNextRunAt(){return nextRunAt;} public void setNextRunAt(LocalDateTime v){nextRunAt=v;}
    public JobStatus getStatus(){return status;} public void setStatus(JobStatus v){status=v;}
    public LocalDateTime getLastRunAt(){return lastRunAt;} public void setLastRunAt(LocalDateTime v){lastRunAt=v;}
    public String getLastMessage(){return lastMessage;} public void setLastMessage(String v){lastMessage=v;}
    public LocalDateTime getCreatedAt(){return createdAt;}
}