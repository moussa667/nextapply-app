CREATE TABLE application_contacts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    application_id UUID NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    email VARCHAR(255),
    linkedin_url VARCHAR(2048),
    role_or_title VARCHAR(150),
    contact_type VARCHAR(50) NOT NULL,
    notes TEXT,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_application_contacts_application
        FOREIGN KEY (application_id) REFERENCES applications (id) ON DELETE CASCADE
);

CREATE TABLE application_actions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    application_id UUID NOT NULL,
    action_type VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL,
    recommended_for DATE,
    completed_at TIMESTAMP WITH TIME ZONE,
    canceled_at TIMESTAMP WITH TIME ZONE,
    skipped_at TIMESTAMP WITH TIME ZONE,
    reasoning_summary TEXT,
    channel VARCHAR(50),
    target_contact_id UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_application_actions_application
        FOREIGN KEY (application_id) REFERENCES applications (id) ON DELETE CASCADE,
    CONSTRAINT fk_application_actions_target_contact
        FOREIGN KEY (target_contact_id) REFERENCES application_contacts (id) ON DELETE SET NULL
);

CREATE INDEX idx_application_contacts_application_id
    ON application_contacts (application_id);

CREATE INDEX idx_application_contacts_application_primary
    ON application_contacts (application_id, is_primary);

CREATE INDEX idx_application_actions_application_status
    ON application_actions (application_id, status);

CREATE INDEX idx_application_actions_application_type_status
    ON application_actions (application_id, action_type, status);

CREATE INDEX idx_application_actions_recommended_for
    ON application_actions (recommended_for);
