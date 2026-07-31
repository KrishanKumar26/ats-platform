CREATE TABLE interviews (
    id                UUID PRIMARY KEY,
    application_id    UUID NOT NULL REFERENCES applications (id) ON DELETE CASCADE,
    scheduled_by_id    UUID NOT NULL REFERENCES recruiter_profiles (id),
    scheduled_at      TIMESTAMP NOT NULL,
    duration_minutes  INTEGER NOT NULL DEFAULT 30,
    mode              VARCHAR(20) NOT NULL,
    location_or_link  VARCHAR(500),
    interviewer_name  VARCHAR(255),
    notes             TEXT,
    status            VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED',
    created_at        TIMESTAMP NOT NULL,
    updated_at        TIMESTAMP NOT NULL
);

CREATE INDEX idx_interviews_application_id ON interviews (application_id);

CREATE TABLE interview_feedback (
    id            UUID PRIMARY KEY,
    interview_id  UUID NOT NULL REFERENCES interviews (id) ON DELETE CASCADE,
    submitted_by_id UUID NOT NULL REFERENCES users (id),
    rating        INTEGER,
    comments      TEXT,
    created_at    TIMESTAMP NOT NULL,
    updated_at    TIMESTAMP NOT NULL
);

CREATE INDEX idx_interview_feedback_interview_id ON interview_feedback (interview_id);
