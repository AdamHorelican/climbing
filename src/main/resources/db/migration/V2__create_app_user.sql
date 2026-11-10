CREATE TABLE app_user (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username      TEXT        NOT NULL CONSTRAINT uq_app_user_username UNIQUE,
    password_hash TEXT        NOT NULL,
    role          TEXT        NOT NULL CONSTRAINT ck_app_user_role CHECK (role IN ('ADMIN', 'MEMBER')),
    active        BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
