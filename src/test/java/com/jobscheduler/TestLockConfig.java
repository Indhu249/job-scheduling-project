package com.jobscheduler;

import com.jobscheduler.scheduler.DistributedLockManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@TestConfiguration
public class TestLockConfig {

    @Bean
    @Primary
    public DistributedLockManager inMemoryDistributedLockManager() {
        return new InMemoryDistributedLockManager();
    }

    public static final class InMemoryDistributedLockManager implements DistributedLockManager {

        private record Lease(String token, Instant expiresAt) {
            boolean isExpired() {
                return Instant.now().isAfter(expiresAt);
            }
        }

        private final ConcurrentHashMap<String, Lease> locks = new ConcurrentHashMap<>();
        private final ConcurrentHashMap<String, Instant> idempotencyKeys = new ConcurrentHashMap<>();

        @Override
        public Optional<String> tryAcquireLock(String jobId, Duration ttl) {
            String token = "test-node:" + UUID.randomUUID();
            Instant expiry = Instant.now().plus(ttl);
            AtomicBoolean acquired = new AtomicBoolean(false);
            locks.compute(jobId, (k, existing) -> {
                if (existing == null || existing.isExpired()) {
                    acquired.set(true);
                    return new Lease(token, expiry);
                }
                return existing;
            });
            return acquired.get() ? Optional.of(token) : Optional.empty();
        }

        @Override
        public boolean releaseLock(String jobId, String token) {
            AtomicBoolean released = new AtomicBoolean(false);
            locks.computeIfPresent(jobId, (k, existing) -> {
                if (existing.token().equals(token)) {
                    released.set(true);
                    return null;
                }
                return existing;
            });
            return released.get();
        }

        @Override
        public boolean renewLock(String jobId, String token, Duration ttl) {
            AtomicBoolean renewed = new AtomicBoolean(false);
            locks.computeIfPresent(jobId, (k, existing) -> {
                if (existing.token().equals(token) && !existing.isExpired()) {
                    renewed.set(true);
                    return new Lease(token, Instant.now().plus(ttl));
                }
                return existing;
            });
            return renewed.get();
        }

        @Override
        public boolean registerIdempotencyKey(String executionKey, Duration ttl) {
            Instant expiry = Instant.now().plus(ttl);
            AtomicBoolean created = new AtomicBoolean(false);
            idempotencyKeys.compute(executionKey, (k, existing) -> {
                if (existing == null || Instant.now().isAfter(existing)) {
                    created.set(true);
                    return expiry;
                }
                return existing;
            });
            return created.get();
        }

        @Override
        public boolean isLocked(String jobId) {
            Lease lease = locks.get(jobId);
            return lease != null && !lease.isExpired();
        }

        public void clear() {
            locks.clear();
            idempotencyKeys.clear();
        }
    }
}
