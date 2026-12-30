# Review Screen State Consistency — Plan Brief

> Full plan: `context/changes/testing-critical-journeys-and-screen-state/plan.md`
> Research: `context/changes/testing-critical-journeys-and-screen-state/research.md`

## What & Why

The review screen can show a score for text that has since changed, or run a review under a different account than the one displayed. This plan fixes both and adds tests for the related behaviour that already works (Risk #7).

## Starting Point

After an edit, the old score, findings and errors stay on screen. Failed re-checks and late answers are handled correctly, but no test protects them. After an account switch in another tab, the page can show the previous email for up to 60 seconds while reviews run as the new user.

## Desired End State

Editing hides the old result or error and keeps the new text. Late answers and expired sessions never show another text's or user's result. A review under the wrong account is refused before it costs anything. The page then clears the previous user's data and says that the review was not submitted.

## Key Decisions Made

| Decision | Choice | Why | Source |
|---|---|---|---|
| Result after an edit | Hide until a new review completes, even if the edit is undone | A visible result must match the text | Test plan / Research |
| Error after an edit | Clear it, unless a review is running | It describes the old text | User |
| Edits during a review | Keep the field read-only and never clear then | Clearing would block later submissions | Research |
| Wrong account | Fix it in this change | Reviews must not run under an account that isn't displayed | User |
| Where to check the account | On the server, in the same request | A browser check leaves a gap before submission | Plan |
| Account identifier | The existing internal account ID, not the email | It is stable and unique, and usage already counts against it | User / Plan |
| Who decides the account | The server session; the sent ID is only compared | A request can't choose whose review it is | User |
| After a refused review | Clear the previous user's data and show a message | The user must know why the text is gone | User |
| Deferred work | Separate rows in `test-plan.md` §3 | Finishing this plan can't mark it complete | User |
| Phases | Three, each with its own commit and criteria | Separates fixes from regression tests | User |

## Scope

**In scope:** clearing on edit, regression tests, the account check in the backend and frontend, and cookbook §6.1.

**Out of scope:** Playwright and its CI step (Phase 4), the memory check (Phase 5), paid AI calls, and keeping text after a session ends (S-03).

## Architecture / Approach

The form clears a finished review when the text changes. For accounts, `/api/me` also returns the internal account ID, and the page sends it with the story. The server compares it with the session's account before it validates the story, counts usage or calls the AI. On a mismatch it returns `ACCOUNT_CHANGED`, and the page clears the previous user's data, shows a message and checks the current user again. A 401 or 403 that reveals a different account shows the same message.

## Phases at a Glance

| Phase | What it delivers | Key risk |
|---|---|---|
| 1. Clear on edit | Two failing tests, then the fix | Clearing during a review blocks later submissions |
| 2. Regression tests | Late answers, recovery and expired sessions | Tests that pass without protecting anything |
| 3. Account consistency | Server check, page handling, then the cookbook | The message must survive the switch, but not sign-out |

**Prerequisites:** Docker for Phase 3. Two Google accounts for its manual check.
**Estimated effort:** roughly 10-20 minutes of Claude's working time, including test runs. Your reviews and manual check come on top.

## Open Risks & Assumptions

- If the regular user check notices a switch before any submission, the form starts empty without a message, as today.
- A tab opened before the deployment must be reloaded before its next review. The user accepted this.
- Component tests can't prove that a real browser and the built app agree. Phase 4 of the test plan covers that.

## Success Criteria (Summary)

- A visible result or error always belongs to the current text.
- A review never runs under an account other than the one displayed. A refused one uses no quota and makes no AI call.
- All tests pass without fixed waits or paid AI calls.
