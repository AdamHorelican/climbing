# Climbing Logbook – Build Plan (MVP)

Each task is one **vertical slice** (migration → API → screen → tests) and one agent task, reviewable in ~20 minutes.
Each task adds only the database tables it needs, in its own Flyway migration.
Requirements: see `REQUIREMENTS.md`. Status: ⬜ todo · 🔄 in progress · ✅ done

| # | Task | Requirements | Status |
|---|---|---|---|
| 1 | **Walking skeleton:** app starts, connects to PostgreSQL, Flyway runs, `GET /api/v1/health` returns OK, a minimal start page, one passing Testcontainers test | – | ✅ |
| 2 | **First deploy to the Pi:** Dockerfile (ARM64), production Compose (app on `127.0.0.1:8080`, database without ports), `.env` on the Pi, reachable through Tailscale | NFR-8, NFR-9 | ✅ |
| 3 | **Grades:** lead and boulder scales with rank, seeded by a migration; read-only API | Glossary | ✅ |
| 4 | **Users and login:** users with role ADMIN or MEMBER; the admin account is created at startup from env vars (password hashed); login page; stay logged in for 30 days | FR-2, NFR-7 | ✅ |
| 5 | **Admin: manage users:** create a member with an initial password, deactivate a member (deactivated users cannot log in) | FR-1, FR-3 | ✅ |
| 6 | Routes: the admin creates, edits and archives routes; everyone sees the active routes, filtered by discipline and grade, as the first screen after login
| FR-5, FR-8 | ⬜ |
| 7 | **Log an attempt:** route detail page with the lead and boulder questions; attempts belong to the logged-in user | FR-10–12, NFR-6 | ⬜ |
| 8 | **Route history + edit/delete:** my attempts on that route, newest first; edit and delete my own attempts | FR-13, FR-14 | ⬜ |
| 9 | **Status on the route list:** not tried / tried, not finished / finished | FR-9 | ⬜ |
| 10 | **History screen:** all my attempts, newest first, grouped by date, including archived routes | FR-15, FR-16 | ⬜ |
| 11 | **Pyramid screen:** successful attempts per grade, per discipline | FR-17 | ⬜ |
| 12 | **Redeploy and use it at the gym** | NFR-1, NFR-3 | ⬜ |

## Later phases (not MVP)
CI/CD, backups, monitoring, public access without Tailscale.
Raise the password minimum before public access.