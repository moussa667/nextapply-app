CREATE TABLE action_reminders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    action_id UUID NOT NULL,
    reminder_type VARCHAR(50) NOT NULL,
    scheduled_for TIMESTAMP WITH TIME ZONE NOT NULL,
    sent_at TIMESTAMP WITH TIME ZONE,
    read_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(20) NOT NULL,
    channel VARCHAR(20) NOT NULL,
    failure_reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_action_reminders_action
        FOREIGN KEY (action_id) REFERENCES application_actions (id) ON DELETE CASCADE
);

CREATE INDEX idx_action_reminders_action_id
    ON action_reminders (action_id);

CREATE INDEX idx_action_reminders_due
    ON action_reminders (status, scheduled_for);

CREATE INDEX idx_action_reminders_in_app_lookup
    ON action_reminders (channel, status, read_at, sent_at DESC);
