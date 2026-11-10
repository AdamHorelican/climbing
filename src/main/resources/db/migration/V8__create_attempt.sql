-- One attempt = one go on one route by one climber. Attempts are private: every query is scoped to user_id.

-- Lets attempt reference (route_id, discipline) as a pair, so an attempt's discipline always matches its route.
ALTER TABLE route ADD CONSTRAINT uq_route_id_discipline UNIQUE (id, discipline);

CREATE TABLE attempt (
    id               BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id          BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    route_id         BIGINT      NOT NULL,
    discipline       TEXT        NOT NULL CONSTRAINT ck_attempt_discipline CHECK (discipline IN ('LEAD', 'BOULDER')),
    -- Snapshot of the route's grade when the attempt was logged; later route edits do not change it.
    grade_id         BIGINT      NOT NULL,
    attempted_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    lead_outcome     TEXT        CONSTRAINT ck_attempt_lead_outcome
                                     CHECK (lead_outcome IN ('CLEAN', 'TOPPED_WITH_BREAKS', 'NOT_TOPPED')),
    breaks           INT         CONSTRAINT ck_attempt_breaks CHECK (breaks >= 0),
    limiter          TEXT        CONSTRAINT ck_attempt_limiter CHECK (limiter IN ('STRENGTH', 'TECHNIQUE')),
    boulder_finished BOOLEAN,
    tries            INT         CONSTRAINT ck_attempt_tries CHECK (tries >= 1),
    felt_difficulty  TEXT        NOT NULL CONSTRAINT ck_attempt_felt_difficulty
                                     CHECK (felt_difficulty IN ('EASY', 'MODERATE', 'MAX_EFFORT')),
    note             TEXT        CONSTRAINT ck_attempt_note_length CHECK (char_length(note) <= 500),
    CONSTRAINT fk_attempt_route_discipline FOREIGN KEY (route_id, discipline) REFERENCES route (id, discipline),
    -- The grade snapshot always belongs to the attempt's discipline (uses uq_grade_id_discipline from V5).
    CONSTRAINT fk_attempt_grade_discipline FOREIGN KEY (grade_id, discipline) REFERENCES grade (id, discipline),
    -- Lead and boulder ask different questions; the other discipline's answers must be empty.
    -- The limiter is optional for lead and not asked for boulder.
    CONSTRAINT ck_attempt_fields_match_discipline CHECK (
        (discipline = 'LEAD' AND lead_outcome IS NOT NULL AND breaks IS NOT NULL
             AND boulder_finished IS NULL AND tries IS NULL)
        OR (discipline = 'BOULDER' AND boulder_finished IS NOT NULL
             AND lead_outcome IS NULL AND breaks IS NULL AND limiter IS NULL)),
    CONSTRAINT ck_attempt_breaks_match_outcome CHECK (
        lead_outcome IS NULL
        OR lead_outcome = 'NOT_TOPPED'
        OR (lead_outcome = 'CLEAN' AND breaks = 0)
        OR (lead_outcome = 'TOPPED_WITH_BREAKS' AND breaks >= 1))
);

-- History on one route, and (task 9) all my attempts, both newest first.
CREATE INDEX ix_attempt_user_route_time ON attempt (user_id, route_id, attempted_at DESC);
CREATE INDEX ix_attempt_user_time ON attempt (user_id, attempted_at DESC);
