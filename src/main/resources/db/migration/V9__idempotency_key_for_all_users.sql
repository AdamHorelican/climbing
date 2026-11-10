-- Idempotency keys now protect "create" requests from every logged-in user (attempts), not only from the admin.
ALTER TABLE idempotency_key RENAME COLUMN admin_id TO user_id;
ALTER TABLE idempotency_key RENAME CONSTRAINT uq_idempotency_key_admin_key TO uq_idempotency_key_user_key;
ALTER TABLE idempotency_key RENAME CONSTRAINT idempotency_key_admin_id_fkey TO idempotency_key_user_id_fkey;

ALTER TABLE idempotency_key DROP CONSTRAINT ck_idempotency_key_resource_type;
ALTER TABLE idempotency_key ADD CONSTRAINT ck_idempotency_key_resource_type
    CHECK (resource_type IN ('USER', 'ROUTE', 'ATTEMPT'));
