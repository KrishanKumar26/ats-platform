CREATE TABLE resume_analyses (
    id                              UUID PRIMARY KEY,
    resume_id                       UUID NOT NULL UNIQUE REFERENCES resumes (id) ON DELETE CASCADE,
    raw_text                        TEXT NOT NULL,
    skills                          TEXT,
    education_lines                 TEXT,
    experience_lines                TEXT,
    total_experience_years_detected INTEGER,
    created_at                      TIMESTAMP NOT NULL,
    updated_at                      TIMESTAMP NOT NULL
);
