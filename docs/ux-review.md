# UX review – Climbing Logbook (task 10, phase 1)

## Scope and method

- **Screens reviewed:** login, Routes (`index.html`, `routes.js`), route page with log form and history
  (`route.html`, `route.js`), History (`history.html`, `history.js`), Pyramid (`pyramid.html`, `pyramid.js`), and
  admin Users (`admin.html`, `admin.js`), plus `app.css` and the API calls they make.
- **Yardsticks:**
  - Nielsen's 10 usability heuristics (N1–N10, listed at the end).
  - The *Frontend rules* in CLAUDE.md.
  - NFR-1: find a route and log an attempt in under 1 minute.
- **Situation assumed:** a phone about 360 px wide, held in one hand, chalky fingers, slow gym Wi-Fi, a short rest
  between climbs.
- **Counting taps:** a native `<select>` costs 2 taps (open, choose). Scrolling is counted separately.
- **Friction log:** `docs/friction-log.md` is still empty (it gets filled after the next gym session). Every
  finding below therefore says *"not in log yet"*. Re-check this table against the log before phase 2.
- **Finding IDs:** H = high, M = medium, L = low.
- **For you to fill in:** each finding has an **Approve** field. Mark it **yes** or **no**. Only "yes" findings go
  into the prototype (phase 2) and the build (phase 3).

**Backend in short:** every fix below works with the existing API. One finding (H3) adds a page route
(`/attempts/{id}` → `attempt.html`) in `WebConfig`. That is a one-line view mapping, not an API change.

---

## High

### H1 – Logging the same thing again means answering every question again
- **Problem:** after "Save attempt" the form is rebuilt empty: nothing is preselected (`route.js`
  `setUpLogForm` → `buildAttemptForm`). A climber who tries the same boulder five times, or repeats a lead
  route, answers outcome, breaks, felt difficulty and limiter from scratch every time. The page already has
  my last attempt on this route (`GET /routes/{id}/attempts`, shown below the form), so it knows the likely
  answer.
- **Heuristic:** N7 Flexibility and efficiency of use; N6 Recognition rather than recall.
- **Friction log:** not in log yet.
- **Fix:** on a route I have tried before, show a large **"Same as last time"** button above the form. One tap
  fills the form with my last attempt's answers (except the note), and the climber then taps Save. Nothing is
  saved without the Save tap, so the climber still confirms. A first-ever attempt keeps the current empty form,
  so no answer is ever guessed.
- **Backend change:** no. The data is already loaded on the page.
- **Approve:** ☐ yes ☐ no

### H2 – Finding a route takes up to 6 taps in three native dropdowns
- **Problem:** the filters are three `<select>`s (discipline, grade, colour) at 2 taps each. The grade select stays
  disabled until a discipline is chosen. The colour list shows only words, not colours, although colour is what
  you see on the wall. The selects are about 38 px tall, under the 44 px rule.
- **Heuristic:** N6 Recognition rather than recall; N7 Flexibility and efficiency; N8 Aesthetic and minimalist
  design. Also breaks the Frontend rules on tap size and segmented buttons.
- **Friction log:** not in log yet.
- **Fix:**
  - A segmented control **All / Lead / Boulder**.
  - A row of **colour chips**, each a swatch plus a text label, 44 px tall, scrolling sideways inside the row
    only. The page itself never scrolls sideways.
  - A row of **grade chips** for the chosen discipline.
  - Every filter is one tap. My status ("Not tried / Tried / Finished") becomes a segmented control too.
  - The list then shows one or two routes, so the target is 3 taps (discipline, colour, route).
- **Backend change:** no. Same query parameters as today.
- **Approve:** ☐ yes ☐ no

### H3 – From History I can't see or fix an attempt where I tapped it
- **Problem:**
  - A History item shows only the outcome summary, without felt difficulty, limiter or note.
  - Tapping it opens the **route page at the top**, with the log form first.
  - To fix a mistake the climber must scroll past the whole log form, find the right attempt among all
    attempts on that route, tap Edit, change, and Save.
  - The context of "the attempt I tapped" is lost.
