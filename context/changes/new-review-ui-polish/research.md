---
date: 2026-12-31T12:04:44+01:00
researcher: Claude (for Jacek Sikora)
git_commit: 57db67da03d250e7eba54fd5033d7ad46056766a
branch: main
repository: speclint
topic: "Visual polish of the New review screen"
tags: [research, frontend, review-form, review-result, theme, accessibility]
status: complete
last_updated: 2026-12-31
last_updated_by: Claude
---

# Research: Visual polish of the New review screen

**Date**: 2026-12-31T12:04:44+01:00
**Researcher**: Claude (for Jacek Sikora)
**Git Commit**: 57db67da03d250e7eba54fd5033d7ad46056766a
**Branch**: main
**Repository**: speclint

## Research Question

What can be polished on the New review screen, and what limits those changes?

`change.md` had no notes, so the user set the scope on 2026-12-31:

- **Areas:** form and first view, running and error states, result layout, theme and shared components.
- **Depth:** visual only, meaning layout, styling and small wording changes. Behavior, API and data stay as they are.

## Summary

The screen works and is consistent, but it looks unfinished. The main gaps, most useful first:

1. **The score isn't prominent.** The save box comes before it, and the score has the same style as the two counts beside it.
2. **Waiting and failure are easy to miss.** Both are small text lines near the button, without an icon or box.
3. **Severity is hard to scan.** Medium and Low badges look the same.
4. **Some colors have low contrast.** The High badge text is 3.97:1, the text box border 1.26:1 and the focus ring 2.58:1 at most.
5. **The first view has no heading or introduction**, unlike the Saved reviews page.
6. **The breakdown table is cut off at 390 px width**, which hides the Findings column.

All six can be fixed with markup, classes and theme tokens. The result component and the tokens are shared, so those fixes also change other screens. No inspected test checks class names, but several depend on exact text, roles and element order (see "What the tests fix in place").

## Method

- Read the review, auth and page components, the shared UI components used here, the theme and the two test files that cover this screen.
- Rendered the current code in headless Chrome at 1280×800 and 390×844, with synthetic data and a faked API. No backend or AI provider was called.
- States viewed as images: running, error, saved result and too-long text on desktop, and saved result at 390 px. Empty, failed save and the opened saved review were only measured.
- The fake data used a High penalty of 20. The real one is 15 (`Severity.java:6`). This doesn't affect layout findings.
- Contrast was calculated from the light theme tokens as Chrome renders them.

Not checked: other browsers, a screen reader, browser zoom and real AI text, which may be longer than the sample.

## Detailed Findings

### 1. Form and first view

- **No page heading.** Before a review, the only heading is the `h1` "SpecLint" in the shared header (`SignedInLayout.tsx:16`). Saved reviews has its own `h2` (`ReviewsPage.tsx:49-57`).
- **No introduction or example.** The text box has no placeholder or hint about what to paste (`ReviewForm.tsx:78-87`). The PRD requires no template, so a hint must not suggest one (`prd.md`, acceptance criteria for FR-003).
- **The notice is the first and heaviest block** (`ReviewForm.tsx:68`). It must stay visible before submission (FR-002), and its text is linked to the text box through `aria-describedby` (`:85`).
- **Uneven spacing.** The form uses one gap between all blocks, so the notice, field, button and status line don't read as groups.
- **The counter stays grey when the text is too long** (`:88`). The error below it and the red border do show the problem (`:91`).
- **Position is fine.** With an empty form, the submit button starts at 481 px on the 800 px high desktop view, so no scrolling is needed.

### 2. Running and error states

- **Running:** the button fades to 50% and says "Reviewing…", and a grey line below says that it can take up to a minute (`ReviewForm.tsx:106-118`). Nothing moves. The PRD requires that progress is indicated, which this meets.
- **The locked text box looks editable.** It is `readOnly` during a review (`:82`), and the shared `Textarea` styles only the `disabled` state (`textarea.tsx:9`).
- **Error:** a red line and a grey line above the button (`:98-101`), without a box or icon. The button moves down by 60 px on desktop (481 to 541).
- **Success:** "Review complete. Score: …" repeats the score in small grey text above the result (`:119`). It is a screen reader announcement, so it can be restyled but must remain in the status element.

### 3. Result layout

- **Order:** heading, save box, metrics, score note, findings, table (`ReviewResult.tsx:31-64`). On desktop, the result heading starts at 618 px, so the score is below an 800 px high window after a review.
- **Equal metrics:** score, total findings and applicable rules share one `Metric` style (`:35-38`).
- **Save box:** three lines of text in the normal saved case (`SaveStatus.tsx:39-65`). "Saved" and "Not saved" use the same outline badge (`:41`), so an unsaved result doesn't stand out.
- **Ambiguous wording:** the save box says that the result disappears when you "leave" the page (`:62-63`). Opening Saved reviews and returning keeps it, because the form is only hidden (`HomePage.tsx:18`). A test confirms this (`SavedReviews.test.tsx:640-655`). A small wording fix fits the scope.
- **Severity:** only High has its own badge style. Medium and Low share `secondary` (`ReviewResult.tsx:98`). The text label is always present and must stay.
- **Findings:** each is a separate bordered card. Two findings for the same rule repeat the rule title. In the sample, five findings took about 770 px on desktop.
- **Table:** Failed is red and medium weight. Passed and Not applicable look identical (`:120`). At 390 px the table needs 427 px and has 342 px, so it scrolls sideways inside its container (`table.tsx:10`) with no visible hint.
- **Shared with saved reviews:** `SavedReviewPage.tsx:83` shows the same component without a save box. There, "Review result" is a second `h2` under the review's own `h2` (`:78`).

