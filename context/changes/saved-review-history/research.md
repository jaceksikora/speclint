---
date: 2026-12-31T08:08:08+01:00
researcher: Claude Code
git_commit: 5d66ba6edfe008e27411d6d67b6228d48e036772
branch: main
repository: speclint
topic: "S-03: save, list and reopen private reviews, with an editable status"
tags: [research, codebase, persistence, migrations, ownership, privacy, session, tests]
status: complete
last_updated: 2026-12-31
last_updated_by: Claude Code
---

# Research: Saved review history with an editable status

> **Follow-up, 2026-12-31 (decided during planning).** These points replace the text below where they differ:
> - The statuses are `NEW`, `IN_PROGRESS` and `COMPLETED`. `COMPLETED` replaces `RESOLVED`, so the PRD sentence about "Resolved" stays unchanged.
> - Failed-save data is kept in a small memory store instead of the session, because it needs strict time and size limits.

**Date**: 2026-12-31T08:08:08+01:00
**Researcher**: Claude Code
**Git Commit**: 5d66ba6edfe008e27411d6d67b6228d48e036772
**Branch**: main
**Repository**: speclint

## Research Question

How can S-03 save, list and reopen a user's reviews, with an editable status (`NEW`, `IN_PROGRESS`, `RESOLVED`), without storing story text or exposing one account's reviews to another? The research covers persistence, migrations, ownership, privacy safeguards and test infrastructure. Deletion (S-07) and comparison (S-04) are out of scope.

Method: the backend code, migrations, frontend code and tests listed below were read at the commit above. No code was run. Points marked **[inferred]** follow from the code but were not reproduced.

## Summary

S-03 fits the current architecture without a new dependency. It needs one additive migration (V4), a small JDBC store, a privacy check, a few endpoints and two or three screens. Five findings should shape the plan:

1. **Account-keyed caching is not enough.** After an account switch in another tab, a list request from the old tab returns the new account's reviews, which would be shown and cached under the old account. The server must also check which account the page displays. The roadmap note covers only the cache key.
2. **The privacy check must run while the story is still in memory,** on both generated text fields of every finding, before the first database write. No such check exists today.
3. **Retrying a save needs the finished result to be kept somewhere.** Keep it on the server, in the session, after the privacy check. A browser copy could be altered and would allow story text or a false score to be saved.
4. **A failed insert must not be logged with its exception.** PostgreSQL error details can contain the row, including finding text.
5. **"Resolved" already has another meaning in the PRD.** It says "Resolved" is only a rule comparison status (`prd.md:246`). The plan must change that sentence and keep the two terms apart on screen.

## Settled Decisions (user, 2026-12-31)

| Topic | Decision | Effect today |
|---|---|---|
| Update operation | Editable status `NEW` (default), `IN_PROGRESS`, `RESOLVED`. No renaming | New |
| Status change | Owner only. Score, findings and AI evaluation stay the same | New |
| Identifier | Keep the PRD's generated neutral identifier | None exists yet, so it must be built |
| Session expiry | Clear sensitive data and show an explanation | Form is cleared, but there is no message, and cached queries stay |
| New review fails | Keep the input, show no outdated result | Already works and is tested (`ReviewForm.test.tsx:303`) |
| Save fails | Show the result until the user edits, then hide it | Hiding on edit works (`ReviewForm.tsx:19-26`). Saving is new |

These close the open S-03 questions in `test-plan.md:106-107` and `roadmap.md` (S-03, "What should happen to unsaved work?").

## Detailed Findings

### 1. Current review flow

- `POST /api/analyses` is the only review endpoint (`ReviewController.java:49-58`). It returns the score, findings, rule results and four version values. It returns no ID and no save state.
- `ReviewService.review` checks the displayed account, then the story, then reserves usage, calls the AI and scores the result (`ReviewService.java:46-71`). No transaction is open during the AI call (`ReviewService.java:15`).
- The story, the scored result and the account ID are all available after scoring (`ReviewService.java:62-64`). That is the place for the privacy check and the save.
- Saving there, before the `finally` block releases the usage reservation (`:68-70`), also keeps a second submission blocked until the save ends. This holds for 90 seconds from the start of the analysis (`UsageLimiter.java:23`).
- The save needs its own short transaction in a separate bean, because a `@Transactional` method called from its own class is not wrapped by Spring.

### 2. Persistence and migration

**What exists**

