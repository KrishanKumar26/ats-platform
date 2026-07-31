CREATE TABLE applications (
    id                    UUID PRIMARY KEY,
    job_id                UUID NOT NULL REFERENCES jobs (id) ON DELETE CASCADE,
    candidate_profile_id  UUID NOT NULL REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    resume_id             UUID NOT NULL REFERENCES resumes (id) ON DELETE RESTRICT,
    status                VARCHAR(20) NOT NULL DEFAULT 'APPLIED',
    cover_note            TEXT,
    ats_score_at_apply    INTEGER,
    created_at            TIMESTAMP NOT NULL,
    updated_at            TIMESTAMP NOT NULL,
    CONSTRAINT uq_application_job_candidate UNIQUE (job_id, candidate_profile_id)
);

CREATE INDEX idx_applications_job_id ON applications (job_id);
CREATE INDEX idx_applications_candidate_profile_id ON applications (candidate_profile_id);
CREATE INDEX idx_applications_status ON applications (status);

CREATE TABLE application_status_history (
    id             UUID PRIMARY KEY,
    application_id UUID NOT NULL REFERENCES applications (id) ON DELETE CASCADE,
    from_status    VARCHAR(20),
    to_status      VARCHAR(20) NOT NULL,
    changed_by_user_id UUID NOT NULL REFERENCES users (id),
    note           VARCHAR(1000),
    created_at     TIMESTAMP NOT NULL,
    updated_at     TIMESTAMP NOT NULL
);

CREATE INDEX idx_application_status_history_application_id ON application_status_history (application_id);
