## Task 9: Grade pyramid (+ real gym session)

Goal: A climber sees their grade pyramid per discipline: how many successful
attempts per grade, hardest at the top (FR-17), to plan training. The
definition of "successful" must exist in exactly one place.

Decisions:
- Reuse the success rule from task 8; don't define it a second time.
  It becomes a generated column in the database (single source of truth).
- The pyramid shows grades from my easiest to my hardest send, including
  empty grades in between, so gaps are visible.
- Every successful attempt counts (a route sent 3 times counts 3 times).
- The pyramid uses the grade snapshot from the attempt, not the route's
  current grade.
- No chart library: the bars are plain HTML/CSS.

Scope:
- Single source of truth for success:
    - New migration: add to attempt a generated column
      successful BOOLEAN GENERATED ALWAYS AS (
      COALESCE(lead_outcome = 'CLEAN', false)
      OR COALESCE(boulder_finished, false)) STORED, NOT NULL.
    - Map it in the Attempt entity as read-only (insertable = false,
      updatable = false).
    - Refactor the task 8 route-status query to use a.successful instead of
      its own CASE expression. Task 8 tests must still pass unchanged.
- GET /api/v1/stats/pyramid?discipline=LEAD|BOULDER (discipline required;
  missing/invalid → 400), current user only:
    - Counts successful attempts per grade, using the attempt's grade
      SNAPSHOT (attempt.grade_id), including attempts on archived routes.
      Every successful attempt counts (a route sent 3 times counts 3 times).
    - Rows: all grades of that discipline from the user's lowest-ranked to
      highest-ranked grade with at least one success, INCLUDING grades with
      0 in between. Ordered by rank DESC (hardest first).
    - Response: [{ grade: {id, label, rank}, count }]. No successes → [].
    - Computed with one aggregate query (GROUP BY), no N+1.
- Frontend:
    - Pyramid tab (nav bar) → /pyramid. Toggle Lead / Boulder.
    - Each row: grade label, a horizontal bar (width relative to the
      largest count, plain CSS, no chart library), the count. Boulder bars
      use the circuit colour of the grade (with the label as text, never
      colour alone). Rows with 0 show an empty bar.
    - Empty state: "No finished climbs yet. Your pyramid grows with every
      send."
    - Light: no images, no libraries.

Out of scope:
- Time filters, comparing users, editing from the pyramid, other stats.

Acceptance criteria:
- [ ] ./mvnw test passes, including all task 8 tests unchanged.
- [ ] Test: the successful column is correct for every combination
  (CLEAN, TOPPED_WITH_BREAKS, NOT_TOPPED, boulder true/false) and
  cannot be set by an INSERT/UPDATE.
- [ ] Tests: counts per grade; a route sent 3 times counts 3;
  TOPPED_WITH_BREAKS doesn't count; archived routes count.
- [ ] Test: after the admin re-grades a route, the pyramid still uses the
  snapshot grade.
- [ ] Test: gaps between lowest and highest send appear with count 0;
  nothing below the lowest or above the highest.
- [ ] Tests: no successes → []; user B's attempts never appear in A's
  pyramid; missing/invalid discipline → 400.
- [ ] Manual (deploy first): a real gym session on the phone. Log every
  attempt; time one log with a stopwatch (NFR-1: under 1 minute);
  check status badges, History and Pyramid after the session.
  Keep a friction log of every annoyance → input for task 10.