- Migrations V1 to V3 create `app_user` and `analysis_usage`. Production is at version 3, from the Railway log of 2026-12-30.
- Both data classes use `JdbcClient` (`AccountService.java:10`, `UsageLimiter.java:27`). There are no JPA entities or repositories, although the JPA starter is present. Follow `JdbcClient`.
- Conventions: `BIGINT GENERATED ALWAYS AS IDENTITY` keys, `TIMESTAMPTZ`, and a comment on each table saying what is not stored (`V2__app_user.sql`, `V3__analysis_usage.sql`).

**Recommended tables (V4)**

| Table | Main columns | Why |
|---|---|---|
| `review` | `id UUID`, `user_id`, `status` with a check constraint and default `NEW`, `created_at` | Owner and status live here only |
| `review_version` | `id`, `review_id`, `version_number`, `score` (0-100), model, prompt, rule set and scoring versions, `created_at`; unique on review and number | S-04 adds versions to the same review |
| `rule_result` | `version_id`, `rule_id`, `severity`, `status`, `penalty`; key on version and rule | S-04 compares by rule ID |
| `finding` | `id`, `version_id`, `rule_id`, `position`, `explanation`, `recommendation` | S-06 needs to dismiss one finding |

- A status change updates only `review.status`, so it can't touch the score, rule results or findings.
- **Trade-off:** a single `review` table would be smaller now, but S-04 would then have to move saved production data. The version table avoids that. S-03 always writes version 1.
- Store severity and penalty with each rule result. `Rule.java` holds the current values, and a later rule set could change them. Titles can come from `Rule` by ID.
- Finding counts and applicable rules can be calculated from the rows, so don't store them twice.
- There is no column for the story, a title, an excerpt or a hash of the story.
- V4 only adds tables, so existing rows are not changed. `infrastructure.md` still asks for a backup before each migration.

**Identifier**

- Generate a UUID on the server. Use it in the address and show a short form, such as `Review 7F3A2C1B`, with the date and score.
- It reveals nothing about the story and doesn't show how many reviews exist.
- `/reviews/<uuid>` already works as a client route, because `SpaWebConfig.java:42-44` refuses only `api` paths and paths with a dot.

### 3. Failed saves and retries

The PRD requires that a failed save keeps the result visible and can be retried without another analysis (`prd.md:183`).

| Option | Assessment |
|---|---|
| **Server session (recommended)** | Holds one checked result without the story. Belongs to the signed-in user and disappears on sign-out or expiry. Lost on restart |
| Browser sends the result back | Rejected. The user could change the score or add story text, and the server no longer has the story to check against |
| Separate server store | Works, but needs its own expiry and ownership rules |

- `AGENTS.md` bans original stories from session records. A result that passed the privacy check is not a story, and a blocked result must not be kept there.
- Create the review UUID before the first save attempt and reuse it on retry. The insert can then ignore an existing ID, so a double click or a lost response can't create a second review.
- If the user signs out during an analysis, writing to the ended session throws an exception. Handle it, so the finished request doesn't become a server error. **[inferred]**
- Catch both `DataAccessException` and `TransactionException`. The current code catches only the first (`ReviewService.java:92`), and it runs without a transaction. **[inferred]**
- Log a fixed code only, never the exception (see Summary, point 4).
- PostgreSQL text can't contain the null character, which JSON can carry. Such a finding would fail on every retry, so reject or remove the character before saving. **[inferred]**
- The response should keep status 200 with a save state such as `SAVED`, `BLOCKED` or `FAILED`, because the result is shown in all three cases.
- If the connection drops after the analysis, the server can still save the review while the page shows an error. The list should therefore refresh after any review attempt. **[inferred]**

### 4. Ownership and account isolation

**Server**

- The session decides the account through `findOrCreate(user.getSubject())` (`ReviewService.java:47`). Every new query needs `user_id` in its `WHERE` clause.
- Return the same 404 for another user's review and for one that doesn't exist, so IDs can't be tested.
- `/api/**` already requires sign-in (`SecurityConfig.java:29`), and CSRF protection covers `PATCH` and `POST` requests (`SecurityConfig.java:35`).
- `ReviewExceptionHandler` handles only `ReviewController` (`ReviewExceptionHandler.java:12`). A second controller must be added there.

**Browser: the gap in the current plan**

1. Tab A shows Anna. In tab B, Ben signs in.
2. The user check in tab A stays fresh for 60 seconds (`session.ts:27`).
3. Tab A loads or refreshes the review list. The request uses the shared cookie, so the server returns Ben's reviews.
4. The page shows them under Anna's email and stores them under Anna's cache key. **[inferred]**

