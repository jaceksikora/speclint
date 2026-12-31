# Saved Review History — Plan Brief

> Full plan: `context/changes/saved-review-history/plan.md`
> Research: `context/changes/saved-review-history/research.md`

## What & Why

Save each completed review without its story text, so a Business Analyst can find it, reopen it and track its status. This is roadmap item S-03. It also adds the "update" operation needed for certification.

## Starting Point

Users can review a story and see the result, but nothing is saved. The database holds only accounts and usage counts, and nothing checks findings for copied story text.

## Desired End State

Completed reviews appear in the user's own list, also after signing out and in again. The user can open one and mark it New, In progress or Completed. Results with copied text or personal data are shown but never saved.

## Key Decisions Made

| Decision | Choice | Why | Source |
|---|---|---|---|
| Update operation | Status: NEW, IN_PROGRESS, COMPLETED | No free text, so no new privacy risk | User |
| Status and score | Stored separately | A status change can't affect the result | User |
| Account safety | Server checks owner and displayed account on every operation | Account IDs in cache keys don't stop a leak after an account switch | Research |
| Failed save | Kept in server memory: one per user, 30 minutes, at most 20 | Limited in time and size, never contains the story | User, Plan |
| Duplicate protection | Review ID created before the first save | A repeated save can't add a second review | Research |
| Tables | Separate table for review versions | S-04 won't have to move saved data | Research |
| Typed text | Kept while viewing saved reviews | No lost work | User |
| Session end | Clear text and cached reviews, and explain | Privacy first | User |

## Scope

**In scope:**

- Privacy check, saving and save retry
- List, opened review and status
- Clearing private data on sign-out, session end and account change
- Extended manual check 3.10

**Out of scope:**

- Deletion (S-07), comparison (S-04), dismissing findings (S-06)
- Renaming, search, filters and paging
- Browser end-to-end tests

## Architecture / Approach

```
story → AI → score → privacy check → save → list / open / status
                          │            │
                    blocked: shown,   failed: kept in memory,
                    never stored      retry saves only
```

Everything stays in the existing app, with one new migration and no new libraries.

## Phases at a Glance

| Phase | What it delivers | Key risk |
|---|---|---|
| 1. Storage and privacy check | Tables, save and read, detection rules | Missed copied text, or too many false alarms |
| 2. Save and retry | Automatic save and safe retry | Duplicates or finding text in logs |
| 3. Saved reviews API | List, open, change status | Access to another user's review |
| 4. Review screen and session cleanup | Save states and clearing data | Data left after an account change |
| 5. Saved reviews screens and final checks | List, status control, README, check 3.10 | Reviews shown under the wrong email |

**Prerequisites:** Docker for backend tests, and two Google accounts for check 3.10.
**Estimated size:** five phases, each with its own tests and commit.

## Open Risks & Assumptions

- How often the privacy check will block real results is unknown. If it is often, the prompt may need a change, which belongs to S-05.
- Waiting results are lost when the server restarts. The user then needs a new review.
- Production memory was already close to 512 MB.
- Phone detection covers 9 to 15 digits, so shorter numbers can be missed.

## Success Criteria (Summary)

- A saved review and its status survive signing out and in.
- Two users never see or change each other's reviews, confirmed by automated tests and check 3.10.
- No story text appears in the database, logs or retry data.
