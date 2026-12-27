# Distributed Job Scheduling System

Backend-only distributed job scheduler built with **Java 17**, **Spring Boot 3.5**, **Quartz Scheduler (Clustered JDBC)**, **Redis (Distributed Locking & Caching)**, and **MySQL 8**.

## Architecture

- **Clustered Coordination (Quartz + MySQL):** `LocalDataSourceJobStore` (`QRTZ_*` tables) with `isClustered: true` coordinates trigger acquisition across multiple instances.
- **Mutual Exclusion & Idempotency (Redis):** `RedisDistributedLockManager` acquires exclusive per-job leases via atomic `SET NX PX` and releases/renews them using owner-verified Lua scripts. Per-fire idempotency keys (`jobId:fireInstanceId`) prevent duplicate execution after redeliveries.
- **Async Worker Execution:** `QuartzJobWrapper` (`@DisallowConcurrentExecution`) hands work off immediately to a configurable `ThreadPoolTaskExecutor` (`jobWorkerExecutor`) so Quartz threads stay responsive.
- **Retry with Exponential Backoff & DLQ:** Failed attempts record full error messages and stack traces, transition to `RETRYING`, and schedule a backoff retry trigger (`min(base * multiplier^(attempt - 1), maxBackoff)`). Exhausted jobs transition to `FAILED` and are written to `dead_letter_jobs` with replay support.
- **Extensible Job Registry:** Handlers implement `JobHandler` (`EMAIL_NOTIFICATION`, `DATA_CLEANUP`, `WEBHOOK_TRIGGER`) and auto-register in `JobHandlerRegistry`.

## Runtime Workflow

1. A client authenticates with HTTP Basic credentials and creates or manages a job through the REST API. `USER` and `ADMIN` can manage jobs; `ADMIN` also has access to deletion and dead-letter queue operations.
2. The API validates the request, saves the job definition in MySQL, and creates the matching Quartz schedule. Quartz supports immediate, delayed, cron, and fixed-interval schedules.
3. A Quartz node claims a due trigger using the clustered JDBC job store. `QuartzJobWrapper` dispatches execution to the worker pool so Quartz threads remain available.
4. The worker obtains the per-job Redis lock and checks the per-fire idempotency key. If the fire was already handled or another worker owns the lock, duplicate work is skipped.
5. The registered handler runs with the job payload. Each attempt is written to the execution log. Successful work completes; failures are retried with exponential backoff according to the job policy.
6. After the retry limit is exhausted, the job is marked failed and recorded in the dead-letter queue. An admin can inspect and replay a dead-letter entry.

```text
Client -> REST API -> MySQL job definition -> Quartz clustered trigger
                                               |
                                               v
                                      Worker pool -> Redis lock/idempotency
                                               |
                                               v
                                     Registered job handler
                                      /             \
                                   success         failure
                                     |               |
                              execution log     retry/backoff
                                                     |
                                          retries exhausted -> DLQ
```

## Project Structure

```text
src/main/java/com/jobscheduler/
  config/       SchedulerProperties, AsyncExecutorConfig, QuartzConfig, RedisConfig
  controller/   JobController, ExecutionLogController, GlobalExceptionHandler
  job/          JobHandler, JobContext, JobHandlerRegistry, EmailNotificationJob, DataCleanupJob, WebhookTriggerJob
  model/        Entities (JobDefinition, JobExecutionLog, DeadLetterJob), enums, and DTOs
  repository/   Spring Data JPA repositories
  scheduler/    DistributedLockManager, RedisDistributedLockManager, QuartzJobWrapper, QuartzSchedulerService
  service/      JobService, JobExecutionService, JobCacheService, domain exceptions
src/main/resources/
  application.yml
  db/migration/
    V1__init_quartz_tables.sql
    V2__init_job_scheduler_tables.sql
```

## Quick Start

1. **Start MySQL 8 and Redis 7:**
   ```bash
   docker compose up -d
   ```

2. **Run the service (Flyway runs automatically on startup):**
   ```bash
   mvn spring-boot:run
   ```

3. **Run the test suite (uses H2 in MySQL mode with real Quartz JDBC JobStore):**
   ```bash
   mvn test
   ```

## Environment Variables

