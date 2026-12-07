## Task 7: Attempts – log, see history on a route, edit, delete

Goal: A climber taps a route, logs an attempt in under a minute (NFR-1), and
sees their own history on that route to track progress (FR-10 – FR-14).
Attempts are private (NFR-6).

Decisions:
- An attempt remembers the grade the route had when it was climbed
  (snapshot), so re-grading a route doesn't change old history.
- No logging on archived routes, but old attempts stay visible and editable.
- The date can't be edited; it is the time of saving.
- Logging uses an Idempotency-Key, so a retry on bad gym Wi-Fi never saves
  the same attempt twice.
- Deleting an attempt really deletes it (nothing else depends on it).
- Another user's attempt returns 404, not 403, so it doesn't reveal that
  the attempt exists.

Scope:
- Enums (stored as text): LeadOutcome { CLEAN, TOPPED_WITH_BREAKS,
  NOT_TOPPED }, FeltDifficulty { EASY, MODERATE, MAX_EFFORT },
  Limiter { STRENGTH, TECHNIQUE }.
- New migration: table attempt
    - id (PK), user_id (FK app_user, not null), route_id (not null),
      discipline (not null, CHECK), grade_id (FK grade, not null),
      attempted_at (timestamptz, not null, default now()),
      lead_outcome, breaks (int >= 0), limiter,
      boulder_finished (boolean), tries (int >= 1),
      felt_difficulty (not null), note (text, max 500 chars).
    - Composite FK (route_id, discipline) → route (id, discipline) (add
      UNIQUE (id, discipline) on route if needed), so discipline always
      matches the route.
    - CHECK: LEAD rows have lead_outcome and breaks set and boulder fields
      NULL; BOULDER rows have boulder_finished set and lead fields NULL.
    - CHECK: CLEAN → breaks = 0; TOPPED_WITH_BREAKS → breaks >= 1.
    - Indexes: (user_id, route_id, attempted_at DESC) and
      (user_id, attempted_at DESC).
- grade_id is a SNAPSHOT: copied from the route's current grade when the
  attempt is created; later route edits do not change existing attempts.
- API (any logged-in user, always scoped to the current user):
    - POST /api/v1/routes/{routeId}/attempts → 201 + Location
      /api/v1/attempts/{id}. Idempotency-Key required (reuse the existing
      mechanism). Body fields depend on the route's discipline; wrong or
      missing fields → 400. Archived route → 409. Unknown route → 404.
    - GET /api/v1/routes/{routeId}/attempts → my attempts on that route,
      newest first (attempted_at DESC, id DESC). Works for archived routes.
    - PUT /api/v1/attempts/{id} → 200. All answer fields editable; user,
      route, grade snapshot and attempted_at are not.
    - DELETE /api/v1/attempts/{id} → 204.
    - Another user's attempt (GET/PUT/DELETE) → 404, never 403, so the
      existence of other users' attempts is not revealed. This applies to
      the admin too.
    - Response: id, routeId, discipline, grade {id, label, rank} (the
      snapshot), attemptedAt, and the answer fields.
- Frontend:
    - Tapping a route in the list opens a route page: route info at the top,
      then the log form for that route's discipline (radio buttons, big tap
      targets, no default answers), then my history on that route with edit
      and delete. Delete asks "Delete this attempt?".
    - After saving: the new attempt appears at the top of the history.
      On a failed save, a retry reuses the same Idempotency-Key.
    - Archived route page: no form, history only.
    - Light: no images, no libraries.

Out of scope:
- Status on the route list, History screen, pyramid (tasks 8–9),
  editing the date, seeing other users' attempts.

Acceptance criteria:
- [ ] ./mvnw test passes.
- [ ] Tests: log a lead and a boulder attempt; edit; delete.
- [ ] Tests: lead fields on a boulder route (and vice versa) → 400;
  CLEAN with breaks > 0 → 400; TOPPED_WITH_BREAKS with 0 → 400;
  the same invalid rows via plain SQL fail (database CHECKs).
- [ ] Test: the attempt keeps its original grade after the admin changes
  the route's grade.
- [ ] Test: logging on an archived route → 409; its history is still readable.
- [ ] Tests: user B's GET/PUT/DELETE on user A's attempt → 404 (also as admin);
  user B's route history doesn't contain A's attempts.
- [ ] Test: same Idempotency-Key twice → exactly one attempt.
- [ ] Test: history newest first, stable order for equal attempted_at.
- [ ] Manual on the phone at the gym (or at home): open a route, log an
  attempt in under a minute, see it in the history, edit it, delete it.