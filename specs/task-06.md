## Task 6: Routes – admin manages, everyone browses

Goal: The gym's routes exist in the app. The admin keeps them up to date
(create, edit, archive), and every climber sees the active routes as the
first screen after login, newest first, with filters (FR-5 – FR-8).
Logging attempts comes in task 7.

(Originally planned as two tasks: admin routes and the route list. Merged,
because the admin needs the list to edit or archive a route.)

Scope:
- Enum HoldColour { RED, YELLOW, BLACK, WHITE, PINK, GRAY, BLUE, GREEN,
  PURPLE, MINT, ORANGE, TEAL }, stored as text.
- Migration: table route
    - id (PK), discipline (text, CHECK LEAD/BOULDER),
      hold_colour (text, CHECK in the 12 colours), grade_id (FK → grade),
      archived (boolean, not null, default false), created_at (not null).
    - The grade must belong to the route's discipline (no lead route with
      grade "green"). Enforced in the service (→ 400) AND in the database:
      UNIQUE (id, discipline) on grade, and a composite foreign key
      (grade_id, discipline) → grade (id, discipline).
    - Two ACTIVE routes with the same discipline, hold colour and grade are
      not allowed. Archived routes don't count. Enforced by a partial unique
      index on (discipline, hold_colour, grade_id) WHERE archived = false.
      (Added after manual testing, in its own new migration.)
- API (any logged-in user):
    - GET /api/v1/routes → active (not archived) routes, newest first
      (created_at descending, then id descending, so the order is always
      the same).
      Optional filters, combinable: discipline, gradeId, holdColour.
      gradeId of another discipline than the discipline filter → 400.
      Unknown gradeId or invalid discipline/holdColour → 400.
      Response per route: id, discipline, holdColour,
      grade {id, label, rank}, createdAt.
    - GET /api/v1/routes/{id} → one route, also if archived (with
      "archived": true), needed later for history. Unknown id → 404.
- API (ADMIN only; current role from the database, as in task 5):
    - POST /api/v1/routes {discipline, holdColour, gradeId} → 201 + Location.
      Idempotency-Key required, same behaviour as in task 5 (reuse the
      mechanism, don't build a second one).
    - PUT /api/v1/routes/{id} {discipline, holdColour, gradeId} → 200.
      The admin may change all fields, including the grade.
    - POST /api/v1/routes/{id}/archive → 204, also if already archived.
      Archiving is permanent: there is no un-archive.
    - Grade from another discipline or unknown gradeId → 400.
    - Editing an archived route → 409.
    - Creating or editing into a duplicate active route → 409 with
      "An identical active route already exists". A database unique
      violation (two requests at the same moment) is mapped to the same 409.
- Frontend:
    - The Routes screen replaces the placeholder start page: filters at the
      top (discipline, grade, colour; the grade list shows only grades of
      the selected discipline), the list below. Light: no images, no libraries.
    - Admin only: "Add route" form, edit and archive buttons on each route.
      Archive asks: "Archive this route? This cannot be undone."
    - Tapping a route does nothing yet (task 7).

Out of scope:
- Attempts, statuses, history, deleting or un-archiving routes,
  multiple gyms.

Note for task 7: because the admin can change a route's grade, task 7 must
decide whether an attempt remembers the grade it had at the time.

Acceptance criteria:
- [ ] ./mvnw test passes.
- [ ] Tests: admin can create, edit (including the grade) and archive;
  archived routes disappear from the list but GET /{id} still
  returns them with "archived": true.
- [ ] Tests: MEMBER → 403 and anonymous → 401 on POST, PUT and archive;
  MEMBER can GET the list.
- [ ] Tests: lead route with a boulder grade → 400 (service); the same
  insert via plain SQL fails (database).
- [ ] Tests: each filter works alone and combined; gradeId not matching
  the discipline filter → 400; invalid colour → 400.
- [ ] Test: newest first, and two routes with the same created_at always
  come in the same order.
- [ ] Tests: archiving twice → 204 both times; editing an archived
  route → 409.
- [ ] Test: same Idempotency-Key twice → exactly one route.
- [ ] Tests: duplicate create → 409; edit into a duplicate → 409; after
  archiving, creating the same route again → 201; a retry with the same
  Idempotency-Key still returns the original 201 (not 409).
- [ ] Manual on the phone: as admin, add 3 routes; as a member in a private
  tab, see them newest first and filter them; archive one as admin,
  and it disappears for the member.

Lesson from the deploy:
- The duplicate-route migration crashed on the Pi, because two identical
  routes already existed there from testing. A migration that adds a
  constraint must first fix existing rows that would violate it.