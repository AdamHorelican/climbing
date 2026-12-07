# Climbing Logbook

A small web app where my friends and I log our climbs in one gym in Horsens, Denmark. It runs on my own Raspberry Pi 5 and I use it from my phone, between climbs.

**Technologies:** Java 25, Spring Boot 4, Spring Data JPA, Spring Security, PostgreSQL 17, Flyway, plain HTML/CSS/JavaScript, JUnit 5 + Testcontainers, Docker, Tailscale, Raspberry Pi 5.

## Why I built it

I used my Raspberry Pi 5 for face recognition in a high school project, and then it was just sitting in my drawer. So I decided to put it to use as my own server and host my own app on it.

I decided to build a climbing log application for me and my friends, so we can get better at climbing. I have been climbing for about a year, and something was missing: motivation.

The app is made for exactly one gym, to keep it simple and easy to understand. The main idea is to log a boulder climb or a lead climb. All routes from the gym are in the app as a list, and every active route is unique by its discipline, colour and difficulty. I had to add filters, so you can find a route fast among about 70 routes.

You log a climb by answering a few questions: if you finished it, how many breaks (lead) or tries (boulder) you needed, how much strength you used, and if it was more technical or more about strength. The last one is optional.

## What it can do

- **Routes:** the list of active routes, newest first, with filters for discipline, grade, hold colour and my status (not tried / tried / finished).
- **Logging:** tap a route, answer a few questions, save. Below the form you see your history on that route.
- **History:** all your climbs, grouped by session (one session = one day).
- **Pyramid:** how many climbs you finished at each grade, for lead and boulder separately.
- **Admin:** I create accounts for my friends, deactivate them, and manage the routes. Routes are archived, not deleted.
- **Privacy:** every climber sees only their own climbs.

## Architecture

```
Phone / laptop
     │  HTTPS (Tailscale, private network)
     ▼
Raspberry Pi 5 ── tailscale serve (TLS ends here)
     │  HTTP on 127.0.0.1:8080 (only reachable from the Pi itself)
     ▼
Docker Compose
  ├─ app: Spring Boot (REST API + static frontend)
  └─ db:  PostgreSQL 17 (no published port, data in a Docker volume)
```

It is a monolith: one application and one database. I have one developer (me), one small server with 4 GB of RAM and about 10 users, so splitting it into microservices would only add problems.

## Where things live

| Path | What it is |
|---|---|
| `src/main/java/dk/horelican/climbing/` | The backend, in layers: `controller` → `service` → `repository` → `model`, plus `dto` |
| `src/main/resources/static/` | The frontend: plain HTML, CSS and JavaScript |
| `src/main/resources/db/migration/` | Flyway migrations. The database structure only changes here |
| `src/test/` | Tests, running against a real PostgreSQL in Docker |
| `Dockerfile`, `compose.prod.yaml` | How the app is built and run on the Pi |
| `compose.yaml` | The database for local development |
| `REQUIREMENTS.md`, `PLAN.md`, `specs/` | What I wanted to build, in which order, and the task for every step |
| `CLAUDE.md` | The rules for the AI agents that wrote most of the code |
| `DEPLOY.md` | My runbook: deploying, checking, and what to do when something breaks |

## Run it locally

You need Java 25 and Docker.

```
cp .env.example .env        # then fill in DB_PASSWORD, ADMIN_USERNAME, ADMIN_PASSWORD
docker compose up -d        # starts PostgreSQL on localhost:5433
./mvnw spring-boot:run      # starts the app on http://localhost:8080
./mvnw test                 # runs all tests (needs Docker)
```

The admin account is created at the first start from `ADMIN_USERNAME` and `ADMIN_PASSWORD`.

## My work, step by step

I started at the end of October. I chose Raspberry Pi OS Lite and set it up headless, so the Pi has more free RAM for the app. I learned about SSH and how its private and public keys work. Then I minimised the attack surface and set up a firewall.

I had a problem where I randomly got disconnected from the Pi. I measured it, and the problem was my dorm Wi-Fi: the Pi lost about 10% of packets and kept reconnecting. The solution for me was to use mobile data.

I set up automatic security updates, so the system installs security fixes by itself.

I installed Docker and learned about images, containers and volumes. An important thing is that Docker bypasses the firewall when you publish a port. So I never open a port to the whole network: the app is published only on localhost, and the database has no published port at all.

I use Tailscale to connect from my phone and PC through a private network.

The `compose.yaml` file describes which images the containers use, the database user and name, the ports, and the volume for the data. The password is not in the file. It comes from a `.env` file that is not in Git.

The next step was requirements and a plan. I created `REQUIREMENTS.md`, `PLAN.md` and `CLAUDE.md`, and I learned about Flyway, migrations and MockMvc.

When the skeleton and the first health API were done, I deployed them to the Pi with a multi-stage Dockerfile. I deployed early on purpose, so problems with the Pi show up while the app is still small.

All passwords are stored as BCrypt hashes, never as plain text, for security reasons.

