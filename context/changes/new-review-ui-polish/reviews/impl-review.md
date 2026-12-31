<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: New Review UI Polish

- **Plan**: context/changes/new-review-ui-polish/plan.md
- **Scope**: Full plan
- **Reviewed phases**: 1, 2, 3, 4
- **Date**: 2026-12-31
- **Verdict**: NEEDS ATTENTION
- **Findings**: 0 critical, 2 warnings, 2 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | WARNING |
| Scope Discipline | PASS |
| Safety & Quality | WARNING |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | WARNING |

## Checks run

- `npm test`: 105 of 105 passed. `npm run lint` and `npm run build`: passed.
- Search of `src/features` and `src/pages`: no hex, `oklch`, palette or arbitrary-value classes.
- `git diff 57db67d`: no change to `backend/`, package files, `src/lib/api.ts` or existing test files.
- `capture.mjs after`, written to a temporary folder: 18 of 18 passed and the breakdown table fits. 17 images are byte-identical to the committed set. `running-mobile` differs in bytes; the cause was not investigated.
- Not repeated: the rendered contrast measurements, 200% zoom, keyboard pass and spinner movement. These rely on the record in `visual-check/README.md`.

## Findings

### F1 — "There is no score" was removed from every review error

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Plan Adherence
- **Location**: frontend/src/features/review/ReviewForm.tsx:117
- **Detail**: Phase 3 §2 says errors keep "the current text". The old line was "There is no score. Your text is still here." and is now "Your text is still here." The commit explains this as avoiding repetition after an unusable result, but only the `INVALID_ANALYSIS` message says "so there is no score". Timeouts, usage limits, an unavailable AI service, network failures and other errors no longer say it. No score is displayed after an error, so the PRD rule still holds. The plan does not record the change.
- **Fix A ⭐ Recommended**: Restore the original sentence.
  - Strength: Matches the plan, and every failed review says plainly that there is no score.
  - Tradeoff: The unusable-result error says it twice, as it did before. The two `error` "after" screenshots and their README notes need updating.
  - Confidence: HIGH — a one-line text change.
  - Blind spot: None significant.
- **Fix B**: Keep the shorter text and record the decision in the plan.
  - Strength: No code change and no repetition.
  - Tradeoff: Most errors leave the missing score unstated.
  - Confidence: MEDIUM — depends on whether users need the explicit sentence.
  - Blind spot: Not tested with users.
- **Decision**: FIXED (Fix A)

### F2 — The save box omits two cases that remove the result

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: frontend/src/features/review/SaveStatus.tsx:62-65
- **Detail**: "This result stays here until you edit the story, run a new review, sign out, or reload or close the page" reads as a complete list. The result also disappears when the session ends or the account changes, and when the saved review is deleted (`ReviewForm.tsx`, `resultDeleted` effect). Session end matters most for an unsaved result, because the same box offers 30 minutes of save attempts. The clearing itself is correct. The wording matches the plan exactly, so this is a flaw in the plan.
- **Fix**: Say "sign out or your session ends", and for a saved result also "delete the saved review". Update the wording in the plan.
  - Strength: The text matches what the page does, which was the purpose of the original correction.
  - Tradeoff: A longer sentence. The result screenshots need retaking.
  - Confidence: HIGH — both clearing paths were traced in the code.
  - Blind spot: An account change is still not named separately.
- **Decision**: FIXED

### F3 — The focus ring fades while a button is busy

- **Severity**: 🔍 OBSERVATION
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: frontend/src/components/ui/button.tsx:7
- **Detail**: `aria-disabled:opacity-50` also fades the outline. Focus deliberately stays on this button during a review, for up to 60 seconds. The faded ring is about 2.3:1 on white (calculated, not measured), below the plan's 3:1 for focus indicators. The contrast table does not list this case. The plan exempts inactive buttons, and the old look had the same fade, so this is not a regression.
- **Fix**: Fade the button's colors instead of the whole element, so the ring keeps full strength.
  - Strength: Keyboard users can still see where focus is during the wait.
  - Tradeoff: Each variant used with `aria-disabled` needs its own faded colors.
  - Confidence: MEDIUM — the approach is simple but has not been tried in every variant.
  - Blind spot: Not measured in the browser.
- **Decision**: FIXED

### F4 — The greyscale check is ticked, but the record qualifies it

- **Severity**: 🔍 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Success Criteria
- **Location**: context/changes/new-review-ui-polish/plan.md, Progress 2.5
- **Detail**: Step 2.5 says the three severities are easy to tell apart, also in greyscale. `visual-check/README.md` says the High and Low badges look similar in greyscale and only the text label separates them. The labels meet the project rule of text alongside color.
- **Fix**: Add a short note under Phase 2 of the plan that text labels separate High and Low in greyscale, and that this is accepted.
- **Decision**: FIXED

## Triage

Completed on 2026-12-31. All four findings are fixed.

- After the fixes, `npm test` (105 of 105), `npm run lint`, `npm run build` and `capture.mjs after` (18 of 18) passed.
- The eight "after" images affected by F1, F2 and F3 were retaken and `visual-check/README.md` was updated.
- F3: checked in Chrome on the busy "Reviewing…", "Saving…" and "Deleting…" buttons. The focus ring is the full `#4f46e5`, at rest and on hover.
