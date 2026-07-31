CREATE TABLE skills (
    id         UUID PRIMARY KEY,
    name       VARCHAR(100) NOT NULL UNIQUE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE candidate_profiles (
    id                      UUID PRIMARY KEY,
    user_id                 UUID NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    phone                   VARCHAR(30),
    location                VARCHAR(255),
    headline                VARCHAR(255),
    summary                 TEXT,
    current_title           VARCHAR(255),
    total_experience_years  NUMERIC(4,1),
    created_at              TIMESTAMP NOT NULL,
    updated_at              TIMESTAMP NOT NULL
);

CREATE TABLE candidate_skills (
    id                   UUID PRIMARY KEY,
    candidate_profile_id UUID NOT NULL REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    skill_id             UUID NOT NULL REFERENCES skills (id) ON DELETE CASCADE,
    proficiency          VARCHAR(20) NOT NULL DEFAULT 'INTERMEDIATE',
    created_at           TIMESTAMP NOT NULL,
    updated_at           TIMESTAMP NOT NULL,
    CONSTRAINT uq_candidate_skill UNIQUE (candidate_profile_id, skill_id)
);

CREATE TABLE resumes (
    id                   UUID PRIMARY KEY,
    candidate_profile_id UUID NOT NULL REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    file_name            VARCHAR(255) NOT NULL,
    storage_path         VARCHAR(500) NOT NULL,
    content_type         VARCHAR(100) NOT NULL,
    file_size_bytes       BIGINT NOT NULL,
    version              INTEGER NOT NULL,
    is_primary           BOOLEAN NOT NULL DEFAULT FALSE,
    created_at           TIMESTAMP NOT NULL,
    updated_at           TIMESTAMP NOT NULL,
    CONSTRAINT uq_resume_candidate_version UNIQUE (candidate_profile_id, version)
);

CREATE INDEX idx_resumes_candidate_profile_id ON resumes (candidate_profile_id);
