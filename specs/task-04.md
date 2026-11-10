## Task 4: Users and login

Goal: Every climb will belong to a user (NFR-6), and only the admin may manage
routes and users. This task adds users, login, and protection for all
endpoints. Decision: server-side sessions stored in PostgreSQL, not JWT,
because a deactivated user (FR-3, lost phone) must lose access immediately,
and a 30-day JWT cannot be revoked.

Allowed new dependencies: spring-boot-starter-security, spring-session-jdbc,
spring-security-test (test scope).

Scope:
- Enum Role { ADMIN, MEMBER } (stored as text).
- Migration V2: table app_user: id (PK), username (unique, not null),
  password_hash (not null), role (not null, CHECK), active (not null,
  default true), created_at (not null). Plus the Spring Session JDBC
  tables in the same or a separate migration (Flyway owns ALL tables).
- Passwords hashed with BCrypt. Never logged, never returned by any API.
- At startup: if no ADMIN exists, create one from env vars ADMIN_USERNAME
  and ADMIN_PASSWORD (fail fast if they are missing and no admin exists).
  If an admin exists, do nothing (changing .env later has no effect).
- Login page /login (plain HTML, same style as index.html). Wrong username
  or password: one generic message ("Invalid username or password").
- Session lasts 30 days and survives app restarts (stored in PostgreSQL).
  Session cookie: HttpOnly, Secure, SameSite=Lax.
- A deactivated user cannot log in, and an existing session of a
  deactivated user is rejected at the next request.
- Public without login: /login, /api/v1/health, CSS. Everything else
  requires login.
- Not logged in: pages redirect to /login; /api/** returns 401 (no redirect).
- CSRF protection stays enabled.
- compose.prod.yaml passes ADMIN_USERNAME and ADMIN_PASSWORD to the app
  (fail fast with :?). Update .env.example.

Out of scope:
- Creating/deactivating members (task 5), logout, password change, JWT,
  rate limiting on login.

Acceptance criteria:
- [ ] ./mvnw test passes; existing grade/health tests now log in as a test user.
- [ ] Test: GET /api/v1/grades without login → 401.
- [ ] Test: GET /api/v1/health without login → 200.
- [ ] Test: GET / without login → redirect to /login.
- [ ] Test: correct login → success; wrong password and unknown username →
  the same error.
- [ ] Test: a deactivated user cannot log in, and their existing session
  is rejected.
- [ ] Test: the stored password is a BCrypt hash, never the plain text.
- [ ] Manual: log in on the phone, redeploy, still logged in.