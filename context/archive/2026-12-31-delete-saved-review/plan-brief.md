# Delete a Saved Review — Plan Brief

> Full plan: `context/changes/delete-saved-review/plan.md`

## What & Why

Users can save, reopen and label reviews, but can't remove them. FR-013 requires permanent deletion after a confirmation. Because it can't be undone, it must remove everything in that review and nothing else.

## Starting Point

Saved reviews can be listed, opened and given a status, always checked against the signed-in owner. A review is stored in four linked tables, and its last result can also remain in server memory and on the New review page.

## Desired End State

The owner opens a review, chooses "Delete review", confirms, and returns to a list without it. Its address shows "Review not found". Other reviews, other users and daily usage are unchanged.

## Key Decisions Made

| Decision | Choice | Why | Decided by |
| --- | --- | --- | --- |
| Result still on New review | Hide it, keep the typed story | The deleted findings leave the screen and memory | User |
| Button placement | Only on the opened review's page | The user sees what they are deleting | Claude, delegated |
| Confirmation | Accessible dialog from the installed `radix-ui` | Handles focus, Escape and screen readers | Claude, delegated |
| Review already deleted | API returns 404; the screen treats it as deleted | A retry after a lost answer ends normally | Claude, delegated |
| Removing linked data | One transaction, no migration | Atomic, with no schema change in production | Claude, technical |
| Waiting save of the same review | Dropped on deletion | A save retry can't bring the review back | Claude, technical |

## Scope

**In scope:**

- `DELETE /api/reviews/{id}` for the owner
- Confirmation, error, retry and success message
- Cache cleanup and hiding the old result
- Backend tests with two users, frontend component tests, short README and test-plan updates

**Out of scope:**

- Undo, soft deletion, bulk deletion or deleting from the list
- Migrations, usage limit changes, S-04 and S-06
- E2E tests, paid AI calls, deployment

## Architecture / Approach

The page sends the deletion with the displayed account. The service checks the account, and the store locks the owned review and deletes findings, rule results, versions and the review in one transaction. The page then returns to the list and removes the review from its cache.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Backend deletion | Owner-only, atomic endpoint with integration tests | Leaving data behind, or touching another review |
| 2. Delete from the review page | Dialog, cache cleanup, component tests, docs | A late answer or old result showing deleted data |

**Prerequisites:** S-03, which is done. Docker must be running for backend tests.
**Estimated effort:** Small: two phases, one commit each.

## Open Risks & Assumptions

- **Accepted race:** if a save retry and a deletion of the same review run within the same moment in two tabs, the retry could save the review again. The user can delete it again.
- **No recovery:** production has no database backups, so a mistaken deletion is final.
- **Several versions:** S-04 isn't built, so the test adds a second version with SQL.
- **Deployment:** pushing to `main` deploys the app and needs separate approval.

## Success Criteria (Summary)

- A confirmed deletion removes the review everywhere; a cancelled one changes nothing.
- Another user can't delete it, and gets the same answer as for an unknown review.
- Other reviews and the daily limits are unchanged.
