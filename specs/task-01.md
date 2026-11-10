## Task 1: Walking skeleton

Goal: Prove the whole setup works end to end (Spring Boot, PostgreSQL,
Flyway, Testcontainers, static frontend) before any feature is built.

Scope:
- GET /api/v1/health returns 200 with {"status":"UP","database":"UP"}.
  "database" is checked with a real query (SELECT 1). If the query fails,
  return 503 with "database":"DOWN".
- Flyway is enabled with no migrations yet.
- A minimal start page at / (index.html in static/): app name and a
  navigation bar with Routes, History, Pyramid as placeholder links.
  No functionality behind them.
- One integration test for the health endpoint (MockMvc + Testcontainers).

Out of scope:
- No tables, entities, users, login or Spring Security.
- No other endpoints or screens.
- No new dependencies in pom.xml.

Acceptance criteria:
- [ ] ./mvnw test passes.
- [ ] The integration test checks status 200 and the exact JSON body.
- [ ] With the dev database running and DB_PASSWORD set, the app starts and
  http://localhost:8080/api/v1/health returns the same JSON.
- [ ] Without DB_PASSWORD, the app fails to start (no default password).
- [ ] http://localhost:8080/ shows the start page with the navigation bar.