An account ID in the cache key doesn't prevent this. Reviews already solve it with `expectedAccountId` and `ACCOUNT_CHANGED` (`ReviewService.java:48-50`). Apply the same check to the list, reopening, status changes and save retries, for example with a request header. On refusal, call the existing `switchUser` (`session.ts:48-52`). Keep the account ID in every key as a second safeguard.

The current messages say "the review was not submitted" (`ReviewException.java:17-18`, `SessionRoute.tsx:54`). They are wrong for a list or status request, so use neutral wording there.

### 5. Session expiry

- A 401 from the user check becomes `null` (`session.ts:61-71`), and `SessionRoute.tsx:35-37` then opens sign-in without a message.
- Only the review request reacts to a 401 (`review.ts:97-98`). List, detail, status and save requests need the same reaction, ideally in one shared place.
- `forgetUserData` runs on sign-out and on an account refusal (`session.ts:40,49`), but not on expiry. Saved reviews would stay in the memory cache after the page moves to sign-in. Expiry must call it.
- Show the message only if a user was displayed on this page before. A first visit and a deliberate sign-out must not show it.
- After a full reload there is nothing left to clear, and no message is needed.
- An untouched open page notices expiry only at the next request or check. The text stays visible until then. The session lasts 8 hours without activity (`application.yaml:63`).

### 6. Privacy check before saving

**Rules from the PRD (`prd.md:171-175`)**

- Block 8 or more consecutive words copied from the story.
- Block a quoted passage with 4 or more consecutive words from the story.
- Ignore case, punctuation and extra spaces.
- Block recognizable personal data, such as email addresses and phone numbers.
- If blocked: show the result temporarily, say why it was not saved, and save nothing.

**What to check:** `explanation` and `recommendation` of every finding (`AnalysisOutcome.java:31`). These are the only free-text fields in a scored result. `rejectionReason` belongs to rejected texts, which are never saved.

**Design**

- A pure class without Spring, like `Scorer`, which receives the story and the findings.
- Split both texts into words of letters and digits, in lower case. Compare runs of 8 words, and runs of 4 words inside quotation marks.
- Support straight and curly quotes. An apostrophe as in "don't" must not open a quotation.
- Limit personal data to email and phone patterns in this slice. Phone patterns must not match ordinary numbers such as "5,000" or dates.
- The message must name the reason, but not repeat the matched text or log it.
- A blocked result has no save retry, because its text would fail again. The user can run a new review.

The prompt already tells the AI not to quote the story (`AnalysisPrompt.java:56`), but nothing enforces it. How often real results would be blocked is unknown.

### 7. Endpoints and screens

| Operation | Suggested endpoint |
|---|---|
| Analyse and save | `POST /api/analyses` (existing, plus ID and save state) |
| Retry the save | `POST /api/reviews/{id}/save` |
| List | `GET /api/reviews`, newest first |
| Reopen | `GET /api/reviews/{id}` |
| Change status | `PATCH /api/reviews/{id}` with `status` only |

- `ReviewResult.tsx` can show a reopened review, because the data has the same shape. Its "Not saved" badge and "This result disappears" text are fixed (`:29`, `:37-38`) and must depend on the save state.
- Add routes inside the signed-in `SessionRoute` (`AppRoutes.tsx:12-14`), and move the shared header out of `HomePage.tsx`.
- Cover loading, empty, error and retry states, as `AGENTS.md` requires.
- Two tabs changing one status can use "last change wins".
- `README.md:8` says reviews aren't saved yet and needs an update.

### 8. Test infrastructure

**Ready to use**

- `ReviewTests.java` has a real PostgreSQL database, a controlled clock, a fake analyser and two simulated users. Tests with the same setup reuse one application context, which keeps the suite fast.
- `theStoryLeavesNoTrace` (`ReviewTests.java:372-394`) already checks logs, the session and `analysis_usage` with a marker.
- The frontend tests have account switching, expiry and delayed answers (`test-plan.md` §6.1).

**Must change**

- `ReviewTests.reset()` clears only `analysis_usage` (`:95`). The new tables need clearing too.
- `theStoryLeavesNoTrace` must also read the new tables. Its fake findings contain no story text, so add a case where a finding copies the marked story.
- The frontend `fetch` stub answers unknown paths with the current user (`ReviewForm.test.tsx:66-80`). Add `/api/reviews`, or tests will receive the wrong data without failing clearly.
- `ReviewForm.test.tsx:212` expects "Not saved", and `:370` expects no alert after expiry. Both contradict the new behaviour.

