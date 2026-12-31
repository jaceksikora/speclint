# New Review UI Polish Implementation Plan

## Overview

Give the New review screen a neutral, professional SaaS look with a restrained indigo accent. The work covers theme tokens, shared components, layout and one wording correction. It accepts all six research findings and supports FR-002, FR-003, FR-004, FR-005 and FR-016 without changing their behavior.

## Current State Analysis

The screen works, but the score doesn't stand out, waiting and errors are plain text lines, and Medium and Low badges look the same. Several colors have low contrast, the first view has no heading, and the breakdown table is cut off at 390 px. Details and measurements are in `research.md`.

The planning check added these facts:

- White text on the current primary hover style (`primary/80`) would have a contrast of 4.19:1 with indigo.
- Focused buttons show a solid border and a 50% ring. On an indigo button, the border blends into the button and the ring is only 2.30:1 on white.
- A too-long text box shows a red ring whether or not it has focus.
- The dialog, outline buttons and status select use `bg-background`. They would turn slate when the page does.

## Desired End State

- The page is light slate with white surfaces. Indigo marks primary actions, the current page and keyboard focus. Severity and status keep their own colors and always have a text label.
- The score is the most prominent item in a result. Total findings and applicable rules are secondary.
- Running, error, saved and not-saved states are easy to tell apart without relying on color.
- All five breakdown columns are visible at 390 px without sideways scrolling.
- Text meets 4.5:1. Form control borders and focus indicators meet 3:1. Inactive buttons are exempt, as in WCAG.
- Business logic, API contracts and interactions are unchanged. All existing frontend tests pass without edits.

To verify, compare the "before" and "after" screenshots and run the checks in each phase.

### Key Discoveries:

- Theme tokens are in `frontend/src/index.css:51-84`. `lucide-react` is installed but unused, so icons need no new dependency.
- `ReviewResult` is shared with the opened review (`SavedReviewPage.tsx:83`), so result changes appear there too.
- Tests fix exact text, roles and structure. The full list is in `research.md`, "What the Tests Fix in Place".
- An archived check drives Chrome with `playwright-core` from a temporary folder (`context/archive/2026-12-31-saved-review-history/simulated-accounts/README.md`). Screenshots can follow the same method.

## What We're NOT Doing

- Changing business logic, API contracts, data, scoring or existing interactions.
- Dark theme. It is defined but unused, so its tokens stay as they are.
- Collapsing passed rules, grouping findings by rule, showing elapsed time or moving focus to the result.
- Turning the mobile table into stacked cards, or hiding any column.
- Redesigning the Saved reviews list. It changes only through shared styles.
- Visual regression tests, new project dependencies, CI changes, paid AI calls or deployment.
- S-04, S-06 and S-08 features.

## Implementation Approach

Change the contract first, then the views. Tokens hold every new color, and shared components in `src/components/ui` hold repeated styles. Views use ordinary Tailwind layout classes and semantic token classes only. They contain no hex or `oklch` values, palette classes such as `bg-slate-50`, or arbitrary values such as `text-[13px]`.

## Critical Implementation Details

**State sequencing:** take the "before" screenshots before editing any frontend file. If this is missed, take them from a separate worktree at commit `57db67d`.

**User experience spec:**

- The form's `role="status"` element must always be present, and its text must stay directly inside it. A test reads the role from the element that contains the text. Style that element itself when it has content, and show no empty box otherwise.
- The new alert component must not set a role by default. Callers keep their current roles, so each error is still announced once.
- `75 / 100` must remain one text element, shown once. The save status element must stay mounted when "Not saved" becomes "Saved".

## Phase 1: Baseline and shared styles

### Overview

Record the current look, then update the theme and shared components that later phases use.

### Changes Required:

#### 1. Screenshot script and baseline

**File**: `context/changes/new-review-ui-polish/visual-check/capture.mjs`, with a short `README.md` beside it

**Intent**: Take the same screenshots before and after the change, so they can be compared directly. The API is faked in the browser, so no backend, Google account or AI call is needed.

**Contract**:

- Takes `before` or `after` as an argument and writes to `../screenshots/<before|after>/<state>-<desktop|mobile>.png`.
- Widths: 1280×800 and 390×844, full page.
- States: `empty`, `too-long`, `running`, `error`, `result-saved`, `result-not-saved`, `opened-review`, `delete-dialog`, `sign-in`. This gives 18 images per run.
- Uses synthetic data only: all ten rules with their real titles and penalties (15, 10 and 5), all three severities and statuses, two findings for one rule, and one long explanation. The score matches the penalties.
- Fails on an unexpected API request or a browser console error, except the failed responses that it fakes itself (the review error and the signed-out check). It also reports whether the breakdown table fits its container.
- Runs from a temporary folder with `playwright-core@1.66.1` and the installed Chrome, against `npm run dev`. The README explains the steps. Nothing is added to `frontend/package.json`.

#### 2. Theme tokens

**File**: `frontend/src/index.css`

**Intent**: Introduce the slate and indigo palette and fix the low-contrast values.

**Contract**: update the light tokens in `:root` and expose new ones in `@theme inline`:

| Token | Value | Contrast |
|---|---|---|
| `--background` | `#f8fafc` | Page |
| `--card`, `--popover` | `#ffffff` | Surfaces |
| `--foreground` and other dark text tokens | `#0f172a` | 17.06 on the page |
| `--muted`, `--secondary`, `--accent` | `#f1f5f9` | Quiet surfaces |
| `--muted-foreground` | `#475569` | 7.24 on the page, 6.92 on muted |
| `--primary`, `--ring` | `#4f46e5` | 6.29 on white, 6.01 on the page |
| `--primary-foreground` | `#ffffff` | 6.29 on primary |
| `--primary-hover` (new) | `#4338ca` | 7.90 with white text |
| `--border` | `#e2e8f0` | Decorative only |
| `--input` | `#64748b` | 4.76 on white |
| `--destructive` | `#b91c1c` | 6.47 on white, 5.46 on its 10% tint |
| `--warning`, `--warning-subtle` (new) | `#92400e`, `#fffbeb` | 6.84 together |
| `--success`, `--success-subtle` (new) | `#065f46`, `#ecfdf5` | 7.29 together |

The base outline color becomes the full `ring` color instead of 50%. The `sidebar` and `chart` tokens are unused and stay unchanged.

#### 3. Existing shared components

**Files**: `frontend/src/components/ui/button.tsx`, `badge.tsx`, `textarea.tsx`, `table.tsx`, `alert-dialog.tsx`

**Intent**: Apply the tokens consistently, and move repeated styles out of the views.

**Contract**:

- **Button:** the primary hover style uses `primary-hover`. Focus is a solid ring with an offset, in every variant. The faded `aria-disabled` style moves here from the views. Outline buttons use the white surface.
- **Badge:** new `warning` and `success` variants. Existing variants keep their names.
- **Textarea:** white surface, a muted style while read-only, and a solid indigo focus ring that also shows when the text is invalid.
- **Table:** tighter cell padding below the `sm` breakpoint. The sideways scroll container stays as a fallback for narrower screens or larger text.
- **Alert dialog:** uses the `popover` surface.

#### 4. New shared components

**Files**: `frontend/src/components/ui/alert.tsx`, `card.tsx`, `spinner.tsx`, `page-heading.tsx`

**Intent**: Replace the repeated bordered boxes and page headings, and add one spinner.

**Contract**:

- **`Alert`:** variants `default`, `destructive`, `warning` and `success`, each with its own `lucide-react` icon. Accepts normal `div` props, including `role`, but sets no role itself.
- **`Card`:** white surface with the shared border, radius and padding. Supports `asChild`, so a finding can remain an `li`.
- **`Spinner`:** turns only when reduced motion isn't requested.
- **`PageHeading`:** an `h2` that passes through `ref`, `id`, `tabIndex` and ARIA attributes, because the Saved reviews heading receives focus after a deletion.
- All icons are hidden from screen readers.

### Success Criteria:

#### Automated Verification:

- 18 "before" screenshots exist, taken before any frontend file changed
- Existing frontend tests pass without edits: `npm test`
- Lint passes: `npm run lint`
- Build passes: `npm run build`

