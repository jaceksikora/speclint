# Visual Identity Implementation Plan

## Overview

Give SpecLint the dark violet identity from the four approved mockups in `frontend/design/`. The work covers colors, fonts, logo, shared components and the layout of every screen. Behavior, API contracts, privacy safeguards and authentication stay the same. It restyles the screens for FR-001 to FR-005, FR-011 to FR-014, FR-016 and FR-017.

## Current State Analysis

The app has a light slate theme with an indigo accent. Views use shared color tokens, so new values in `index.css` reach every screen. The header sits inside a 768 px column, the list shows plain text statuses, and the score is a number without a ring. Details, sampled colors and test constraints are in `research.md`.

Planning added these facts:

- Muted, lavender and red text on the gradient fall below 4.5:1 (3.80, 3.53 and 3.59 on `#5522f1`). Off-white has 6.74 there.
- Google's button rules name the Google Sans Medium font, a white fill, a `#747775` 1 px border and `#1F1F1F` text. The "G" must keep its shape and colors.
- `:root` holds the active colors. The `.dark` block and the `dark:` classes are unused.

## Desired End State

- All screens share one dark violet look, one header and one centered container.
- At 1536 × 1024 the four main screens closely match their mockups, except for the differences listed below.
- Text has at least 4.5:1 contrast. Large text, control borders and focus indicators have at least 3:1.
- All five breakdown columns fit at 360 px. The empty form and its button are visible at 1280 × 800 without scrolling.
- Existing frontend tests pass. Only the expected list score changes, from `85` to `85 / 100`.

To verify, use the checks in each phase and the record from Phase 5.

**Accepted differences from the mockups:** a visible "Review status" label, "Back to saved reviews" as the back link, a colon after "Recommendation", and a visible "Review result" heading on New review.

### Key Discoveries:

- `ReviewResult` serves both result views (`ReviewForm.tsx:136`, `SavedReviewPage.tsx:84`), so the ring is built once.
- Exactly one element must have the text `75 / 100` (`ReviewForm.test.tsx:252`), and one must have `Signed in as …` (`AppRoutes.test.tsx:59`).
- The breakdown table scrolls sideways below about 357 px, so 360 px leaves about 3 px to spare.
- `lucide-react` already has every icon in the mockups except the logo and the Google "G".

## What We're NOT Doing

- Backend, API, scoring, routing, session, privacy check or persistence changes.
- A theme switcher or a light theme.
- New interactions, such as a mobile menu, sorting, filtering or collapsing findings.
- Score colors by range. The PRD defines no score bands, so the ring is always violet.
- Animating the score ring.
- Stacked cards in place of the mobile tables. The Saved reviews table may scroll inside its card on narrow phones.
- Visual regression tests or CI changes.
- Changes to the `new-review-ui-polish` files, screenshots or status.
- Paid AI calls, pushes or deployment.

## Implementation Approach

Change the shared contract first, then the views. Tokens hold every color, and shared components hold repeated styles. Files in `src/features` and `src/pages` contain no hex values, palette classes or arbitrary color values. The Google button is a shared component, so its fixed brand colors also stay out of the views.

## Critical Implementation Details

**Colors**

- Put the new values in `:root`, do not add the `dark` class, and set `color-scheme: dark` so the native select and scrollbars render dark.
- Remove the `.dark` block and the `dark:` classes. Keep the `@custom-variant dark` line, because without it any remaining `dark:` class would follow the computer's own setting.

**User experience spec**

- Text placed directly on the gradient uses `foreground`, never `muted-foreground`, `highlight` or `destructive`. The one exception is the large violet word in the sign-in headline.
- No control sits on the bright part of the gradient without a solid surface.
- For the score and the email, one visually hidden element holds the full text. The visible version is hidden from screen readers, so nothing is read twice.
- Do not add a `display` class to the element with the `hidden` attribute in `HomePage.tsx`. It could make the hidden form visible.
- Status elements that are always present stay mounted, and no new `role="alert"` is added.

