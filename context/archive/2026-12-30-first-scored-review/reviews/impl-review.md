<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: First Scored Review

- **Plan**: context/changes/first-scored-review/plan.md
- **Scope**: All four phases. The Phase 4 release steps (4.8-4.15) were reviewed after deployment; see the end of this report
- **Reviewed phases**: 1, 2, 3, 4
- **Commits**: dd37ef2, c753c7c, 9beb1c5, 3ad37e4, e8fb61f, 3ab95c5
- **Date**: 2026-12-30
- **Verdict**: NEEDS ATTENTION
- **After triage**: seven findings fixed, F7 deferred to S-03 and S-04. Nothing is left open.
- **Findings**: 0 critical, 4 warnings, 4 observations (F6 raised to a warning during triage)

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | WARNING |
| Scope Discipline | PASS |
| Safety & Quality | WARNING |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | WARNING |

Checks run on 2026-12-30: `mvnw verify` passed (147 tests, in a scratch copy), `npm test` passed (28 tests), and lint and the frontend build passed. No class in `com.speclint.review` is public. All rule definitions, severities and the precedence match the PRD.

Checks after the fixes, same day: `mvnw verify` passed (152 tests, in a scratch copy), `npm test` passed (29 tests), and lint, type check and frontend build passed. The new regression tests for F1, F2, F4 and F6 failed before their fixes. No paid calls were made. The verdicts above describe the code before the fixes.

## Findings

### F1 — One click can send two paid requests

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Plan Adherence
- **Location**: backend/src/main/java/com/speclint/review/StoryAnalyzer.java:75, backend/src/main/resources/application.yaml (`max-retries: 0`)
- **Detail**: The plan says one analysis is one paid call. `max-retries: 0` turns off only the SDK's retries. The HTTP library underneath, OkHttp, has its own. Reproduced against the fake server: a reused connection dropped before the answer, and a 503 with `Retry-After: 0`, each sent the request twice. Only one use is counted, so the daily limits undercount. Prepaid credit still caps the total cost.
- **Fix**: Mark the request body as single-use through Spring AI's HTTP client customizer, and add one regression test for each of the two cases.
  - Strength: Blocks both cases at the source and keeps the current error handling.
  - Tradeoff: A small extra class. A dropped connection then shows an error and needs a manual retry, as the plan intends.
  - Confidence: MEDIUM — the problem is reproduced, but the fix hasn't been tried yet.
  - Blind spot: How often real connections drop this way.
- **Decision**: FIXED. `SingleRequestCustomizer` marks the request body as single-use. One regression test covers each case.

### F2 — `ANTHROPIC_LOG` can write stories to the logs

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: backend/src/main/resources/application.yaml (`logging.level`)
- **Detail**: If this environment variable is set to `debug`, the Anthropic library prints stories and answers directly to the error output and ignores our log settings. Reproduced against the fake server. The variable isn't set in this local environment. `research.md:160` warns against it, but the code and README don't.
- **Fix**: Treat analysis as unavailable while `ANTHROPIC_LOG` is set, and document it in the README.
- **Decision**: FIXED. Analysis is off while `ANTHROPIC_LOG` has any value, with a warning at startup and a README note. One regression test.

### F3 — Three ticked criteria are only partly proven

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Success Criteria
- **Location**: ReviewTests.java:272, StoryAnalyzerTests.java:91 and :232
- **Detail**: The code is correct today, but these tests could miss a later mistake. 3.8: the second user's review may start after the first has finished. 2.2: the test checks only two rule headings in the prompt, not the safety instructions or precedence. 2.7: a completely missing key isn't tested, only empty and placeholder values.
- **Fix**: Tighten these three tests. No new test areas.
- **Decision**: FIXED. The second user now finishes while the first review is still running. The test compares the whole system prompt and checks its key instructions. The missing-key case uses the default from the settings file.

### F4 — A story can stay visible after switching accounts

- **Severity**: 🔵 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: frontend/src/pages/HomePage.tsx:26
- **Detail**: With two tabs in one browser, signing out and in as someone else in tab B leaves the first user's story in tab A, under the new user's email.
- **Fix**: Tie the form to the signed-in user, so it resets when the user changes (one line).
- **Decision**: FIXED. The form resets when the signed-in user changes. One regression test.

### F5 — Screen readers may miss the progress message

- **Severity**: 🔵 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: frontend/src/features/review/ReviewForm.tsx:85
- **Detail**: The status area is hidden while empty, so screen readers may not announce the first message in it.
- **Fix**: Keep the area present when empty (remove `empty:hidden`).
- **Decision**: FIXED. The status area stays present when empty. No automated test, because it depends on CSS and screen reader behavior.