#### Manual Verification:

- "Before" screenshots show the correct states and only synthetic data
- White surfaces, indigo buttons and focus rings look right on the form, the opened review and the delete dialog

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase. Phase blocks use plain bullets — the corresponding `- [ ]` checkboxes for these items live in the `## Progress` section at the bottom of the plan.

---

## Phase 2: Result

### Overview

Make the result easy to scan: score first, then save status, findings and breakdown.

### Changes Required:

#### 1. Score and metrics

**File**: `frontend/src/features/review/ReviewResult.tsx`

**Intent**: Make the score the visual focus and place it above the save box.

**Contract**: One card holds the three metrics and the note that 100 doesn't certify readiness. The score is clearly larger than the other two. All stay in the same `dl`, with each value directly after its label. The score has no red, amber or green color, because the PRD defines no score bands. On mobile, the secondary metrics sit below the score.

#### 2. Findings

**File**: `frontend/src/features/review/ReviewResult.tsx`

**Intent**: Separate severities visually and improve the reading order inside each card.

**Contract**: High uses `destructive`, Medium `warning` and Low `secondary`. One mapping serves the finding cards. Text order stays: severity, rule ID and title, explanation, recommendation. The recommendation is visually separated, and its "Recommendation:" label stays. AI text stays plain text, and long words wrap inside the card. The "No violations were detected." message uses the `success` alert without a role.

#### 3. Breakdown table

**File**: `frontend/src/features/review/ReviewResult.tsx`

**Intent**: Fit all five columns at 390 px and make failed rules easy to find.

**Contract**: Uses CSS only. The table keeps its elements, header scopes, column order and cell text, and no `display` value of a table element changes. Status text may wrap. Failed stays red and medium weight, and Not applicable becomes muted. The table sits in a card without extra inner padding on mobile.

#### 4. Save status and wording

**File**: `frontend/src/features/review/SaveStatus.tsx`

**Intent**: Make an unsaved result stand out, keep the saved case quiet, and correct the claim that leaving the page removes the result.

**Contract**: The box uses the `Alert` component: `success` when saved and `warning` when not saved. Badges use the matching variants, with the exact labels `Saved` and `Not saved`. The retry error stays a single `role="alert"`. The retry behavior doesn't change. The last line becomes:

- Saved: "This result stays here until you edit the story, run a new review, delete the saved review, sign out or your session ends, or reload or close the page. The saved review stays in your account unless you delete it."
- Not saved: "This result stays here until you edit the story, run a new review, sign out or your session ends, or reload or close the page."

### Success Criteria:

#### Automated Verification:

- Existing frontend tests pass without edits: `npm test`
- Lint passes: `npm run lint`
- Build passes: `npm run build`
- At 390 px, the breakdown table fits its container with all five columns visible

#### Manual Verification:

- The score is the first thing noticed, and the three severities are easy to tell apart, also in greyscale
- "Not saved" stands out from "Saved", and retrying a failed save still works
- Opening Saved reviews and returning keeps the result, as the new wording says
- The opened review looks right with the new result layout

Note from the implementation review: in greyscale, the High and Low badges look similar. The text label tells them apart, and this is accepted.

**Implementation Note**: Pause here for manual confirmation before proceeding to the next phase.

---

## Phase 3: Form, states and page shell

### Overview

Give the first view a clear structure, and make waiting and errors obvious.

### Changes Required:

#### 1. Form

**File**: `frontend/src/features/review/ReviewForm.tsx`

**Intent**: Introduce the page, group related elements and keep the privacy notice visible but less dominant.

**Contract**:

- `PageHeading` "New review", followed by: "Paste an English user story to check it against 10 quality rules." It must not suggest a required template.
- The privacy notice uses the `default` alert, without a role. It keeps its text, its `privacy-notice` ID and its place before the text box.
- The text box, counter and button sit together in one card. The counter turns red when the text is too long. The existing message still explains the problem in text.

#### 2. Running and error states

**File**: `frontend/src/features/review/ReviewForm.tsx`

**Intent**: Make it clear that a review is running, or that it failed.

