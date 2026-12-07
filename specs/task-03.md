## Task 3: Grades (reference data)

Goal: Routes (task 6) need a valid, sortable grade, and the route filters
need the list of grades per discipline. Grades are reference data:
identical in every environment, created by a Flyway migration.

Decisions:
- Discipline is a Java enum (2 values, never changes, the code branches on it).
- Grade is a database table (about 30 values, needs a rank for sorting and
  counting, may get new grades later, and the frontend loads the list).
- Ranks go in steps of 10, so a grade can be added in between or below
  later without renumbering the others.

Scope:
- Enum Discipline { LEAD, BOULDER }, stored as text (EnumType.STRING), never as a number.
- Migration V1__create_grade.sql:
    - table grade: id (PK), discipline (text, NOT NULL, CHECK IN ('LEAD','BOULDER')),
      label (text, NOT NULL), rank (int, NOT NULL)
    - UNIQUE (discipline, label) and UNIQUE (discipline, rank)
    - seed rows, ranks in steps of 10:
      LEAD: 4a=40, 4a+=50, 4b=60, 4b+=70, 4c=80, 4c+=90, 5a=100, 5a+=110,
      5b=120, 5b+=130, 5c=140, 5c+=150, 6a=160, 6a+=170, 6b=180,
      6b+=190, 6c=200, 6c+=210, 7a=220, 7a+=230, 7b=240, 7b+=250,
      7c=260, 7c+=270, 8a=280, 8a+=290, 8b=300   (27 grades)
      BOULDER: green=10, yellow=20, blue=30, purple=40, red=50, black=60
- JPA entity Grade, repository, service, controller.
- GET /api/v1/grades?discipline=LEAD returns 200 with a JSON array
  [{"id":…, "label":"4a", "rank":40}, …] ordered by rank ascending (easiest first).
- discipline is required: missing or invalid (e.g. SKIING) → 400.

Out of scope:
- No endpoints to create, edit or delete grades (changes = new migration).
- No routes, users, attempts or screens.

Acceptance criteria:
- [ ] ./mvnw test passes.
- [ ] Tests: LEAD returns 27 grades, first 4a, last 8b, ordered by rank.
- [ ] Tests: BOULDER returns 6 grades, green first, black last.
- [ ] Tests: missing discipline → 400; discipline=SKIING → 400.
- [ ] The database rejects a duplicate (discipline, label) and an unknown discipline.
- [ ] After deploying to the Pi, /api/v1/grades?discipline=BOULDER works via Tailscale,
  and flyway_schema_history on the Pi shows V1.

Changes after plan review:
- Each constraint check in the constraint tests is its own @Transactional
  test method, so a wrongly accepted insert is rolled back and can't break
  other tests (test isolation).