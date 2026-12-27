-- ============================================================================
-- Custom Job Scheduling System tables: definitions, execution logs, and DLQ
-- ============================================================================

CREATE TABLE IF NOT EXISTS job_definitions (
    id                      VARCHAR(36)  NOT NULL,
    name                    VARCHAR(150) NOT NULL,
    job_type                VARCHAR(100) NOT NULL,
    job_group               VARCHAR(100) NOT NULL DEFAULT 'DEFAULT',
    description             VARCHAR(500) NULL,
    payload                 LONGTEXT     NULL,
    schedule_type           VARCHAR(32)  NOT NULL,
    cron_expression         VARCHAR(120) NULL,
    interval_seconds        BIGINT       NULL,
    run_at                  DATETIME(6)  NULL,
    time_zone               VARCHAR(64)  NOT NULL DEFAULT 'UTC',
    state                   VARCHAR(32)  NOT NULL,
    max_retries             INT          NOT NULL DEFAULT 3,
    retry_backoff_seconds   BIGINT       NOT NULL DEFAULT 5,
    retry_backoff_multiplier DOUBLE      NOT NULL DEFAULT 2.0,
    total_executions        BIGINT       NOT NULL DEFAULT 0,
    failed_executions       BIGINT       NOT NULL DEFAULT 0,
    last_execution_status   VARCHAR(32)  NULL,
    last_executed_at        DATETIME(6)  NULL,
    next_fire_time          DATETIME(6)  NULL,
    created_at              DATETIME(6)  NOT NULL,
    updated_at              DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT chk_job_definitions_payload_json CHECK (payload IS NULL OR JSON_VALID(payload)),
    INDEX idx_job_definitions_type (job_type),
    INDEX idx_job_definitions_state (state),
    INDEX idx_job_definitions_group (job_group),
    INDEX idx_job_definitions_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS job_execution_logs (
    id                      VARCHAR(36)   NOT NULL,
    job_id                  VARCHAR(36)   NOT NULL,
    job_type                VARCHAR(100)  NOT NULL,
    quartz_fire_instance_id VARCHAR(190)  NULL,
    node_id                 VARCHAR(150)  NOT NULL,
    status                  VARCHAR(32)   NOT NULL,
    start_time              DATETIME(6)   NULL,
    end_time                DATETIME(6)   NULL,
    duration_ms             BIGINT        NULL,
    attempt_count           INT           NOT NULL DEFAULT 1,
    next_retry_at           DATETIME(6)   NULL,
    result_payload          TEXT          NULL,
    error_message           VARCHAR(2000) NULL,
    stack_trace             LONGTEXT      NULL,
    created_at              DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_exec_logs_job_id (job_id),
    INDEX idx_exec_logs_status (status),
    INDEX idx_exec_logs_start_time (start_time),
    INDEX idx_exec_logs_job_created (job_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS dead_letter_jobs (
    id                  VARCHAR(36)   NOT NULL,
    job_id              VARCHAR(36)   NOT NULL,
    job_type            VARCHAR(100)  NOT NULL,
    payload             LONGTEXT      NULL,
    final_error_message VARCHAR(2000) NULL,
    stack_trace         LONGTEXT      NULL,
    total_attempts      INT           NOT NULL,
    failed_at           DATETIME(6)   NOT NULL,
    replayed            BOOLEAN       NOT NULL DEFAULT FALSE,
    replayed_at         DATETIME(6)   NULL,
    PRIMARY KEY (id),
    CONSTRAINT chk_dlq_payload_json CHECK (payload IS NULL OR JSON_VALID(payload)),
    INDEX idx_dlq_job_id (job_id),
    INDEX idx_dlq_replayed (replayed),
    INDEX idx_dlq_failed_at (failed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
