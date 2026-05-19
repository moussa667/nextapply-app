ALTER TABLE application_actions
    ADD COLUMN canceled_by_rule BOOLEAN NOT NULL DEFAULT FALSE;
