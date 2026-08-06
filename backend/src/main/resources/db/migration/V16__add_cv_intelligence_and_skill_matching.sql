ALTER TABLE users
    ADD COLUMN professional_title VARCHAR(150);

CREATE TABLE candidate_cvs (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    display_name VARCHAR(150) NOT NULL,
    original_file_name VARCHAR(255) NOT NULL,
    mime_type VARCHAR(120) NOT NULL,
    file_size BIGINT NOT NULL,
    storage_key VARCHAR(500) NOT NULL,
    extracted_text TEXT,
    analysis_status VARCHAR(30) NOT NULL,
    analysis_error VARCHAR(300),
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    analyzed_at TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_candidate_cvs_default_per_user
    ON candidate_cvs (user_id)
    WHERE is_default = TRUE;

CREATE INDEX idx_candidate_cvs_user_created_at
    ON candidate_cvs (user_id, created_at DESC);

CREATE TABLE cv_skills (
    id UUID PRIMARY KEY,
    cv_id UUID NOT NULL REFERENCES candidate_cvs (id) ON DELETE CASCADE,
    canonical_name VARCHAR(100) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    evidence_excerpt VARCHAR(500),
    confidence DOUBLE PRECISION,
    verified BOOLEAN NOT NULL DEFAULT FALSE,
    manually_added BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_cv_skills_cv_created_at
    ON cv_skills (cv_id, created_at DESC);

ALTER TABLE applications
    ADD COLUMN selected_cv_id UUID REFERENCES candidate_cvs (id) ON DELETE SET NULL;

CREATE TABLE application_skill_analyses (
    id UUID PRIMARY KEY,
    application_id UUID NOT NULL UNIQUE REFERENCES applications (id) ON DELETE CASCADE,
    cv_id UUID REFERENCES candidate_cvs (id) ON DELETE SET NULL,
    required_skills TEXT,
    preferred_skills TEXT,
    matched_skills TEXT,
    preferred_matched_skills TEXT,
    missing_skills TEXT,
    selected_skills TEXT,
    analysis_provider VARCHAR(50) NOT NULL,
    analysis_version VARCHAR(50) NOT NULL,
    experience_requirement VARCHAR(150),
    contract_type VARCHAR(100),
    detected_location VARCHAR(150),
    primary_responsibilities TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_application_skill_analyses_cv
    ON application_skill_analyses (cv_id);
