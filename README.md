# Job Scheduler

A beginner-friendly job scheduling REST API built with **Java 17**, **Spring Boot 3.5.7**, **Spring Security**, **Spring Data JPA**, **H2/PostgreSQL**, and **Swagger UI**.

The application stores job records and login accounts in a relational database. Spring Security loads users and roles from that database and checks passwords using BCrypt.

## Live demo

- [Swagger UI](https://job-scheduling-project.onrender.com/swagger-ui/index.html)
- [OpenAPI JSON](https://job-scheduling-project.onrender.com/v3/api-docs)

The demo runs on the free Render plan with the Spring Boot `h2` profile (`SPRING_PROFILES_ACTIVE=h2`). After inactivity, the first request can take about a minute. Demo data can reset when the service restarts or redeploys.

All `/api/**` endpoints require authentication. The credentials shown in the local setup section are for local development.

## Features

- Create one-time and recurring jobs
- List all jobs and retrieve a job by ID
- Pause, resume, and manually run jobs
- Delete jobs with ADMIN access
- Store login accounts and roles in the database
- BCrypt password hashing
- Admin APIs to view existing accounts and create accounts
- Swagger UI for interactive API testing
- Simple scheduled polling using Spring's `@Scheduled`
- File-based H2 database for persistent local testing
- PostgreSQL support using the same JPA entities and repositories

The sample job execution updates the job status and last execution time. It does not send real emails, call webhooks, or perform external business actions.

## Technology stack

- Java 17
- Spring Boot 3.5.7
- Spring Web and Bean Validation
- Spring Security (HTTP Basic)
- Spring Data JPA / Hibernate
- H2 (local persistent database)
- PostgreSQL (optional database)
- Springdoc OpenAPI / Swagger UI
- Maven

## Application flow

1. A client sends a request through Swagger UI or another REST client.
2. Spring Security loads the account and role from the database.
3. Spring Security compares the supplied password with the stored BCrypt hash.
4. The controller calls the service.
5. The service reads or saves job data through the JPA repository.
6. The scheduled task checks the database every few seconds and updates due jobs.

## Run locally with persistent H2

You do not need Docker, PostgreSQL, Render, or a paid hosting plan for local API testing.

### Prerequisites

- Java 17
- Maven

### 1. Clone the repository

```bash
git clone https://github.com/Indhu249/job-scheduling-project.git
cd job-scheduling-project
```

### 2. Start the application

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=h2
```

The H2 profile stores its database files under the project's `./data` directory. The directory and database are created automatically. Job records, user accounts, and roles remain available after the application stops and starts again.

**Do not delete the `data` directory** if you want to keep your local records. The directory is excluded from Git so your local database and passwords are not pushed to GitHub.

Hibernate uses `ddl-auto: update`, so it updates the schema without dropping existing tables and records.

### 3. Open Swagger UI

```text
http://localhost:8080/swagger-ui/index.html
```

OpenAPI JSON:

```text
http://localhost:8080/v3/api-docs
```

### 4. Sign in

Click **Authorize** in Swagger UI and use one of the default accounts created on the first application start:

| Role | Username | Password |
|---|---|---|
| USER | `user` | `change-me-user` |
| ADMIN | `admin` | `change-me-admin` |

These are learning-only defaults. Set stronger values using the environment variables below before exposing the application to other people.

Default accounts are inserted only when their usernames do not already exist. Restarting the app does not reset their passwords or roles. If you change the environment variables after an account has already been created, the existing database account is not overwritten.

- USER can create, view, pause, resume, and manually run jobs.
- ADMIN can perform all USER actions, delete jobs, and manage login accounts.

## Account management APIs

All account-management endpoints require ADMIN authentication.

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/users` | List saved usernames, roles, and enabled status |
| POST | `/api/users` | Create a saved account with USER or ADMIN role |

Example request for `POST /api/users`:

```json
{
  "username": "testuser",
  "password": "testuser123",
  "role": "USER"
}
```

The response contains the username, role, and enabled status. It never returns the password or BCrypt hash.

Use the ADMIN account in Swagger's **Authorize** dialog to call these endpoints. A newly created account is saved in H2 and can log in after application restarts.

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

## Use PostgreSQL instead (optional)

The default application profile uses PostgreSQL. To start the local database with Docker Compose:

```bash
docker compose up -d
mvn spring-boot:run
```

Local PostgreSQL defaults:

| Setting | Value |
|---|---|
| Database | `job_scheduler` |
| Username | `scheduler` |
| Password | `scheduler_password` |
| Port | `5432` |

Stop PostgreSQL:

```bash
docker compose down
```

Add `-v` only if you intentionally want to delete the database volume and its data.

The same user-account and job tables are used with H2 and PostgreSQL. The database changes through the active Spring profile; the application code and security flow stay the same.

## Environment variables

| Variable | Default | Purpose |
|---|---|---|
| `APP_USER_USERNAME` | `user` | Initial USER account name |
| `APP_USER_PASSWORD` | `change-me-user` | Initial USER account password |
| `APP_ADMIN_USERNAME` | `admin` | Initial ADMIN account name |
| `APP_ADMIN_PASSWORD` | `change-me-admin` | Initial ADMIN account password |
| `DB_URL` | `jdbc:postgresql://localhost:5432/job_scheduler` | PostgreSQL JDBC URL |
| `DB_USERNAME` | `scheduler` | PostgreSQL username |
| `DB_PASSWORD` | `scheduler_password` | PostgreSQL password |
| `PORT` | `8080` | HTTP server port |
| `SCHEDULER_POLL_INTERVAL_MS` | `5000` | Delay between scheduler checks |

The H2 profile has its own file-based connection settings in `application-h2.yml` and does not require PostgreSQL environment variables.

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
- Uses Spring Data JPA repositories for both jobs and login accounts.
- Passwords are stored as BCrypt hashes; raw passwords are not stored or returned.
- Designed for one application instance. Multiple instances could pick up the same due job.
- Job execution is a demonstration and does not perform real external work.
- H2 file storage persists on the same machine. It is not a cloud database and does not automatically sync between computers.
- Uses Hibernate `ddl-auto=update` for this learning project; a production system should use managed database migrations.

## Build and test

```bash
mvn clean test
```
