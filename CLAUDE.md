# Climbing Logbook

Mobile-first web app for logging climbing attempts in one gym.
- **What to build:** `REQUIREMENTS.md` is the source of truth for behaviour. If a task conflicts with it, stop and ask.
- **Order of work:** `PLAN.md`. Only implement the task you were given.

## Stack
Java 25, Spring Boot 4, Maven (wrapper), Spring Web MVC (REST/JSON), Spring Data JPA, PostgreSQL 17, Flyway, Bean Validation, JUnit 5 + Testcontainers.
Frontend: plain HTML, CSS and JavaScript served by Spring Boot from `src/main/resources/static/`. No frontend framework, no build step, no images (pages must stay light for slow gym internet).

## Commands
- Dev database: `docker compose up -d` (PostgreSQL on localhost:5433)
- Run tests: `./mvnw test` (Windows: `mvnw.cmd test`). Tests use Testcontainers and need Docker running.
- Run app: `./mvnw spring-boot:run` (needs env var `DB_PASSWORD`)

## Architecture
Monolith. Base package `dk.horelican.climbing`, sub-packages:
- `controller` – REST endpoints only: HTTP in/out, validation, status codes. Never calls a repository directly.
- `service` – interface + `Impl`. All business rules live here.
- `repository` – Spring Data JPA interfaces.
- `model` – JPA entities.
- `dto` – Java records for request and response bodies.

## Conventions
- Constructor injection only. No field injection, no Lombok, no MapStruct.
- Never return entities from controllers: map to DTO records in small private methods.
- URLs: `/api/v1/<plural-noun>`, e.g. `/api/v1/routes/{id}`.
- Status codes: 200 OK, 201 Created + `Location` header, 204 No Content, 400 for invalid input, 404 when not found.
- Compare objects with `.equals()`, never `==` (e.g. `Long` ids).

## Database
- Enums are stored as text (@Enumerated(EnumType.STRING)), never as numbers.
- The schema changes ONLY through Flyway migrations in `src/main/resources/db/migration` (`V1__description.sql`, `V2__…`). Never edit a migration that already exists; add a new one.
- `spring.jpa.hibernate.ddl-auto=validate`: Hibernate must never create or change tables.
- Table and column names in `snake_case`.
- Grades are ordered: every grade has a numeric rank. Lead and boulder grades are separate scales.

## Security and privacy
- Never build SQL by concatenating strings; always use parameters.
- Never log or return passwords or password hashes.
- A climber must never read, change or delete another climber's data. Scope every attempt query to the current user in the service/repository layer, not only in the UI.
- Secrets only from environment variables. Never hardcode passwords, never commit `.env`.
- Do not add Spring Security or authentication unless the task asks for it.

## Testing
- Every endpoint gets an integration test (MockMvc + Testcontainers `postgres:17`) for the success case and the main error case (400 / 404).
- Business logic in services gets unit tests.
- A task is only done when `./mvnw test` passes.

## How to work
- Do only the given task. Don't refactor or "improve" unrelated code.
- Don't add new dependencies without asking first.
- If something is unclear or missing in the task, ask instead of guessing.
- Don't edit `REQUIREMENTS.md`, `CLAUDE.md` or `PLAN.md`.
- When finished, write a short summary (max ~15 lines) for a developer who is learning:
    - the files you changed
    - the 2–3 most important design decisions and *why* you made them (including alternatives you rejected)
    - anything you were unsure about, or that I should check carefully in review
    - how to verify the result


## Frontend rules
- Mobile-first, designed for 360px width; no horizontal scrolling.
- Bottom tab bar navigation: Routes, History, Pyramid (+ Users for ADMIN).
- Tap targets at least 44×44 px; form choices as large segmented
  buttons, not small radio circles.
- Colour is never the only signal: hold colours = swatch + text label.
- Text contrast meets WCAG AA; visible focus styles.
- Every screen handles loading, empty and error states explicitly.
- One shared stylesheet with design tokens (CSS custom properties for
  colours, spacing, font sizes); no hard-coded values in components.
- System font stack, no web fonts, no images, no frameworks, no build step.
- No decorative gradients or emoji icons.