## Phase 1: Foundation

### Overview

Set up the colors, gradient, fonts, logo, shared components and the screenshot script.

### Changes Required:

#### 1. Color tokens and background

**File**: `frontend/src/index.css`

**Intent**: Replace the light palette with the dark violet one and add the gradient background.

**Contract**: Starting values, from the mockup samples and adjusted for contrast:

| Token | Value | Note |
|---|---|---|
| `--background` | `#080617` | Page |
| `--card` | `#100e2b` | Cards |
| `--popover` | `#17162d` | Dialog, finding cards |
| `--muted`, `--secondary`, `--accent` | `#1f1b42` | Quiet surfaces |
| `--notice` (new) | `#2c2363` | Privacy notice |
| `--foreground` and the other light text tokens | `#f7f5ff` | 17.38 on cards |
| `--muted-foreground` | `#bdb7dc` | 9.80 on cards |
| `--primary`, `--primary-foreground` | `#8948fc`, `#ffffff` | 4.78 together |
| `--primary-hover` | `#7a35f0` | 5.84 with white. Darker, because a lighter violet would fail |
| `--highlight` (new) | `#c4a5ff` | Violet text and icons, 9.09 on cards |
| `--border` | `#3b2c62` | Decorative card border. Compare its strength with the mockups |
| `--input` | `#8577b5` | Control borders, 4.74 on cards |
| `--ring` | `#d3bdff` | Focus, 11.16 on cards |
| `--destructive` | `#ff9b93` | 9.25 on cards |
| `--warning`, `--warning-subtle` | `#fabb63`, `#2b2118` | 9.26 together |
| `--success`, `--success-subtle` | `#8df9b7`, `#14302a` | 11.01 together |
| `--severity-high`, `-medium`, `-low` (new) | `#fa827a`, `#fabb63`, `#9eacfb` | With `#080617` text: 8.14, 11.78, 9.29 |
| `--status-new`, `-progress`, `-completed` (new) | `#353767`, `#503c29`, `#334e43` | With `foreground`: 10.28, 9.64, 8.42 |
| Status dots (new) | `#9eacfb`, `#f7b924`, `#8df9b7` | Decorative |

- Add a solid, dark red `--destructive-subtle`, so error boxes stay readable over the gradient.
- The gradient is made of CSS radial gradients at the top of the page: near black on the left, ultramarine and violet toward the upper right, then a soft lavender highlight. It has a fixed height and fades to solid `--background`.
- On narrow screens the bright area is smaller or darker, so headings stay on a dark area.
- Values may change if a rendered check fails. Record final values in Phase 5.

#### 2. Fonts

**Files**: `frontend/package.json`, `frontend/package-lock.json`, `frontend/src/index.css`

**Intent**: Add the two approved fonts, served from the app itself.

**Contract**: Add `@fontsource-variable/geist-mono` with a `--font-mono` token, and `@fontsource/google-sans` with only its Medium weight. No other dependency is added.

#### 3. Logo and favicon

**Files**: `frontend/src/components/ui/logo.tsx` (new), `frontend/public/favicon.svg`

**Intent**: Draw the folded document with a checkmark as a local SVG and use the same shape as the favicon.

**Contract**: The mark is decorative and hidden from screen readers, because "SpecLint" always stands beside it as text. It scales through its class. If it is shown several times, its SVG IDs must not clash. The favicon keeps its path and stays recognizable at 16 px.

#### 4. Shared components

**Files**: in `frontend/src/components/ui/`: `button.tsx`, `badge.tsx`, `card.tsx`, `alert.tsx`, `textarea.tsx`, `table.tsx`, `alert-dialog.tsx`, `page-heading.tsx`

**Intent**: Move the new look into the shared pieces before the views use it.

**Contract**:

