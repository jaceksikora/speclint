# Delete a Saved Review Implementation Plan

## Overview

Let a signed-in user permanently delete one of their own saved reviews after confirming (roadmap S-07, PRD FR-013). The change adds one endpoint, one store operation and one confirmed action on the opened review's page. It needs no migration, new dependency or AI call.

## Current State Analysis

- Users can list, open and change the status of saved reviews. Nothing deletes them.
- A review is stored in four tables: `review` → `review_version` → `rule_result` → `finding`. Their foreign keys have no cascade, so PostgreSQL refuses to delete a parent before its children.
- `analysis_usage` references only the user, so usage limits don't depend on saved reviews.
- A result whose save failed waits in memory for up to 30 minutes and can be saved with the same review ID.
- The review form stays mounted, but hidden, behind the saved review pages. It keeps the last result and its save message.

## Desired End State

The owner opens a review, chooses "Delete review", confirms, and returns to a list without it. The review, all its versions, rule results and findings are gone from the database. Opening its address shows "Review not found", and the API answers 404. Other reviews, other users and usage counts are unchanged. The tests in both phases and the manual browser check verify this.

### Key Discoveries:

- `SavedReviewService.changeStatus` shows the pattern to follow: check the displayed account, parse the ID, filter by owner, and answer `REVIEW_NOT_FOUND` otherwise.
- `SavedReviewTests.operations()` already drives the sign-in, CSRF and displayed-account tests. A new operation added there is covered by all three.
- `PendingSaves` can still hold a review that is in the database, if the save succeeded but its answer was lost. After a deletion, `retrySave` would write it again.
- `SaveStatus` tells the user "The saved review stays in your account", which is false after a deletion.
- `useChangeStatus` shows the cache rule to keep: updates must not bring back data that was removed after an account change.
- Radix `AlertDialog` is already installed through `radix-ui`.

## What We're NOT Doing

- Undo, a recycle bin or soft deletion: the PRD says deleted reviews cannot be recovered
- Deleting from the list, or several reviews at once
- Deleting single versions, or an account
- A migration or `ON DELETE CASCADE`
- Removing or changing `analysis_usage` rows
- Version comparison (S-04) or dismissing findings (S-06)
- Live updates in other tabs: they show the deletion at their next request
- E2E tests (test plan Phase 4), paid AI calls and unrelated refactoring

## Implementation Approach

Build and prove the API first, then the screen. The database work is one transaction that locks the owned review row, then deletes from the lowest table up. This is preferred to a cascade because it needs no schema change in production and keeps rollback simple. A future table that references a review makes deletion fail visibly until it is handled.

A second deletion gets the same 404 as an unknown review and changes nothing. The screen treats that 404 as "already deleted", so a retry after a lost answer ends normally.

## Critical Implementation Details

- **State sequencing:** removing a query while its page still uses it makes TanStack Query fetch it again, which shows a loading state or "Review not found" before the list. Remove the opened review's data only once its page is gone. If the user left before the answer arrived, remove it at once.
- **Late answers:** cancel running requests for the user's reviews before updating the list, or an older answer can bring the deleted row back. Then invalidate only the list, not the opened review, so an open list whose request was cancelled loads again. Implementation note (2026-12-31): only the list request is cancelled. Cancelling another review's first load would leave that page loading.
- **Lifecycle:** callbacks passed to `mutate` run only while the page is still mounted; callbacks on the hook always run. Cache updates belong on the hook, and navigation belongs in `mutate`. Then a late answer can't move a user who has gone elsewhere.

## Phase 1: Backend deletion

### Overview

Add an owner-only endpoint that removes a review and everything under it, or nothing.

### Changes Required:

#### 1. Store

**File**: `backend/src/main/java/com/speclint/review/ReviewStore.java`

**Intent**: Delete one owned review with all its versions, rule results and findings, in one transaction. Update the class comment, which mentions only saving, reading and updating.

**Contract**: `boolean delete(long accountId, UUID reviewId)`, `@Transactional` with the existing 5-second timeout. It first selects the review by ID and owner `FOR UPDATE`, and returns false without deleting if there is none. The lock makes parallel deletions and status changes wait, and blocks new versions. Then it deletes `finding`, `rule_result`, `review_version` and `review`, in that order, for every version and not only version 1.

