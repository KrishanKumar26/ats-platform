CREATE TABLE companies (
    id          UUID PRIMARY KEY,
    name        VARCHAR(255) NOT NULL,
    website     VARCHAR(255),
    description TEXT,
    industry    VARCHAR(255),
    location    VARCHAR(255),
    verified    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP NOT NULL,
    updated_at  TIMESTAMP NOT NULL
);

CREATE TABLE recruiter_profiles (
    id         UUID PRIMARY KEY,
    user_id    UUID NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    company_id UUID REFERENCES companies (id) ON DELETE SET NULL,
    job_title  VARCHAR(255),
    phone      VARCHAR(30),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX idx_recruiter_profiles_company_id ON recruiter_profiles (company_id);

CREATE TABLE jobs (
    id                       UUID PRIMARY KEY,
    company_id               UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    created_by_recruiter_id  UUID NOT NULL REFERENCES recruiter_profiles (id) ON DELETE CASCADE,
    title                    VARCHAR(255) NOT NULL,
    description              TEXT NOT NULL,
    employment_type          VARCHAR(20) NOT NULL,
    location_type            VARCHAR(20) NOT NULL,
    location                 VARCHAR(255),
    min_experience_years     INTEGER,
    max_experience_years     INTEGER,
    education_requirement    VARCHAR(500),
    status                   VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    published_at             TIMESTAMP,
    closed_at                TIMESTAMP,
    created_at               TIMESTAMP NOT NULL,
    updated_at               TIMESTAMP NOT NULL
);

CREATE INDEX idx_jobs_company_id ON jobs (company_id);
CREATE INDEX idx_jobs_status ON jobs (status);

CREATE TABLE job_skills (
    id         UUID PRIMARY KEY,
    job_id     UUID NOT NULL REFERENCES jobs (id) ON DELETE CASCADE,
    skill_id   UUID NOT NULL REFERENCES skills (id) ON DELETE CASCADE,
    required   BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uq_job_skill UNIQUE (job_id, skill_id)
);

CREATE INDEX idx_job_skills_job_id ON job_skills (job_id);