- **Button:** violet primary button. The focus ring keeps its full color while a button is busy.
- **Badge:** solid `high`, `medium` and `low` variants, and `new`, `in-progress` and `completed` variants with a CSS dot. The text is always present.
- **Card:** solid surface, lavender border, larger radius and a restrained shadow.
- **Alert:** solid backgrounds, plus an optional icon that replaces the default one. It still sets no role.
- **Table:** lavender row lines. The mobile cell padding does not grow.
- **Page heading:** fluid large size. It stays an `h2` that accepts focus and passes its attributes through.

#### 5. Screenshot script

**File**: `context/changes/visual-identity/visual-check/capture.mjs`, with a `README.md`

**Intent**: Extend a copy of the previous script, so every phase can be checked in Chrome with a fake API and synthetic data.

**Contract**:

- **States:** `sign-in`, `sign-in-error`, `empty`, `filled`, `too-long`, `running`, `error`, `result-saved`, `result-not-saved`, `list`, `list-empty`, `list-loading`, `list-error`, `opened-review`, `score-0`, `score-100`, `long-content`, `delete-dialog` and `not-found`.
- `filled`, `list` and `opened-review` use the mockup data. `long-content` has a long email, long findings and a long unbroken word.
- **Sizes:**
  - every state at 1280 × 800 and 390 × 844
  - `sign-in`, `filled`, `list` and `opened-review` at 1536 × 1024
  - `sign-in`, `empty`, `list` and `opened-review` at 375 and 360 px
  - `list` and `opened-review` at 320 px
- **It fails on:**
  - an unexpected API request or console error
  - sideways scrolling of the page itself, at any size
  - a breakdown table that doesn't fit at 360 px or wider
  - an empty form whose button is below the fold at 1280 × 800
- It writes to a folder given as an argument and can run selected states only. The browser driver is installed in a temporary folder, not in the project.

### Success Criteria:

#### Automated Verification:

- Existing frontend tests pass without edits: `npm test`
- Lint passes: `npm run lint`
- Build passes: `npm run build`
- The built files load no font, image or style from another site
- The screenshot script runs all states without unexpected requests or console errors

#### Manual Verification:

- The background at 1536 × 1024 resembles the mockups and the upper left stays dark
- The logo matches the mockups and the favicon is recognizable in a browser tab

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase. Until Phase 4 is done, layout failures from the script on screens not yet restyled are expected. Phase blocks use plain bullets — the corresponding `- [ ]` checkboxes for these items live in the `## Progress` section at the bottom of the plan.

---

## Phase 2: Header and sign-in

### Overview

Build the shared page frame and the first mockup.

### Changes Required:

#### 1. Header and container

**File**: `frontend/src/features/auth/SignedInLayout.tsx`

**Intent**: Match the header in mockups 02 to 04 and align all signed-in pages to one container.

**Contract**:

- **Desktop:** a full-width dark bar with the logo and name, two tabs, the email and "Sign out" in one row. The active tab has a violet underline and does not rely on color alone.
- **Phones:** logo, shortened email and "Sign out" in the first row, both tabs in the second. The two rows also apply at 200% zoom when space runs out.
- A long email is cut off visually and never pushes "Sign out" away. The hidden `Signed in as …` text holds the full address.
- The sign-out error stays a single alert, readable below the bar.
- The container is centered and about 1,380 px wide at most. Page margins on phones do not exceed today's 16 px.
- `SpecLint` stays the `h1`, and the links keep their names and order in the page.

#### 2. Google button

**File**: `frontend/src/components/ui/google-button.tsx` (new), with the "G" as a local SVG

**Intent**: Style the existing link as Google's light button.