### 4. Theme and shared components

- **Neutral shadcn theme.** In the light theme, every color token used by this screen is grey, black or white, except `--destructive` (`index.css:51-84`). There are no success, warning or severity tokens.
- **Dark theme is defined but unused.** `index.css:86-118` defines it, but no code in `frontend/src` or `index.html` adds the `dark` class.
- **Icons are available.** `lucide-react` is installed (`package.json`), and nothing in `frontend/src` imports it. No new dependency is needed.
- **Repeated styles without a shared component:**
  - Bordered box: privacy notice, save box, finding card, session notice and sign-in notice.
  - Page heading: the same three classes in four places.
  - Busy button: `aria-disabled:opacity-50` is repeated in the form, save box and delete dialog.

| Pair (light theme) | Contrast | Usual WCAG AA minimum |
|---|---|---|
| Grey text on the page | 4.74 | 4.5 |
| Grey text on the notice | 4.54 | 4.5 |
| Red error text on the page | 4.77 | 4.5 |
| Red text on the High badge | **3.97** | 4.5 |
| Text box border on the page | **1.26** | 3 |
| Focus border (`--ring`) | **2.58** | 3 |
| Focus halo (`--ring` at 50%) | **1.54** | 3 |

The PRD sets no contrast target, so using WCAG AA is a recommendation. Red on a 10% red background is also the style of the "Delete permanently" button (`button.tsx:19`), so that button has the same 3.97 contrast.

The main navigation links have no focus style of their own (`SignedInLayout.tsx:44`). They use the browser outline in the half-transparent ring color (`index.css:122`).

## What the Tests Fix in Place

Checked in `ReviewForm.test.tsx` and `SavedReviews.test.tsx`. A visual change should keep these, or change the test on purpose:

- **Exact text, once on the page:** `75 / 100`, `Saved`, `Not saved`, and the counter `5,000 / 5,000 characters`. Splitting the score into a large number and a small "/ 100", or showing it twice, breaks the lookup (`ReviewForm.test.tsx:201`, `:251-252`).
- **Metric structure:** the value must directly follow its label (`:253-254`).
- **Finding text order:** severity, rule ID and title, with nothing between them: `HighSPEC-004 Missing acceptance criteria` (`:258`).
- **Lists:** findings must be the first list items in the result (`:257-261`).
- **Images:** no element with the `img` role in the result (`:262`). Icons must be hidden from screen readers, which also suits decorative icons.
- **Table:** exact columns, order and cell text (`:264-272`). Hiding columns with CSS would pass in jsdom, but would remove information that FR-016 requires.
- **Names:** region `Review result`, label `User story`, and buttons `Review story`, `Try again` and `Try saving again`.
- **Alerts:** many tests expect one alert, so a restyled error must not add a second `role="alert"`.
- **Opened saved review:** its result must not contain the word "saved" (`SavedReviews.test.tsx:220`).

## Behavior to Leave Alone

- The status element is always present, because screen readers announce only changes inside it (`ReviewForm.tsx:116-117`).
- While busy, buttons use `aria-disabled` instead of `disabled` to keep keyboard focus (`:105-111`).
- An edit hides the old result, but must not reset a running review (`:38-39`).
- The note that 100 doesn't certify readiness stays visible (`ReviewResult.tsx:41`).
- AI text stays plain text, and severity and status always have a text label.
- The form stays mounted while other signed-in pages are open (`HomePage.tsx:18-21`).

## Recommendation

Suggested order for the plan:

1. **Theme and shared pieces.** Fix the badge, border and focus contrast. Add severity and success colors, and one shared notice box with an icon.
2. **Result.** Put the score first and make it larger, shorten the save box when saved, make "Not saved" stand out, and give each severity its own style. Make the table fit or show that it scrolls.
3. **Form and states.** Add a heading and one-line introduction, group the fields, show a spinner while running, mark the locked text box, and put errors in the shared box.

The spinner should respect the reduced motion setting. A dark theme, collapsing passed rules, elapsed time and moving focus to the result are outside the agreed scope.

**Checks:** the existing frontend tests, lint and build, plus a manual look at each state at both widths. The test plan excludes broad visual regression tests while the UI is changing (`test-plan.md` §7), so none are suggested.

## Historical Context

- `context/archive/2026-12-30-first-scored-review/plan.md:255-261` defined the current notice, counter, progress, result order and "text, not just color" rule. The parts still in force are listed above. Its "Not saved" text was later replaced by the save box.
- `context/foundation/test-plan.md`, "Results After an Edit": hiding the old result after an edit is a user decision.
- `context/foundation/roadmap.md`: S-04 (compare versions), S-06 (dismiss findings) and S-08 (Product Owner questions) are proposed and concern review results. Keep the finding card and score area simple, so these can be added.

## Related Research

- `context/archive/2026-12-30-testing-critical-journeys-and-screen-state/research.md`: screen state after edits, errors and account changes.
- `context/archive/2026-12-31-saved-review-history/research.md`: how the result component came to be shared.

## Open Questions

For the user, to decide during planning:

1. **Color:** keep the neutral look with color only for severity and status, or add a brand color? Recommended: keep it neutral. No brand color was found in the inspected files.
2. **Narrow screens:** the PRD requires only desktop browsers. Should the table still be fixed at 390 px? Recommended: yes, if CSS alone is enough.
3. **Shared changes:** may the opened review, delete dialog and sign-in page change slightly through shared tokens? Recommended: yes, with a quick look at each.
