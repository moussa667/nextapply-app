CREATE TABLE cv_analysis_runs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    cv_id UUID NOT NULL REFERENCES candidate_cvs (id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    analysis_provider VARCHAR(80),
    analysis_version VARCHAR(50),
    successful BOOLEAN NOT NULL DEFAULT FALSE,
    reanalysis BOOLEAN NOT NULL DEFAULT FALSE,
    proposed_skill_count INTEGER NOT NULL DEFAULT 0,
    confirmed_skill_count INTEGER NOT NULL DEFAULT 0,
    rejected_skill_count INTEGER NOT NULL DEFAULT 0,
    manual_skill_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMPTZ
);

CREATE INDEX idx_cv_analysis_runs_cv_completed_at
    ON cv_analysis_runs (cv_id, completed_at DESC);

CREATE INDEX idx_cv_analysis_runs_user_reanalysis
    ON cv_analysis_runs (user_id, reanalysis, completed_at DESC);

ALTER TABLE candidate_cvs
    ADD COLUMN last_analysis_run_id UUID REFERENCES cv_analysis_runs (id) ON DELETE SET NULL;

WITH inserted_runs AS (
    INSERT INTO cv_analysis_runs (
        cv_id,
        user_id,
        analysis_provider,
        analysis_version,
        successful,
        reanalysis,
        proposed_skill_count,
        confirmed_skill_count,
        rejected_skill_count,
        manual_skill_count,
        created_at,
        updated_at,
        completed_at
    )
    SELECT
        cv.id,
        cv.user_id,
        COALESCE(MAX(NULLIF(sk.extraction_provider, '')), 'legacy'),
        'backfill-v18',
        TRUE,
        FALSE,
        COUNT(sk.id) FILTER (WHERE sk.manually_added = FALSE),
        COUNT(sk.id) FILTER (WHERE sk.manually_added = FALSE AND sk.verified = TRUE),
        0,
        COUNT(sk.id) FILTER (WHERE sk.manually_added = TRUE),
        COALESCE(cv.analyzed_at, cv.updated_at, cv.created_at),
        COALESCE(cv.updated_at, cv.created_at),
        COALESCE(cv.analyzed_at, cv.updated_at, cv.created_at)
    FROM candidate_cvs cv
    LEFT JOIN cv_skills sk ON sk.cv_id = cv.id
    WHERE cv.analysis_status = 'ANALYZED'
    GROUP BY cv.id, cv.user_id, cv.analyzed_at, cv.updated_at, cv.created_at
    RETURNING id, cv_id
)
UPDATE candidate_cvs cv
SET last_analysis_run_id = inserted_runs.id
FROM inserted_runs
WHERE cv.id = inserted_runs.cv_id;
