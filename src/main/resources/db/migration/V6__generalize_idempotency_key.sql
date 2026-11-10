-- Idempotency keys now serve every "create" endpoint (members and routes), not only members.
-- A replay is decided by the stored request fingerprint instead of by looking at the created row, because a route
-- can be edited after it was created and must still be recognised as the same request on retry.
ALTER TABLE idempotency_key
    ADD COLUMN resource_type       TEXT,
    ADD COLUMN resource_id         BIGINT,
    ADD COLUMN request_fingerprint TEXT;

-- Existing keys were all for created members. Same fingerprint format as the code: 'username=<username>'.
UPDATE idempotency_key k
SET resource_type       = 'USER',
    resource_id         = k.created_user_id,
    request_fingerprint = 'username=' || u.username
FROM app_user u
WHERE u.id = k.created_user_id;

-- resource_id points to app_user or route depending on resource_type, so it cannot have a foreign key.
ALTER TABLE idempotency_key
    ALTER COLUMN resource_type SET NOT NULL,
    ALTER COLUMN resource_id SET NOT NULL,
    ALTER COLUMN request_fingerprint SET NOT NULL,
    ADD CONSTRAINT ck_idempotency_key_resource_type CHECK (resource_type IN ('USER', 'ROUTE')),
    DROP COLUMN created_user_id;