**Contract**: White fill, `#747775` 1 px border, `#1F1F1F` text in Google Sans Medium, and the text "Sign in with Google". Take the "G" unchanged from [Google's asset bundle](https://developers.google.com/static/identity/images/signin-assets.zip) and hide it from screen readers. It stays a normal link to `/api/auth/login/google` with a visible focus ring.

#### 3. Sign-in page

**File**: `frontend/src/pages/SignInPage.tsx`

**Intent**: Build mockup 01.

**Contract**:

- **Left column:** logo and name, the `h1` "Catch requirement gaps before refinement." with the last word in violet, and "Check your user stories against 10 quality rules and get a clear recommendation for each finding."
- **Card:** logo, the `h2` "Sign in to SpecLint", "Review stories and access your saved reviews.", then the button.
- The session-ended and failed sign-in messages keep their text and roles, and appear in the card above the button.
- On phones the columns stack. The button is visible without scrolling at 390 × 844 when no message is shown.

#### 4. Other page frames

**Files**: `frontend/src/features/auth/SessionRoute.tsx`, `frontend/src/pages/NotFoundPage.tsx`

**Intent**: Give the loading, sign-in check error, account notice and not-found views the same look.

**Contract**: The account notice uses the same container width as the pages. It keeps its position in the component tree, so it is announced only once. All text and roles stay the same.

### Success Criteria:

#### Automated Verification:

- Existing frontend tests pass without edits: `npm test`
- Lint passes: `npm run lint`
- Build passes: `npm run build`
- `sign-in`, `sign-in-error` and `not-found` screenshots pass at all their sizes

#### Manual Verification:

- Sign-in at 1536 × 1024 closely matches `01-sign-in.png`, and the header matches the other three mockups
- The two-row header works at 390, 375 and 360 px, also with a long email
- The Google button follows Google's published rules
- Tab moves through the header in a logical order, and the focus ring is always visible

**Implementation Note**: Pause here for manual confirmation before proceeding to the next phase.

---

## Phase 3: New review and result

### Overview

Build mockup 02 and the shared result from mockup 04.

### Changes Required:

#### 1. Form

**File**: `frontend/src/features/review/ReviewForm.tsx`

**Intent**: Put the notice, field, counter and button in one card.

**Contract**:

- The order in the card is notice with shield, "User story" label, text box, then the counter on the left and the button on the right. On phones the button sits below the counter.
- The notice keeps its exact wording, its ID and its link to the text box.
- The counter uses the mono font. The button gets a decorative sparkle icon, and its three labels stay the same.
- The form starts empty. Validation, busy state, focus handling and duplicate-submit protection do not change.
- At 1280 × 800 the empty form and its button fit without scrolling.

#### 2. Score and counts

**Files**: `frontend/src/features/review/ScoreRing.tsx` (new), `frontend/src/features/review/ReviewResult.tsx`

**Intent**: Show the score in a ring beside the two smaller counts, separated by thin lines.

**Contract**:

- The ring is a decorative SVG driven by the existing score. At 0 it shows only the track, without a dot from a rounded line end. At 100 it is a full circle.
- One hidden `<score> / 100` text sits in the `dl` after "Score". The visible digits and "/ 100" are hidden from screen readers.
- "Total findings" and "Applicable rules" stay directly followed by their values.
- The note that 100 doesn't certify readiness stays visible in the summary card.
- `ReviewResult` can hide its "Review result" heading visually. It is visible on New review only, and always names the region.

#### 3. Findings and breakdown

**File**: `frontend/src/features/review/ReviewResult.tsx`

**Intent**: Match the finding cards in the mockup and keep the full table below.

**Contract**:

- Findings keep their order, count and text order: severity, rule ID and title, explanation, "Recommendation:" and its text. The rule ID uses the mono font, and the recommendation gets a decorative lightbulb.
- Long text has a readable line length, and long words wrap inside the card.
- The breakdown keeps all ten rows, five columns, cell text and header scopes. It uses plain text for severity, not pills, so all columns fit at 360 px.
- AI text stays plain text.

#### 4. Save status

**File**: `frontend/src/features/review/SaveStatus.tsx`

**Intent**: Fit the saved and not-saved boxes to the dark theme.

**Contract**: Styles only. Text, roles and retry behavior do not change.

#### 5. Tests

**File**: `frontend/src/features/review/ReviewResult.test.tsx` (new)

**Intent**: Protect the new ring where it could mislead users.

**Contract**: For scores 0 and 100, the accessible score text appears once, the ring and visible digits are hidden from screen readers, and the arc is empty or full. A second test checks that the region keeps its name when the heading is hidden.

### Success Criteria:

#### Automated Verification:

- Existing frontend tests pass without edits, and the new tests pass: `npm test`
- Lint passes: `npm run lint`
- Build passes: `npm run build`
- Screenshots of all New review states pass, and the empty form fits at 1280 × 800
- The breakdown table fits at 390, 375 and 360 px

#### Manual Verification:

- New review at 1536 × 1024 closely matches `02-new-review.png`
- The score is the first thing noticed, and scores 0 and 100 look right
- High, Medium and Low are clear from their text labels, also in greyscale
- Running, error, saved and not-saved states are easy to tell apart, and retrying a failed save works

**Implementation Note**: Pause here for manual confirmation before proceeding to the next phase.

---

## Phase 4: Saved reviews

### Overview

Build mockup 03 and finish the page around the result from mockup 04.

### Changes Required:

#### 1. List

**File**: `frontend/src/pages/ReviewsPage.tsx`

**Intent**: Match the table in the mockup with real data.

**Contract**:

- Four columns in one card: linked identifier with a decorative document icon, mono date, large score with a small "/ 100", and a status pill.
- The order, links, header scopes and focus after a deletion stay the same. The score cell reads `85 / 100`.
- Loading, empty, error and "The review was deleted." messages keep their text and roles, and stay readable over the gradient.
- On phones, sizes shrink and the icon may be hidden. If the table is still too wide, it scrolls inside its card, never the page.

#### 2. Review page

**Files**: `frontend/src/pages/SavedReviewPage.tsx`, `frontend/src/features/review/ReviewStatusSelect.tsx`, `frontend/src/features/review/LoadError.tsx`

**Intent**: Match the top of mockup 04.

**Contract**:

- Back link with an arrow, large identifier and mono date on the left. The status select is on the right on desktop and below on phones.
- "Review status", the select, its saving message and its error share one solid surface. The native select, its options and its focus handling stay.
- The page passes the hidden-heading option to `ReviewResult`.
- "Review not found" and loading errors use the same style.

#### 3. Delete dialog

**File**: `frontend/src/features/review/DeleteReview.tsx`

**Intent**: Fit the button and dialog to the dark theme.

**Contract**: Styles only. "Delete review" stays below the breakdown. Text, focus handling and the busy state do not change.

#### 4. Test update

**File**: `frontend/src/pages/SavedReviews.test.tsx`

**Intent**: Record the approved list format.

**Contract**: The expected score cell at line 179 changes from `85` to `85 / 100`. No other expectation changes.

### Success Criteria:

#### Automated Verification:

- All frontend tests pass, with only the list score expectation changed: `npm test`
- Lint passes: `npm run lint`
- Build passes: `npm run build`
- Screenshots of all list, opened review and dialog states pass at their sizes

#### Manual Verification:

- The list and the opened review at 1536 × 1024 closely match `03-saved-reviews.png` and `04-review-detail.png`
- Changing the status shows its saving and saved messages clearly
- Deleting a review with the keyboard works, and focus moves to the list heading

**Implementation Note**: Pause here for manual confirmation before proceeding to the next phase.

---

## Phase 5: Visual verification

### Overview

Check the finished screens in a real browser, fix what fails, and record the results.

### Changes Required:

#### 1. Full check and fixes

**Files**: any frontend file from Phases 1 to 4, for fixes within this plan only

**Intent**: Prove the look and accessibility on rendered pages, not from calculated colors.

**Contract**:

- **Mockups:** compare the four main screens side by side at 1536 × 1024.
- **Contrast:** measure text, icons, control borders and focus on the rendered page, including hover and error states. For text on the gradient, use the brightest pixel behind it, at every checked width.
- **Keyboard:** go through all screens and the dialog, including busy buttons.
- **Zoom:** use Chrome's own 200% page zoom, not a smaller window.
- **Reduced motion:** the spinner stands still.

#### 2. Record

**Files**: `context/changes/visual-identity/visual-check/README.md`, `context/changes/visual-identity/screenshots/`

**Intent**: Keep the evidence short and honest.

**Contract**: The README lists final colors, measured contrast, results, accepted differences and remaining gaps. It says which results were observed and which were simulated. Only eight images are stored: the four main screens at 1536 × 1024 and 390 × 844. All others stay in a temporary folder.

### Success Criteria:

#### Automated Verification:

- All frontend tests pass: `npm test`
- Lint passes: `npm run lint`
- Build passes: `npm run build`
- The full screenshot run passes for every state and size
- Measured contrast meets 4.5:1 for normal text and 3:1 for large text, control borders and focus
- No change in `backend/`, `frontend/src/lib/api.ts` or the previous change's folder, and only the two approved fonts are added to `package.json`
- `src/features` and `src/pages` contain no hex values, palette classes or arbitrary color values

#### Manual Verification:

- All four screens are accepted against the mockups
- Keyboard, 200% zoom and reduced motion checks pass on all screens
- The README states the results and remaining gaps correctly

**Implementation Note**: After this phase, run `/10x-impl-review visual-identity`.

---

## Testing Strategy

### Unit Tests:

- Existing tests protect text, roles, focus, privacy and account handling. They should pass with one approved edit.
- New tests cover only the ring at 0 and 100 and the hidden heading. Styles are checked in the browser.

### Integration Tests:

- The screenshot script opens each state in Chrome with a fake API. It is evidence for this change, not part of CI.

### Manual Testing Steps:

1. Open each main screen beside its mockup at 1536 × 1024.
2. Submit the example story, check the running state, then the result.
3. Fail a save, then retry it.
4. Open a saved review, change its status, then delete it with the keyboard only.
5. Repeat the main screens at 390 and 360 px.

If Windows blocks Oxlint, run lint with the Docker command in `README.md`.

## Performance Considerations

The two fonts add downloads. Load only the needed weight of Google Sans, and let the browser fetch it only where it is used. The gradient is plain CSS without an image or blur filter.

## Migration Notes

No data changes. The change can be undone by reverting its commits. Browsers may show the old favicon until their cache refreshes.

## References

- Research: `context/changes/visual-identity/research.md`
- Design brief and mockups: `frontend/design/BRIEF.md`, `frontend/design/*.png`
- Previous visual change: `context/changes/new-review-ui-polish/plan.md`
- [Google's button guidelines](https://developers.google.com/identity/branding-guidelines), read on 2026-12-31

## Manual Verification Results

Recorded on 2027-01-02. The user tested with the real frontend, backend and PostgreSQL, and with simulated Google sign-in and AI. The user accepted the MVP and the visual identity. Checks that did not pass stay unchecked below.

- **Passed:** 2.5, 2.7, 3.6, 3.7, 3.9, 4.5 and 5.8.
- **Partially verified:** 4.6. Changing the status worked, but the clarity of its messages was not confirmed.
- **Skipped, residual risk accepted:** 4.7. Deletion worked, but the keyboard path and the focus afterwards were not checked by hand.
- **Skipped, residual risk accepted:** 2.6, 2.8, 3.8, 5.9 and 5.10.

Details and the automated evidence are in `visual-check/README.md`.

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Foundation

#### Automated

- [x] 1.1 Existing frontend tests pass without edits: `npm test` — 345759e
- [x] 1.2 Lint passes: `npm run lint` — 345759e
- [x] 1.3 Build passes: `npm run build` — 345759e
- [x] 1.4 The built files load no font, image or style from another site — 345759e
- [x] 1.5 The screenshot script runs all states without unexpected requests or console errors — 345759e

#### Manual

- [x] 1.6 The background at 1536 × 1024 resembles the mockups and the upper left stays dark — 345759e
- [x] 1.7 The logo matches the mockups and the favicon is recognizable in a browser tab — 345759e

### Phase 2: Header and sign-in

#### Automated

- [x] 2.1 Existing frontend tests pass without edits: `npm test` — d79c358
- [x] 2.2 Lint passes: `npm run lint` — d79c358
- [x] 2.3 Build passes: `npm run build` — d79c358
- [x] 2.4 `sign-in`, `sign-in-error` and `not-found` screenshots pass at all their sizes — d79c358

#### Manual

- [x] 2.5 Sign-in at 1536 × 1024 closely matches `01-sign-in.png`, and the header matches the other three mockups
- [ ] 2.6 The two-row header works at 390, 375 and 360 px, also with a long email
- [x] 2.7 The Google button follows Google's published rules
- [ ] 2.8 Tab moves through the header in a logical order, and the focus ring is always visible

### Phase 3: New review and result

#### Automated

- [x] 3.1 Existing frontend tests pass without edits, and the new tests pass: `npm test` — 7acfc3c
- [x] 3.2 Lint passes: `npm run lint` — 7acfc3c
- [x] 3.3 Build passes: `npm run build` — 7acfc3c
- [x] 3.4 Screenshots of all New review states pass, and the empty form fits at 1280 × 800 — 7acfc3c
- [x] 3.5 The breakdown table fits at 390, 375 and 360 px — 7acfc3c

#### Manual

- [x] 3.6 New review at 1536 × 1024 closely matches `02-new-review.png`
- [x] 3.7 The score is the first thing noticed, and scores 0 and 100 look right
- [ ] 3.8 High, Medium and Low are clear from their text labels, also in greyscale
- [x] 3.9 Running, error, saved and not-saved states are easy to tell apart, and retrying a failed save works

### Phase 4: Saved reviews

#### Automated

- [x] 4.1 All frontend tests pass, with only the list score expectation changed: `npm test` — a17adc2
- [x] 4.2 Lint passes: `npm run lint` — a17adc2
- [x] 4.3 Build passes: `npm run build` — a17adc2
- [x] 4.4 Screenshots of all list, opened review and dialog states pass at their sizes — a17adc2

#### Manual

- [x] 4.5 The list and the opened review at 1536 × 1024 closely match `03-saved-reviews.png` and `04-review-detail.png`
- [ ] 4.6 Changing the status shows its saving and saved messages clearly
- [ ] 4.7 Deleting a review with the keyboard works, and focus moves to the list heading

### Phase 5: Visual verification

#### Automated

- [x] 5.1 All frontend tests pass: `npm test` — dbbb2ea
- [x] 5.2 Lint passes: `npm run lint` — dbbb2ea
- [x] 5.3 Build passes: `npm run build` — dbbb2ea
- [x] 5.4 The full screenshot run passes for every state and size — dbbb2ea
- [x] 5.5 Measured contrast meets 4.5:1 for normal text and 3:1 for large text, control borders and focus — dbbb2ea
- [x] 5.6 No change in `backend/`, `frontend/src/lib/api.ts` or the previous change's folder, and only the two approved fonts are added to `package.json` — dbbb2ea
- [x] 5.7 `src/features` and `src/pages` contain no hex values, palette classes or arbitrary color values — dbbb2ea

#### Manual

- [x] 5.8 All four screens are accepted against the mockups
- [ ] 5.9 Keyboard, 200% zoom and reduced motion checks pass on all screens
- [ ] 5.10 The README states the results and remaining gaps correctly
