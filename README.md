# Job Scheduler

A beginner-friendly job scheduling REST API built with **Java 17**, **Spring Boot 3.5.7**, **Spring Security**, **Spring Data JPA**, **H2/PostgreSQL**, and **Swagger UI**.

The application lets authenticated users create jobs, store them in a database, and execute them when their scheduled time arrives.

## Features

- Create one-time and recurring jobs
- List all jobs and retrieve a job by ID
- Pause, resume, and manually run jobs
- Delete jobs with ADMIN access
- HTTP Basic authentication with BCrypt password hashing
- Swagger UI for interactive API testing
- Simple scheduled polling using Spring's `@Scheduled`
- H2 in-memory database profile for quick local testing
- PostgreSQL profile for persistent local or hosted database use

The sample job execution updates the job status and last execution time. It does not send real emails, call webhooks, or perform external business actions.

## Technology stack

- Java 17
- Spring Boot 3.5.7
- Spring Web and Bean Validation
- Spring Security (HTTP Basic)
- Spring Data JPA / Hibernate
- H2 (local testing)
- PostgreSQL (persistent database option)
- Springdoc OpenAPI / Swagger UI
- Maven

## Application flow

1. A client sends a request through Swagger UI or another REST client.
2. Spring Security checks the username and password.
3. The controller calls the service.
4. The service saves or reads job details through the JPA repository.
5. A scheduled task checks the database every few seconds.
6. Due jobs are executed and their status is updated.

## Run locally (free H2 setup)

You do not need Docker, PostgreSQL, Render, or a paid hosting plan for local API testing.

### Prerequisites

- Java 17
- Maven

### 1. Download the project

Clone the repository and open its root folder:

```bash
git clone https://github.com/Indhu249/job-scheduling-project.git
cd job-scheduling-project
```

### 2. Start the application with H2

Run:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=h2
```

The H2 profile uses an in-memory database. Spring Boot creates the tables automatically when the application starts. The data is temporary and is cleared when the application stops.

### 3. Open Swagger UI

Open:

```text
http://localhost:8080/swagger-ui/index.html
```

OpenAPI JSON:

```text
http://localhost:8080/v3/api-docs
```

### 4. Sign in through Swagger

Click **Authorize** and use either local account:

| Role | Username | Password |
|---|---|---|
| USER | `user` | `change-me-user` |
| ADMIN | `admin` | `change-me-admin` |

These are learning-only defaults. Change them using the environment variables described below before exposing the application to other people.

The USER can create, view, pause, resume, and manually run jobs. The ADMIN can do all USER actions and delete jobs.

## Use PostgreSQL instead (optional)

The default profile uses PostgreSQL. If you want persistent data, start a local PostgreSQL database using Docker Compose:

```bash
docker compose up -d
```

The local database defaults are:

| Setting | Value |
|---|---|
| Database | `job_scheduler` |
| Username | `scheduler` |
| Password | `scheduler_password` |
| Port | `5432` |

Then start the application without the H2 profile:

```bash
mvn spring-boot:run
```

Stop PostgreSQL when finished:

```bash
docker compose down
```

Add `-v` only if you also want to delete the local database volume and its data.

## Environment variables

You can override the local credentials and database settings without changing source code.

| Variable | Default | Purpose |
|---|---|---|
| `APP_USER_USERNAME` | `user` | USER account name |
| `APP_USER_PASSWORD` | `change-me-user` | USER account password |
| `APP_ADMIN_USERNAME` | `admin` | ADMIN account name |
| `APP_ADMIN_PASSWORD` | `change-me-admin` | ADMIN account password |
| `DB_URL` | `jdbc:postgresql://localhost:5432/job_scheduler` | PostgreSQL JDBC URL |
| `DB_USERNAME` | `scheduler` | PostgreSQL username |
| `DB_PASSWORD` | `scheduler_password` | PostgreSQL password |
| `PORT` | `8080` | HTTP server port |
| `SCHEDULER_POLL_INTERVAL_MS` | `5000` | Delay between scheduler checks |

The H2 profile has its own in-memory connection settings in `application-h2.yml`. It does not require PostgreSQL environment variables.

## REST API

All `/api/**` endpoints require authentication.

| Method | Endpoint | Description | Access |
|---|---|---|---|
| POST | `/api/jobs` | Create a job | USER, ADMIN |
| GET | `/api/jobs` | List all jobs | USER, ADMIN |
| GET | `/api/jobs/{id}` | Get one job | USER, ADMIN |
| POST | `/api/jobs/{id}/pause` | Pause a job | USER, ADMIN |
| POST | `/api/jobs/{id}/resume` | Resume a paused job | USER, ADMIN |
| POST | `/api/jobs/{id}/run` | Run a job immediately | USER, ADMIN |
| DELETE | `/api/jobs/{id}` | Delete a job | ADMIN |

### Create a one-time job

```json
{
  "name": "Send welcome notification",
  "description": "Example one-time job",
  "scheduleType": "ONE_TIME",
  "runAt": "2027-01-01T10:00:00"
}
```

### Create a recurring job

```json
{
  "name": "Check pending orders",
  "description": "Runs every 60 seconds",
  "scheduleType": "FIXED_INTERVAL",
  "intervalSeconds": 60
}
```

Use the date-time format `yyyy-MM-dd'T'HH:mm:ss` for `runAt`.

## Schedule types and statuses

Schedule types:

- `ONE_TIME`: runs once at the supplied `runAt` date and time.
- `FIXED_INTERVAL`: runs repeatedly after the supplied number of seconds.

Job statuses:

- `SCHEDULED`
- `PAUSED`
- `RUNNING`
- `COMPLETED`
- `FAILED`

The scheduler checks for due jobs every five seconds by default.

## Learning scope and limitations

This version intentionally keeps the implementation simple:

- No Quartz, Redis, distributed locks, caching, async worker pools, retry engine, or dead-letter queue.
- Uses Spring's `@Scheduled` annotation and a database query.
- Designed for one application instance. Multiple instances could pick up the same due job.
- Job execution is a demonstration and does not perform real external work.
- H2 is in-memory: its data is lost when the application stops.
- Uses `spring.jpa.hibernate.ddl-auto=update` with PostgreSQL and `create-drop` with H2 for this learning project; a production system should use managed database migrations.

## Build and test

Run:

```bash
mvn clean test
```
