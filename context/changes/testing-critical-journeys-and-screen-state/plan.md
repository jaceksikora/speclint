# Review Screen State Consistency Implementation Plan

## Overview

Make the review screen show only what belongs to the current text and the current account (Risk #7 in `context/foundation/test-plan.md`). The work has three phases: clear outdated results and errors on edit, protect behaviour that already works, and refuse a review submitted under a different account than the one displayed.

Requirements: FR-001, FR-003, FR-004, FR-005, and the PRD rules for manual retry.

## Current State Analysis

- The text and the review are separate state in `ReviewForm.tsx`. An edit changes only the text (line 49), so the old score, findings and "Review complete" message stay (lines 85-91). An old error stays too.
- These already work but have no test: edited text survives a failed re-check, the field is read-only during a review, and a late answer after an account switch is ignored.
- The page reuses its user check for 60 seconds (`session.ts:17`), while every request uses the browser's current session cookie. After an account switch in another tab, a review can run as user B while the page shows user A.
- `ReviewController.analyze` reads the account from the session. It doesn't know which account the page displayed.
- The identity model already has a stable internal key: `app_user.id`, one per Google account (`V2` migration comment, `AccountService.findOrCreate`). Usage is counted against it. The email is only a session value, never stored, and `/api/me` returns nothing else.

## Desired End State

- Any edit hides a finished result, its status message and any review error. The new text stays. Undoing the edit doesn't bring them back.
- Late answers, failed re-checks and expired sessions never show a result for the wrong text or user.
- A review runs only if the signed-in account is the one displayed. Otherwise nothing is sent to the AI provider, no usage is counted, the previous user's data is cleared, and a message explains that the account has changed and the review was not submitted.
- `npm test` and `mvnw verify` prove this without a real AI call.

### Key Discoveries:

- Calling `review.reset()` during a review detaches the form from the request. The callback that clears `submitting.current` then never runs, and every later submission is blocked (`ReviewForm.tsx:26-30`, research "The trap").
- `HomePage.tsx:27` ties the form to the email, so a new user gets a new form. A message kept inside the form would disappear with it.
- `SessionRoute` stays mounted while the user check runs again, but the page inside it doesn't. A message kept there survives the switch. It also survives sign-out, because React keeps the state when moving between the two `SessionRoute` elements in `AppRoutes.tsx`.
- `review.ts:46-51` already refreshes the current user after 401 and 403. Phase 3 adds an account comparison after that refresh.
- `useSignOut` (`session.ts:27-38`) already shows how to forget everything the previous user loaded.
- `ReviewExceptionHandler` already turns a `ReviewException.Code` into the JSON error that the screen shows.
- `analyze` in `ReviewForm.test.tsx` can hold an answer back (lines 132-150), so timing can be controlled without waits.
- The JSON body limit is 65,536 characters (`application.yaml:9`), so an account ID fits beside the largest valid story.

## What We're NOT Doing

- **E2E journey (Risk #5), Playwright and its CI step:** `test-plan.md` §3 Phase 4, planned in M3L4.
- **512 MB and response-time check:** `test-plan.md` §3 Phase 5, a separate task.
- **Paid AI calls:** all tests use fakes.
- **Keeping text after a session expires:** this stays with S-03. After an account switch, the text is cleared on purpose.
- **A message when the regular user check notices a switch:** no review was refused then, so the form starts empty without a message, as today.
- **Schema changes:** the account ID already exists.
- **Unsaved results after an edit once saving exists:** open for S-03.
- **Out-of-order answers within one form:** they can't happen, because the field is read-only and a second submission is refused. We test those protections instead.
- **Detecting a switch before the user submits:** the displayed email may still be up to 60 seconds old. Only the submission is protected.
- **Rewriting existing tests**, including the 100 ms wait in the offline test, except where the request format changes.

## Implementation Approach

Use the cheapest layer that shows each failure: component tests for the screen, and one group of MockMvc tests for the account check.

**Why the account check is on the server:** a browser check before submitting leaves a gap, because the account can change between the check and the submission. Instead, the page sends the internal ID of the account it displays. The server finds the account of that same request from its session, compares the two, and uses that same account for the review. There is no gap.

**Why the internal ID:** it is unique and never changes, while an email can. It also keeps the email and the Google identifier out of the request. The ID is not a credential: the server only compares it, and the session decides whose review it is.

Test rules for all phases:

- Assert what the user sees or what is sent. Don't assert component state, hook calls or `reset()`.
- Control timing with promises that the test resolves. Add no `setTimeout` or fixed waits.
- Before asserting that a late answer shows nothing, wait until the answer has been processed. The mutation cache becoming empty is the existing signal for this (`ReviewForm.test.tsx:266`).

## Critical Implementation Details

- **State sequencing (Phase 1):** decide whether a review is running from both `submitting.current` and `review.isPending`. `isPending` alone is one render late.
- **Account source (Phase 3):** send the ID that came with the displayed email, passed down from `HomePage`. Reading a fresh value at submission would hide the mismatch that the server must detect.
- **Clearing order (Phase 3):** clear the previous user's data at once, before the new user check finishes and even if it fails. Don't wait for that check inside the failed review, because the old story would stay in memory until it ends.

## Phase 1: Clear outdated results and errors on edit

### Overview

An edit removes everything that described the previous text. Tests come first and must fail for the expected reason.

### Changes Required:

#### 1. Failing tests

**File**: `frontend/src/features/review/ReviewForm.test.tsx`

**Intent**: Prove the product decision of 2026-12-30 and the rule for errors.

**Contract**: Two tests:

- **Result:** after a success, an edit removes the "Review result" region and the "Review complete" message and keeps the new text. Restoring the original text doesn't bring them back. A new review shows its own, different score.
- **Error:** after a failed review, an edit removes the error and the button says "Review story" again. The new text stays, and the next submission works.

#### 2. Clear on edit

**File**: `frontend/src/features/review/ReviewForm.tsx`

**Intent**: Forget the finished review when the text changes, whether it succeeded or failed.

**Contract**: The text field's change handler stores the text and calls `review.reset()` only when no review is running. The "too long" message depends on the text alone and is unaffected.

#### 3. Result note

**File**: `frontend/src/features/review/ReviewResult.tsx`

**Intent**: Tell the user that editing also removes the result.

**Contract**: The note says that the result disappears when the user edits the story, or leaves or reloads the page.

### Success Criteria:

#### Automated Verification:

- Both new tests fail before the fix because the old result or error is still visible
- Frontend tests pass: `npm test`
- Lint passes: `npm run lint`, or the Docker command in `README.md`
- Type check and build pass: `npm run build`

#### Manual Verification:

- The result note is clear and matches what the screen does

**Implementation Note**: Commit this phase separately. Pause for the user's confirmation before Phase 2.

---

## Phase 2: Protect late responses, recovery and session changes

### Overview

Add regression tests for behaviour that already works. No production code changes are expected. If a test exposes a defect, stop and report it before fixing anything.

### Changes Required:

#### 1. Late responses and race conditions

**File**: `frontend/src/features/review/ReviewForm.test.tsx`

**Intent**: Prove that an answer can't appear beside a different text or user.

**Contract**: Two tests with held-back answers:

- **Running review:** the text field is read-only while the review runs. After the answer, it is editable and the result is shown. Check the `readOnly` property, because `fireEvent.change` ignores it.
- **Account switch:** user A's successful answer arrives after the page has switched to user B. B sees an empty form and no result or status message from A, and can then run a review.

The existing double-click test already covers duplicate submission.

#### 2. Error recovery

**File**: `frontend/src/features/review/ReviewForm.test.tsx`

**Intent**: Prove that a failure never restores an old result or loses the edited text.

**Contract**: Two tests:

- **Failed re-check:** after a success, an edit and a failed review, the error is shown, the old result is not, and the edited text stays. "Try again" sends the edited text and shows the new result.
- **Refused request with a valid session:** a 403 shows an error, keeps the user on the page with their text, and allows a retry.

#### 3. Session expiration

**File**: `frontend/src/features/review/ReviewForm.test.tsx`

**Intent**: Cover an expired session after an earlier result, and a session check that fails.

**Contract**: Two tests:

- **Expired during a re-check:** after a success and an edit, a 401 leads to sign-in and nothing from the review stays visible.
- **Session check unavailable:** the review returns 401 and the following user check returns 500. The page shows an error, keeps the text and allows a retry. The fetch stub needs a way to make `/api/me` fail.

### Success Criteria:

#### Automated Verification:

- Each new test fails when the behaviour it protects is temporarily removed, and the removal is reverted
- Frontend tests pass three times in a row: `npm test`
- No fixed waits were added, and no production file changed
- Lint, type check and build pass: `npm run lint`, `npm run build`

#### Manual Verification:

- The test names describe the user risk clearly

**Implementation Note**: Commit this phase separately. Pause for the user's confirmation before Phase 3.

---

## Phase 3: Keep the displayed and submitting account the same

### Overview

Refuse a review when the session belongs to a different account than the page displays, then clear the previous user's data and explain what happened. Backend and frontend tests come first. The cookbook follows once the phase is accepted.

### Changes Required:

#### 1. Failing backend tests

**Files**: `backend/src/test/java/com/speclint/review/ReviewTests.java`, `backend/src/test/java/com/speclint/account/GoogleSignInTests.java`

**Intent**: Prove that a mismatch costs nothing and that the session alone decides the account.

**Contract**:

- **Refusal:** a different or missing `expectedAccountId` returns 409 with code `ACCOUNT_CHANGED`.
- **No AI call:** the analyzer is never called for a refused request.
- **No quota used:** no usage row is added for either account. With 19 analyses used, a user can still run the 20th after a refused request, and the next one returns `USER_LIMIT`.
- **Session decides:** sending another user's ID never runs a review or counts usage for that user.
- **Privacy:** a refused request leaves no story text in the logs.
- **Current user:** `/api/me` returns the account ID and email only. The ID is the same after signing in again and different for another Google user.
- Existing helpers send the matching ID. The raw body for the largest valid request includes it too. All existing scenarios keep their meaning.

#### 2. Expose the account ID

**File**: `backend/src/main/java/com/speclint/account/CurrentUserController.java`

**Intent**: Give the page the stable ID that belongs to the email it displays.

**Contract**: `GET /api/me` returns `{ "accountId": number, "email": string }`. The ID is `app_user.id`, found through `AccountService.findOrCreate` from the session's Google subject. The Google subject is not returned.

#### 3. Server check

**Files**: `backend/src/main/java/com/speclint/review/ReviewController.java`, `ReviewService.java`, `ReviewException.java`

**Intent**: Compare the displayed account with the session account in the same request that starts the review.

**Contract**:

- `POST /api/analyses` accepts `{ "story": string, "expectedAccountId": number }`. The request's `toString` still hides its content.
- `ReviewService` finds the account once from the session's Google subject, compares it with `expectedAccountId`, and uses that same account to reserve usage.
- The check runs before story validation, usage reservation and the AI call. A missing ID counts as a mismatch.
- New code `ACCOUNT_CHANGED`, status 409, message: "The signed-in account has changed, so the review was not submitted. Reload the page and try again."

#### 4. Failing frontend tests

**File**: `frontend/src/features/review/ReviewForm.test.tsx`

**Intent**: Prove that the page clears the old user's data and explains the refusal.

**Contract**:

- **Account switched in another tab:** the page still shows A when the user edits a reviewed story and submits. The request contains A's ID. After `ACCOUNT_CHANGED`, the page shows B's email, an empty form, no result, and a message that the account has changed and the review was not submitted. Nothing is sent again automatically.
- **User check fails after the refusal:** A's email, text and result are gone, and the message is still shown. "Try again" then leads to B's empty form.
- **Next review:** B can submit a review, and the message disappears when B does.
- **Sign-out:** the message is not shown on the sign-in page.
- **Same user again:** if the user switches back to A before the new check, A's old text is still cleared and the message is shown.
- **403 during a switch:** the CSRF check can refuse the request before the account check runs. If the user check then returns B, the page shows B's empty form and the same message.
- The existing request-body assertion includes `expectedAccountId`. The user stubs here and in `src/app/AppRoutes.test.tsx` return an account ID.

#### 5. Send and handle the account

**Files**: `frontend/src/app/AppRoutes.tsx`, `frontend/src/features/auth/session.ts`, `SessionRoute.tsx`, `frontend/src/features/review/review.ts`, `ReviewForm.tsx`, `frontend/src/pages/HomePage.tsx`

**Intent**: Send the displayed account's ID. When the server refuses it, forget the previous user and say why.

**Contract**:

- `CurrentUser` includes `accountId`. `HomePage` uses it instead of the email as the form's key and passes it to `ReviewForm`. The email is only displayed.
- On `ACCOUNT_CHANGED`, clear the cached user and everything else the previous user loaded, then check the current user again. The form also clears its own text, because a fast check that returns the same user would otherwise leave it in place. Other 409 errors, such as `ANALYSIS_RUNNING`, keep the text and behave as today.
- After a 401 or 403, the user check runs as today. If it returns a different account, show the same message. The changed form key has already cleared the text. If it returns the same account or fails, the text stays, as today.
- The two `SessionRoute` elements in `AppRoutes.tsx` have different keys, so the message can't reach the sign-in page.
- `SessionRoute` keeps the message and shows it both above the page and when the user check fails. The message uses `role="alert"`: "Your account has changed, so the review was not submitted. The previous text was cleared." The page header shows the current email.
- The message disappears when the user submits a review, signs out or reloads the page.

#### 6. Cookbook and decision record

**File**: `context/foundation/test-plan.md`

**Intent**: Record how to add a screen-state test, after this phase's code is accepted and committed.

**Contract**: Fill in §6.1 with the location, naming, reference tests, controlled answers, the "processed" signal and the run command. Add a short Phase 1 note to §6.6 and update the test counts in §4. Add the internal ID, the clearing rule and the message to the account decision in §3. Leave §3 Phases 4 and 5, §6.2 and §6.3 open. Use a separate `docs` commit.

### Success Criteria:

#### Automated Verification:

- The new backend and frontend tests fail before the fix for the expected reason
- An account mismatch triggers no AI call
- An account mismatch consumes no usage quota for either account, and the 20th daily analysis is still available afterwards
- The account used for a review always comes from the session, whatever ID the request contains
- After a mismatch, the previous user's email, text and result are gone, even if the user check fails
- After a mismatch, or a 401 or 403 that reveals a different account, a message says that the account has changed and the review was not submitted
- Backend checks pass with Docker running: `.\mvnw.cmd verify`
- Frontend checks pass: `npm test`, `npm run lint`, `npm run build`
- `test-plan.md` §6.1 is filled in, and §3 Phases 4 and 5 are still `not started`
- The message is not shown after sign-out or once the user submits a new review

#### Manual Verification:

- With two Google accounts and no `ANTHROPIC_API_KEY`, switching accounts in tab B and submitting in tab A within 60 seconds shows B's email, an empty form and the message in tab A

**Implementation Note**: Commit the code, ask the user for confirmation, then commit the cookbook separately.

---

## Testing Strategy

### Unit Tests:

- None. The behaviour appears only when the form, the request and the session work together.

### Integration Tests:

- Component tests with Vitest and Testing Library render the real routes and replace only `fetch`.
- MockMvc tests use the real security setup and PostgreSQL, with the analyzer replaced.

### Manual Testing Steps:

1. Start the app without `ANTHROPIC_API_KEY`, so no paid call is possible.
2. Sign in as A in tab A. In tab B, sign out and sign in as B.
3. Return to tab A within 60 seconds and submit a synthetic story.
4. Check that tab A shows B's email, an empty form and the message that the review was not submitted.

## Performance Considerations

No extra request per review. Each user check now runs one small account query. A refused submission causes one user check.

## Migration Notes

No database change. The backend and frontend ship in one image. A tab opened before the deployment sends no `expectedAccountId`, so its next review is refused with the reload message. The user accepted this. To roll back, redeploy the previous image.

## References

- Research: `context/changes/testing-critical-journeys-and-screen-state/research.md`
- Product decision and deferred work: `context/foundation/test-plan.md` §3
- Controlled answer pattern: `frontend/src/features/review/ReviewForm.test.tsx:132`
- Earlier account-switch fix: `context/archive/2026-12-30-first-scored-review/reviews/impl-review.md`, F4

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Clear outdated results and errors on edit

#### Automated

- [x] 1.1 Both new tests fail before the fix because the old result or error is still visible — fc68e26
- [x] 1.2 Frontend tests pass: `npm test` — fc68e26
- [x] 1.3 Lint passes: `npm run lint`, or the Docker command in `README.md` — fc68e26
- [x] 1.4 Type check and build pass: `npm run build` — fc68e26

#### Manual

- [x] 1.5 The result note is clear and matches what the screen does — fc68e26

### Phase 2: Protect late responses, recovery and session changes

#### Automated

- [x] 2.1 Each new test fails when the behaviour it protects is temporarily removed, and the removal is reverted — ba1b11c
- [x] 2.2 Frontend tests pass three times in a row: `npm test` — ba1b11c
- [x] 2.3 No fixed waits were added, and no production file changed — ba1b11c
- [x] 2.4 Lint, type check and build pass: `npm run lint`, `npm run build` — ba1b11c

#### Manual

- [x] 2.5 The test names describe the user risk clearly — ba1b11c

### Phase 3: Keep the displayed and submitting account the same

#### Automated

- [x] 3.1 The new backend and frontend tests fail before the fix for the expected reason — 2531fae
- [x] 3.2 An account mismatch triggers no AI call — 2531fae
- [x] 3.3 An account mismatch consumes no usage quota for either account, and the 20th daily analysis is still available afterwards — 2531fae
- [x] 3.4 The account used for a review always comes from the session, whatever ID the request contains — 2531fae
- [x] 3.5 After a mismatch, the previous user's email, text and result are gone, even if the user check fails — 2531fae
- [x] 3.6 After a mismatch, or a 401 or 403 that reveals a different account, a message says that the account has changed and the review was not submitted — 2531fae
- [x] 3.7 Backend checks pass with Docker running: `.\mvnw.cmd verify` — 2531fae
- [x] 3.8 Frontend checks pass: `npm test`, `npm run lint`, `npm run build` — 2531fae
- [x] 3.9 `test-plan.md` §6.1 is filled in, and §3 Phases 4 and 5 are still `not started` — 27e7039
- [x] 3.11 The message is not shown after sign-out or once the user submits a new review — 2531fae

#### Manual

- [ ] 3.10 With two Google accounts and no `ANTHROPIC_API_KEY`, switching accounts in tab B and submitting in tab A within 60 seconds shows B's email, an empty form and the message in tab A
