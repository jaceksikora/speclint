<!-- PLAN-REVIEW-REPORT -->
# Plan Review: Review Screen State Consistency

- **Plan**: `context/changes/testing-critical-journeys-and-screen-state/plan.md`
- **Mode**: Deep
- **Date**: 2026-12-30
- **Verdict**: SOUND
- **Findings**: 0 critical, 1 warning, 2 observations. All fixed in the plan.

## Verdicts

These describe the plan before the fixes.

| Dimension | Verdict |
|---|---|
| End-State Alignment | WARNING |
| Lean Execution | PASS |
| Architectural Fitness | PASS |
| Blind Spots | WARNING |
| Plan Completeness | PASS |

## Grounding

12/12 paths, symbols, brief and plan, Progress and phases: all consistent.

The frontend changes and tests were prototyped in a throwaway copy with simulated responses. The backend design was checked only by reading the code. The same assistant session wrote and reviewed the plan, without a separate review agent, so this is not an independent review.

## Findings

### F1 — The account message survives sign-out

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: End-State Alignment
- **Location**: Phase 3, change 5
- **Detail**: The plan said the message disappears on sign-out. In the prototype it stayed on the sign-in page, because React keeps the state of `SessionRoute` between the two route groups. No planned test covered this.
- **Fix**: Give the two `SessionRoute` elements different keys and add a sign-out test.
- **Decision**: FIXED. Passed in the prototype.

### F2 — Old text can stay if the same user comes back

- **Severity**: 🔵 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Blind Spots
- **Location**: Phase 3, change 5
- **Detail**: If the user switches back before a very fast user check, the form stays, while the message says that the text was cleared.
- **Fix**: The form also clears its own text on `ACCOUNT_CHANGED`. Add a test.
- **Decision**: FIXED. Passed in the prototype.

### F3 — A 403 during a switch clears the form without a message

- **Severity**: 🔵 OBSERVATION
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Blind Spots
- **Location**: Phase 3, changes 4 and 5
- **Detail**: During a switch, the CSRF check can return 403 before the account check runs. The page then showed an empty form for the new user without saying that the review was not submitted. The timing was not reproduced in a real browser.
- **Fix**: After a 401 or 403, compare the account that the user check returns, and show the same message if it differs. Add a test.
- **Decision**: FIXED. Passed in the prototype.
