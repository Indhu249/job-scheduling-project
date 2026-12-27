package com.jobscheduler.job;

import com.jobscheduler.model.dto.JobTypeInfo;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Factory / Registry that maps job type identifiers to {@link JobHandler} strategies.
 * Auto-registers all Spring-managed handlers and allows programmatic registration.
 */
@Component
public class JobHandlerRegistry {

    private final Map<String, JobHandler> handlers = new ConcurrentHashMap<>();

    public JobHandlerRegistry(List<JobHandler> discoveredHandlers) {
        for (JobHandler handler : discoveredHandlers) {
            register(handler);
        }
    }

    public void register(JobHandler handler) {
        String normalizedType = normalize(handler.getJobType());
        JobHandler existing = handlers.putIfAbsent(normalizedType, handler);
        if (existing != null) {
            throw new IllegalStateException("Duplicate JobHandler registered for type: " + normalizedType);
        }
    }

    public Optional<JobHandler> findHandler(String jobType) {
        if (jobType == null || jobType.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(handlers.get(normalize(jobType)));
    }

    public JobHandler getRequiredHandler(String jobType) {
        return findHandler(jobType)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unsupported jobType '" + jobType + "'. Registered types: " + getRegisteredTypes()));
    }

    public boolean supports(String jobType) {
        return findHandler(jobType).isPresent();
    }

    public List<String> getRegisteredTypes() {
        return handlers.keySet().stream().sorted().toList();
    }

    public List<JobTypeInfo> listJobTypes() {
        return handlers.values().stream()
                .map(h -> new JobTypeInfo(normalize(h.getJobType()), h.getDescription()))
                .sorted(Comparator.comparing(JobTypeInfo::jobType))
                .toList();
    }

    private String normalize(String jobType) {
        return jobType.trim().toUpperCase();
    }
}
