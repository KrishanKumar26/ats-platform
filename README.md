# AI Recruitment & ATS Platform

Centralized recruitment platform connecting candidates and recruiters, with AI-assisted resume screening,
applicant tracking, job matching, candidate ranking, and interview workflows.

## Tech Stack

- **Backend:** Java 21, Spring Boot 4, Spring MVC, Spring Data JPA (Hibernate), Maven
- **Security:** Spring Security, JWT (access + refresh tokens), role-based access control
- **Database:** PostgreSQL, Flyway migrations
- **API Docs:** springdoc-openapi (Swagger UI)
- **AI Layer:** Pluggable `AiService` interface — starts with a deterministic rule-based implementation,
  swappable for an external LLM/ML provider without touching callers
- **Deployment:** Render, via Docker (Render has no native Java/Maven runtime — Docker is required there;
  local development never needs Docker)

## Project Structure

Package-by-feature under `com.ats.platform`:

```
common/        shared base entity, API response envelope, exception handling
config/        cross-cutting Spring configuration (JPA auditing, security, CORS, OpenAPI)
security/      JWT issuing/parsing, filters, RBAC
user/          User, Role — shared identity for all actors
candidate/     CandidateProfile, skills
resume/        Resume upload, versioning, storage
recruiter/     RecruiterProfile, Company
job/           Job postings, JobSkill
ai/            Resume parsing, ATS scoring, matching, recommendations, interview analysis
application/   Application, ApplicationStatusHistory (the tracking pipeline)
interview/     Interview scheduling, InterviewFeedback
admin/         Admin management & analytics
notification/  Notification delivery
audit/         AuditLog
```

## Local Development

### Prerequisites
- JDK 21
- Maven (or use the bundled `./mvnw`)
- A local PostgreSQL 16 instance

### Set up PostgreSQL

Install and start Postgres locally (Homebrew shown; Postgres.app or any local install works too):

```bash
brew install postgresql@16
brew services start postgresql@16
createuser ats_user --pwprompt   # set password to match DB_PASSWORD below
createdb ats_platform --owner ats_user
```

Email sending (candidate/recruiter notifications) is not required for local development — leave `MAIL_*`
settings unset and Spring Mail will simply not be used until a job actually sends mail.

### Configure environment

```bash
cp .env.example .env
```

Adjust values as needed to match your local Postgres credentials.

### Run the application

```bash
./mvnw spring-boot:run
```

The API starts on `http://localhost:8080`. Swagger UI is available at `http://localhost:8080/swagger-ui.html`.

### Run tests

```bash
./mvnw test
```

Tests run against an in-memory H2 database in PostgreSQL-compatibility mode (see `application-test.yml`), so no
local Postgres instance is required for the test suite.

## Configuration Profiles

- `dev` (default) — verbose SQL logging, local defaults
- `prod` — quiet logging, expects all secrets via environment variables
- `test` — in-memory H2, Flyway disabled, schema generated from entities

## Deployment (Render)

The app deploys to [Render](https://render.com) as a Docker web service, defined in `render.yaml`
(a [Render Blueprint](https://render.com/docs/blueprint-spec)). Render has no native Java/Maven runtime — only
Node, Python, Ruby, Go, Rust, and Elixir are natively supported — so Java apps there require a Dockerfile. This
only affects the deploy step: local development still never touches Docker, and `Dockerfile` exists solely for
Render's build.

### One-time setup

1. Push this repo to GitHub/GitLab.
2. In the Render dashboard, choose **New > Blueprint** and point it at the repo. Render reads `render.yaml` and
   provisions:
   - A **Postgres** database (`ats-postgres`)
   - A **web service** (`ats-platform`) built from `Dockerfile`, with a 5GB persistent disk mounted at
     `/app/data/resumes` for resume storage
3. Render prompts for the env vars marked `sync: false` in `render.yaml` — set `ADMIN_BOOTSTRAP_EMAIL` and
   `ADMIN_BOOTSTRAP_PASSWORD` at minimum (mail settings are optional; leave blank if not sending email yet).
4. `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET` are wired automatically — `DB_URL` arrives from
   Render as a bare `postgres://` connection string, which `PlatformApplication.main()` rewrites to the
   `jdbc:postgresql://` form Spring Data JPA needs (see `normalizeDatabaseUrl`/`toJdbcUrl`) before the app
   context starts.

### Notes on the persistent disk

Render's **Free** plan does not support persistent disks or long-lived free databases — `render.yaml` specifies
the `starter` service plan and `basic-1gb` database plan accordingly. Without the disk, resume files would be
lost on every redeploy/restart, since Render's default filesystem is ephemeral. Migrating resume storage to
S3-compatible object storage would remove this dependency on a paid disk and is a reasonable future enhancement,
but is out of scope for this project's phases.

## Development Approach

This project is being built in phases (see the project tracker shared with the product owner). Each phase adds
one vertical slice of functionality — schema migration, entities, services, controllers, and tests — so the
application is always in a runnable, testable state at the end of a phase.