## How I worked with AI agents

AI agents (Claude Code) wrote most of the code. My job was to decide what to build and to check what they built:

1. **Spec:** for every task I wrote a spec with a goal, scope, what is out of scope, and acceptance criteria that can be checked.
2. **Plan review:** the agent first made a plan in plan mode, without changing files. I reviewed it with five questions: does it match the spec, are the decisions good, what did it find that I didn't know, is every decision tested, are the risks named.
3. **Build and test:** the agent built it and ran the tests. Then I ran the tests myself and tested the app on my phone.
4. **Second reviewer:** for security tasks (login, users, privacy), a separate agent session reviewed the changes without seeing how they were made, so the code was not grading itself.

One example: when testing the admin page on my phone, I found that I could still change the password of a deactivated user. The agent built exactly what the spec said, so the gap was in my spec. I fixed the spec and then the code.

## Decisions

### Why sessions and not JWT

**Context.** Users stay logged in for 30 days, so they don't have to log in every time at the gym. But the admin must be able to take access away, for example when someone loses their phone.

**Decision.** I use server-side sessions, stored in PostgreSQL with Spring Session JDBC. The browser only gets a random session ID in a cookie (HttpOnly, Secure, SameSite=Lax).

**Why.** A JWT is valid until it expires, and the server can't cancel it. With a 30-day JWT, a lost phone would stay logged in for up to 30 days. To fix that I would need a blocklist on the server, and then I am storing state again, so it is basically a session. With sessions, when the admin deactivates a user, the next request is rejected. JWT makes more sense when many services must check a login without a shared database. My app is one service with one database, so I don't need it.

**Trade-offs.** Every request checks the session in the database. For 10 users this is no problem. Cookies also need CSRF protection, which Spring Security gives me. Sessions are in the database and not in memory, so a redeploy doesn't log anyone out.

### An attempt remembers the grade from that day

The admin can change the grade of a route later (gyms re-grade routes). If an attempt only pointed to the route, my old climbs would suddenly count as the new grade in the pyramid. So every attempt stores a copy of the grade it had when I climbed it. My history shows what I really climbed.

### Idempotency key against bad gym Wi-Fi

The Wi-Fi in the gym is slow. If I tap "Save" and the answer gets lost, I tap again, and without protection the climb would be saved twice, which makes my pyramid wrong. So every "create" request sends a random key. If the same key comes again, the server returns the first answer and creates nothing new.

### Archive instead of delete

When a route is taken down in the gym, the admin archives it. If it was deleted, my old climbs on it would lose their route, or be deleted too. Archived routes disappear from the list, but my history keeps them.

### One rule for "finished"

What counts as a finished climb (lead: clean, boulder: finished) is needed in the route list and in the pyramid. I put the rule in one place, in the database itself, as a generated column. So the two screens can never disagree.

### No N+1 queries

The route list shows my status for every route. The simple way would be one database query per route, so 501 queries for 500 routes. The app uses two queries, however many routes there are, and a test checks that the number of queries doesn't grow.

## Testing

The tests run against a real PostgreSQL 17 in Docker (Testcontainers), the same version as on the Pi, not against a fake in-memory database. So the database rules (foreign keys, unique indexes, checks) are tested too. Every endpoint has tests for the success case and the main errors, and the security rules have their own tests: no login → 401, member on an admin endpoint → 403, another user's climb → 404.

## Running costs

Running the app on the Raspberry Pi costs less than 2 $ per month (about 5–12 DKK of electricity).

## Backups

While I was testing the app, I set up backups and learned about RPO and RTO.

- Every night at 03:30 the Pi makes a backup with `pg_dump` and keeps the last 14 days. My laptop copies the new backups every day over Tailscale, so a copy is always outside the Pi.
- **RPO** is how much data I can lose. I back up every night, so in the worst case I lose one day of climbs.
- **RTO** is how long the app can be down. The worst thing that can happen is that the SD card dies. That would take about two hours with a spare SD card, or the whole day without one. This is my estimate; I haven't tested it with a full recovery drill yet.
- I tested a restore into a separate database, because a backup you have never restored is not really a backup.

## What I learned the hard way

- **A migration must handle the data that already exists.** I added a rule that two active routes can't be the same. It worked on my laptop, but on the Pi it crashed, because I had already created two identical routes there while testing. Now my agent rules say that a migration that adds a constraint must first fix the existing rows.
- **Pushing is not deploying.** Once I tested on my phone and the new feature was missing. I simply forgot to push. Now there is a checklist in `DEPLOY.md`, and CI/CD will fix it for good.

## What's next

- An MCP server in Python, so I can ask Claude about my climbs.
- CI/CD with GitHub Actions: tests on every push, and the image built by GitHub instead of on the Pi.
- Monitoring and alerts, so I know when the app is down before I am at the gym.
- "My devices" with logout, so a user can end a session on a lost phone.
- A UX redesign based on real use at the gym.
- Public access for friends without Tailscale, but only after rate limiting and stronger passwords.