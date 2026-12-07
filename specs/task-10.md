## Task 10: UX review and redesign (with checkpoints)

Goal: Logging a climb at the gym must be effortless: obvious with chalky
fingers, on slow Wi-Fi, in under a minute (NFR-1), with fewer taps than
today. Based on real usage (docs/friction-log.md), not only on taste.

This task has 3 phases. STOP at the end of each phase and wait for my
explicit approval. Never start the next phase on your own.
(Each phase runs in a fresh Claude Code session; the files carry the
results from one phase to the next.)

Phase 1 – UX review (read-only, no code changes)
- Read REQUIREMENTS.md, docs/friction-log.md, the frontend
  (src/main/resources/static) and the API it uses.
- Walk through these flows as a climber on a phone at the gym:
    1. Find a specific route and log an attempt.
    2. Log a second attempt on the same route.
    3. Open a climb in History, see its answers, fix a mistake.
    4. Check progress in the Pyramid.
       Count the taps for each flow.
- Evaluate against Nielsen's 10 usability heuristics. Look especially for
  smart defaults where the app already knows the answer (e.g. a
  "Same as last time" option when logging a route tried before; a
  History item opening with its saved answers filled in).
- Write docs/ux-review.md: findings ranked high / medium / low, each with
  the problem, the heuristic, where it appears in the friction log (if
  it does), a concrete fix, and whether it needs a backend change.
  End with the current tap count per flow and the target after fixes.
- STOP.

Phase 2 – Clickable prototype (only for findings I marked "yes")
- Static HTML/CSS/JS in prototype/ with fake data, not connected to the
  API, not served by the app. Screens: route list, route page with log
  form, History, Pyramid, admin Users.
- Follow the Frontend rules in CLAUDE.md. Define the design tokens
  (colours, spacing, font sizes) in one CSS file.
- Include loading, empty and error states for every screen.
- STOP. I review it in Chrome's device mode and request changes until
  I write "prototype approved".

Phase 3 – Build (on a new branch: ux-redesign)
- Rebuild the real frontend to match the approved prototype; reuse the
  prototype's design tokens. Delete prototype/ at the end.
- Backend changes ONLY for findings marked "yes" that need one; each gets
  tests. All existing API behaviour and tests stay unchanged otherwise.
- Do not merge into main.

Out of scope:
- New features beyond the approved findings, chart or UI libraries, web
  fonts, images, a build step.

Acceptance criteria:
- [ ] Phase 1: docs/ux-review.md exists with ranked findings and tap
  counts; no code changed.
- [ ] Phase 2: the prototype covers all listed screens and states.
- [ ] Phase 3: ./mvnw test passes; the frontend matches the approved
  prototype; every flow meets its target tap count.
- [ ] Phase 3: every rule in the CLAUDE.md Frontend section is met.
- [ ] Manual: a second gym session; compare with the first friction log.