### F6 — Very large requests are read into memory before the length check

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: backend/src/main/java/com/speclint/review/ReviewController.java:50
- **Detail**: No request size limit is set, so a signed-in user could send tens of megabytes and might exhaust the 512 MB container.
- **Access check**: Access is **not** restricted to approved test users. Google lets anyone sign in to a Testing app that requests only `openid`, `email` and `profile`, which is all SpecLint requests ([support page](https://support.google.com/cloud/answer/15549945?hl=en), [developer guide](https://developers.google.com/identity/protocols/oauth2/production-readiness/overview)). SpecLint has no list of allowed users either. This comes from Google's documentation; signing in with an unlisted account hasn't been tried (postponed S-01 check 3.8).
- **Fix**: Limit JSON requests in `application.yaml`: `spring.jackson.factory.constraints.read.max-string-length: 20000` and `max-document-length: 65536`, with focused regression tests.
  - Strength: Settings only, no new class. In a scratch copy, reading a 100,000-character story stopped after about 32,000 bytes with `INVALID_REQUEST`. Stories of 5,000 characters still worked, even with every character escaped, and 5,001 still gave `STORY_TOO_LONG`.
  - Tradeoff: Applies to every JSON request the app reads. This is the only endpoint that reads JSON today.
  - Confidence: HIGH — tried with the existing endpoint tests.
  - Blind spot: Tried with simulated requests, not through the running server.
- **Decision**: FIXED. One test shows that oversized requests are rejected and use no allowance. Another shows that 5,000-character stories still fit: Chinese text, emoji, and the largest valid request, about 30,000 bytes with every character escaped.

### F7 — Unsaved text or results can disappear without explanation

- **Severity**: 🔵 OBSERVATION
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: frontend/src/features/review/ReviewForm.tsx:26, frontend/src/features/auth/SessionRoute.tsx:31
- **Detail**: When a session expires, the user goes to sign-in and the text is lost without a message. A new review removes the previous result, even if the new one fails. After editing the text, the old score stays without a note that it belongs to the earlier text.
- **Fix**: Handle these with saving in S-03 and revised versions in S-04.
  - Strength: Those slices change this behavior anyway.
  - Tradeoff: The rough edges stay until then.
  - Confidence: HIGH — nothing saved can be lost, because S-02 saves nothing.
  - Blind spot: None significant.
- **Decision**: DEFERRED to S-03 (saving) and S-04 (revised versions), as the user decided.

### F8 — Small mismatches in the plan and test data

- **Severity**: 🔵 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Plan Adherence
- **Location**: context/changes/first-scored-review/plan.md (Phase 1), frontend/src/features/review/ReviewForm.test.tsx:34
- **Detail**: The plan's validation list lacks the two rules added at the user's request in c753c7c and 3ad37e4. A frontend test uses a wrong title and severity for SPEC-008.
- **Fix**: Add the two rules to the plan and correct the test data.
- **Decision**: FIXED. Both validation rules are in the plan, and the test data matches the PRD.

## Phase 4 release review

Date: 2026-12-30. Production commit: `7f68736`. **Verdict: PASS**, with three observations that don't block closing the change.

| Plan requirement | Evidence | Result |
|---|---|---|
| At most 20 paid calls, results recorded | 8 calls, about $0.009, in `live-check.md` | PASS |
| Prepaid credit, auto-reload off, key set by the user | Confirmed by the user. The key is on Railway, and `ANTHROPIC_LOG` isn't | PASS |
| Push only after approval | Approved by the user before the push | PASS |
| CI passes before deployment | Last job passed at 13:16:21 UTC, and the build started at 13:16:30 | PASS |
| Migration V3 | Applied without errors on PostgreSQL 18.7 | PASS |
| Railway reaches Anthropic | Two real reviews, 8.5 s and 7.0 s | PASS |
| Memory below 512 MB | 462-473 MB after the reviews | PASS, with little to spare |
| No story text in the logs | No marker in the app or HTTP logs, and no story text in any app line | PASS |
| README covers the variable, limits and switching off | Checked | PASS |

### Observations

- **R1: the README overstates who is kept out.** It says to add each person who needs to sign in as a test user. F6 found that Google doesn't enforce this for the scopes SpecLint uses. Correct the README with the next change. OPEN.
- **R2: the Claude API key isn't sealed on Railway.** `infrastructure.md` recommends sealing it, but the CLI can still read it. The user can seal it in the dashboard. Check the Google client secret too. OPEN.
- **R3: some manual testing steps have no recorded result.** These are going offline, reloading, and pressing Back after sign-out. Automated tests cover the offline case and clearing the story on sign-out. Reloading and Back have no test of their own. They aren't acceptance criteria. OPEN.

The 512 MB limit is an open risk in `infrastructure.md` and roadmap question 8.
