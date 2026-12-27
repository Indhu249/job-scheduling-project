package com.jobscheduler.scheduler;

import com.jobscheduler.config.SchedulerProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

/**
 * Redis-backed distributed lock manager using atomic SET NX PX acquisition
 * and Lua scripts for owner-verified lock release and TTL renewal.
 */
@Component
@ConditionalOnProperty(prefix = "spring.cache", name = "type", havingValue = "redis", matchIfMissing = true)
public class RedisDistributedLockManager implements DistributedLockManager {

    private static final Logger log = LoggerFactory.getLogger(RedisDistributedLockManager.class);

    static final String UNLOCK_LUA_SCRIPT = """
            if redis.call('get', KEYS[1]) == ARGV[1] then
                return redis.call('del', KEYS[1])
            else
                return 0
            end
            """;

    static final String RENEW_LUA_SCRIPT = """
            if redis.call('get', KEYS[1]) == ARGV[1] then
                return redis.call('pexpire', KEYS[1], ARGV[2])
            else
                return 0
            end
            """;

    private final StringRedisTemplate redisTemplate;
    private final SchedulerProperties properties;
    private final DefaultRedisScript<Long> unlockScript;
    private final DefaultRedisScript<Long> renewScript;

    public RedisDistributedLockManager(StringRedisTemplate redisTemplate, SchedulerProperties properties) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
        this.unlockScript = new DefaultRedisScript<>(UNLOCK_LUA_SCRIPT, Long.class);
        this.renewScript = new DefaultRedisScript<>(RENEW_LUA_SCRIPT, Long.class);
    }

    @Override
    public Optional<String> tryAcquireLock(String jobId, Duration ttl) {
        String key = lockKey(jobId);
        String token = properties.getNodeId() + ":" + UUID.randomUUID();
        Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, token, ttl);
        if (Boolean.TRUE.equals(acquired)) {
            log.debug("Acquired Redis lock key={} token={} ttl={}", key, token, ttl);
            return Optional.of(token);
        }
        log.debug("Could not acquire Redis lock key={} (already held)", key);
        return Optional.empty();
    }

    @Override
    public boolean releaseLock(String jobId, String token) {
        String key = lockKey(jobId);
        Long result = redisTemplate.execute(unlockScript, Collections.singletonList(key), token);
        boolean released = Long.valueOf(1L).equals(result);
        log.debug("Release Redis lock key={} released={}", key, released);
        return released;
    }

    @Override
    public boolean renewLock(String jobId, String token, Duration ttl) {
        String key = lockKey(jobId);
        Long result = redisTemplate.execute(
                renewScript,
                Collections.singletonList(key),
                token,
                String.valueOf(ttl.toMillis())
        );
        return Long.valueOf(1L).equals(result);
    }

    @Override
    public boolean registerIdempotencyKey(String executionKey, Duration ttl) {
        String key = idempotencyKey(executionKey);
        Boolean created = redisTemplate.opsForValue().setIfAbsent(key, properties.getNodeId(), ttl);
        return Boolean.TRUE.equals(created);
    }

    @Override
    public boolean isLocked(String jobId) {
        Boolean exists = redisTemplate.hasKey(lockKey(jobId));
        return Boolean.TRUE.equals(exists);
    }

    private String lockKey(String jobId) {
        return properties.getLock().getKeyPrefix() + jobId;
    }

    private String idempotencyKey(String executionKey) {
        return properties.getLock().getIdempotencyPrefix() + executionKey;
    }
}