| Variable | Default | Description |
|---|---|---|
| `SERVER_PORT` | `8080` | HTTP server port |
| `MYSQL_HOST` / `MYSQL_PORT` | `localhost` / `3306` | MySQL connection |
| `MYSQL_DATABASE` | `job_scheduler` | Schema name |
| `MYSQL_USER` / `MYSQL_PASSWORD` | `scheduler` / `scheduler_password` | MySQL credentials |
| `REDIS_HOST` / `REDIS_PORT` | `localhost` / `6379` | Redis connection |
| `REDIS_PASSWORD` | *(empty)* | Redis password |
| `SCHEDULER_NODE_ID` | `scheduler-node-1` | Node identifier recorded in execution logs and lock tokens |
| `WORKER_POOL_CORE_SIZE` / `MAX_SIZE` / `QUEUE_CAPACITY` | `8` / `16` / `200` | Async worker thread pool sizing |
| `ADMIN_USERNAME` / `ADMIN_PASSWORD` | `admin` / `change-this-admin-password` | Admin account for protected API endpoints |
| `USER_USERNAME` / `USER_PASSWORD` | `user` / `change-this-user-password` | Standard account for protected API endpoints |

## Security

The API uses stateless HTTP Basic authentication. Set `ADMIN_PASSWORD` and `USER_PASSWORD` to strong values before starting the service outside local development; the defaults are only for quick local setup. Passwords are stored as BCrypt hashes in the running service, and accounts are configured through environment variables (there is no user-management endpoint or persistent user table).

- Both `USER` and `ADMIN` can manage jobs and read execution history.
- Only `ADMIN` can delete job definitions or access/replay dead-letter queue entries.
- `/actuator/health` and `/actuator/info` are public; other API routes require authentication.

Example authenticated request:
```bash
curl -u "$USER_USERNAME:$USER_PASSWORD" http://localhost:8080/api/v1/jobs
```

HTTP Basic should be used behind HTTPS when the service is reachable over an untrusted network.

## REST API Overview

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/v1/jobs` | Create immediate, delayed, cron, or fixed-interval job |
| `GET` | `/api/v1/jobs` | List jobs (filter by `state`, `jobType`, `jobGroup`) |
| `GET` | `/api/v1/jobs/types` | List registered job handler types |
| `GET` | `/api/v1/jobs/{jobId}` | Fetch job details (cached in Redis) |
| `PUT` | `/api/v1/jobs/{jobId}` | Update payload, retry policy, or reschedule |
| `POST` | `/api/v1/jobs/{jobId}/pause` | Pause job |
| `POST` | `/api/v1/jobs/{jobId}/resume` | Resume paused job |
| `POST` | `/api/v1/jobs/{jobId}/trigger` | Trigger immediate ad-hoc execution |
| `DELETE` | `/api/v1/jobs/{jobId}` | Delete job definition and Quartz triggers |
| `GET` | `/api/v1/executions` | Query execution audit logs (filter by `status`) |
| `GET` | `/api/v1/executions/{executionId}` | Get a single execution audit log |
| `GET` | `/api/v1/jobs/{jobId}/executions` | Get execution history for a job |
| `GET` | `/api/v1/dlq` | List Dead Letter Queue entries (filter by `replayed`) |
| `GET` | `/api/v1/jobs/{jobId}/dlq` | List DLQ entries for a specific job |
| `POST` | `/api/v1/dlq/{dlqId}/replay` | Replay a Dead Letter Queue entry |

### Example Requests

Immediate email job:
```bash
curl -X POST http://localhost:8080/api/v1/jobs \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Welcome Email",
    "jobType": "EMAIL_NOTIFICATION",
    "scheduleType": "IMMEDIATE",
    "maxRetries": 3,
    "retryBackoffSeconds": 5,
    "retryBackoffMultiplier": 2.0,
    "payload": {
      "to": "alice@example.com",
      "subject": "Welcome!",
      "body": "Your account is active."
    }
  }'
```

Recurring cron cleanup job:
```bash
curl -X POST http://localhost:8080/api/v1/jobs \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Nightly Session Cleanup",
    "jobType": "DATA_CLEANUP",
    "scheduleType": "CRON",
    "cronExpression": "0 0 2 * * ?",
    "timeZone": "UTC",
    "payload": {
      "targetTable": "expired_sessions",
      "retentionDays": 30,
      "batchSize": 500
    }
  }'
```

One-time delayed webhook job:
```bash
curl -X POST http://localhost:8080/api/v1/jobs \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Order Callback",
    "jobType": "WEBHOOK_TRIGGER",
    "scheduleType": "ONE_TIME_DELAYED",
    "delaySeconds": 60,
    "payload": {
      "url": "https://example.com/webhooks/orders",
      "method": "POST"
    }
  }'
```

