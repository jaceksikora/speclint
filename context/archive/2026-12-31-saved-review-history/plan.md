# Saved Review History Implementation Plan

## Overview

Save each completed review without its story text, so the user can find it, reopen it and set its status. This is roadmap item S-03 (FR-011, FR-012, FR-017). Every operation checks who owns the review and which account the page displays.

## Current State Analysis

- `POST /api/analyses` returns a scored result that is never stored (`ReviewController.java:49-58`). The page always says "Not saved" (`ReviewResult.tsx:29`).
- The database holds only accounts and usage counts (migrations V1 to V3). Data access uses `JdbcClient`, with no JPA entities.
- Nothing checks generated text for copied story text or personal data. The prompt asks the AI not to quote, but that isn't enforced (`AnalysisPrompt.java:56`).
- Reviews already refuse a page that displays another account (`ReviewService.java:47-50`). No other request does.
- When a session ends, the page moves to sign-in without a message, and cached queries stay in memory (`SessionRoute.tsx:35-37`, `session.ts:54-59`).

## Desired End State

- A completed review is saved automatically and appears in the user's list, also after signing out and in again.
- The user can open a saved review and set its status to New, In progress or Completed. The score and findings don't change.
- A result with copied story text or personal data is shown but not saved, with the reason.
- If saving fails, the user can retry for 30 minutes. A retry never calls the AI and never creates a second review.
- No user sees or changes another user's reviews, even after an account switch in another tab.

Verify with the automated tests of each phase and the extended manual check 3.10.

### Key Discoveries:

- After an account switch, an old tab could load the new user's list and show it under the old email. An account ID in the cache key doesn't prevent this, so the server must check the displayed account (`research.md`, section 4).
- The story, result and account are all known after scoring, and the usage reservation is still held (`ReviewService.java:60-70`). Saving there keeps a second submission blocked.
- Spring Security publishes `LogoutSuccessEvent` on sign-out, so review code can react without changing the security setup.
- `/reviews` and `/reviews/<uuid>` already work as page addresses (`SpaWebConfig.java:42-44`).

## What We're NOT Doing

- Deleting reviews (S-07), comparing or adding versions (S-04), dismissing findings (S-06)
- Renaming reviews, notes, search, filters, sorting options or paging
- A status history, or conflict handling for two tabs: the last change wins
- Keeping retry data after a server restart
- Personal data patterns other than email addresses and phone numbers
- Browser end-to-end tests (test plan Phase 4) and the 512 MB check (Phase 5)
- Changes to the prompt, rules, scoring or AI model

## Implementation Approach

Build from the inside out: storage and the privacy check first, then saving, then reading and status, then the screens. Nothing is saved before the privacy check exists and is tested.

New backend code stays in the `review` package. Pure logic has no Spring dependency, like `Scorer`. No new libraries are needed.

Tests cover risks #3, #4, #6 and #7 of `test-plan.md`, at the cheapest layer that gives a real signal. Backend tests reuse the setup of `ReviewTests`, so they share one application context.

Don't push until all phases are done, because a push to `main` deploys.

## Critical Implementation Details

**Order when saving.** Score, check privacy while the story is in memory, then create the review ID and time, then save. Do all of this before the usage reservation is released. The save runs in its own short transaction in a separate bean. Spring ignores `@Transactional` on calls within the same class.

**Time limits.** The connection pool waits 30 seconds by default, which would hold back a finished score during an outage. Set `spring.datasource.hikari.connection-timeout` to 5 seconds and give the save transaction a 5-second timeout. In the worst case, a 60-second analysis, the save (10 seconds) and releasing the reservation (5 seconds) take about 75 seconds. That stays under the 90 seconds for which a second submission is blocked.

**Logging.** A database exception can contain the row, including finding text. On a failed save, log only the review ID and the exception's class name. Catch both `DataAccessException` and `TransactionException`, because neither extends the other.

**Clearing the cache on an account change.** Child pages may already be loading the new user's data. Remove the previous account's data, not everything.

## Phase 1: Storage and Privacy Check

### Overview

Add the tables, the code that writes and reads reviews, and the check that decides whether a result may be saved. Users see no change yet.

### Changes Required:

#### 1. Migration

**File**: `backend/src/main/resources/db/migration/V4__saved_review.sql`

