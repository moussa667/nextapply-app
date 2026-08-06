ALTER TABLE users
    ADD COLUMN role VARCHAR(50) NOT NULL DEFAULT 'USER',
    ADD COLUMN is_suspended BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN suspended_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN email_verified_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN last_login_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN last_seen_at TIMESTAMP WITH TIME ZONE;

UPDATE users
SET email_verified_at = COALESCE(updated_at, created_at)
WHERE email_verified = TRUE
  AND email_verified_at IS NULL;

CREATE INDEX idx_users_role
    ON users (role);

CREATE INDEX idx_users_suspended
    ON users (is_suspended);

CREATE INDEX idx_users_last_login_at
    ON users (last_login_at);

CREATE INDEX idx_users_last_seen_at
    ON users (last_seen_at);

CREATE INDEX idx_users_email_verified_at
    ON users (email_verified_at);

CREATE TABLE admin_email_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    sent_by_user_id UUID,
    target_type VARCHAR(50) NOT NULL,
    target_user_id UUID,
    recipient_email VARCHAR(255) NOT NULL,
    segment_name VARCHAR(50),
    subject VARCHAR(255) NOT NULL,
    body TEXT NOT NULL,
    status VARCHAR(20) NOT NULL,
    failure_reason TEXT,
    sent_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_admin_email_logs_sent_by_user
        FOREIGN KEY (sent_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_admin_email_logs_target_user
        FOREIGN KEY (target_user_id) REFERENCES users (id) ON DELETE SET NULL
);

CREATE INDEX idx_admin_email_logs_sent_at
    ON admin_email_logs (sent_at DESC);

CREATE INDEX idx_admin_email_logs_target_type
    ON admin_email_logs (target_type, sent_at DESC);

CREATE TABLE admin_audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    admin_user_id UUID,
    action_type VARCHAR(50) NOT NULL,
    target_type VARCHAR(50) NOT NULL,
    target_id UUID,
    metadata_json TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_admin_audit_logs_admin_user
        FOREIGN KEY (admin_user_id) REFERENCES users (id) ON DELETE SET NULL
);

CREATE INDEX idx_admin_audit_logs_created_at
    ON admin_audit_logs (created_at DESC);

CREATE INDEX idx_admin_audit_logs_action_type
    ON admin_audit_logs (action_type, created_at DESC);
