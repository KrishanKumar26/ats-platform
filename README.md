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
- **Deployment:** Docker / Docker Compose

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
- Docker (for PostgreSQL + Mailhog)

### Run infrastructure

```bash
docker compose up -d
```

This starts PostgreSQL on `5432` and Mailhog (SMTP dev server) on `1025` (UI at `http://localhost:8025`).

### Configure environment

```bash
cp .env.example .env
```

Adjust values as needed. Defaults match `docker-compose.yml`.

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
Docker dependency is required for the test suite.

## Configuration Profiles

- `dev` (default) — verbose SQL logging, local defaults
- `prod` — quiet logging, expects all secrets via environment variables
- `test` — in-memory H2, Flyway disabled, schema generated from entities

## Building for Production

```bash
docker build -t ats-platform .
docker run -p 8080:8080 --env-file .env ats-platform
```

## Development Approach

This project is being built in phases (see the project tracker shared with the product owner). Each phase adds
one vertical slice of functionality — schema migration, entities, services, controllers, and tests — so the
application is always in a runnable, testable state at the end of a phase.