**Intent**: Store reviews so that S-04 can add versions and S-06 can dismiss single findings without moving data. Say in a comment that story text is never stored.

**Contract**: Four new tables. Existing tables don't change.

- `review`: `id UUID` primary key, `user_id` referencing `app_user`, `status` limited to `NEW`, `IN_PROGRESS`, `COMPLETED` with default `NEW`, `created_at`. Index on `user_id, created_at`.
- `review_version`: `id`, `review_id`, `version_number`, `score` limited to 0-100, model, prompt, rule set and scoring versions, `created_at`. Unique on review and number.
- `rule_result`: `version_id`, `rule_id`, `severity`, `status`, `penalty`. Primary key on version and rule.
- `finding`: `id`, `version_id`, `rule_id`, `position`, `explanation`, `recommendation`.

#### 2. Review store

**File**: `backend/src/main/java/com/speclint/review/ReviewStore.java`

**Intent**: Write a complete review in one transaction and read it back for its owner.

**Contract**:

- `save(draft)`: writes version 1 with all rule results and findings, or nothing. If the review ID already exists, it changes nothing and counts as saved.
- `find(accountId, reviewId)`: the review, or empty if it doesn't exist or belongs to someone else. Every query filters by account.
- The draft holds the review ID, account ID, creation time, scored review and four version values. It has no field for the story.
- `find` returns its own read model, `SavedReview`, with the severity and penalty of the stored rows. Only rule titles come from `Rule`. Don't reuse `ScoredReview` here: it has no severity, so a later rule change would alter old reviews.

#### 3. Privacy check

**File**: `backend/src/main/java/com/speclint/review/PrivacyCheck.java`

**Intent**: Apply the PRD rules to the explanation and recommendation of every finding, before anything is stored.

**Contract**: A pure function from story and scored review to one of: clear, `COPIED_TEXT`, `PERSONAL_DATA`. It never returns the matched text.

- Copied text: 8 or more consecutive story words in one field, or 4 or more inside quotation marks. Case, punctuation and extra spaces are ignored.
- A word is a run of letters or digits. An apostrophe inside it stays part of the word, so "don't" is one word. A hyphen splits it, so "e-mail" is two.
- Straight and curly quotes count, single and double. An apostrophe inside a word doesn't open a quotation. Backticks and «…» count too, and invisible characters are ignored (both added after the implementation review).
- Personal data: email addresses, and phone numbers with 9 to 15 digits.
- A phone number may start with `+`. Its digits may be joined only by single spaces, hyphens, dots or brackets. A comma never joins digits, so "5,000" and "100,000,000" don't match.
- ISO dates and times, such as "2026-12-31 14:30", are excluded before looking for phone numbers.
- Accepted limit: another number with 9 to 15 digits and no separators counts as a phone number.
- Accepted limit: a phone number written with separators is missed if only a space, dot or hyphen separates it from other digits and they have more than 15 digits together.
- Accepted limit: after a word in single quotes, a later plural apostrophe, such as in clerks', can make ordinary text count as quoted, so a harmless result isn't saved.

#### 4. Null characters in AI text

**File**: `backend/src/main/java/com/speclint/review/AnalysisParser.java`

**Intent**: PostgreSQL can't store the null character, so such a finding could never be saved. Remove it when reading the AI answer.

**Contract**: `text()` removes the character before its blank check.

#### 5. Tests

**File**: `backend/src/test/java/com/speclint/review/PrivacyCheckTests.java`, `ReviewStoreTests.java`, `AnalysisParserTests.java`; `backend/src/test/java/com/speclint/DatabaseMigrationTests.java`

**Intent**: Prove the limits, the all-or-nothing save and the upgrade.

**Contract**: The migration test applies V1 to V3 in a separate schema, adds an account and a usage row, applies V4 and compares the rows.

### Success Criteria:

#### Automated Verification:

