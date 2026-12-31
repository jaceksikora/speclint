# Visual Identity — Plan Brief

> Full plan: `context/changes/visual-identity/plan.md`
> Research: `context/changes/visual-identity/research.md`

## What & Why

SpecLint gets the distinctive dark violet identity from the four approved mockups. The goal is high visual fidelity on every screen, without changing how anything works.

## Starting Point

The app has a light slate and indigo theme built on shared color tokens. The header sits in a narrow column, the score is a plain number, and list statuses are plain text.

## Desired End State

Every screen shares one dark look, one header with the new logo, and one wide container. The score appears in a violet ring, and severities and statuses are colored labels. The main screens closely match the mockups on desktop and work down to 360 px.

## Key Decisions Made

| Decision | Choice | Why | Source |
| --- | --- | --- | --- |
| Appearance | One dark theme, no switcher | Requested scope | Change notes |
| List score | Show "60 / 100" and update one test expectation | Matches the mockup, and the test stays as strict | Plan |
| Mono font | Geist Mono | Matches Geist and looks the same everywhere | Plan |
| Google button | Styled link with Google's logo and the Google Sans font | Follows Google's published rules | Plan |
| Status select | "Review status" label stays visible | Project rules require visible labels | Plan |
| "Review result" heading | Visible on New review, screen readers only on saved reviews | Matches the mockup and still separates form from result | Plan |
| Mobile header | Two rows, with a shortened email | Everything stays visible without a new menu | Plan |
| Back link | Keep "Back to saved reviews" | Tests use it, and the tab already has the shorter name | Research |
| Low severity | Periwinkle with a text label | Not in the mockups, fits the palette | Research |
| Score color | Always violet | The PRD defines no score bands | Research |

## Scope

**In scope:**

- Colors, gradient, two fonts, logo, favicon and shared components
- Sign-in, New review, Saved reviews, review page, and their loading, empty, error and dialog states
- One test expectation, new score ring tests and browser checks

**Out of scope:**

- Backend, API, scoring, routing, sign-in flow and privacy changes
- Theme switcher, mobile menu and other new interactions
- Visual regression tests, CI changes, paid AI calls, pushes and deployment

## Architecture / Approach

Colors live in `index.css`, repeated styles live in `src/components/ui`, and views only combine them. The score and email keep one full text for screen readers beside their visual versions. A script opens every state in Chrome with a fake API.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Foundation | Colors, gradient, fonts, logo, shared components, screenshot script | Shared changes affect every screen |
| 2. Header and sign-in | New header, container, sign-in page and page frames | Long emails and the two-row phone header |
| 3. New review and result | Form card, score ring, findings and breakdown | Table fit at 360 px, form fit at 1280 × 800 |
| 4. Saved reviews | List, review page and delete dialog | Status select over the bright gradient |
| 5. Visual verification | Measured results, fixes and eight stored screenshots | Problems found late on several screens |

**Prerequisites:** Node, Google Chrome, and internet access for the font packages, the Google logo and the temporary browser driver.
**Estimated effort:** five phases and about 25 frontend files, with a pause for your check after each phase.

## Open Risks & Assumptions

- White text on the brightest part of the gradient has only 1.61:1. The plan keeps text off it, and Phase 5 measures the real pages.
- The breakdown table has about 3 px to spare at 360 px.
- The Saved reviews table may scroll inside its card on narrow phones.
- The mockups differ slightly from each other in fonts and margins, so an exact pixel match isn't possible.
- Only Chrome is checked. Other browsers and a full screen reader test are not included.
- `frontend/design/` is not in Git yet. It should be committed with Phase 1.

## Success Criteria (Summary)

- The four main screens are accepted beside their mockups.
- Text and controls meet the contrast targets on real pages, and everything works by keyboard.
- Existing tests pass with one approved edit, and nothing behaves differently.
