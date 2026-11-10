# Climbing Logbook – Requirements (MVP, v1.0)

## Purpose
A mobile-first web app for one climbing gym. The admin keeps a list of the gym's routes; climbers log their attempts on them between climbs and see their own progress.

## Users and roles
- **Admin** (only Adam): manages routes and climber accounts. The admin is also a climber.
- **Climber**: logs their own attempts and sees their own history and stats.
- Max 10 users. Each climber sees **only their own** attempts and stats. No leaderboard or social features.

## Glossary
| Term | Meaning |
|---|---|
| Route | A lead route or a boulder in the gym, created by the admin |
| Discipline | `LEAD` or `BOULDER` |
| Hold colour | The colour of the holds that identifies the route on the wall |
| Lead grade | French sport grade from 4a upwards, optional `+` (e.g. `6a`, `6a+`), never `-`. Usually 4a–7b, but easier and harder must be possible |
| Boulder grade | Colour circuit, easiest to hardest: green < yellow < blue < purple < red < black |
| Attempt | One go on one route by one climber (one log entry) |
| Archived route | A route removed from the wall: hidden from the route list, but its history is kept |

**Grades are ordered.** Every grade has a rank, so grades can be sorted, filtered and counted correctly (stored as plain text, `6a+` and `6b` would not sort reliably). Lead and boulder grades are separate scales and are never compared with each other.

## Functional requirements

### Accounts
- **FR-1** The admin creates climber accounts with a username and an initial password.
- **FR-2** A climber logs in with username and password and stays logged in for 30 days on that device. There is no logout button.
- **FR-3** The admin can deactivate an account. Replaces logout for the lost-phone case.
- Climbers cannot change their password in the MVP; the admin manages passwords.

### Routes
- **FR-5** The admin creates a route with: discipline, hold colour, grade.
- **FR-6** The admin can edit a route and archive it. Routes are never deleted.
- **FR-7** The first screen after opening the app is the list of active routes.
- **FR-8** The route list can be filtered by discipline and by grade.
- **FR-9** Each route in the list shows my status: *not tried* / *tried, not finished* / *finished*.

### Logging attempts
- **FR-10** I open a route and log one attempt. The date and time are set automatically.
- **FR-11** Questions for a **lead** attempt:
    - Outcome: clean (no breaks) / topped with breaks / didn't reach the top
    - Number of breaks (rests on the rope)
    - Felt difficulty: easy / moderate / 100% (used all my power)
    - Limiter: strength / technique (single choice)
    - Note for self-reflection (optional free text)
- **FR-12** Questions for a **boulder** attempt:
    - Finished: yes / no
    - Number of tries (optional; usually filled in when logging a finished boulder, empty when logging single tries)
    - Felt difficulty: easy / moderate / 100%
    - Note (optional)
- **FR-13** I can edit and delete my own attempts.
- **FR-14** The route detail page shows my history on that route (all my attempts, newest first), so I can see my progress.

### Navigation
- **FR-15** Three screens, reachable from a navigation bar: **Routes** (default), **History**, **Pyramid**.
- **FR-16** The History screen lists all my attempts across all routes, newest first, including attempts on archived routes. This is where archived routes' history is found. grouped by session; one session = one day (Copenhagen time)

### Stats
- **FR-17** A grade pyramid per discipline: number of successful attempts per grade, all time. Every successful attempt counts, so a route finished three times counts three times.

## Non-functional requirements
- **NFR-1 Speed:** finding a route and logging an attempt takes at most 1 minute on a phone.
- **NFR-2 Mobile-first:** works well in a phone browser; no app install.
- **NFR-3 Lightweight:** no images or heavy libraries; pages load fast on slow gym internet.
- **NFR-4 Online only:** no offline mode.
- **NFR-5 Language:** English.
- **NFR-6 Privacy:** a climber can never read, change or delete another climber's data. This is enforced in the backend, not just hidden in the UI.
- **NFR-7 Passwords** are stored hashed, never in plain text.
- **NFR-8 Hosting:** runs on a Raspberry Pi 5 (4 GB RAM) in Docker, as one application (monolith) plus PostgreSQL.
- **NFR-9 Access:** in the MVP, reachable through Tailscale only. Public access is a later phase, after authentication and security hardening.

## Out of scope for the MVP
Leaderboards and seeing friends' climbs, sessions (attempts are grouped by date instead), multiple gyms, offline mode, images, style tags (overhang, slab…), time filters on stats, climbers changing their own password, public access without Tailscale.