- Privacy tests cover 7 and 8 copied words, 3 and 4 quoted words, case and punctuation, both text fields, emails, phone numbers, and dates and plain numbers that must pass
- A saved review reads back with the same score, rule results, findings and versions, and with status NEW
- A failure while writing findings leaves no rows in any review table
- Saving the same review ID twice leaves one review
- Another account can't read the review through the store
- Existing accounts and usage rows survive the V4 migration
- An AI answer with a null character can be saved
- All backend checks pass: `.\mvnw.cmd verify` in `backend/`
- A review stored with a severity different from `Rule` reads back with the stored severity
- Privacy tests cover "don't" and "e-mail" at the word limits, phone separators, 8, 9, 15 and 16 digits, ISO dates with times, and "100,000,000"

**Implementation Note**: This phase has no manual check. After the automated checks pass, pause for the user's confirmation before the next phase.

---

## Phase 2: Save and Retry

### Overview

Save every completed review. If saving fails, keep the checked result on the server for a limited time, so the user can retry only the save.

### Changes Required:

#### 1. Save after scoring

**File**: `backend/src/main/java/com/speclint/review/ReviewService.java`, `backend/src/main/resources/application.yaml`

**Intent**: Run the privacy check and the save after scoring. The result is returned in every case, because the user has already used an analysis for it.

**Contract**: The completed review also carries a save state: `SAVED` with the review ID, `BLOCKED` with the reason, or `FAILED` with the review ID. A blocked result is not kept anywhere on the server.

The time limits from Critical Implementation Details are set here. The connection limit applies to every database call.

#### 2. Store for failed saves

**File**: `backend/src/main/java/com/speclint/review/PendingSaves.java`, `backend/src/main/java/com/speclint/config/SchedulingConfig.java`, `backend/src/test/resources/config/application.yaml`

**Intent**: Hold results that passed the privacy check but couldn't be written.

**Contract**: In memory only, safe for parallel use, and controlled by the shared `Clock`.

- One result per user, stored under the Google subject. Sign-out can then remove it without a database call. A newer one replaces it.
- At most 20 in total. The oldest is dropped first.
- Not usable after 30 minutes. A scheduled clean-up every minute also removes it from memory.
- Removed after a successful retry and on `LogoutSuccessEvent` for that user.
- Holds the Phase 1 draft, so it can't contain the story.
- `SchedulingConfig` adds `@EnableScheduling`, because the app has no scheduling yet and the clean-up would never run without it. A property, on by default, switches it off in the test configuration, so it doesn't use the mocked clock in the background.

#### 3. Retry endpoint

**File**: `backend/src/main/java/com/speclint/review/SavedReviewController.java`, `ReviewService.java`, `ReviewException.java`, `ReviewExceptionHandler.java`

**Intent**: Let the user retry only the save. The code path has no access to the AI and doesn't use the daily limit.

**Contract**: `POST /api/reviews/{id}/save`, with no body.

- The header `X-Displayed-Account` carries the account ID the page displays. If it is missing or different, the answer is 409 `ACCOUNT_CHANGED`, and nothing else happens. Phase 3 uses the same check.
- Already saved and owned by the user: success without writing.
- Waiting result with this ID for this user: save it. If that fails, answer 503 `SAVE_FAILED` and keep it. The 30 minutes don't start again.
- Any other database failure during the retry, including the account lookup before it, also gives 503 `SAVE_FAILED` and keeps the result. It is logged as described in Critical Implementation Details.
- Anything else, including another user's ID: 404 `SAVE_NOT_AVAILABLE`.
- The exception handler covers the new controller.
- The server message for `ACCOUNT_CHANGED` becomes neutral, because it no longer applies only to submitting: "The signed-in account has changed. Reload the page and try again."

#### 4. Analysis response

**File**: `backend/src/main/java/com/speclint/review/ReviewController.java`

**Intent**: Tell the page whether the review was saved.

**Contract**: The response gains `save` with `state`, `reviewId` (saved or failed) and `reason` (blocked). The HTTP status stays 200.

#### 5. Tests

**File**: `backend/src/test/java/com/speclint/review/ReviewTests.java`, `PendingSavesTests.java`

**Intent**: Prove that story text is never kept and that a retry is safe.

**Contract**: `reset()` also clears the new tables and waiting results. `theStoryLeavesNoTrace` also reads the new tables and waiting results, and includes findings that copy the marked story.

### Success Criteria:

#### Automated Verification:

- A completed review is saved once for the signed-in user, and the response says SAVED
- A blocked result is returned with its score and reason, writes no review rows, can't be retried and leaves no marker in logs, session or waiting results
- A failed save returns the score with FAILED, and the log contains no finding text
- A retry saves the original result without calling the AI or using the daily limit
- Two parallel retries, and a retry after a successful save, leave exactly one review
- A second user and a page that displays another account can't retry the save
- A waiting result works just before 30 minutes and not at 30 minutes, and the clean-up removes it from memory
- The 21st waiting result removes the oldest, and sign-out removes the user's own
- A failed analysis or a text that is not a requirement saves nothing
- All backend checks pass: `.\mvnw.cmd verify` in `backend/`
- A retry during a database outage, including a failed account lookup, answers 503 SAVE_FAILED and keeps the result
- The clean-up is registered when scheduling is on
- The configured connection limit and the save transaction limit are 5 seconds

**Implementation Note**: This phase has no manual check. After the automated checks pass, pause for the user's confirmation before the next phase.

---

## Phase 3: Saved Reviews API

### Overview

Let the owner list and open reviews and change their status.

### Changes Required:

#### 1. Endpoints

**File**: `backend/src/main/java/com/speclint/review/SavedReviewController.java`

**Intent**: Offer the three remaining operations. All of them take the account from the session and require `X-Displayed-Account`, as in Phase 2.

**Contract**:

| Request | Answer |
|---|---|
| `GET /api/reviews` | The user's reviews, newest first: `id`, `identifier`, `createdAt`, `score`, `status` |
| `GET /api/reviews/{id}` | The same fields plus the result, in the shape of the analysis response without `save` |
| `PATCH /api/reviews/{id}` with `{"status": "..."}` | The updated status |

- `identifier` is `Review` plus the first 8 characters of the ID in capitals, for example `Review 7F3A2C1B`.
- A review that doesn't exist, belongs to someone else or has a malformed ID gives the same 404 `REVIEW_NOT_FOUND`.
- A missing or unknown status gives 400 `INVALID_REQUEST`.
- Reviews created at the same moment are ordered by ID, so the list order is stable.

#### 2. Service and store

**File**: `backend/src/main/java/com/speclint/review/SavedReviewService.java`, `ReviewStore.java`

**Intent**: Check the displayed account in one place, used by every saved review operation including the Phase 2 retry. Update only the status column.

**Contract**: The status update filters by review ID and account ID, and touches only `review.status`. Nothing in scoring or analysis reads the status.

#### 3. Tests

**File**: `backend/src/test/java/com/speclint/review/SavedReviewTests.java`

**Intent**: Prove ownership and account checks for every operation, not only for the owner.

**Contract**: Two simulated users, each with a review. Same test setup as `ReviewTests`.

### Success Criteria:

#### Automated Verification:

- The list shows only the user's own reviews, newest first, and is empty for a new user
- An opened review matches the original result
- Each valid status can be set, and the score, rule results, findings and versions stay identical
- An unknown or missing status is refused, and the stored status doesn't change
- A second user gets the same 404 as for an unknown review when opening or changing it, and nothing changes
- Every saved review operation is refused when the account header is missing or belongs to another user
- Every saved review operation needs sign-in, and every change needs a CSRF token
- A review saved before sign-out is still there after signing in again
- All backend checks pass: `.\mvnw.cmd verify` in `backend/`

**Implementation Note**: This phase has no manual check. After the automated checks pass, pause for the user's confirmation before the next phase.

---

## Phase 4: Review Screen and Session Cleanup

### Overview

Show whether a review was saved, offer a retry, and clear private data whenever the user changes or the session ends.

### Changes Required:

#### 1. Requests for the displayed account

**File**: `frontend/src/features/auth/session.ts`

**Intent**: Give all saved review requests one shared way to send the displayed account and react to session problems.

**Contract**: A hook that returns a request function. It adds `X-Displayed-Account`. On 409 `ACCOUNT_CHANGED` it calls `switchUser` and shows the account message. On 401 or 403 it checks the user again. A late refusal must not clear a newer user's page, as in `review.ts:88-103`.

#### 2. Clearing data

**File**: `frontend/src/features/auth/SessionRoute.tsx`, `session.ts`

**Intent**: Remove the previous user's cached reviews and submitted story on sign-out, session expiry and any account change, including one found by the regular user check.

