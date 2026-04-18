CREATE TABLE applications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    company_name VARCHAR(150) NOT NULL,
    job_title VARCHAR(150) NOT NULL,
    application_date DATE NOT NULL,
    effective_application_date DATE NOT NULL,
    channel VARCHAR(100),
    location VARCHAR(150),
    company_type VARCHAR(100),
    job_url VARCHAR(2048),
    notes TEXT,
    current_status VARCHAR(50) NOT NULL,
    do_not_follow_up BOOLEAN NOT NULL DEFAULT FALSE,
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_applications_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE application_status_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    application_id UUID NOT NULL,
    previous_status VARCHAR(50),
    new_status VARCHAR(50) NOT NULL,
    changed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    changed_by_user_id UUID NOT NULL,
    note TEXT,
    CONSTRAINT fk_application_status_history_application
        FOREIGN KEY (application_id) REFERENCES applications (id) ON DELETE CASCADE,
    CONSTRAINT fk_application_status_history_changed_by_user
        FOREIGN KEY (changed_by_user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_applications_user_archived
    ON applications (user_id, archived);

CREATE INDEX idx_applications_user_status
    ON applications (user_id, current_status);

CREATE INDEX idx_application_status_history_application_changed_at
    ON application_status_history (application_id, changed_at DESC);
