<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: Delete a Saved Review Implementation Plan

- **Plan**: context/changes/delete-saved-review/plan.md
- **Scope**: Full plan (commits 9a83bcd and 09b6cb1)
- **Reviewed phases**: 1, 2
- **Date**: 2026-12-31
- **Verdict**: APPROVED
- **Findings**: 0 critical, 1 warning, 4 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | PASS |
| Scope Discipline | PASS |
| Safety & Quality | WARNING |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | PASS |

## Success criteria evidence

- Backend `verify`: 287 tests passed, including the 82 focused ones. Rerun for this review.
- Frontend: 103 tests, build and lint (in Docker) passed. Rerun for this review.
- Break-checks 1.3, 1.4 and 2.5 went red during implementation. They were not repeated, because the code has not changed since.
- Manual checks 2.6 to 2.9: confirmed by the user on 2026-12-31.

F1 to F4 were found by reading the code. They were not reproduced in a running application.

## Findings

### F1 — A review reopened during its deletion stays visible

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: frontend/src/pages/SavedReviewPage.tsx (unmount cleanup), frontend/src/features/review/savedReviews.ts (`useDeleteReview`)
- **Detail**: The user confirms, presses Back while the deletion is slow, and opens the same review again. The deletion then succeeds, but the hook skips the review because a page uses it, and the new page doesn't know about the deletion. The deleted findings stay on screen, and in browser memory for up to 5 minutes after the user leaves. Nothing is wrong on the server.
- **Fix**: Let the opened page check `useDeletedReviews`. If its review is listed, it shows "Review not found", and it forgets the review when it closes. Add a test that reopens the review while the deletion is held.
  - Strength: Reuses the hook that already hides the result on New review.
  - Tradeoff: The page must still go straight to the list after a normal deletion, without a flash of "Review not found".
  - Confidence: HIGH — two reviewers traced it independently.
  - Blind spot: Not reproduced in a browser.
- **Decision**: FIXED

### F2 — Cancelling after a lost answer shows a deleted review as intact

- **Severity**: 👁️ OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: frontend/src/features/review/savedReviews.ts (`useDeleteReview`)
- **Detail**: If the server deletes the review but its answer is lost, the user sees an error. After Cancel, the page shows the review as before, because nothing loads it again. Saves and new reviews already refresh the list after every attempt for this reason.
- **Fix**: After a failed deletion, invalidate the user's saved reviews. The open dialog already hides load errors, so a retry still works. The result on New review would stay.
- **Decision**: FIXED

### F3 — Opening a review during its deletion can show a score without findings

- **Severity**: 👁️ OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: backend/src/main/java/com/speclint/review/ReviewStore.java (`find`)
- **Detail**: `find` runs two queries, and each sees the database at its own moment. If a deletion commits between them, the answer has a score but no rules or findings. The window is very small and nothing wrong is stored.
- **Fix**: Read with `isolation = Isolation.REPEATABLE_READ`, so both queries see the same moment.
- **Decision**: FIXED

### F4 — Screen readers may not announce the deletion message

- **Severity**: 👁️ OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: frontend/src/pages/ReviewsPage.tsx
- **Detail**: The message is already there when the list appears, and many screen readers announce only later changes. Focus goes to the heading, so only the heading may be read. Not tested with a screen reader.
- **Fix**: Connect the message to the focused heading with `aria-describedby`.
- **Decision**: FIXED

### F5 — The plan doesn't record which requests a deletion cancels

- **Severity**: 👁️ OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Plan Adherence
- **Location**: context/changes/delete-saved-review/plan.md ("Late answers")
- **Detail**: The plan cancels all of the user's review requests. The code cancels only the list request, because cancelling another review's first load would leave that page loading forever. The code is right, and the plan is out of date.
- **Fix**: Add a short note to the plan.
- **Decision**: FIXED

## Checked and dismissed

- One reviewer suspected that the "older list answer" test can't fail. It went red during implementation when `cancelQueries` was removed.