**Contract**: When the known account changes or becomes signed out, data of the previous account is removed. Data of the new account stays. Every per-user query key contains the account ID. A submitted story is removed at once, even while its review is running. Submissions are matched by their account ID, so the new user's own submission stays.

#### 3. Messages

**File**: `frontend/src/features/auth/SessionRoute.tsx`, `session.ts`, `frontend/src/app/AppRoutes.tsx`, `frontend/src/pages/SignInPage.tsx`

**Intent**: Explain why the text disappeared.

**Contract**:

- Session ended: the sign-in page shows "Your session has ended. For your privacy, your text and reviews were cleared from this page. Saved reviews are still in your account."
- It doesn't appear on a first visit or after the user clicked Sign out.
- The reason is kept in memory above both `SessionRoute`s, because their different keys stop state from reaching the sign-in page. It is set when a displayed user becomes signed out without a click on Sign out. A reload or the next sign-in clears it.
- Account changed while submitting: the current message stays, as the user decided on 2026-12-30.
- Account changed during a saved review operation: "Your account has changed, so the action was not completed. The previous user's data was cleared."
- Account changed, found by the regular user check: "Your account has changed. The previous user's data was cleared." It doesn't replace the message of a refused request.
- Account messages disappear when the user submits a review, after the next successful save retry or status change, and on sign-out or reload. Loading a list doesn't remove them.

#### 4. Save states

**File**: `frontend/src/features/review/ReviewResult.tsx`, `ReviewForm.tsx`, `review.ts`

**Intent**: Replace the fixed "Not saved" text with the real state, in words and not only by colour.

**Contract**:

| State | Shown |
|---|---|
| Saved | "Saved", and that story text is not stored |
| Blocked | "Not saved", with the reason: copied story text or personal data. No save retry |
| Failed | "Not saved", with a "Try saving again" button, usable for 30 minutes |
| Retry running | Button locked, so a double click sends one request |
| Retry failed (503, another server error or no connection) | Still "Not saved", with an error message and the button ready again |
| Retry no longer possible (404) | "This result can no longer be saved. Run a new review to save one." |

- A 409, 401 or 403 follows the shared request rules of item 1. If the same user is still signed in, the button stays.
- Editing the text hides the result in every state, as today. This also applies while a save retry is running.
- When a new review fails, the text stays and no old result is shown, as today.

#### 5. Tests

**File**: `frontend/src/features/review/ReviewForm.test.tsx`, `frontend/src/app/AppRoutes.test.tsx`

**Intent**: Extend the existing tests, following `test-plan.md` section 6.1.

**Contract**: The simulated server answers `/api/reviews` addresses explicitly and fails on unknown ones. The old expectations of "Not saved" (`:212`) and of no message after expiry (`:370`) change to the new behaviour.

Two account switch tests (`:477` and `:607`) expect the old account's running review to stay in memory. Change them to expect that it is removed at once. They need another sign that the late answer was processed, for example waiting for the answered request to finish. What they prove about the screen stays the same. For 4.8, these are the only account switch expectations that may change.

### Success Criteria:

#### Automated Verification:

- Saved, blocked and failed results show the right message, and only a failed one offers a save retry
- A double click on the retry sends one save request and no analysis request
- A result that couldn't be saved stays visible until the text is edited, then disappears, also when a late save answer arrives
- When the session ends, the text, result and cached data are gone and the message is shown
- The message doesn't appear on a first visit or after signing out
- When the regular user check finds another account, the previous account's cached data is removed and the new account's data stays
- A save retry refused because of an account change clears the page and shows the saved review message
- All existing tests on edits, failed reviews and account switches still pass
- All frontend checks pass: `npm run lint`, `npm test` and `npm run build` in `frontend/`
- A save retry that fails with a server error or no connection keeps the result and the button
- When the regular user check finds another account, the account message is shown, and it disappears as described in item 3

#### Manual Verification:

- Saved and blocked messages are clear on the real page, and the keyboard reaches every control

**Implementation Note**: After the automated checks pass, pause for the user's confirmation of the manual check before the next phase.

---

## Phase 5: Saved Reviews Screens and Final Checks

### Overview

Add the list and the opened review with its status, then finish the documentation and the manual checks.

### Changes Required:

#### 1. Shared page frame

