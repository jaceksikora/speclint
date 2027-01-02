---
date: 2026-12-31T13:03:41+01:00
researcher: Claude Opus 5.6 (Claude Code)
git_commit: 7a71a733f6553430b4226495c6f8974027357e62
branch: main
repository: speclint
topic: "What does the frontend need for the approved dark violet identity, and what must it keep?"
tags: [research, frontend, design-tokens, accessibility, responsive]
status: complete
last_updated: 2026-12-31
last_updated_by: Claude Opus 5.6 (Claude Code)
---

# Research: Visual identity

**Date**: 2026-12-31T13:03:41+01:00
**Researcher**: Claude Opus 5.6 (Claude Code)
**Git Commit**: 7a71a733f6553430b4226495c6f8974027357e62
**Branch**: main
**Repository**: speclint

## Research Question

How can the four approved mockups (`frontend/design/`) be applied to the current frontend with high fidelity, while keeping its behavior, tests, accessibility and privacy safeguards? The scope comes from `change.md` and `frontend/design/BRIEF.md`.

Paths below are relative to `frontend/src/` unless they start with `frontend/` or `context/`.

## Summary

- **The change fits in the frontend.** All four screens already have the data the mockups show. Nothing found needs a backend, API or routing change.
- **Most color work is in one file.** Views use semantic token classes, so new values in `index.css` reach every screen. New tokens are still needed: one violet cannot serve as both button fill and text accent, and some pills need their own colors.
- **Four mockup details conflict with existing tests:** the split score, the bare email, "/ 100" in the list and the back link name. The first two can match the mockup without test edits. The other two need a decision.
- **The bright gradient is the main accessibility risk.** White text on the brightest sampled area has a contrast of 1.61:1. Text and controls must stay off it or have a solid surface.
- **The tightest layouts** are the breakdown table at 360 px and the empty form at 1280 × 800.

## Detailed Findings

### Theme

- Light values are in `:root` (`index.css:56`). An unused grey dark set is in `.dark` (`index.css:96`), and no element gets the `dark` class in the files inspected.
- `button.tsx`, `badge.tsx` and `textarea.tsx` contain `dark:` styles. These apply only under `.dark` (`index.css:6`). Adding that class would also switch on their translucent fills.
- **Suggested approach:** put the new values in `:root`, do not add the class, and set `color-scheme: dark` so the native status select and scrollbars render dark. This gives one appearance and no switcher.
- The current dark-on-light colors cannot stay. On the sampled card color `#100e2b`, `--destructive` has 2.90:1 and `--muted-foreground` 2.47:1.
- `--primary` is used as a button fill (`button.tsx:11`) and as text or icon color (`SignedInLayout.tsx:47`, `ReviewForm.tsx:128`). The mockup button violet has 4.78:1 with white text but only 3.93:1 against the card, too low for normal text. Add a separate lavender accent.
- `body` has a flat background (`index.css:138`). The gradient can sit there or on a decorative layer. It should have a fixed height at the top of the page, so long results continue on solid ink as the brief asks.

### Colors sampled from the mockups

Each value is the average of a 3 × 3 pixel area. The images contain noise and soft edges, so these are starting points, not a specification.

| Use | Sample |
|---|---|
| Card, notice, finding card | `#100e2b`, `#2c2363`, `#17162d` |
| Header | `#0f0829` |
| Primary button | `#8948fc` |
| Score ring, its track | `#9e5ff5`, `#312d48` |
| "Recommendation" text | `#b89ae5` |
| High, Medium | `#fa827a`, `#fabb63` |
| In progress pill, dot | `#503c29`, `#f7b924` |
| New pill, dot | `#353767`, `#9eacfb` |
| Completed pill, dot | `#334e43`, `#8df9b7` |
| Gradient, dark to bright | `#0c0628`, `#270d7b`, `#5522f1`, `#7841f7`, `#ae81f8`, `#dbc1fa` |

### Contrast

Calculated from the samples with the WCAG formula. These are not measurements of a rendered page.

| Pair | Ratio | Result |
|---|---|---|
| White on the button | 4.78 | Passes, with little room for a lighter hover color |
| White beside the intro text on New review | 7.28 | Passes |
| White left of the status select | 5.39 | Passes |
| White above the status select (`#ae81f8`) | 2.88 | Fails, also for large text |
| White on the brightest sample (`#dbc1fa`) | 1.61 | Fails |
| White on the brightest header sample | 6.59 | Passes |
| Ink on High / Medium | 8.14 / 11.78 | Passes |
| White on the In progress / New / Completed pills | 10.40 / 11.09 / 9.08 | Passes |
| "Recommendation" on a finding card | 7.39 | Passes |
| Score ring on the card | 4.86 | Passes 3:1 |
| Lavender `#b89ae5` focus ring on `#ae81f8` / `#dbc1fa` | 1.21 / 1.48 | Fails |

