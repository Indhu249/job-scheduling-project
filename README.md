# Job Scheduler

A beginner-friendly job scheduling REST API built with **Java 17**, **Spring Boot 3.5.7**, **Spring Security**, **Spring Data JPA**, **PostgreSQL**, and **Swagger UI**.

The application lets users create jobs, store them in a database, and execute them when their scheduled time arrives.

## Features

- Create one-time and recurring jobs
- List all jobs and retrieve a job by ID
- Pause, resume, and manually run jobs
- Delete jobs with ADMIN access
- HTTP Basic authentication with BCrypt password hashing
- Swagger UI for interactive API testing
- Simple scheduled polling using Spring's `@Scheduled`

The sample job execution updates the job status and last execution time. It does not send real emails, call webhooks, or perform external business actions.

## Technology stack

- Java 17
- Spring Boot 3.5.7
- Spring Web and Bean Validation
- Spring Security (HTTP Basic)
- Spring Data JPA / Hibernate
- PostgreSQL
- Springdoc OpenAPI / Swagger UI
- Maven
- Docker

## Application flow

1. A client sends a request through Swagger UI or another REST client.
2. Spring Security checks the username and password.
3. The controller calls the service.
4. The service saves or reads job details through the JPA repository.
5. A scheduled task checks the database every few seconds.
6. Due jobs are executed and their status is updated.

## Run locally

### Prerequisites

- Java 17
- Maven
- Docker Desktop (to run PostgreSQL locally)

### 1. Start PostgreSQL

From the project root, run:

```bash
docker compose up -d
```

This starts PostgreSQL on port 5432 and creates the `job_scheduler` database.

Local database defaults:

| Setting | Value |
|---|---|
| Database | `job_scheduler` |
| Username | `scheduler` |
| Password | `scheduler_password` |
| Port | `5432` |

The local application defaults in `application.yml` use PostgreSQL username `postgres` and password `password`. To use the Docker Compose credentials instead, set these environment variables before starting the application:

```bash
DB_URL=jdbc:postgresql://localhost:5432/job_scheduler
DB_USERNAME=scheduler
DB_PASSWORD=scheduler_password
```

### 2. Start the application

```bash
mvn spring-boot:run
```

The API runs at `http://localhost:8080`.

### 3. Open Swagger UI

Open:

```text
http://localhost:8080/swagger-ui/index.html
```

OpenAPI JSON is available at:

```text
http://localhost:8080/v3/api-docs
```

### 4. Stop PostgreSQL

```bash
docker compose down
```

Add `-v` only if you also want to delete the local database volume and its data.

## Deploy to Render

The repository includes a Dockerfile, PostgreSQL driver, and Render-compatible port configuration.

### 1. Create a PostgreSQL database

1. Sign in to [Render](https://dashboard.render.com/).
2. Select **New + → PostgreSQL**.
3. Create a database named `job-scheduler-db`.
4. Choose a region and an available plan.
5. After creation, copy the database's **Internal Hostname**, database name, username, and password from its connection details.

Use the internal hostname when the web service and database are deployed in the same Render region.

### 2. Create the web service

1. Select **New + → Web Service**.
2. Connect this GitHub repository: `Indhu249/job-scheduling-project`.
3. Select the `main` branch.
4. Choose **Docker** as the runtime.
5. Set the Dockerfile path to `./Dockerfile`.
6. Choose an available instance plan.
7. Create the service.

Render builds the Docker image and starts the Spring Boot application. The application listens on the port supplied through Render's `PORT` environment variable.

### 3. Add environment variables

In the Render web service, open **Environment** and add:

| Key | Value |
|---|---|
| `DB_URL` | `jdbc:postgresql://<INTERNAL_HOST>:5432/<DATABASE_NAME>` |
| `DB_USERNAME` | Your Render PostgreSQL username |
| `DB_PASSWORD` | Your Render PostgreSQL password |
| `APP_USER_USERNAME` | `user` (or your chosen username) |
| `APP_USER_PASSWORD` | A strong password you choose |
| `APP_ADMIN_USERNAME` | `admin` (or your chosen username) |
| `APP_ADMIN_PASSWORD` | A different strong password you choose |
| `SCHEDULER_POLL_INTERVAL_MS` | `5000` |

Replace `<INTERNAL_HOST>` and `<DATABASE_NAME>` with the actual values shown in your Render database details. Do not include angle brackets in the saved value.

Do not use the local example passwords in a deployed environment. Do not commit production credentials to GitHub.

Save the variables and deploy/redeploy the service.

### 4. Test with Swagger UI

After the Render service reports **Live**, open:

```text
https://<YOUR-RENDER-SERVICE>.onrender.com/swagger-ui/index.html
```

OpenAPI JSON:

```text
https://<YOUR-RENDER-SERVICE>.onrender.com/v3/api-docs
```

Replace the hostname with the actual URL shown on your Render service page.

In Swagger UI:

1. Click **Authorize**.
2. Enter the USER username and password to create, view, pause, resume, or manually run jobs.
3. Use the ADMIN username and password to test the delete endpoint.
4. Click an endpoint, select **Try it out**, enter the request data, and select **Execute**.

Swagger UI and the OpenAPI document are public, but the job API endpoints remain protected by Spring Security.

## Spring Security

The application uses HTTP Basic authentication. Passwords are encoded with BCrypt.

| Role | Permissions |
|---|---|
| USER | Create, view, pause, resume, and manually run jobs |
| ADMIN | All USER permissions and delete jobs |

The default credentials below are for local learning only. Deployed credentials must be set using Render environment variables.

| Environment variable | Local default | Purpose |
|---|---|---|
| `APP_USER_USERNAME` | `user` | USER account name |
| `APP_USER_PASSWORD` | `change-me-user` | USER account password |
| `APP_ADMIN_USERNAME` | `admin` | ADMIN account name |
| `APP_ADMIN_PASSWORD` | `change-me-admin` | ADMIN account password |
| `DB_URL` | `jdbc:postgresql://localhost:5432/job_scheduler` | JDBC database URL |
| `DB_USERNAME` | `postgres` | Database username |
| `DB_PASSWORD` | `password` | Database password |
| `PORT` | `8080` | HTTP server port |
| `SCHEDULER_POLL_INTERVAL_MS` | `5000` | Delay between scheduler checks |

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
- Uses `spring.jpa.hibernate.ddl-auto=update` for this learning project; a production system should use managed database migrations.

## Build and test

Run:

```bash
mvn clean test
```

Build the Docker image locally (optional):

```bash
docker build -t job-scheduler .
```
