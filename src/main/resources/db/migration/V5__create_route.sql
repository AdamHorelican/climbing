-- A route's grade must belong to the route's discipline (no lead route with grade "green"). The service checks this,
-- and the database enforces it too: the unique (id, discipline) pair on grade lets route reference both columns at
-- once through a composite foreign key.
ALTER TABLE grade ADD CONSTRAINT uq_grade_id_discipline UNIQUE (id, discipline);

-- No unique constraint on colour + grade: the gym can have two identical-looking routes.
CREATE TABLE route (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    discipline  TEXT        NOT NULL CONSTRAINT ck_route_discipline CHECK (discipline IN ('LEAD', 'BOULDER')),
    hold_colour TEXT        NOT NULL CONSTRAINT ck_route_hold_colour CHECK (hold_colour IN
                    ('RED', 'YELLOW', 'BLACK', 'WHITE', 'PINK', 'GRAY', 'BLUE', 'GREEN', 'PURPLE', 'MINT', 'ORANGE',
                     'TEAL')),
    grade_id    BIGINT      NOT NULL,
    archived    BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_route_grade_discipline FOREIGN KEY (grade_id, discipline) REFERENCES grade (id, discipline)
);
