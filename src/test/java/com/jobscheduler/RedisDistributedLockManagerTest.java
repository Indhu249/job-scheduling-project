package com.jobscheduler;

import com.jobscheduler.config.SchedulerProperties;
import com.jobscheduler.scheduler.RedisDistributedLockManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RedisDistributedLockManagerTest {

    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOps;
    private RedisDistributedLockManager lockManager;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        redisTemplate = mock(StringRedisTemplate.class);
        valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);

        SchedulerProperties properties = new SchedulerProperties();
        properties.setNodeId("node-alpha");
        properties.getLock().setKeyPrefix("lock:");
        properties.getLock().setIdempotencyPrefix("idem:");
        lockManager = new RedisDistributedLockManager(redisTemplate, properties);
    }

    @Test
    void acquireReturnsTokenWhenKeyAbsent() {
        when(valueOps.setIfAbsent(eq("lock:job-1"), anyString(), eq(Duration.ofSeconds(30))))
                .thenReturn(Boolean.TRUE);

        Optional<String> token = lockManager.tryAcquireLock("job-1", Duration.ofSeconds(30));

        assertThat(token).isPresent();
        assertThat(token.get()).startsWith("node-alpha:");
    }

    @Test
    void acquireReturnsEmptyWhenAlreadyHeld() {
        when(valueOps.setIfAbsent(eq("lock:job-1"), anyString(), eq(Duration.ofSeconds(30))))
                .thenReturn(Boolean.FALSE);

        Optional<String> token = lockManager.tryAcquireLock("job-1", Duration.ofSeconds(30));

        assertThat(token).isEmpty();
    }

    @Test
    void releaseExecutesAtomicLuaScript() {
        when(redisTemplate.execute(any(RedisScript.class), eq(List.of("lock:job-1")), eq("tok-1")))
                .thenReturn(1L);

        assertThat(lockManager.releaseLock("job-1", "tok-1")).isTrue();

        when(redisTemplate.execute(any(RedisScript.class), eq(List.of("lock:job-1")), eq("wrong-tok")))
                .thenReturn(0L);

        assertThat(lockManager.releaseLock("job-1", "wrong-tok")).isFalse();
    }

    @Test
    void renewExecutesAtomicLuaScriptWithMillis() {
        when(redisTemplate.execute(any(RedisScript.class), eq(List.of("lock:job-1")), eq("tok-1"), eq("45000")))
                .thenReturn(1L);

        assertThat(lockManager.renewLock("job-1", "tok-1", Duration.ofSeconds(45))).isTrue();
    }

    @Test
    void idempotencyKeyUsesSetIfAbsent() {
        when(valueOps.setIfAbsent(eq("idem:job-1:fire-99"), eq("node-alpha"), eq(Duration.ofMinutes(5))))
                .thenReturn(Boolean.TRUE, Boolean.FALSE);

        assertThat(lockManager.registerIdempotencyKey("job-1:fire-99", Duration.ofMinutes(5))).isTrue();
        assertThat(lockManager.registerIdempotencyKey("job-1:fire-99", Duration.ofMinutes(5))).isFalse();
    }
}