- A visible "Review status" label, the "Saving the status…" message and a status error would all sit near the select, in the bright area. They need a solid surface or a darker gradient there.
- One lavender focus ring does not work everywhere. A two-tone ring or a solid surface behind the control would.
- At narrower widths the gradient sits differently behind the text, so each width needs its own check.
- The sampled textarea border has 1.54:1 on the card. The one-pixel line is blended in the sample, so the drawn line may be brighter. The final `--input` color still needs 3:1.

### Shared components and layout

| Area | Now | Needed |
|---|---|---|
| Header | Inside a 768 px column, with the links on their own row (`SignedInLayout.tsx:15`) | Full-width bar with logo, tabs, email and "Sign out" |
| Container | `max-w-3xl` | One wider container. The mockup cards are about 1,350 to 1,425 px wide at 1536 px |
| Account notice | Separate `max-w-3xl` box above the header (`SessionRoute.tsx:61`) | Same width as the new container |
| Loading, sign-in check error, page not found | Own `max-w-2xl` pages (`SessionRoute.tsx:30`, `NotFoundPage.tsx:7`) | Same background and logo |
| Page heading | `text-xl` in one component (`page-heading.tsx`) | Fluid large size, still an `h2` that accepts focus |
| Status pill | Plain text in the list (`ReviewsPage.tsx:112`) | New badge variants with a CSS dot |
| Severity | Tinted badges, Low uses `secondary` (`ReviewResult.tsx:19`) | Solid pills. Low is not in the mockups |
| Notice | `Alert` with an Info icon, outside the card (`ReviewForm.tsx:80`) | Inside the card with a shield. `Alert` needs a way to change its icon |
| Dialog | `bg-popover` with a 50% black overlay (`alert-dialog.tsx`) | Works through tokens |

- With a wide container, prose needs its own maximum line length. Explanations and recommendations can be long.
- `lucide-react` already has the shield, sparkles, lightbulb, file, arrow and chevron icons. The logo and score ring need local SVGs.
- `frontend/public/favicon.svg` is a different purple mark and can be replaced at the same path.
- `ReviewResult` serves both new and saved reviews (`ReviewForm.tsx:136`, `SavedReviewPage.tsx:84`), so the ring is built once.

### Fonts

- The app bundles Geist (`index.css:4`) and defines no mono font. The mockups use several different sans-serif faces, so none is a reference.
- **Suggested:** keep Geist. For mono, either the system stack with no dependency, or `@fontsource-variable/geist-mono` (6.0.1 is available, OFL-1.1), which matches Geist and looks the same on every computer. The brief asks to avoid new dependencies unless justified.

### Google button

