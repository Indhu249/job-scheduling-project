package com.jobscheduler.model;

/**
 * Execution audit log statuses required for tracking every job run.
 */
public enum ExecutionStatus {
    PENDING,
    RUNNING,
    SUCCESS,
    FAILED,
    RETRYING
}
