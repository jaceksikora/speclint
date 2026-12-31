<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: Saved Review History

- **Plan**: context/changes/saved-review-history/plan.md
- **Scope**: Full plan (5 of 5 phases)
- **Reviewed phases**: 1, 2, 3, 4, 5
- **Commits**: 5d66ba6..5e2b0e0
- **Date**: 2026-12-31
- **Verdict**: NEEDS ATTENTION
- **Findings**: 0 critical, 3 warnings, 4 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | PASS |
| Scope Discipline | PASS |
| Safety & Quality | WARNING |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | WARNING |

## Checks run on 2026-12-31

| Check | Result |
|---|---|
| Backend: `mvnw.cmd verify` | Pass, 276 tests, none skipped |
| Frontend: `npm run lint` | Pass |
| Frontend: `npm test` | Pass, 87 tests |
| Frontend: `npm run build` | Pass |
| `docker build .` | Pass. The container was not started |

Manual checks:

- 4.10 and 5.12 are marked done. The only evidence is the commit message of 5e2b0e0.
- 5.10 and 5.11 are pending. The same steps are recorded as passed with simulated users, and the user accepted the residual risk. This review did not repeat that run.
- 5.13 is pending until an approved deployment. S-03 is not done until the pending checks are closed.

## Triage, 2026-12-31

- **Fixed:** F1, F2, F3, F4, F7
- **Accepted as known limits:** F5, F6

The verdict and the checks above describe the code before triage.

## Findings

### F1 — Invisible characters bypass the privacy check

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: backend/src/main/java/com/speclint/review/PrivacyCheck.java (`normalize`)
- **Detail**: Characters such as a soft hyphen or zero-width space, common in text pasted from Word or web pages, split a word in two. If the story contains one inside a word, a copied passage with that word doesn't match and is saved. A probe on a copy of the class returned CLEAR for a 10-word copy, a 4-word quotation, an email address and a phone number. The same copy without the character returned COPIED_TEXT.
- **Fix**: Remove `\p{Cf}` characters in `normalize`, and add tests with one in the story and one in the finding.
- **Decision**: FIXED

### F2 — Opening a review needs two database connections at once

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: backend/src/main/java/com/speclint/review/ReviewStore.java (`find`)
- **Detail**: `find` runs the `rules` query inside the row mapper, while the first query still holds its connection. There is no transaction, so the second query takes another one. The pool size isn't configured (Hikari's default is 10). About ten simultaneous opens or save retries could block each other for 5 seconds and then fail. This is unlikely with 1-10 users.
- **Fix**: Add `@Transactional(readOnly = true)` to `find`, so both queries share one connection.
- **Decision**: FIXED

### F3 — The connection limit test can't notice a missing setting

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Success Criteria
- **Location**: backend/src/test/java/com/speclint/review/ReviewTests.java:591 and :616
- **Detail**: `keepsTheResultWhenTheDatabaseIsUnreachable` resets the shared pool to a hard-coded 5000. It runs before `aSaveGivesUpQuickly`, which expects 5000 (confirmed in the test report). If the setting were removed from `application.yaml`, criterion 2.13 would still pass in a full run. The setting itself is correct today.
- **Fix**: Remember the original timeout before changing it, and restore that value in the `finally` block.
- **Decision**: FIXED

### F4 — Backticks and «…» are not treated as quotation marks

- **Severity**: 🔍 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: backend/src/main/java/com/speclint/review/PrivacyCheck.java (`normalize`)
- **Detail**: AI models often quote with backticks. A 4 to 7 word story passage quoted that way is saved. The plan lists only straight and curly quotes, so this is a gap in the plan, not drift. The 8-word rule still applies.
- **Fix**: Map backticks and guillemets to `"` in `normalize`, and add tests.
- **Decision**: FIXED

### F5 — A spaced phone number is missed next to other digits

- **Severity**: 🔍 OBSERVATION
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: backend/src/main/java/com/speclint/review/PrivacyCheck.java (`hasPhoneNumber`)
- **Detail**: `600 700 800 600 700 801` counts as one number with 18 digits, which is over the limit of 15. Its parts have only 3 digits each, so the result is saved. `31.12.2026 600 700 800` has the same problem. The existing test covers two numbers in a row only without inner spaces.
- **Fix A ⭐ Recommended**: Accept it and record it as a known limit in the plan.
  - Strength: No new false alarms, and the 9 to 15 digit rule stays simple.
  - Tradeoff: A rare phone number could be saved.
  - Confidence: MEDIUM — the AI would have to write two such numbers with only a space between them.
  - Blind spot: No real AI output was checked for this.
- **Fix B**: Inside a run of more than 15 digits, also check neighbouring groups for 9 to 15 digits.
  - Strength: Closes the gap for both examples.
  - Tradeoff: `1234 5678 9012 3456` would be blocked, although a current test expects it to pass.
  - Confidence: HIGH — the change stays within one method.
  - Blind spot: The number of extra false alarms is unknown.
- **Decision**: ACCEPTED via Fix A (known limit recorded in plan.md)

### F6 — A harmless result can be blocked as copied text

- **Severity**: 🔍 OBSERVATION
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: backend/src/main/java/com/speclint/review/PrivacyCheck.java (`quotations`)
- **Detail**: In `The term 'office' is vague; say how to print monthly invoices for the clerks' use.`, the quotation is taken to run from `'office` to the apostrophe in `clerks'`. Four story words inside it then block the save. The user must spend another analysis to get a saved review.
- **Fix A ⭐ Recommended**: Accept it and record it as a known limit in the plan.
  - Strength: The code chooses the last possible end on purpose, so it doesn't miss copied text.
  - Tradeoff: A user occasionally loses one of 20 daily analyses.
  - Confidence: HIGH — blocking too much is the safer mistake for a privacy check.
  - Blind spot: How often it happens with real AI output is unknown.
- **Fix B**: End the quotation at the first closing quote that doesn't follow an "s".
  - Strength: Fixes this example.
  - Tradeoff: Quotations with an inner apostrophe after another letter could be cut short and missed.
  - Confidence: MEDIUM — natural text has many exceptions.
  - Blind spot: Not tested against the existing quotation cases.
- **Decision**: ACCEPTED via Fix A (known limit recorded in plan.md)

### F7 — A failed save can enter memory after sign-out

- **Severity**: 🔍 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: backend/src/main/java/com/speclint/review/SavedReviewService.java (`save`); README.md, "Saved reviews"
- **Detail**: If a user signs out while an analysis is running and its save then fails, the result stays in memory for up to 30 minutes. The README says that signing out removes it. The result contains no story, has passed the privacy check, and only the same user could retry it.
- **Fix**: State the exception in the README. Tracking sign-out times would add more code than this risk justifies.
- **Decision**: FIXED
