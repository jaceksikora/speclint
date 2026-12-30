<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: Review Screen State Consistency

- **Plan**: context/changes/testing-critical-journeys-and-screen-state/plan.md
- **Scope**: Full plan. Code in `310c2ea..2531fae`, cookbook in `27e7039`
- **Reviewed phases**: 1, 2, 3
- **Date**: 2026-12-30
- **Verdict**: APPROVED
- **Findings**: 0 critical, 0 warnings, 4 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | PASS |
| Scope Discipline | PASS |
| Safety & Quality | PASS |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | WARNING |

**Success criteria:** `mvnw verify` (158 tests), `npm test` (45 tests), lint and build were rerun on `2531fae` and passed. Manual check 3.10 (account switch with two real Google accounts) has not been run. The user deferred it on 2026-12-30, so it is pending, not passed.

**Additions to the plan, both judged sound:** a late refusal doesn't clear a page that already shows another account, and the account-change test covers 401 as well as 403.

**Method:** two independent reviewers read the code. They did not run it.

## Findings

### F1 — A very late refusal can affect a newer review

- **Severity**: 👁️ OBSERVATION
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: frontend/src/features/review/review.ts:63-79
- **Detail**: A late refusal is judged only by account ID. Both cases need a slow refusal and a user who types and submits before it arrives. The server refuses before the AI call, so the answer is normally fast.
  - Message beside the wrong review: the page has already switched to user B and B has submitted. A's refusal then shows "the review was not submitted" beside B's review.
  - New work lost: the accounts change A, B, A. The old refusal then clears A's new text, and the result of any review already running there, which has been counted and paid for.
- **Fix**: Clear the page only if the form that sent the refused review is still shown, and show the message only if no newer review has started. Add a test for each case.
  - Strength: Closes both cases and keeps the message true.
  - Tradeoff: More state to track for a rare race.
  - Confidence: MEDIUM — the cause is confirmed in the code, but the fix has not been tried.
  - Blind spot: How often refusals are slow in production is unknown.
- **Decision**: FIXED — both cases, each with a test that failed before the fix

### F2 — Future saved data is not cleared on every account change

- **Severity**: 👁️ OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: frontend/src/features/auth/session.ts:48-59
- **Detail**: When the regular user check finds a different account, the form is replaced but other cached data is not cleared. The user check is the only cached query today, so nothing leaks. Once S-03 caches saved reviews, a new user could briefly see the previous user's data.
- **Fix**: Add a note to S-03 in the roadmap: put the account ID in the key of every per-user query.
- **Decision**: FIXED — note added to S-03 in the roadmap

### F3 — The user check now needs the database and writes to it

- **Severity**: 👁️ OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: backend/src/main/java/com/speclint/account/CurrentUserController.java:29
- **Detail**: `GET /api/me` calls `findOrCreate`, which rewrites the account row each time. The plan accepted one small query per check. If the database is down, the first page load shows an error with a retry button, and an open page stays as it is. Reviews already needed the database.
- **Fix**: Accept it for the MVP's 1-10 users. If it matters later, read the ID first and insert only when it is missing.
- **Decision**: ACCEPTED — fine for the MVP's 1-10 users

### F4 — Two tests check for absence a little early

- **Severity**: 👁️ OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Success Criteria
- **Location**: frontend/src/features/review/ReviewForm.test.tsx:355, 490
- **Detail**: The session-end test and the account-switch test make negative checks without first waiting for the empty mutation cache. An automatic resend that came late could go unnoticed. Both tests did fail when their protected behaviour was removed.
- **Fix**: Wait for the empty mutation cache before those checks, as the neighbouring tests do.
- **Decision**: FIXED — both tests now wait
