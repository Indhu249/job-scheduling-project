package com.jobscheduler.service;

import com.jobscheduler.model.dto.JobResponse;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class JobCacheService {

    public static final String JOBS_CACHE_NAME = "jobs";

    private final CacheManager cacheManager;

    public JobCacheService(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    public Optional<JobResponse> get(String jobId) {
        Cache cache = cacheManager.getCache(JOBS_CACHE_NAME);
        if (cache == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(cache.get(jobId, JobResponse.class));
    }

    public void put(JobResponse response) {
        Cache cache = cacheManager.getCache(JOBS_CACHE_NAME);
        if (cache != null && response != null && response.getId() != null) {
            cache.put(response.getId(), response);
        }
    }

    public void evict(String jobId) {
        Cache cache = cacheManager.getCache(JOBS_CACHE_NAME);
        if (cache != null) {
            cache.evict(jobId);
        }
    }
}
