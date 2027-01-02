---
change_id: visual-identity
title: New dark violet visual identity across all four screens
status: archived
created: 2026-12-31
updated: 2027-01-02
archived_at: 2027-01-02T13:56:05Z
---

## Notes

We are introducing a new visual identity for SpecLint.

Read design/BRIEF.md and visually inspect all four PNG
mockups in the design/ directory before defining the scope.

These mockups represent the approved visual direction.
Aim for high visual fidelity across all four screens.

Key requirements:
- Dark navy and violet gradient background
- Custom SpecLint SVG logo and favicon
- Consistent typography and navigation
- Dark cards with subtle lavender borders
- Circular score indicator
- Color-coded severity and status badges
- Responsive desktop and mobile layouts
- Preserve accessibility and keyboard navigation

Reuse the existing frontend architecture, design tokens
and shared components.

Preserve all existing functionality, business logic,
API contracts, privacy safeguards and authentication.

Do not change the backend.
Do not introduce a theme switcher.
Do not make paid AI calls.
Do not push or deploy.

Follow the existing 10x workflow.
Record the design brief and references in the change notes.
Do not implement anything yet.

### Design brief and references

The files are in `frontend/design/`, not a root `design/` folder. They were untracked when this change was opened.

- [BRIEF.md](../../../frontend/design/BRIEF.md) holds the full visual system, guardrails and verification list. Read it in full before planning.
- [01-sign-in.png](../../../frontend/design/01-sign-in.png): logo, large headline with "refinement." in violet and supporting text on the left. Bordered card with logo, heading and white Google button on the right. No header.
- [02-new-review.png](../../../frontend/design/02-new-review.png): shared header, large page heading and one form card. The card holds the privacy notice with a shield, the outlined field, a mono character count on the left and the violet button with a sparkle icon on the right.
- [03-saved-reviews.png](../../../frontend/design/03-saved-reviews.png): one table card with document icons, mono dates, a large score with a small "/ 100" and status pills with dots (amber In progress, periwinkle New, green Completed).
- [04-review-detail.png](../../../frontend/design/04-review-detail.png): back link, large heading, mono date and status select on the right. Summary card with score ring and two counts, then finding cards with solid severity pills (coral High, amber Medium), mono rule IDs and a lightbulb by the violet "Recommendation" label.

Shared header: logo and name, two tabs with the active one underlined, email and "Sign out" on the right.

### Differences between the mockups and the current app

Observed while opening this change. To settle in the plan, not decided here. The brief says the running app and its tests define functionality.

- **Email:** the mockups show only the address. The app shows "Signed in as …", which existing tests look for.
- **Status select:** the mockup has no visible label. The app has "Review status", and AGENTS.md requires visible labels.
- **Back link:** the mockup says "Saved reviews". The app says "Back to saved reviews". The same name as the tab would give two links with one name.
- **Sign-in copy:** the headline and card text are new. The app has "Improve your user stories before refinement."
- **Result heading:** the mockup has no "Review result" heading. The app uses it to name the result section on both pages.
- **Score list:** the mockup adds "/ 100" to each score and aligns scores left. The app shows a right-aligned number.
- **Typography:** the mockups are not consistent with each other in typeface or heading weight. The app bundles Geist, with no mono font bundled.
- **Container:** left edges differ slightly between mockups. The brief asks for one centered container. The app's is currently much narrower (`max-w-3xl`).
- **Not shown in any mockup:** Low severity, mobile layouts, the score breakdown, the disclaimer, delete and its dialog, save messages, and the loading, empty, error and not-found states.
- **Google button:** the brief prefers approved Google artwork if available. None is in the repository's design folder.
- **Contrast:** header, status select and heading text can sit over the bright upper-right gradient. The brief requires checking there.
- **Audience:** the brief names QA engineers. AGENTS.md names Business Analysts. This should not change product copy.

### Related work

`new-review-ui-polish` is still in `context/changes/` with status `impl_reviewed`. Keep this change separate. Its `visual-check/` capture script may be reusable for the screenshots.
