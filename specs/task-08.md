## Task 8: Where I've been – route status and History screen

Goal: At the gym I see at a glance which routes I haven't finished (FR-9),
and I can browse my whole climbing history by session, including archived
routes (FR-15, FR-16). Everything is scoped to the current user (NFR-6).

Decisions:
- For lead, only CLEAN counts as finished; TOPPED_WITH_BREAKS is "tried".
- A status filter on the route list ("show only routes I haven't finished").
- History loads at most 50 attempts per page.
- One session = one calendar day in Copenhagen time. Sessions are derived
  from the attempts; there is no "start session" button.

Scope:
- Status per route for the current user (derived, never stored):
    - NOT_TRIED: no attempts.
    - FINISHED: at least one successful attempt. Successful = LEAD with
      lead_outcome CLEAN, or BOULDER with boulder_finished = true.
      (TOPPED_WITH_BREAKS is not successful.)
    - TRIED: attempts exist, none successful.
- GET /api/v1/routes: each route gets "myStatus". New optional filter
  myStatus (NOT_TRIED / TRIED / FINISHED), combinable with the existing
  filters. Invalid value → 400.
    - The statuses are computed in ONE database query for the whole list
      (aggregation over attempt), never one query per route (no N+1).
- Sessions: one session = one calendar day in Europe/Copenhagen time
  (derived from attempted_at, never stored). Morning and evening attempts
  on the same day are one session.
- GET /api/v1/attempts → all my attempts on all routes, newest first
  (attempted_at DESC, id DESC), including archived routes.
    - Cursor pagination: limit (default 50, max 50) and an optional cursor
      from the previous page; the response contains the items and
      "nextCursor" (null on the last page). Stable when new attempts are
      added while paging. A session may continue on the next page.
    - Each item: attempt fields, route {id, discipline, holdColour,
      archived}, grade snapshot {label}, and "sessionDate" = the date of
      attempted_at in Europe/Copenhagen.
- Frontend:
    - Route list: a status badge on each route (not tried / tried /
      finished) and a status filter next to the existing filters.
    - History tab (nav bar): items grouped by sessionDate, newest session
      first. Session heading, e.g. "Tuesday 10 November · 6 attempts".
      "(archived)" marked, tap → route page. "Load more" while nextCursor
      is not null; a session continuing from the previous page stays in
      one group.
    - Light: no images, no libraries.

Out of scope:
- Pyramid (task 9), statistics, other users' data, editing from the
  History screen (editing stays on the route page).

Acceptance criteria:
- [ ] ./mvnw test passes.
- [ ] Tests: the three statuses, for lead and boulder; TOPPED_WITH_BREAKS
  only → TRIED; one CLEAN among several failures → FINISHED.
- [ ] Test: the myStatus filter alone and combined with others; invalid → 400.
- [ ] Test: the number of SQL queries for the route list stays the same
  with 3 routes and with 30 routes (no N+1).
- [ ] Test: user B's attempts never change user A's statuses or history.
- [ ] Tests: History newest first; archived routes included; paging with
  limit 2 returns all items exactly once, in order, nextCursor null on
  the last page.
- [ ] Tests (sessions): attempts at 09:00 and 19:00 on the same day →
  the same sessionDate; attempts on two different days → two
  sessionDates; an attempt at 23:30 Copenhagen time in summer (UTC+2)
  and in winter (UTC+1) has the Copenhagen date, not the UTC date.
- [ ] Test: paging with limit 2 through one session of 5 attempts → all
  items once, all with the same sessionDate.
- [ ] Manual on the phone: statuses match what I logged; the "not tried"
  filter works; History shows my sessions; "Load more" works.

Note from the plan review:
- The plan used two queries (routes + all statuses at once) instead of one.
  Accepted: the intent was "no N+1", and the query count stays constant,
  which the 3-vs-30 routes test proves.