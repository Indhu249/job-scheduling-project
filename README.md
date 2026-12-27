# Job Scheduler

A beginner-friendly job scheduling REST API built with **Java 17**, **Spring Boot**, **Spring Security**, **Spring Data JPA**, and **MySQL**.

This project demonstrates how to create jobs, store them in a database, and run them when their scheduled time arrives.

## Technologies
- Java 17
- Spring Boot 3.5.7
- Spring Web (REST APIs)
- Spring Security (HTTP Basic authentication)
- Spring Data JPA / Hibernate
- MySQL 8
- Maven

## How it works
1. A client sends a request to the REST API.
2. Spring Security checks the username and password.
3. The controller calls the service.
4. The service saves or reads job details through the JPA repository.
5. A simple scheduler checks the database every few seconds.
6. Due jobs are executed and their status is updated.

The sample execution updates job status and execution time. It does not send real emails, call webhooks, or delete business data.

## Project structure
```text
src/main/java/com/jobscheduler/
  config/SecurityConfig.java
  controller/JobController.java
  controller/GlobalExceptionHandler.java
  model/JobDefinition.java
  model/JobStatus.java
  model/ScheduleType.java
  model/dto/CreateJobRequest.java
  repository/JobRepository.java
  scheduler/JobScheduler.java
  service/JobService.java
  JobSchedulerApplication.java
src/main/resources/application.yml
```

## Run locally

### 1. Start MySQL
Install Docker, then run:
```bash
docker compose up -d
```
This starts MySQL on port 3306 and creates the `job_scheduler` database.

### 2. Start the application
```bash
mvn spring-boot:run
```
The API runs at `http://localhost:8080`.

### 3. Stop MySQL
```bash
docker compose down
```

## Spring Security

The API uses HTTP Basic authentication and BCrypt password hashing.

| Role | Default username | Permissions |
|---|---|---|
| USER | `user` | Create, view, pause, resume, and manually run jobs |
| ADMIN | `admin` | All USER permissions and delete jobs |

Default credentials are for local learning only. Change them before exposing the application outside your machine.

| Environment variable | Default | Purpose |
|---|---|---|
| `APP_USER_USERNAME` | `user` | Normal username |
| `APP_USER_PASSWORD` | `change-me-user` | Normal password |
| `APP_ADMIN_USERNAME` | `admin` | Admin username |
| `APP_ADMIN_PASSWORD` | `change-me-admin` | Admin password |
| `DB_URL` | `jdbc:mysql://localhost:3306/job_scheduler` | Database URL |
| `DB_USERNAME` | `scheduler` | Database username |
| `DB_PASSWORD` | `scheduler_password` | Database password |
| `SCHEDULER_POLL_INTERVAL_MS` | `5000` | Scheduler polling interval |

Example:
```bash
curl -u user:change-me-user http://localhost:8080/api/jobs
```

Only ADMIN can delete:
```bash
curl -u admin:change-me-admin -X DELETE http://localhost:8080/api/jobs/JOB_ID
```

Use HTTPS and strong passwords in any shared or deployed environment. Never commit real credentials.

## Schedule types
- `ONE_TIME`: runs once at the supplied `runAt` date and time.
- `FIXED_INTERVAL`: runs repeatedly after the supplied number of seconds.

The scheduler checks for due jobs every 5 seconds by default.

## REST API

All endpoints require authentication.

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/jobs` | Create a job |
| GET | `/api/jobs` | List all jobs |
| GET | `/api/jobs/{id}` | Get one job |
| POST | `/api/jobs/{id}/pause` | Pause a job |
| POST | `/api/jobs/{id}/resume` | Resume a paused job |
| POST | `/api/jobs/{id}/run` | Run a job immediately |
| DELETE | `/api/jobs/{id}` | Delete a job (ADMIN only) |

### Create a one-time job
```bash
curl -u user:change-me-user -X POST http://localhost:8080/api/jobs \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Send welcome notification",
    "description": "Example one-time job",
    "scheduleType": "ONE_TIME",
    "runAt": "2027-01-01T10:00:00"
  }'
```

### Create a recurring job
```bash
curl -u user:change-me-user -X POST http://localhost:8080/api/jobs \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Check pending orders",
    "description": "Runs every 60 seconds",
    "scheduleType": "FIXED_INTERVAL",
    "intervalSeconds": 60
  }'
```

Use the date-time format `yyyy-MM-dd'T'HH:mm:ss`.

## Learning scope and limitations

This version intentionally avoids advanced infrastructure:
- No Quartz, Redis, distributed locks, caching, async worker pools, retry engine, or dead-letter queue.
- Uses Spring's `@Scheduled` annotation and a simple database query.
- Designed for one application instance. Multiple instances could pick up the same due job.
- Job execution is a demonstration, not a production job-processing engine.

## Build and test
```bash
mvn clean test
```
