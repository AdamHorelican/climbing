## Task 5: Admin manages users

Goal: The admin can give friends access, reset their passwords and take access
away (FR-1, FR-3), without touching the database, and it works reliably on bad
gym Wi-Fi.

Scope:
- Admin-only API (role ADMIN):
    - GET  /api/v1/users → list: id, username, role, active, createdAt.
      Never the password hash.
    - POST /api/v1/users {username, password} → creates a MEMBER. 201 + Location.
      The request DTO has ONLY username and password (no role, no active):
      the role is always MEMBER.
    - POST /api/v1/users/{id}/deactivate → 204. Deactivating an already
      deactivated user also returns 204 (idempotent). Takes effect at the
      member's next request.
    - POST /api/v1/users/{id}/password {password} → 204. The admin sets a new
      password (BCrypt).
- Idempotency for POST /api/v1/users:
    - The client sends an Idempotency-Key header (random UUID). Required: missing → 400.
    - The server stores each key with the admin who used it, the created
      user's id and the response status (new migration, own table).
    - Same key again from the same admin → the original response
      (201 + the same Location), nothing is created twice.
    - Same key with a different username → 422.
    - Keys older than 24 hours may be deleted.
- For any logged-in user: GET /api/v1/me → {username, role}.
- Validation: username 3–30 characters (lowercase letters, digits, . - _),
  password at least 3 characters. Invalid input → 400. Username taken → 409.
- Rules:
    - Permission is checked BEFORE validation: MEMBER → 403 and anonymous → 401
      for every /api/v1/users endpoint, whatever the body contains.
    - The admin cannot deactivate themselves → 409.
    - Unknown user id → 404.
    - Admin-only endpoints check the user's CURRENT role in the database,
      not the role saved in the session at login.
- Errors as Problem Details JSON (Spring's built-in RFC 9457 support), short
  human-readable message, no stack traces.
- Frontend: admin page /admin (plain HTML + JS), linked as "Users" in the
  nav bar only for the admin. User list with status, a "create member" form,
  a "set password" action and deactivate buttons. All POSTs send the CSRF
  token. The create form generates one Idempotency-Key per submission and
  reuses it on retry until it succeeds.

Out of scope:
- Re-activating, deleting or renaming users, more than one admin, members
  changing their own password, logout, rate limiting.

Acceptance criteria:
- [ ] ./mvnw test passes.
- [ ] Tests: admin can list, create, deactivate and set a password; the list
  never contains a password hash.
- [ ] Test: "role":"ADMIN" in the create body is ignored; the user is a MEMBER.
- [ ] Tests: MEMBER → 403 and anonymous → 401 on every /api/v1/users endpoint.
- [ ] Test: a MEMBER sending an already-taken username gets 403, not 409.
- [ ] Tests: duplicate username → 409; invalid username → 400.
- [ ] Test: deactivating twice → 204 both times; admin deactivating themselves → 409.
- [ ] Tests: same Idempotency-Key twice → same 201 and Location, only one user
  in the database; same key with a different username → 422;
  missing key → 400.
- [ ] Test: a deactivated member's existing session → 401 on the next request.
- [ ] Test: changing a user's role in the database takes effect on the next request.
- [ ] Manual on the phone: create a member, log in as them in a private window,
  deactivate them as admin, and their next click goes to /login.