**File**: `frontend/src/app/AppRoutes.tsx`, `frontend/src/pages/HomePage.tsx`, `frontend/src/features/auth/SignedInLayout.tsx`

**Intent**: Share the header and add links to "New review" and "Saved reviews". Keep typed text while the user looks at saved reviews.

**Contract**: The review form stays loaded for the whole signed-in area and is hidden outside `/`. Hidden means that keyboard and screen readers can't reach it. It is still tied to the account ID, so another user starts empty. Nothing goes to browser storage.

`SignedInLayout` passes the session context on to its own `Outlet`. Otherwise the pages inside it can't show the account message.

#### 2. List and opened review

**File**: `frontend/src/pages/ReviewsPage.tsx`, `SavedReviewPage.tsx`, `frontend/src/features/review/savedReviews.ts`

**Intent**: Show the user's reviews at `/reviews` and one review at `/reviews/:id`.

**Contract**:

- List: identifier as a link, date, score and status as text. The empty list links to a new review.
- Opened review: identifier, date, status control and the existing `ReviewResult`, without the save state.
- Both show loading and error states with a retry button. An unknown review says "Review not found" and links to the list.
- Saved review queries use `retry: false`, like `useCurrentUser`. Otherwise an error would appear only after three automatic retries.
- The list refreshes after every review attempt, because a review can be saved even if its answer was lost.

#### 3. Status control

**File**: `frontend/src/features/review/ReviewStatusSelect.tsx`

**Intent**: Let the owner change the status of the opened review.

**Contract**: A native select labelled "Review status" with New, In progress and Completed. It is locked while saving. On failure it returns to the stored status and shows a message.

#### 4. Tests

**File**: `frontend/src/pages/SavedReviews.test.tsx`

**Intent**: Cover the screens and the isolation between accounts with the real routes.

**Contract**: Same simulated server as `ReviewForm.test.tsx`, with one shared helper if both files need it.

#### 5. Documentation

**File**: `README.md`, `context/foundation/test-plan.md`

**Intent**: Describe saving in the README. Fill in cookbook section 6.5 with the patterns for testing saved review operations.

**Contract**: Section 6.5 names the location, reference tests and run command. The row for Phase 3 in the rollout table stays `not started`.

### Success Criteria:

#### Automated Verification:

- The list shows loading, empty, error with retry, and filled states
- An opened review shows its result as plain text, and an unknown one says it wasn't found
- Changing the status sends only the status, updates the list, and returns to the old value on failure
- Typed text is still there after visiting saved reviews, and is cleared on sign-out, session end and account change
- After an account switch in another tab, opening the list, opening a review and changing a status show no data of either user under the wrong email
- The list refreshes after a review attempt, also when the attempt shows an error
- All frontend checks pass: `npm run lint`, `npm test` and `npm run build` in `frontend/`
- All backend checks pass: `.\mvnw.cmd verify` in `backend/`
- The production image builds: `docker build .`
- An error or an unknown review is shown after one request, without automatic retries

#### Manual Verification:

- Check 3.10, submitting: after switching from A to B in another tab, submitting in the old tab shows B's email, an empty form and the account message
- Check 3.10, saved reviews: after the same switch, opening the list and changing the status of A's open review are refused, no review appears under the wrong email, and A's status is unchanged
- A saved review and its status are still there after signing out and in with a real account
- After an approved deployment: V4 is applied, a review can be saved and reopened, the logs contain no story or finding text, and memory use is recorded

**Implementation Note**: The manual checks need the user. S-03 is not done until both 3.10 checks pass. Pushing and deploying need the user's explicit approval.

---

## Testing Strategy

### Unit Tests:

- The privacy check, at each PRD limit and just below it
- Waiting results: 30 minutes, 20 entries, one per user

### Integration Tests:

- Saving, retrying, listing, opening and changing the status with a real PostgreSQL and two users
- No story text in tables, logs, session or waiting results
- The V4 migration with existing data

### Frontend Tests:

- Save states, session end, account switches and late answers, with answers controlled by the test

For the privacy check, the ownership filter and the displayed-account check, remove the protection temporarily and confirm that a test fails. Then restore it.

Backend and frontend checks don't depend on each other, so run them at the same time.

### Manual Testing Steps:

Check 3.10, in the local app with two Google accounts, A and B:

1. With paid calls on, save one synthetic review as A and one as B. This takes two paid calls, about $0.004 in total at most, based on the live check.
2. Set `ANTHROPIC_API_KEY=not-configured` and restart. Saved reviews stay in the database.
3. Sign in as A in tab A. In tab B, sign out and sign in as B. Within 60 seconds of loading tab A, submit a synthetic story there.
4. Repeat the switch. In tab A, open the review list instead.
5. Repeat the switch with one of A's reviews open in tab A, and change its status there.
6. After each switch, tab A must show the account message and B's email, with no data under the wrong email. Sign in as A and check that the status didn't change.

## Performance Considerations

- Waiting results are limited to 20. Each comes from one AI answer of at most 8,000 tokens, so together they should stay around 1 MB.
- The list loads all of a user's reviews. That is enough for 1-10 users with at most 20 analyses a day.
- Production memory was close to 512 MB before this change. Record it after deployment for roadmap question 8.

## Migration Notes

- V4 only adds tables. The previous version of the app still works with them, so a rollback needs no database change.
- `infrastructure.md` asks for a database backup before each migration. The user decided on 2026-12-31 to skip it for V4. See `deployment-plan.md`.
- Reviews made before this change were never stored and can't be recovered.

## References

- Research: `context/changes/saved-review-history/research.md`
- Requirements: `context/foundation/prd.md`, FR-011, FR-012, FR-017 and "Privacy check before saving"
- Risks and test patterns: `context/foundation/test-plan.md`, sections 2 and 6.1
- Similar data access: `backend/src/main/java/com/speclint/review/UsageLimiter.java:39-82`
- Account refusal on the page: `frontend/src/features/review/review.ts:81-104`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Storage and Privacy Check

#### Automated

- [x] 1.1 Privacy tests cover 7 and 8 copied words, 3 and 4 quoted words, case and punctuation, both text fields, emails, phone numbers, and dates and plain numbers that must pass — 2d23b97
- [x] 1.2 A saved review reads back with the same score, rule results, findings and versions, and with status NEW — 2d23b97
- [x] 1.3 A failure while writing findings leaves no rows in any review table — 2d23b97
- [x] 1.4 Saving the same review ID twice leaves one review — 2d23b97
- [x] 1.5 Another account can't read the review through the store — 2d23b97
- [x] 1.6 Existing accounts and usage rows survive the V4 migration — 2d23b97
- [x] 1.7 An AI answer with a null character can be saved — 2d23b97
- [x] 1.8 All backend checks pass: `.\mvnw.cmd verify` in `backend/` — 2d23b97
- [x] 1.9 A review stored with a severity different from `Rule` reads back with the stored severity — 2d23b97
- [x] 1.10 Privacy tests cover "don't" and "e-mail" at the word limits, phone separators, 8, 9, 15 and 16 digits, ISO dates with times, and "100,000,000" — 2d23b97

### Phase 2: Save and Retry

#### Automated

- [x] 2.1 A completed review is saved once for the signed-in user, and the response says SAVED — 3c68e41
- [x] 2.2 A blocked result is returned with its score and reason, writes no review rows, can't be retried and leaves no marker in logs, session or waiting results — 3c68e41
- [x] 2.3 A failed save returns the score with FAILED, and the log contains no finding text — 3c68e41
- [x] 2.4 A retry saves the original result without calling the AI or using the daily limit — 3c68e41
- [x] 2.5 Two parallel retries, and a retry after a successful save, leave exactly one review — 3c68e41
- [x] 2.6 A second user and a page that displays another account can't retry the save — 3c68e41
- [x] 2.7 A waiting result works just before 30 minutes and not at 30 minutes, and the clean-up removes it from memory — 3c68e41
- [x] 2.8 The 21st waiting result removes the oldest, and sign-out removes the user's own — 3c68e41
- [x] 2.9 A failed analysis or a text that is not a requirement saves nothing — 3c68e41
- [x] 2.10 All backend checks pass: `.\mvnw.cmd verify` in `backend/` — 3c68e41
- [x] 2.11 A retry during a database outage, including a failed account lookup, answers 503 SAVE_FAILED and keeps the result — 3c68e41
- [x] 2.12 The clean-up is registered when scheduling is on — 3c68e41
- [x] 2.13 The configured connection limit and the save transaction limit are 5 seconds — 3c68e41