#### 2. Service

**File**: `backend/src/main/java/com/speclint/review/SavedReviewService.java`

**Intent**: Apply the same account and ownership rules as the other operations, and stop a waiting save from recreating a deleted review.

**Contract**: `void delete(String googleSubject, String displayedAccount, String id)`. It throws `ACCOUNT_CHANGED` for a different displayed account, and `REVIEW_NOT_FOUND` for an unknown, malformed or already deleted ID and for another user's review. After a successful deletion it calls `pending.remove(googleSubject, reviewId)`. A 404 leaves waiting results alone. Accepted race: a save retry that read the waiting result just before the deletion can still save the review again. The user can delete it again.

#### 3. Controller

**File**: `backend/src/main/java/com/speclint/review/SavedReviewController.java`

**Intent**: Expose the operation.

**Contract**: `DELETE /api/reviews/{id}` with the `X-Displayed-Account` header returns 204 without a body. Errors use the existing format and codes.

#### 4. Integration tests

**Files**: `backend/src/test/java/com/speclint/review/SavedReviewTests.java`, `ReviewStoreTests.java`, `ReviewTests.java`

**Intent**: Prove the risks with PostgreSQL and two users. The AI stays mocked.

**Contract**:

- `operations()` includes the deletion, and the CSRF test covers all three changing operations.
- Second user: Ben's attempts on Anna's review, an unknown ID and a malformed ID get the same 404 body, and Anna's review is unchanged.
- Owner: deletion returns 204. The review then leaves the list, and opening it, changing its status and deleting it again all return 404. No row for it remains in any of the four tables.
- Other data: Anna's second review and Ben's review keep all their stored rows, also after the repeated deletion.
- Several versions: a review with a second version, added with SQL because S-04 isn't built, is removed completely.
- Rollback: an ordinary table created only for this test (not `TEMP`, which can't reference a permanent table) references the review and makes the last delete fail. All four tables then still hold the review. Drop that table in the cleanup, before the reviews are deleted.
- Usage: `analysis_usage` rows are identical before and after deletion. A user with 20 analyses today still gets `USER_LIMIT` after deleting a review, and the analyzer isn't called.
- Waiting save: a result that is both saved and waiting is deleted. A retry of that save then returns `SAVE_NOT_AVAILABLE`, and no review is created.

### Success Criteria:

#### Automated Verification:

- Focused tests pass in `backend/`: `.\mvnw.cmd test "-Dtest=SavedReviewTests,ReviewStoreTests,ReviewTests"`
- The full backend check passes in `backend/`, with Docker running: `.\mvnw.cmd verify`
- Temporarily removing the owner filter from the deletion makes the second-user test fail
- Temporarily removing the transaction from the deletion makes the rollback test fail

**Implementation Note**: Restore both temporary changes before committing. This phase has no manual checks. Pause for the user before Phase 2.

---

## Phase 2: Delete from the review page

### Overview

Add the confirmed action, remove the deleted review from the screen and memory, and document the feature.

### Changes Required:

#### 1. Confirmation dialog component

**File**: `frontend/src/components/ui/alert-dialog.tsx`

**Intent**: Add the shared dialog in the style of the existing UI components.

**Contract**: Thin wrappers around `AlertDialog` from `radix-ui`, with only the parts used here. Radix provides the dialog role, focus trap, Escape and focus return.

#### 2. Deletion hook

**File**: `frontend/src/features/review/savedReviews.ts`

**Intent**: Send the deletion for the displayed account and clean the cache as described in "Critical Implementation Details".

**Contract**: `useDeleteReview(accountId)` takes the review ID as its variable, uses the mutation key `userKey(accountId, 'delete')` and `SHOW_FAILURES_AT_ONCE`, and sends the request through `useAccountRequest`. Only a 404 with the code `REVIEW_NOT_FOUND` counts as success. On success it removes the review from the cached list without creating a list that isn't there, and removes the opened review's query only if it is inactive (`type: 'inactive'`). If the page is still open, the `mutate` callback sets a "deleted" ref in `OpenedReview` before navigating, and that component's unmount cleanup removes the query.

#### 3. Delete action

**Files**: `frontend/src/features/review/DeleteReview.tsx`, `frontend/src/pages/SavedReviewPage.tsx`

**Intent**: Let the user delete the opened review after an explicit confirmation.

**Contract**: A "Delete review" button below the result opens the dialog.

- **Text:** the title is "Delete Review AAAAAAAA?", with the review's own identifier. The description is "This permanently deletes the review and its findings. It can't be undone. Your daily analysis limit stays the same."
- **Buttons:** "Cancel" has the first focus. The confirming button says "Delete permanently" and uses the `destructive` style.
- **Cancel or Escape:** closes the dialog and sends nothing.
- **While deleting:** the button says "Deleting…", the dialog stays open, and a second click sends nothing. Use the ref and `aria-disabled` pattern from `SaveStatus`. Cancel and Escape do nothing, and Cancel has `aria-disabled`. The confirming button is a normal `Button`, because `AlertDialog.Action` closes the dialog on click.
- **Failure:** the dialog stays open and shows an alert: "We couldn't confirm that the review was deleted." followed by `describeError`. The user can try again or cancel. `OpenedReview` holds the dialog's open state. While it is open, the page keeps showing the loaded review even if a background reload fails, so a 404 can't remove the dialog before the retry.
- **Success:** clears the session notice and replaces the page with `/reviews`, so Back doesn't lead to the deleted review.

#### 4. Message in the list

**File**: `frontend/src/pages/ReviewsPage.tsx`

**Intent**: Confirm the deletion and give the keyboard focus a sensible place.

**Contract**: Router state carries only the account ID. If it matches the displayed account, the page shows "The review was deleted." with `role="status"` and focuses the "Saved reviews" heading. Nothing about the review is kept in browser history. The message appears once: the page copies it to component state and clears the router state with a replace navigation, so a reload or Back doesn't repeat it.

#### 5. Result on the New review page

**File**: `frontend/src/features/review/ReviewForm.tsx`

**Intent**: Hide the result of a deleted review and keep the typed story, as the user decided on 2026-12-31.

**Contract**: The form watches successful deletions of this account, for example with `useMutationState` and the key above. It resets its finished review when the deleted ID equals `save.reviewId`, whatever the save state. It never resets a running review or the result of a different review.

#### 6. Component tests

**Files**: `frontend/src/pages/SavedReviews.test.tsx`

**Intent**: Prove the visible behaviour through the real routes with the simulated server, which needs a `DELETE` answer.

**Contract**:

- Opening the dialog sends nothing. Cancel and Escape send nothing and keep the review.
- Confirming sends one deletion, even after a double click. The list opens without the review, with the message and focus on the heading, and other reviews stay.
- The deleted review's data is gone from the query cache, and no request for it follows the deletion.
- A held older list answer doesn't bring the review back.
- Opening the deleted review's address shows "Review not found".
- A failure keeps the review and offers another attempt. A 404 on that attempt ends as a normal deletion.
- While a deletion runs, Cancel and Escape keep the dialog open.
- After a lost answer, a background reload that gets a 404 keeps the dialog, and the retry ends as a normal deletion.
- Leaving the list and returning with Back doesn't show the message again.
- After reviewing a story and deleting its saved review, New review shows the story without the result. Deleting a different review keeps the result.
- `OLD_TAB_ACTIONS` includes the deletion. The existing account-switch tests then show that nothing is deleted.

#### 7. Documentation

**Files**: `README.md`, `context/foundation/test-plan.md`

**Intent**: Describe the feature where saved reviews are described, and keep the cookbook current.

**Contract**: README "Saved reviews" and its opening summary mention deletion: permanent, owner only, and no effect on usage limits. Test plan §6.5 names the deletion reference tests and the rollback technique. Don't change §1–§5 or the rollout status.

### Success Criteria:

#### Automated Verification:

- Saved review tests pass in `frontend/`: `npx vitest run src/pages/SavedReviews.test.tsx`
- All frontend tests pass in `frontend/`: `npm test`
- Lint passes in `frontend/`: `npm run lint`, or the Docker command in `README.md` if Windows blocks Oxlint
- Type check and build pass in `frontend/`: `npm run build`
- Temporarily removing the form reset makes the New review test fail

#### Manual Verification:

- With simulated accounts, cancelling keeps the review, and confirming removes it from the list, also after a reload
- The deleted review's address shows "Review not found" when opened directly, and the browser's Back button shows no deleted content
- The second simulated user can't open or delete the first user's review, and keeps their own
- The dialog works with the keyboard only, and is readable in a narrow window

**Implementation Note**: Restore the temporary change before committing. For the manual checks, use the local setup in `context/archive/2026-12-31-saved-review-history/simulated-accounts/README.md`, which uses a fake AI. Pause for the user's confirmation after the automated checks pass.

---

## Testing Strategy

### Unit Tests:

- None separately. Deletion has no pure logic, and the integration and component tests cover the risks at the cheapest useful layer.

### Integration Tests:

- Test plan risk #4: a second user is refused, and nothing changes.
- Test plan risk #6: a failed deletion leaves the saved review complete.
- Existing protection: usage limits survive a deletion.

### Manual Testing Steps:

1. Start the simulated-accounts setup and sign in as the first user.
2. Review a story, open it from Saved reviews, choose "Delete review" and cancel. The review is still there.
3. Delete it. The list opens with a message and without the review. Reload and check again.
4. Open New review. The story is still there and the result is gone.
5. Open the deleted review's address directly, and press Back.
6. Sign in as the second user, open the first user's remaining review by its address, and check that it isn't found.
7. Repeat a deletion with the keyboard only, in a narrow window.

## Performance Considerations

None. A review has a handful of versions, each with 10 rule results. The primary key and unique constraints already index the lookups by review and version.

## Migration Notes

No schema change, so the previous application version works with the same database. A rollback removes the feature but can't restore deleted reviews. Production has no database backups. Pushing to `main` deploys the app, so it needs the user's separate approval.

## References

- Requirements: `context/foundation/prd.md` (FR-013, Access Control, Non-Functional Requirements)
- Roadmap: `context/foundation/roadmap.md` (S-07)
- Test strategy: `context/foundation/test-plan.md` (§2 risks #4 and #6, §6.5)
- Previous slice: `context/archive/2026-12-31-saved-review-history/plan.md`
- Similar implementation: `changeStatus` in `SavedReviewService.java`, `useChangeStatus` in `savedReviews.ts`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Backend deletion

#### Automated

- [x] 1.1 Focused tests pass in `backend/`: `.\mvnw.cmd test "-Dtest=SavedReviewTests,ReviewStoreTests,ReviewTests"` — 9a83bcd
- [x] 1.2 The full backend check passes in `backend/`, with Docker running: `.\mvnw.cmd verify` — 9a83bcd
- [x] 1.3 Temporarily removing the owner filter from the deletion makes the second-user test fail — 9a83bcd
- [x] 1.4 Temporarily removing the transaction from the deletion makes the rollback test fail — 9a83bcd

### Phase 2: Delete from the review page

#### Automated

- [x] 2.1 Saved review tests pass in `frontend/`: `npx vitest run src/pages/SavedReviews.test.tsx` — 09b6cb1
- [x] 2.2 All frontend tests pass in `frontend/`: `npm test` — 09b6cb1
- [x] 2.3 Lint passes in `frontend/`: `npm run lint`, or the Docker command in `README.md` if Windows blocks Oxlint — 09b6cb1
- [x] 2.4 Type check and build pass in `frontend/`: `npm run build` — 09b6cb1
- [x] 2.5 Temporarily removing the form reset makes the New review test fail — 09b6cb1

#### Manual

- [x] 2.6 With simulated accounts, cancelling keeps the review, and confirming removes it from the list, also after a reload — 09b6cb1
- [x] 2.7 The deleted review's address shows "Review not found" when opened directly, and the browser's Back button shows no deleted content — 09b6cb1
- [x] 2.8 The second simulated user can't open or delete the first user's review, and keeps their own — 09b6cb1
- [x] 2.9 The dialog works with the keyboard only, and is readable in a narrow window — 09b6cb1
