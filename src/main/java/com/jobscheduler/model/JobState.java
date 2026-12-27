package com.jobscheduler.model;

/**
 * Lifecycle state of a persisted job definition.
 */
public enum JobState {
    SCHEDULED,
    PAUSED,
    RUNNING,
    COMPLETED,
    FAILED,
    DEAD_LETTER
}