### Phase 3: Saved Reviews API

#### Automated

- [x] 3.1 The list shows only the user's own reviews, newest first, and is empty for a new user — 0834efa
- [x] 3.2 An opened review matches the original result — 0834efa
- [x] 3.3 Each valid status can be set, and the score, rule results, findings and versions stay identical — 0834efa
- [x] 3.4 An unknown or missing status is refused, and the stored status doesn't change — 0834efa
- [x] 3.5 A second user gets the same 404 as for an unknown review when opening or changing it, and nothing changes — 0834efa
- [x] 3.6 Every saved review operation is refused when the account header is missing or belongs to another user — 0834efa
- [x] 3.7 Every saved review operation needs sign-in, and every change needs a CSRF token — 0834efa
- [x] 3.8 A review saved before sign-out is still there after signing in again — 0834efa
- [x] 3.9 All backend checks pass: `.\mvnw.cmd verify` in `backend/` — 0834efa

### Phase 4: Review Screen and Session Cleanup

#### Automated

- [x] 4.1 Saved, blocked and failed results show the right message, and only a failed one offers a save retry — 0e89b7f
- [x] 4.2 A double click on the retry sends one save request and no analysis request — 0e89b7f
- [x] 4.3 A result that couldn't be saved stays visible until the text is edited, then disappears, also when a late save answer arrives — 0e89b7f
- [x] 4.4 When the session ends, the text, result and cached data are gone and the message is shown — 0e89b7f
- [x] 4.5 The message doesn't appear on a first visit or after signing out — 0e89b7f
- [x] 4.6 When the regular user check finds another account, the previous account's cached data is removed and the new account's data stays — 0e89b7f
- [x] 4.7 A save retry refused because of an account change clears the page and shows the saved review message — 0e89b7f
- [x] 4.8 All existing tests on edits, failed reviews and account switches still pass — 0e89b7f
- [x] 4.9 All frontend checks pass: `npm run lint`, `npm test` and `npm run build` in `frontend/` — 0e89b7f
- [x] 4.11 A save retry that fails with a server error or no connection keeps the result and the button — 0e89b7f
- [x] 4.12 When the regular user check finds another account, the account message is shown, and it disappears as described in item 3 — 0e89b7f

#### Manual

- [x] 4.10 Saved and blocked messages are clear on the real page, and the keyboard reaches every control — 0e89b7f

### Phase 5: Saved Reviews Screens and Final Checks

#### Automated

- [x] 5.1 The list shows loading, empty, error with retry, and filled states — 529e88d
- [x] 5.2 An opened review shows its result as plain text, and an unknown one says it wasn't found — 529e88d
- [x] 5.3 Changing the status sends only the status, updates the list, and returns to the old value on failure — 529e88d
- [x] 5.4 Typed text is still there after visiting saved reviews, and is cleared on sign-out, session end and account change — 529e88d
- [x] 5.5 After an account switch in another tab, opening the list, opening a review and changing a status show no data of either user under the wrong email — 529e88d
- [x] 5.6 The list refreshes after a review attempt, also when the attempt shows an error — 529e88d
- [x] 5.7 All frontend checks pass: `npm run lint`, `npm test` and `npm run build` in `frontend/` — 529e88d
- [x] 5.8 All backend checks pass: `.\mvnw.cmd verify` in `backend/` — 529e88d
- [x] 5.9 The production image builds: `docker build .` — 529e88d
- [x] 5.14 An error or an unknown review is shown after one request, without automatic retries — 529e88d

#### Manual

- [ ] 5.10 Check 3.10, submitting: after switching from A to B in another tab, submitting in the old tab shows B's email, an empty form and the account message
- [ ] 5.11 Check 3.10, saved reviews: after the same switch, opening the list and changing the status of A's open review are refused, no review appears under the wrong email, and A's status is unchanged
- [x] 5.12 A saved review and its status are still there after signing out and in with a real account — 529e88d
- [x] 5.13 After an approved deployment: V4 is applied, a review can be saved and reopened, the logs contain no story or finding text, and memory use is recorded — fb1211f