**Contract**: While running, the status element shows the spinner beside its current text, and the text box has its read-only style. After success, the status text stays, but quieter. Errors use the `destructive` alert with the current text and one `role="alert"`. The button text, `aria-disabled` behavior and keyboard focus don't change.

#### 3. Page shell and sign-in

**Files**: `frontend/src/features/auth/SignedInLayout.tsx`, `SessionRoute.tsx`, `frontend/src/pages/SignInPage.tsx`

**Intent**: Bring the header, navigation, session notices and sign-in page into the same style.

**Contract**: The current page link is indigo, with heavier text and an underline, so color isn't the only cue. Links have a visible focus indicator. Page padding is smaller below the `sm` breakpoint. Session notices and sign-in errors use `Alert` inside or on the elements that already have the alert role. In `SessionRoute`, the outer alert element stays in place, so its message is still announced once. The sign-in content sits in a card. The Google link remains a normal link with the same address.

#### 4. Shared pieces on the opened review and delete dialog

**Files**: `frontend/src/pages/SavedReviewPage.tsx`, `ReviewsPage.tsx`, `frontend/src/features/review/LoadError.tsx`, `ReviewStatusSelect.tsx`, `DeleteReview.tsx`

**Intent**: Use the shared heading, alert and button styles instead of repeated classes.

**Contract**: Replace existing classes only. No text, role, focus or deletion behavior changes. The status select uses the `input` border and the white surface.

### Success Criteria:

#### Automated Verification:

- Existing frontend tests pass without edits: `npm test`
- Lint passes: `npm run lint`
- Build passes: `npm run build`
- Views contain no hex or `oklch` colors, palette classes or arbitrary values: checked with a search of `src/features` and `src/pages`

#### Manual Verification:

- The empty form shows its heading, notice, text box and button without scrolling at 1280×800
- Running and error states are obvious at both widths, and the spinner doesn't turn with reduced motion enabled
- Keyboard focus is visible on links, buttons, the status select and the text box, including when the text is too long
- Focus stays on the submit button during a review and after an error

**Implementation Note**: Pause here for manual confirmation before proceeding to the next phase.

---

## Phase 4: Visual verification

### Overview

Compare the result with the baseline and check each screen affected by shared styles.

### Changes Required:

#### 1. "After" screenshots

**File**: `context/changes/new-review-ui-polish/screenshots/after/`

**Intent**: Run the Phase 1 script again on the finished code, with the same data and widths.

**Contract**: The same 18 file names as in `before/`. If the script had to change, repeat both sets, using a worktree at `57db67d` for the baseline.

#### 2. Comparison record

**File**: `context/changes/new-review-ui-polish/visual-check/README.md`

**Intent**: Show the before and after images side by side, with what was checked and any remaining issue.

**Contract**: One row per state and width, with both images. Add the contrast measured from the rendered page for each text, control border and focus pair in use, including hover styles and tinted backgrounds.

### Success Criteria:

#### Automated Verification:

- 18 "after" screenshots exist, with the same names as the "before" set
- The screenshot script reports no unexpected request, console error or cut-off breakdown table
- Measured contrast is at least 4.5:1 for text and 3:1 for control borders and focus indicators
- Existing frontend tests, lint and build pass: `npm test`, `npm run lint`, `npm run build`
- `git diff 57db67d` shows no change to `backend/`, `frontend/package.json`, `frontend/package-lock.json`, `frontend/src/lib/api.ts` or existing test files

#### Manual Verification:

- New review looks consistent and professional in all six states at both widths
- The opened review, delete dialog and sign-in page look right at both widths
- The Saved reviews list still looks right with the shared table and heading styles
- At 200% browser zoom, no content is lost or overlapping

---

## Testing Strategy

### Unit Tests:

- No new tests. The existing component tests already protect text, roles, order and behavior, and must pass without edits. A failing test means that the markup should be corrected, not the test.
- `test-plan.md` §7 excludes broad visual regression tests while the UI is changing. The screenshots are review evidence, not a test suite.

### Integration Tests:

- None. No backend or API code changes.

### Manual Testing Steps:

1. Compare each "before" and "after" pair.
2. Tab through New review, the opened review and the delete dialog, and check that focus is always visible.
3. Run a review with the faked API, open Saved reviews and return. The result should still be there.
4. Turn on reduced motion and check the running state.

If Windows blocks Oxlint, use the Docker command in `README.md`.

## Performance Considerations

Only the icons in use are imported, so the bundle should grow very little. No new font or dependency is added.

## Migration Notes

No data or configuration changes. Reverting the commits restores the old look.

## References

- Related research: `context/changes/new-review-ui-polish/research.md`
- Screenshot method: `context/archive/2026-12-31-saved-review-history/simulated-accounts/README.md`
- Requirements: `context/foundation/prd.md`, FR-002, FR-003, FR-004, FR-005 and FR-016
- Test exclusions: `context/foundation/test-plan.md` §7

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Baseline and shared styles

#### Automated

- [x] 1.1 18 "before" screenshots exist, taken before any frontend file changed — 87feb5c
- [x] 1.2 Existing frontend tests pass without edits: `npm test` — 87feb5c
- [x] 1.3 Lint passes: `npm run lint` — 87feb5c
- [x] 1.4 Build passes: `npm run build` — 87feb5c

#### Manual

- [x] 1.5 "Before" screenshots show the correct states and only synthetic data — 87feb5c
- [x] 1.6 White surfaces, indigo buttons and focus rings look right on the form, the opened review and the delete dialog — 87feb5c

### Phase 2: Result

#### Automated

- [x] 2.1 Existing frontend tests pass without edits: `npm test` — 82c86a9
- [x] 2.2 Lint passes: `npm run lint` — 82c86a9
- [x] 2.3 Build passes: `npm run build` — 82c86a9
- [x] 2.4 At 390 px, the breakdown table fits its container with all five columns visible — 82c86a9

#### Manual

- [x] 2.5 The score is the first thing noticed, and the three severities are easy to tell apart, also in greyscale — 82c86a9
- [x] 2.6 "Not saved" stands out from "Saved", and retrying a failed save still works — 82c86a9
- [x] 2.7 Opening Saved reviews and returning keeps the result, as the new wording says — 82c86a9
- [x] 2.8 The opened review looks right with the new result layout — 82c86a9

### Phase 3: Form, states and page shell

#### Automated

- [x] 3.1 Existing frontend tests pass without edits: `npm test` — 0e2f724
- [x] 3.2 Lint passes: `npm run lint` — 0e2f724
- [x] 3.3 Build passes: `npm run build` — 0e2f724
- [x] 3.4 Views contain no hex or `oklch` colors, palette classes or arbitrary values: checked with a search of `src/features` and `src/pages` — 0e2f724

#### Manual

- [x] 3.5 The empty form shows its heading, notice, text box and button without scrolling at 1280×800 — 0e2f724
- [x] 3.6 Running and error states are obvious at both widths, and the spinner doesn't turn with reduced motion enabled — 0e2f724
- [x] 3.7 Keyboard focus is visible on links, buttons, the status select and the text box, including when the text is too long — 0e2f724
- [x] 3.8 Focus stays on the submit button during a review and after an error — 0e2f724

### Phase 4: Visual verification

#### Automated

- [x] 4.1 18 "after" screenshots exist, with the same names as the "before" set — 4819420
- [x] 4.2 The screenshot script reports no unexpected request, console error or cut-off breakdown table — 4819420
- [x] 4.3 Measured contrast is at least 4.5:1 for text and 3:1 for control borders and focus indicators — 4819420
- [x] 4.4 Existing frontend tests, lint and build pass: `npm test`, `npm run lint`, `npm run build` — 4819420
- [x] 4.5 `git diff 57db67d` shows no change to `backend/`, `frontend/package.json`, `frontend/package-lock.json`, `frontend/src/lib/api.ts` or existing test files — 4819420

#### Manual

- [x] 4.6 New review looks consistent and professional in all six states at both widths — 4819420
- [x] 4.7 The opened review, delete dialog and sign-in page look right at both widths — 4819420
- [x] 4.8 The Saved reviews list still looks right with the shared table and heading styles — 4819420
- [x] 4.9 At 200% browser zoom, no content is lost or overlapping — 4819420