- Sign-in is a normal link to the backend (`SignInPage.tsx:29`), and it must stay one with the name "Sign in with Google".
- [Google's branding guidelines](https://developers.google.com/identity/branding-guidelines) offer downloadable buttons in SVG and PNG. For a custom light button, the search summary of that page lists a `#FFFFFF` fill, `#1F1F1F` text, a `#747775` border and the standard color "G". I did not open the page itself, so confirm the values before building.
- The logo must be a local file, because the brief forbids remote assets.

### Where the mockups meet the tests

| Mockup | Test | Options |
|---|---|---|
| Score split into "60" and "/ 100" | `75 / 100` must be the text of exactly one element (`ReviewForm.test.tsx:252`) | One visually hidden `75 / 100`, with the ring and visible digits hidden from screen readers. No test edit |
| Email without "Signed in as" | Exact text `Signed in as …` (`AppRoutes.test.tsx:59`) | The same technique, or keep the words visible. No test edit |
| "60 / 100" in the list | The score cell must be exactly `85` (`SavedReviews.test.tsx:179`) | Update that assertion, add "/ 100" with CSS, or leave it out |
| Back link "Saved reviews" | Clicks "Back to saved reviews" (`SavedReviews.test.tsx:229`, `:600`, `:618`) and expects one link named "Saved reviews" (`:256`) | Keep the current text |
| "Recommendation" without a colon | `Recommendation: Add…` in the item text (`ReviewForm.test.tsx:259`) | Keep the colon |
| No "Review result" heading | The result region has that name (`ReviewForm.test.tsx:250`) | Keep it visible, or hide it visually |
| Status select without a label | Found by "Review status" (`SavedReviews.test.tsx:160`) | A hidden label would pass, but `AGENTS.md` requires visible labels |

Also fixed by the tests: severity, rule ID and title follow each other in the text (`HighSPEC-004 Missing…`), and "Total findings" and "Applicable rules" are directly followed by their values. The result has no element with the `img` role, and the breakdown table keeps its cell text and column order.

### Behavior to keep

- The home page hides the form with the `hidden` attribute and keeps it mounted (`HomePage.tsx:17`). A layout class such as `flex` on that same element could make it visible again.
- The form's status element is always present (`ReviewForm.tsx:127`), and the save status stays mounted when "Not saved" becomes "Saved" (`SaveStatus.tsx:42`).
- Busy buttons use `aria-disabled`, so focus stays on them. Their focus ring must keep its full color.
- After a deletion, focus moves to the "Saved reviews" heading (`ReviewsPage.tsx`).
- The spinner turns only when motion is allowed (`spinner.tsx`). A score ring animation would need the same rule. The simplest ring has none.
- The privacy notice keeps its exact wording and its link to the text box through `aria-describedby` (`ReviewForm.tsx:98`).

### Tight layouts

- **Breakdown table:** the previous change recorded that it scrolls sideways below about 357 px. At 360 px there is therefore only about 3 px to spare. Wider page margins, larger table text or severity pills in this table would break the 360 px requirement.
- **Empty form:** in the mockup the card ends at 933 px of 1024. At 1280 × 800 the same proportions would not fit, so the heading, notice and text box need smaller sizes there.
- **Saved reviews on mobile:** icons, mono dates and pills widen a table whose cells do not wrap (`table.tsx`). It has a scroll container, but the need for scrolling was not measured. The brief sets the "all columns fit" rule only for the breakdown.
- **Header on mobile:** logo, two tabs, a long email and "Sign out" cannot share one row at 360 px. No mockup shows this.

### Verification tools

- `context/changes/new-review-ui-polish/visual-check/capture.mjs` fakes the API in Chrome with synthetic data. Its opened review matches the mockup values: score 60, five findings, 8 of 10 rules and `Review 7F3A2C1B`.
- It covers nine states at 1280 × 800 and 390 × 844. This change also needs the Saved reviews list (filled, empty, loading, error), 1536 × 1024, 375, 360 and 320 px, scores 0 and 100, a long email and long findings.
- It should be copied into this change's folder, so the evidence of the previous change stays as it is.
- Checks are `npm test`, `npm run lint` and `npm run build` in `frontend/`. The last recorded test result was 105 of 105. I did not rerun them.

## Code References

- `index.css:56` - active color tokens
- `components/ui/` - shared button, badge, card, alert, table and heading
- `features/auth/SignedInLayout.tsx:15` - header and page container
- `features/review/ReviewResult.tsx:51` - score, shared by both result views
- `features/review/ReviewForm.tsx:80` - privacy notice and form
- `pages/ReviewsPage.tsx:111` - score and status cells
- `pages/SignInPage.tsx:13` - sign-in page

## Architecture Insights

- The existing pattern is tokens first, shared components second and views last. The previous review found no hard-coded colors in `features/` or `pages/`. The new gradient and pill colors can follow this as named tokens.
- Components set no live-region roles themselves. Callers decide what is announced, so restyling must not add a second alert.

## Historical Context (from prior changes)

- `context/changes/new-review-ui-polish/plan.md` deliberately excluded a dark theme and a redesign of the list. This change replaces both decisions, as requested.
- The same plan gave the score no red, amber or green color, because the PRD defines no score bands. A single violet ring keeps to that.
- Its review fixed a focus ring that faded on busy buttons. New button styles can bring that back.
- Its contrast table and "after" screenshots describe the light theme. They remain valid for that change only.

## Related Research

- `context/changes/new-review-ui-polish/research.md` - test constraints and behavior of the New review screen

## Open Questions

For the plan, with a suggested answer:

1. **"/ 100" in the list:** update the one assertion to `85 / 100`. It stays just as strict, and the text is real. This edits an existing test, so it needs approval.
2. **Status label:** keep "Review status" visible, on a solid surface with the select.
3. **"Review result" heading:** keep it visible on New review, where it separates the result from the form. Hide it visually on a saved review, to match the mockup.
4. **Mono font:** add Geist Mono, if one small font dependency is acceptable. Otherwise use the system font.
5. **Mobile header:** logo and "Sign out" in the first row, the tabs below, and the email shortened visually with its full text available.
6. **Low severity:** use a periwinkle pill related to the "New" color, with its text label.

Not checked: rendered contrast, the real size of the list on mobile, browsers other than Chrome, and screen readers.