- **Heuristic:** N6 Recognition rather than recall; N7 Efficiency; N4 Consistency (one tap in the route list
  opens the route, but one tap in History doesn't open the attempt).
- **Friction log:** not in log yet.
- **Fix:**
  - Tapping a History item opens that **attempt** (`/attempts/{id}`): route header (swatch, colour, grade,
    discipline), the answer form **filled with the saved answers**, and Save and Delete buttons.
  - A secondary link "Open route" goes to the route page.
  - The same attempt view can be reused from the route page's own history list, instead of the inline edit
    form.
- **Backend change:** no API change. It uses the existing `GET /api/v1/attempts/{id}`, `GET /api/v1/routes/{id}`
  and `PUT`/`DELETE /api/v1/attempts/{id}`. It needs one view mapping in `WebConfig`
  (`/attempts/{id}` → `attempt.html`), like `/routes/{id}` today.
- **Approve:** ☐ yes ☐ no

### H4 – The navigation is at the top, out of thumb reach
- **Problem:** the nav bar sits under the "Climbing Logbook" header at the top of every page. One-handed on a
  phone, the top of the screen is the hardest place to reach. The header also uses about 60 px on every screen.
- **Heuristic:** N4 Consistency and standards (mobile apps put tabs at the bottom). Also breaks the CLAUDE.md
  rule "Bottom tab bar navigation".
- **Friction log:** not in log yet.
- **Fix:**
  - A fixed **bottom tab bar** with Routes, History and Pyramid (+ Users for ADMIN). Each tab is at least 44 px
    tall with a text label and a clear active state; no emoji or icons.
  - The page title becomes a small per-screen heading.
  - Content gets bottom padding so the bar never hides the last item.
- **Backend change:** no.
- **Approve:** ☐ yes ☐ no

### H5 – No loading states on slow Wi-Fi
- **Problem:** while a request is in flight, the screens show nothing:
  - The route list stays empty.
  - The route header is blank.
  - The History and Pyramid lists are empty.
  - On the route page, the log form appears before the history is loaded.

  On slow gym Wi-Fi an empty screen looks the same as "you have no routes" or "it's broken", so the user taps
  again or reloads.
- **Heuristic:** N1 Visibility of system status. Also breaks the Frontend rule "every screen handles loading,
  empty and error states explicitly".
- **Friction log:** not in log yet.
- **Fix:**
  - Each list area shows a text **"Loading…"** placeholder until the first answer arrives. Grey placeholder rows
    are an option, but use no animation-heavy effects.
  - The empty and error states replace it.
  - Buttons show progress while a request runs, e.g. "Saving…" on Save, which is already disabled during the
    request today.
- **Backend change:** no.
- **Approve:** ☐ yes ☐ no

### H6 – The Save button is below the fold
- **Problem:** the lead form has outcome (3 buttons), breaks stepper, felt difficulty (3), limiter (2), note
  and Save. Together with the route header and back link, Save lands below the first screen at 360×640. After
  answering, the climber must scroll to save, and the "Saved." confirmation appears down there too.
- **Heuristic:** N7 Efficiency; N1 Visibility of system status (the confirmation is easy to miss).
- **Friction log:** not in log yet.
- **Fix:**
  - Lay outcome, felt difficulty and limiter out as compact segmented rows.
  - Hide the note behind an **"Add note"** button; it is optional and opens the keyboard.
  - Keep a **sticky Save bar** at the bottom, above the tab bar, while the form is on screen.
  - After saving, show a clear confirmation such as "Saved – Clean · Moderate" at the top of the history list,
    and move focus there.
- **Backend change:** no.
- **Approve:** ☐ yes ☐ no

---

## Medium

### M1 – Errors leave the user without a way forward
- **Problem:** load errors show "No connection. Try again." but there is no retry control, so the only way out
  is a full page reload. History hides "Load more" when the first page fails.
- **Heuristic:** N9 Help users recognize, diagnose and recover from errors; N3 User control and freedom.
- **Friction log:** not in log yet.
- **Fix:** every error state gets a **Retry** button that repeats the failed request. For saves the wording stays
  as today ("Tap Save again to retry safely", which is idempotent).
- **Backend change:** no.
- **Approve:** ☐ yes ☐ no

### M2 – Filters are forgotten when coming back from a route page
- **Problem:** filter → open route → log → back. Whether the filters survive depends on the browser's back
  cache. In particular, the grade options are only filled after a discipline *change* event, so a restored
  discipline can come back with an empty grade list. Most gym sessions stay in one discipline and wall area, so
  re-filtering after every climb repeats the 3–6 filter taps.
- **Heuristic:** N7 Efficiency; N6 Recognition rather than recall.
- **Friction log:** not in log yet.
- **Fix:** keep the chosen filters in the URL (`/?discipline=LEAD&holdColour=BLUE`) and restore them on load.
  This works with browser back and survives a reload. As a convenience, also remember the last discipline per
  device (`localStorage`, optional, wrapped in try/catch). The same goes for the Pyramid's last discipline.
- **Backend change:** no.
- **Approve:** ☐ yes ☐ no

### M3 – Browser `confirm()` dialogs for Delete and Archive
- **Problem:** deleting an attempt and archiving a route use `confirm()`. That is a blocking, unstyled dialog with
  small buttons, and it is not consistent with the admin's "tap again to confirm" pattern for Deactivate.
- **Heuristic:** N4 Consistency and standards; N5 Error prevention (keep it, but make it consistent).
- **Friction log:** not in log yet.
- **Fix:** use the same two-step button everywhere. The first tap changes it to "Tap again to delete" (red),
  and it resets after a few seconds or when tapping elsewhere.
- **Backend change:** no.
- **Approve:** ☐ yes ☐ no

### M4 – Admin buttons crowd every route in the list
- **Problem:** for the admin, who is also a climber, every row in the route list has "Edit" and "Archive" buttons
  under the tappable route. At the gym the admin mostly logs climbs. The buttons double the row height, and
  "Archive" sits right where a thumb lands after scrolling.
- **Heuristic:** N8 Aesthetic and minimalist design; N5 Error prevention.
- **Friction log:** not in log yet.
- **Fix:** move Edit and Archive to the **route page** (an "Admin" section at the bottom, visible to ADMIN only),
  and keep "Add route" in the Routes screen behind its own button. The list rows become the same for everyone.
- **Backend change:** no.
- **Approve:** ☐ yes ☐ no

### M5 – Several tap targets are under 44 px
- **Problem:** filter selects (~38 px), the Edit/Delete/Archive buttons (~36 px), "Set password" and Deactivate on
  the Users screen (~36 px), the Pyramid toggle (~40 px) and the "← All routes" link (text height only) are all
  under 44 px. The segmented answer buttons (48 px) and steppers (48 px) already pass.
- **Heuristic:** N5 Error prevention (mis-taps). Also breaks the Frontend rule on tap targets.
- **Friction log:** not in log yet.
- **Fix:** a single token for minimum control height (44 px) used by every button, input, select and link that
  acts as a button.
- **Backend change:** no.
- **Approve:** ☐ yes ☐ no

### M6 – No design tokens; colours and sizes are hard-coded
- **Problem:** `app.css` repeats raw values (`#1a5fb4` about 15 times, `#555`, `#ddd`, paddings 8/12/16 px, font
  sizes). It breaks the Frontend rule "one shared stylesheet with design tokens", and makes a consistent
  redesign hard.
- **Heuristic:** N4 Consistency and standards.
- **Friction log:** not in log yet.
- **Fix:** CSS custom properties on `:root` for colours (primary, text, muted, border, success, warning, danger,
  the hold and circuit colours), spacing scale, font sizes, radius and control height. Components use only
  tokens. The prototype defines them first (phase 2) and the build reuses them (phase 3).
- **Backend change:** no.
- **Approve:** ☐ yes ☐ no

---

## Low

### L1 – Focus styles exist only on the answer buttons
- **Problem:** `.choice` has a clear focus ring. Links, nav tabs, the other buttons and the selects rely on the
  browser default, which differs by browser and can be faint.
- **Heuristic:** N4 Consistency. Also the Frontend rule "visible focus styles".
- **Fix:** one `:focus-visible` style (token colour, 3 px outline) for all interactive elements.
- **Backend change:** no.
- **Approve:** ☐ yes ☐ no

### L2 – Contrast edge cases
- **Problem:** most text passes WCAG AA, but there are two edge cases:
  - The inactive user name `#777` on white is 4.48:1, just under 4.5:1.
  - The yellow, white and mint swatches are hard to see on white without their border. The colour bars in the
    boulder pyramid have the same problem.
- **Heuristic:** N8 Aesthetic and minimalist design (legibility). Also the Frontend rule "WCAG AA".
- **Fix:** darken muted text to a token that passes 4.5:1, and give every light swatch or bar a visible outline.
- **Backend change:** no.
- **Approve:** ☐ yes ☐ no

### L3 – Route list sorted by date added
- **Problem:** the list is newest route first. At the wall, climbers think in grade and colour; "added 3 Nov"
  doesn't help them find a route.
- **Heuristic:** N2 Match between system and the real world.
- **Fix:** keep the server order but group the visible list by grade (easiest first), or make the date
  secondary text. The meta line becomes "Blue · Lead", and the date moves to the route page.
- **Backend change:** no. Sorting by grade rank can be done in the browser; the grade `rank` is in the response.
- **Approve:** ☐ yes ☐ no

### L4 – Inconsistent date/time formats and wording
- **Problem:** on the route page, the attempt time comes out like "10 Nov 2026, 19:05" (browser locale); in
  History it is just "19:05" under a weekday heading; the route list shows "added 10/11/2026". Labels also mix
  "Didn't reach the top" with "Not finished" and "Tries" with "tries".
- **Heuristic:** N4 Consistency and standards.
- **Fix:** one small formatting helper in `app.js` (day heading, time, short date), using `en-GB` everywhere,
  plus a short wording list in the prototype.
- **Backend change:** no.
- **Approve:** ☐ yes ☐ no

### L5 – The note field always takes space and invites the keyboard
- **Problem:** the optional note textarea is always open. A tap near it brings up the keyboard and pushes Save
  away. This is covered by H6's fix ("Add note" button); listed separately in case H6 is not approved.
- **Heuristic:** N8 Aesthetic and minimalist design.
- **Fix:** collapse the note behind "Add note"; open it automatically when editing an attempt that already has
  one.
- **Backend change:** no.
- **Approve:** ☐ yes ☐ no

---

## What already works well (keep)

- The answer choices are already large segmented buttons (48 px), and nothing is preselected on a first attempt,
  so every answer is deliberate (N5).
- Breaks are hidden for "Clean" and preset to the minimum otherwise (N5).
- Retries are safe: saving reuses the Idempotency-Key and the message says so (N9).
- Archived routes are clearly marked, and the log form is hidden on them (N1, N5).
- Status badges in the route list use text plus colour, never colour alone.
- The pyramid labels every bar and shows the count as a number.

---

## Tap counts per flow

The scenarios use a **lead route, 6b, blue holds, topped with 2 breaks, moderate, limiter technique**, at
360×640, starting on the screen named in each flow.

| # | Flow | Today | Target after fixes | Fixes used |
|---|------|-------|--------------------|------------|
| 1 | Find a specific route and log an attempt (from Routes) | **12 taps + 1 scroll**: discipline 2, grade 2, colour 2, route 1, outcome 1, breaks "+" 1, felt 1, limiter 1, scroll, Save 1 | **8 taps, no scroll**: Lead 1, Blue 1, route 1, outcome 1, "+" 1, felt 1, limiter 1, Save 1 (**7** when the discipline is remembered, M2) | H2, H6, M2 |
| 2 | Log a second attempt on the same route (same answers) | **5 taps + 1 scroll**: outcome 1, "+" 1, felt 1, limiter 1, scroll, Save 1 | **2 taps**: "Same as last time" 1, Save 1 (+1 per answer that changed) | H1, H6 |
| 3 | Open a climb in History, see its answers, fix one answer | **5 taps + 2 scrolls**: History tab 1, item 1, scroll past the log form, Edit 1, change 1, scroll, Save 1; the answers are only visible after Edit | **4 taps, no scroll**: History tab 1, item 1 (answers shown immediately), change 1, Save 1 | H3, H4, H6 |
| 4 | Check progress in the Pyramid (Boulder) | **2 taps**: Pyramid tab 1, Boulder 1 | **1–2 taps**: Pyramid tab 1 (opens on the last discipline, M2), +1 to switch | H4, M2 |

Flows 1 and 2 also save a few seconds per tap because the targets are larger and Save no longer needs a scroll.
That matters most with chalky fingers (NFR-1).

---

## Heuristics used

1. **N1** Visibility of system status
2. **N2** Match between system and the real world
3. **N3** User control and freedom
4. **N4** Consistency and standards
5. **N5** Error prevention
6. **N6** Recognition rather than recall
7. **N7** Flexibility and efficiency of use
8. **N8** Aesthetic and minimalist design
9. **N9** Help users recognize, diagnose and recover from errors
10. **N10** Help and documentation (no findings: the app is small and its labels are self-explanatory)
