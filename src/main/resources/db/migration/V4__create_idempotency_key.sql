-- One row per successful "create member" request, so a retried request (same Idempotency-Key from the same admin)
-- returns the original 201 instead of creating the user twice. The request's username is not stored: it is compared
-- with the created user's username (usernames cannot be changed). Rows older than 24 hours may be deleted.
CREATE TABLE idempotency_key (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    idempotency_key UUID        NOT NULL,
    admin_id        BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    created_user_id BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    response_status INT         NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_idempotency_key_admin_key UNIQUE (admin_id, idempotency_key)
);

CREATE INDEX ix_idempotency_key_created_at ON idempotency_key (created_at);
