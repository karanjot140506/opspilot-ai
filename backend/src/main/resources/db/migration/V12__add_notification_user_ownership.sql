ALTER TABLE notifications
    ADD COLUMN recipient_user_id BIGINT
        REFERENCES users(id) ON DELETE CASCADE;

CREATE INDEX idx_notifications_recipient_user
    ON notifications(recipient_user_id);

-- Only backfill notifications where normalized email identifies exactly one
-- application user. Unmatched and ambiguous notifications remain unassigned.
WITH normalized_users AS (
    SELECT lower(btrim(email)) AS normalized_email,
           min(id) AS user_id,
           count(*) AS user_count
    FROM users
    GROUP BY lower(btrim(email))
), unique_users AS (
    SELECT normalized_email, user_id
    FROM normalized_users
    WHERE user_count = 1
)
UPDATE notifications AS notification
SET recipient_user_id = application_user.user_id
FROM team_members AS team_member
JOIN unique_users AS application_user
  ON application_user.normalized_email = lower(btrim(team_member.email))
WHERE notification.recipient_team_member_id = team_member.id;
