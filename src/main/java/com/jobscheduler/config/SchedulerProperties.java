package com.jobscheduler.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "scheduler")
public class SchedulerProperties {

    private String nodeId = "scheduler-node-1";
    private WorkerPool workerPool = new WorkerPool();
    private Lock lock = new Lock();
    private Retry retry = new Retry();
    private Cache cache = new Cache();

    public String getNodeId() {
        return nodeId;
    }

    public void setNodeId(String nodeId) {
        this.nodeId = nodeId;
    }

    public WorkerPool getWorkerPool() {
        return workerPool;
    }

    public void setWorkerPool(WorkerPool workerPool) {
        this.workerPool = workerPool;
    }

    public Lock getLock() {
        return lock;
    }

    public void setLock(Lock lock) {
        this.lock = lock;
    }

    public Retry getRetry() {
        return retry;
    }

    public void setRetry(Retry retry) {
        this.retry = retry;
    }

    public Cache getCache() {
        return cache;
    }

    public void setCache(Cache cache) {
        this.cache = cache;
    }

    public static class WorkerPool {
        private int coreSize = 8;
        private int maxSize = 16;
        private int queueCapacity = 200;
        private int awaitTerminationSeconds = 30;

        public int getCoreSize() {
            return coreSize;
        }

        public void setCoreSize(int coreSize) {
            this.coreSize = coreSize;
        }

        public int getMaxSize() {
            return maxSize;
        }

        public void setMaxSize(int maxSize) {
            this.maxSize = maxSize;
        }

        public int getQueueCapacity() {
            return queueCapacity;
        }

        public void setQueueCapacity(int queueCapacity) {
            this.queueCapacity = queueCapacity;
        }

        public int getAwaitTerminationSeconds() {
            return awaitTerminationSeconds;
        }

        public void setAwaitTerminationSeconds(int awaitTerminationSeconds) {
            this.awaitTerminationSeconds = awaitTerminationSeconds;
        }
    }

    public static class Lock {
        private String keyPrefix = "scheduler:lock:job:";
        private String idempotencyPrefix = "scheduler:idempotency:";
        private long ttlSeconds = 120;
        private long idempotencyTtlSeconds = 3600;

        public String getKeyPrefix() {
            return keyPrefix;
        }

        public void setKeyPrefix(String keyPrefix) {
            this.keyPrefix = keyPrefix;
        }

        public String getIdempotencyPrefix() {
            return idempotencyPrefix;
        }

        public void setIdempotencyPrefix(String idempotencyPrefix) {
            this.idempotencyPrefix = idempotencyPrefix;
        }

        public long getTtlSeconds() {
            return ttlSeconds;
        }

        public void setTtlSeconds(long ttlSeconds) {
            this.ttlSeconds = ttlSeconds;
        }

        public long getIdempotencyTtlSeconds() {
            return idempotencyTtlSeconds;
        }

        public void setIdempotencyTtlSeconds(long idempotencyTtlSeconds) {
            this.idempotencyTtlSeconds = idempotencyTtlSeconds;
        }
    }

    public static class Retry {
        private int defaultMaxRetries = 3;
        private long defaultBackoffSeconds = 5;
        private double defaultBackoffMultiplier = 2.0;
        private long maxBackoffSeconds = 3600;

        public int getDefaultMaxRetries() {
            return defaultMaxRetries;
        }

        public void setDefaultMaxRetries(int defaultMaxRetries) {
            this.defaultMaxRetries = defaultMaxRetries;
        }

        public long getDefaultBackoffSeconds() {
            return defaultBackoffSeconds;
        }

        public void setDefaultBackoffSeconds(long defaultBackoffSeconds) {
            this.defaultBackoffSeconds = defaultBackoffSeconds;
        }

        public double getDefaultBackoffMultiplier() {
            return defaultBackoffMultiplier;
        }

        public void setDefaultBackoffMultiplier(double defaultBackoffMultiplier) {
            this.defaultBackoffMultiplier = defaultBackoffMultiplier;
        }

        public long getMaxBackoffSeconds() {
            return maxBackoffSeconds;
        }

        public void setMaxBackoffSeconds(long maxBackoffSeconds) {
            this.maxBackoffSeconds = maxBackoffSeconds;
        }
    }

    public static class Cache {
        private String jobKeyPrefix = "scheduler:cache:job:";
        private long ttlSeconds = 300;

        public String getJobKeyPrefix() {
            return jobKeyPrefix;
        }

        public void setJobKeyPrefix(String jobKeyPrefix) {
            this.jobKeyPrefix = jobKeyPrefix;
        }

        public long getTtlSeconds() {
            return ttlSeconds;
        }

        public void setTtlSeconds(long ttlSeconds) {
            this.ttlSeconds = ttlSeconds;
        }
    }
}
