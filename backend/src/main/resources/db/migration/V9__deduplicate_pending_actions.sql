WITH duplicate_pending_actions AS (
    SELECT ranked.id
    FROM (
        SELECT
            id,
            ROW_NUMBER() OVER (
                PARTITION BY application_id, action_type, status
                ORDER BY recommended_for ASC NULLS LAST, created_at ASC, id ASC
            ) AS row_number
        FROM application_actions
        WHERE status = 'PENDING'
    ) ranked
    WHERE ranked.row_number > 1
)
UPDATE action_reminders reminder
SET
    status = 'CANCELED',
    failure_reason = COALESCE(reminder.failure_reason || E'\n\n', '') || 'Parent action was deduplicated.',
    updated_at = CURRENT_TIMESTAMP
FROM duplicate_pending_actions duplicate
WHERE reminder.action_id = duplicate.id
  AND (
      reminder.status IN ('PENDING', 'FAILED')
      OR (reminder.channel = 'IN_APP' AND reminder.status = 'SENT' AND reminder.read_at IS NULL)
  );

WITH duplicate_pending_actions AS (
    SELECT ranked.id
    FROM (
        SELECT
            id,
            ROW_NUMBER() OVER (
                PARTITION BY application_id, action_type, status
                ORDER BY recommended_for ASC NULLS LAST, created_at ASC, id ASC
            ) AS row_number
        FROM application_actions
        WHERE status = 'PENDING'
    ) ranked
    WHERE ranked.row_number > 1
)
UPDATE application_actions action
SET
    status = 'CANCELED',
    canceled_at = COALESCE(action.canceled_at, CURRENT_TIMESTAMP),
    canceled_by_rule = TRUE,
    reasoning_summary = COALESCE(action.reasoning_summary || E'\n\n', '')
        || 'Automatically canceled during pending-action deduplication.',
    updated_at = CURRENT_TIMESTAMP
FROM duplicate_pending_actions duplicate
WHERE action.id = duplicate.id;

CREATE UNIQUE INDEX uq_application_actions_pending_type
    ON application_actions (application_id, action_type)
    WHERE status = 'PENDING';