**Tests S-03 must ship** (risks #3, #4 and #6, `test-plan.md:96`)

| Risk | Test | Layer |
|---|---|---|
| #3 | 7 and 8 copied words; 3 and 4 quoted words; email and phone; similar text that must pass | Unit |
| #3 | A blocked result writes no rows, isn't in the session, and leaves no marker in logs | Integration |
| #4 | A second user gets 404 on open, status change and save retry, and nothing changes; the list shows only their own | Integration |
| #4 | A list, open or status request from a page showing another account is refused | Integration and frontend |
| #6 | V3 data survives V4 | Integration |
| #6 | A failed save leaves no partial rows, and a retry saves once without another AI call | Integration |
| — | A status change leaves the score, rule results and findings unchanged; an unknown status is refused | Integration |
| — | A review saved before sign-out is there after signing in again | Integration |
| #7 | Failed save: result stays, then hides on edit; expiry: data cleared and message shown | Frontend |

Copied-text detection and the save path should each be broken temporarily to prove that their tests fail, as §6.1 recommends.

### 9. Manual check 3.10

- The roadmap steps still work. The account check runs before the API key check (`ReviewService.java:47-59`), so no paid call is needed.
- They cover only submitting a story. Add one step for the new risk: with a saved review in each account, open the review list in tab A within 60 seconds of the switch. It must not show B's reviews under A's email.
- This extra step needs saved reviews. They can come from two paid reviews, about $0.001-0.002 each in the live check, or from rows added to the local database.
- The user must run this check, because it needs two real Google accounts.

## PRD and Roadmap Changes for Planning

1. **PRD:** add FR-017, "User can set the status of a saved review". FR-016 is the highest number in use.
2. **PRD terminology:** add "Review status: one saved review; NEW, IN_PROGRESS, RESOLVED; set by the user". Limit the sentence at `prd.md:246` to findings and rules. Say that the status is the user's own note and not a result of the analysis.
3. **PRD failed save (`prd.md:183`):** the result stays visible until the user edits the text.
4. **PRD session expiry (`prd.md:185`):** text is cleared with an explanation.
5. **Roadmap S-03:** add FR-017 to the outcome and references, close the unknown, and correct the risk note about cache keys.
6. **Test plan:** close the two open S-03 points at lines 106-107.

## Code References

- `backend/src/main/java/com/speclint/review/ReviewService.java:46-71` - review flow and the place to check and save
- `backend/src/main/java/com/speclint/review/ReviewController.java:33-58` - response without an ID or save state
- `backend/src/main/java/com/speclint/review/AnalysisOutcome.java:31` - the two generated text fields
- `backend/src/main/java/com/speclint/review/UsageLimiter.java:39-82` - JDBC and transaction pattern
- `frontend/src/features/auth/session.ts:22-59` - user check, sign-out and clearing data
- `frontend/src/features/auth/SessionRoute.tsx:12-45` - redirect to sign-in and the account message
- `frontend/src/features/review/review.ts:56-106` - account refusal and session handling
- `frontend/src/features/review/ReviewResult.tsx:21-40` - fixed "Not saved" text
- `backend/src/test/java/com/speclint/review/ReviewTests.java:63-99,372-394` - reusable test setup and privacy test

## Architecture Insights

- The server never trusts the page to say whose data it is. The page only states which account it displays, and the server compares.
- Business rules are pure classes (`Scorer`, `AnalysisParser`), and services own the flow. The privacy check fits the first group.
- Errors carry fixed codes, and logs carry no generated text (`ReviewException.java:49`, `StoryAnalyzer.java:28-31`). Saving must keep to this.

## Historical Context (from prior changes)

- `context/archive/2026-12-30-first-scored-review/reviews/impl-review.md`, F7 - text lost without a message on expiry was left to S-03. Still true.
- `context/archive/2026-12-30-testing-critical-journeys-and-screen-state/reviews/impl-review.md`, F2 - recommended account IDs in cache keys. Useful, but incomplete (section 4).
- `context/archive/2026-12-30-testing-critical-journeys-and-screen-state/plan.md`, check 3.10 - deferred to S-03 and still not run.

## Related Research

- `context/archive/2026-12-30-first-scored-review/research.md`
- `context/archive/2026-12-30-testing-critical-journeys-and-screen-state/research.md`

## Open Questions

None block planning. Suggested defaults:

1. **Label for `RESOLVED`:** show it under a visible "Review status" label, so it isn't confused with a resolved rule in S-04.
2. **Where to change the status:** on the opened review only. The list shows it as text.
3. **Personal data patterns:** email and phone only.

Not verified:

- How often the privacy check would block real results.
- The effect of saving on memory. Production used 462-473 MB, close to the 512 MB limit (roadmap question 8).
