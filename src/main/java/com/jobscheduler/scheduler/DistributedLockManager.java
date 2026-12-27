package com.jobscheduler.scheduler;

import java.time.Duration;
import java.util.Optional;

/**
 * Contract for distributed locking and execution idempotency guards.
 */
public interface DistributedLockManager {

    /**
     * Attempts to acquire an exclusive lock for the given job.
     *
     * @param jobId unique job identifier
     * @param ttl   maximum time the lock should be held before auto-expiry
     * @return a unique lock ownership token if acquired, or empty if already locked
     */
    Optional<String> tryAcquireLock(String jobId, Duration ttl);

    /**
     * Releases the lock only if the caller still owns it (matches the token).
     *
     * @param jobId unique job identifier
     * @param token ownership token returned by {@link #tryAcquireLock}
     * @return true if released, false if not owned or already expired
     */
    boolean releaseLock(String jobId, String token);

    /**
     * Extends the lock TTL if the caller still owns it.
     *
     * @param jobId unique job identifier
     * @param token ownership token returned by {@link #tryAcquireLock}
     * @param ttl   new TTL duration
     * @return true if renewed, false if not owned or already expired
     */
    boolean renewLock(String jobId, String token, Duration ttl);

    /**
     * Registers a one-time idempotency token for a specific job fire instance.
     *
     * @param executionKey unique key identifying a single fire instance
     * @param ttl          how long to remember the execution key
     * @return true if this is the first time seeing the key, false if it was already registered
     */
    boolean registerIdempotencyKey(String executionKey, Duration ttl);

    /**
     * Checks whether a lock is currently held for the given job.
     */
    boolean isLocked(String jobId);
}
