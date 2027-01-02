---
project: "SpecLint"
version: 1
status: draft
created: 2026-12-30
updated: 2027-01-02
prd_version: 1
main_goal: speed
top_blocker: decisions
milestone_id: first-complete-review-loop
milestone_seq: 1
milestone_status: open
---

# Roadmap: SpecLint

> Derived from `context/foundation/prd.md` (v1) + auto-researched codebase baseline.
> Edit-in-place; the next milestone continues this file. Archive only when an independent roadmap replaces it.
> Slices below are listed in dependency order. The "At a glance" table is the index.

## Milestone

**M-1: First complete review loop** — Status: open

- **Intent:** A Business Analyst can take one user story through the whole workflow: sign in, review, save, revise, compare and manage the results. The findings meet the PRD's accuracy and repeatability targets.
- **Source materials:** `context/foundation/prd.md` (v1)
- **Done when:** every F-NN and S-NN below is `done`.
- **Scope anchors:** US-01, FR-001 to FR-006, FR-008 to FR-017 (the PRD merged FR-007 into FR-016)

## Vision recap

Business Analysts lack a standardized, measurable way to check a user story while writing it, so missing rules and negative scenarios surface later, in refinement, implementation or testing. SpecLint checks a story against a fixed, versioned set of quality rules. Each finding has a severity, an explanation and a recommendation. Repeated reviews show which rule violations were resolved, which remain and which are new.

## North star

**S-02: user can paste a user story and see its quality score and findings** — this is the first point where the product delivers real value, so the speed goal puts it ahead of saving, comparing and managing reviews.

> "North star" here means the smallest end-to-end slice whose delivery would show that the core product idea works. It comes as early as its prerequisites allow, because everything else only matters if this works.

## At a glance

| ID | Change ID | Outcome (user can …) | Prerequisites | PRD refs | Status |
| --- | --- | --- | --- | --- | --- |
| F-01 | deployed-app-skeleton | (foundation) the current app skeleton runs at a public HTTPS address | — | NFR: response time (release environment) | done |
| S-01 | google-sign-in | sign in with Google, reach a private start page and sign out | — | FR-001, FR-014, FR-015, US-01 | done |
| S-02 | first-scored-review | paste a user story and see its quality score and findings | F-01, S-01 | FR-002, FR-003, FR-004, FR-005, FR-016, US-01 | done |
| S-03 | saved-review-history | find and reopen their own saved reviews, and set their status | S-02 | FR-011, FR-012, FR-017 | done |
| S-04 | revise-and-compare | submit a revised story and see what changed | S-03 | FR-009, FR-010, US-01 | proposed |
| S-05 | trusted-review-results | rely on findings that meet the accuracy and repeatability targets | S-02 | FR-003, FR-004, FR-005, US-01 | blocked |
| S-06 | dismiss-findings | dismiss a false alarm and reopen it | S-04 | FR-008, US-01 | proposed |
| S-07 | delete-saved-review | permanently delete a saved review | S-03 | FR-013 | done |
| S-08 | clarification-questions | see questions to clarify with the Product Owner | S-02 | FR-006 | proposed |

**Status on 2027-01-02:** 5 of 9 items are done. The MVP covers sign-in, a scored review and managing saved reviews. S-04, S-05, S-06 and S-08 are not built, so the milestone stays open.

### Supporting changes

These completed changes have no roadmap ID, because they add no new user outcome. All are archived.

| Change ID | Result | Archive |
| --- | --- | --- |
| testing-critical-journeys-and-screen-state | Test plan Phase 1: a visible result always matches the current text and account | `context/archive/2026-12-30-testing-critical-journeys-and-screen-state/` |
| new-review-ui-polish | Clearer review form, states and result | `context/archive/2026-12-31-new-review-ui-polish/` |
| visual-identity | Dark violet design on all four screens, which replaced the look of the previous change | `context/archive/2026-12-31-visual-identity/` |
| flaky-sign-out-test | Stable sign-out test, with no change to the application | `context/archive/2026-12-31-flaky-sign-out-test/` |

## Streams

Navigation aid — groups items that share a Prerequisites chain. Canonical ordering still lives in the dependency graph below; this table is the proposed reading order across parallel tracks.

| Stream | Theme | Chain | Note |
| --- | --- | --- | --- |
| A | Core review loop | `F-01` → `S-02` → `S-03` → `S-04` → `S-06` | The shortest path to the full workflow, so it leads under the speed goal. |
| B | Account access | `S-01` | Runs alongside `F-01`; joins Stream A at `S-02`. |
| C | Analysis content and quality | `S-08` → `S-05` | Branches from Stream A at `S-02`. The order is a preference, not a dependency: `S-08` changes the analysis, so it should land before the final evaluation. |
| D | Review management | `S-07` | Branches from Stream A at `S-03`. |

## Baseline

What was in place in the codebase on `2026-12-30`, before the first slice (auto-researched + user-confirmed).
This is a historical snapshot. For the current state, see the statuses in "At a glance".
Foundations below assume these are present and do NOT re-scaffold them.

- **Frontend:** partial — application shell, routing and one shared button exist; no product screens (`frontend/src/app/`, `frontend/src/pages/HomePage.tsx`)
- **Backend / API:** partial — the application starts and serves the frontend; no API endpoints (`backend/src/main/java/com/speclint/config/`)
- **Data:** partial — database, migrations and database tests are wired; no feature tables (`backend/src/main/resources/db/migration/V1__baseline.sql`)
- **Auth:** partial — API routes reject unauthenticated calls; no sign-in method (`backend/src/main/java/com/speclint/config/SecurityConfig.java`)
- **Deploy / infra:** partial — container image and CI workflow exist and a platform is chosen; nothing is deployed (`Dockerfile`, `.github/workflows/ci.yml`, `context/foundation/infrastructure.md`)
- **Observability:** absent — framework default logging only. No separate foundation: the PRD asks for no monitoring, and keeping story text out of logs belongs to S-02.

## Foundations

### F-01: Deployed application skeleton

- **Outcome:** (foundation) the current app skeleton runs with its database at a public HTTPS address, and a passing CI run gates each deployment.
- **Change ID:** deployed-app-skeleton
- **PRD refs:** NFR: response time (release environment)
- **Unlocks:** S-02; the verification path for S-01 sign-in on the public address; the response-time check in S-05
- **Prerequisites:** —
- **Parallel with:** S-01
- **Blockers:** —
- **Unknowns:**
  - Does the hosting account get unrestricted outbound network access? Sign-in and the AI provider both need it. — Owner: user. Block: no.
  - Does the app stay within the free plan's memory limit? — Owner: user. Block: no.
- **Risk:** `infrastructure.md` lists memory limits, blocked deployments and restricted network access as risks. They are cheaper to find with an empty app than after the analysis is built.
- **Status:** done

## Slices

### S-01: Sign in and sign out

- **Outcome:** user can sign in with Google, reach a private start page and sign out; signed-out visitors to a protected page are sent to sign-in.
- **Change ID:** google-sign-in
- **PRD refs:** FR-001, FR-014, FR-015, US-01
- **Prerequisites:** —
- **Parallel with:** F-01
- **Blockers:** —
- **Unknowns:**
  - Who creates the Google sign-in credentials, and for which addresses? — Owner: user. Block: no.
- **Risk:** Sign-in can work locally and still fail behind the host's HTTPS proxy, so repeat the check on the public address once F-01 lands. FR-015 needs no work, because the product has no local passwords.
- **Status:** done

### S-02: First scored review

- **Outcome:** user can read the privacy notice, paste a user story and see its quality score, findings and score breakdown, clearly marked as not saved.
- **Change ID:** first-scored-review
- **PRD refs:** FR-002, FR-003, FR-004, FR-005, FR-016, US-01
- **Prerequisites:** F-01, S-01
- **Parallel with:** —
- **Blockers:** —
- **Unknowns:**
  - Is the estimated cost per analysis right? Check it on the first live analyses. — Owner: user. Block: no.
- **Risk:** This is the heaviest slice. Response validation, the timeout, usage limits and keeping story text out of logs must ship with the first live analysis, because adding them later would expose cost and privacy. Saving waits for S-03 to keep the slice contained.
- **Status:** done

### S-03: Saved review history

- **Outcome:** user can have a review saved without its story text, then find it in their own list, reopen it and set its status (NEW, IN_PROGRESS or COMPLETED).
- **Change ID:** saved-review-history
- **PRD refs:** FR-011, FR-012, FR-017
- **Prerequisites:** S-02
- **Parallel with:** S-05, S-08
- **Blockers:** —
- **Unknowns:**
  - What should happen to unsaved work? Today the text is lost without a message when the session expires, and a new review removes the previous result even if the new one fails. (Finding F7 from S-02) — Resolved 2026-12-31: on session expiry, clear the text and explain why. If a new review fails, keep the text but show no old result. If saving fails, keep the result until the user edits the text. — Owner: user. Block: no.
- **Risk:** This is the first time review data is stored, so the privacy check before saving and the per-user access checks must land here. Later slices rely on both. Put the account ID in the key of every cached per-user query, and let the server refuse every saved review request from a page that displays another account. The key alone isn't enough: an old tab could load the new user's reviews under the previous user's email. (Finding F2 from the Phase 1 review in `test-plan.md`)
- **Outstanding manual check:** account switch with two real Google accounts. Not run yet; the user deferred it to this slice on 2026-12-30. On 2026-12-31 the user decided to close S-03 without it and accepted the risk. It stays open in question 9 of "Open Roadmap Questions". (Check 3.10 of change `testing-critical-journeys-and-screen-state`)
  - Steps: turn paid calls off with `ANTHROPIC_API_KEY=not-configured`. Sign in as A in tab A. In tab B, sign out and sign in as B. Within 60 seconds of loading tab A, submit a synthetic story there.
  - Expected in tab A: B's email, an empty form, and the message that the account has changed and the review was not submitted.
  - Added 2026-12-31, saved review isolation: first save one synthetic review in each account. Then repeat the switch and, instead of submitting, open the review list in tab A. Repeat it again with one of A's reviews open, and change its status.
  - Expected in tab A each time: a message that the account has changed, and B's email. A's reviews are gone, B's reviews never appear under A's email, and the status of A's review is unchanged.
  - Accepted residual risk, 2026-12-31: no second Google account is available, so this check is still pending. The same steps passed with two simulated users, which the user accepts as evidence of application behaviour. See `change.md` of `saved-review-history`.
- **Status:** done

### S-04: Revise and compare

- **Outcome:** user can submit a revised story in the same review and see both scores, finding counts and how each rule's status changed.
- **Change ID:** revise-and-compare
- **PRD refs:** FR-009, FR-010, US-01
- **Prerequisites:** S-03
- **Parallel with:** S-05, S-07, S-08
- **Blockers:** —
- **Unknowns:**
  - How should the screen show that a score belongs to an earlier text? — Resolved 2026-12-30: hide the previous result after an edit until a new review completes. Built in Phase 1 of `test-plan.md`, before this slice. (Finding F7 from S-02) — Owner: user. Block: no.
- **Risk:** Comparison is on the PRD's always-preserve list, so it comes before the smaller management features. A failed re-check must never change the last saved version.
- **Status:** proposed

### S-05: Trusted review results

- **Outcome:** user can rely on findings that meet the PRD's accuracy, repeatability and response-time targets, confirmed by an evaluation on stories kept out of development.
- **Change ID:** trusted-review-results
- **PRD refs:** FR-003, FR-004, FR-005, US-01
- **Prerequisites:** S-02
- **Parallel with:** S-03, S-04, S-06, S-07
- **Blockers:** —
- **Unknowns:**
  - Are the draft rule definitions and examples right? They must be confirmed before the evaluation stories are labelled. (PRD Open Question 6) — Owner: user. Block: yes.
  - Are the severity weights and the accuracy and repeatability targets right? (PRD Open Question 4) — Owner: user. Block: no.
  - Does the chosen low-cost model meet the accuracy targets? If not, evaluate a stronger model within the spending limit. — Owner: user. Block: no.
  - Does `medium` thinking effort give better results than the current `low` for its extra cost and time? Compare both on the same stories. (Moved from S-02) — Owner: user. Block: no.
  - Does SPEC-004 raise false positives? The user suspects one in run 5 of `context/archive/2026-12-30-first-scored-review/live-check.md`. — Owner: user. Block: no.
  - Is FR-006 kept? If so, S-08 should land before the final evaluation. — Owner: user. Block: no.
- **Risk:** Accuracy is the least certain part of the product, so start calibration soon after S-02. Any later change to the analysis instructions or rules means repeating the paid final evaluation.
- **Status:** blocked

### S-06: Dismiss and reopen findings

- **Outcome:** user can dismiss a false alarm and reopen it without changing the score, and see which rules had dismissed findings in the previous version.
- **Change ID:** dismiss-findings
- **PRD refs:** FR-008, US-01
- **Prerequisites:** S-04
- **Parallel with:** S-05, S-07, S-08
- **Blockers:** —
- **Unknowns:** —
- **Risk:** The label for previously dismissed findings needs two versions to exist, so this follows S-04. It completes the last of the PRD's seven workflow steps.
- **Status:** proposed

### S-07: Delete a saved review

- **Outcome:** user can permanently delete one of their saved reviews after confirming.
- **Change ID:** delete-saved-review
- **PRD refs:** FR-013
- **Prerequisites:** S-03
- **Parallel with:** S-04, S-05, S-06, S-08
- **Blockers:** —
- **Unknowns:** —
- **Risk:** Deletion cannot be undone, so it must remove every version and finding of that review and nothing belonging to another user.
- **Status:** done

### S-08: Questions for the Product Owner

- **Outcome:** user can see questions to clarify with the Product Owner when a finding needs a business decision.
- **Change ID:** clarification-questions
- **PRD refs:** FR-006
- **Prerequisites:** S-02
- **Parallel with:** S-03, S-04, S-06, S-07
- **Blockers:** —
- **Unknowns:**
  - Will this be cut to save time? The PRD names FR-006 as the next scope reduction. — Owner: user. Block: no.
- **Risk:** Kept separate so it can be dropped cleanly. If kept, it changes the analysis output, so finish it before the final evaluation in S-05.
- **Status:** proposed

## Backlog Handoff

Updated 2027-01-02. "done" means that the change is complete and archived.

| Roadmap ID | Change ID | Suggested issue title | Ready for `/10x-plan` | Notes |
| --- | --- | --- | --- | --- |
| F-01 | deployed-app-skeleton | Deploy the app skeleton to a public address | done | — |
| S-01 | google-sign-in | Sign in and out with Google | done | Two manual checks are open: question 9 |
| S-02 | first-scored-review | Review a pasted story and show score and findings | done | — |
| S-03 | saved-review-history | Save, list and reopen reviews | done | One manual check is open, as an accepted risk: question 9 |
| S-04 | revise-and-compare | Submit a revision and compare versions | yes | S-03 is done. Run `/10x-plan revise-and-compare` |
| S-05 | trusted-review-results | Calibrate and evaluate review quality | no | S-02 is done. Still needs confirmed rule definitions: question 6 |
| S-06 | dismiss-findings | Dismiss and reopen findings | no | Needs S-04 |
| S-07 | delete-saved-review | Delete a saved review | done | One production check is open: question 9 |
| S-08 | clarification-questions | Show questions for the Product Owner | yes | S-02 is done. First candidate to cut, so decide that first |

## Open Roadmap Questions

1. **Which AI provider will process stories?** — Resolved 2026-12-30: Anthropic (Claude API), using Claude Haiku 5.5. The model stays configurable. Block: none.
2. **How long does the provider retain submitted content, and is that acceptable?** — Resolved 2026-12-30: accepted for this demo. Anthropic deletes API inputs and outputs within 30 days, but can keep content flagged for policy violations for up to 2 years ([policy](https://privacy.claude.com/en/articles/7996866-how-long-do-you-store-my-organization-s-data)). Only synthetic, public or approved anonymised stories may be submitted. Block: none.
3. **What are the operating costs, including repeated evaluation runs, and what monthly spending limit applies?** — Resolved 2026-12-30: spending stays minimal because this is a demo. The limit is $5 a month, with prepaid credits and auto-reload off. Estimated cost is about $0.0025 per analysis, to be checked against actual usage. Block: none.
4. **Are the severity weights and the accuracy and repeatability targets right?** — Owner: user. Calibrate on the separate development examples, then confirm on the golden dataset (the stories reserved for the final evaluation) before release. Block: none; answered during S-05.
5. **Are the cost estimates (30-60 minutes of discussion, 1-2 days of rework) accurate?** — Owner: user. Initial assumptions; does not block release. Block: none.
6. **Are the draft rule definitions and examples right?** — Owner: user. Confirm before labelling the golden dataset. Block: S-05.
7. **Are the initial limits right (60-second timeout, 20 analyses per user and 100 in total per day, 8-word and 4-word copy detection)?** — Owner: user. Check against test results before release. Block: none.
8. **Does the app run reliably with 512 MB of memory?** — Owner: user. Verify before the Railway trial ends, because the Free plan allows 0.5 GB. Production used 462-473 MB after two reviews, with a 1 GB limit. With S-03 it used 474 MB after one review (2026-12-31). See the risk register in `infrastructure.md`. Block: none.
9. **Do these manual checks pass?** — Owner: user. They have no recorded result, and none needs a paid call unless noted. Block: none.
   - Account switch with two real Google accounts: the steps are in S-03, and saving one review per account needs two paid calls. The user accepted the risk on 2026-12-31, after the same steps passed with two simulated users.
   - Offline: submitting shows an error and keeps the text, and reconnecting sends nothing. An automated test covers this.
   - Deleting a review on the public site. It passed locally with simulated accounts (S-07). It needs a saved review, and creating one is a paid call.
   - Reloading the page removes the story.
   - After signing out, Back shows no story or result.
   - Cancelling at Google returns to the sign-in page with a message (S-01, step 3.6).
   - A Google account that isn't on the test user list can sign in, as Google's documentation says. Then decide whether to publish the Google app or limit who can sign in (S-01, step 3.8).
   - Visual identity: seven manual checks were skipped or only partly confirmed, such as the phone header, keyboard use and 200% zoom. The user accepted the risk on 2027-01-02, and scripts covered part of them. See `context/archive/2026-12-31-visual-identity/visual-check/README.md`.

## Parked

- **Team workspaces, review sharing, administrative roles and organization-level permissions** — Why parked: PRD §Non-Goals; reviews are private and one role is enough.
- **Individual finding matching and semantic similarity** — Why parked: PRD §Non-Goals; comparison is at rule level.
- **Semantic detection of confidential business information** — Why parked: PRD §Non-Goals; only deterministic checks are in scope.
- **Locally hosted AI models** — Why parked: PRD §Non-Goals; possible in future versions.
- **PDF export** — Why parked: PRD §Non-Goals.
- **Importing from Jira or other external tools** — Why parked: PRD §Non-Goals; stories are pasted in.
- **Automatically rewriting entire user stories** — Why parked: PRD §Non-Goals; findings carry recommendations instead.
- **User-defined rules, configurable weights, industry-specific rule sets and custom quality gates** — Why parked: PRD §Non-Goals; core rules stay the same for all users.
- **Cross-story comparison** — Why parked: PRD §Non-Goals; each review covers one story.
- **Languages other than English** — Why parked: PRD §Non-Goals.
- **Validation with a real Business Analyst and evidence of time savings** — Why parked: secondary success criteria in the PRD, deferred under the speed goal.

## Milestone History

## Done

- **S-01: user can sign in with Google, reach a private start page and sign out; signed-out visitors to a protected page are sent to sign-in** — Archived 2026-12-30 → `context/archive/2026-12-30-google-sign-in/`. Lesson: —.
- **F-01: (foundation) the current app skeleton runs with its database at a public HTTPS address, and a passing CI run gates each deployment** — Archived 2026-12-30 → `context/archive/2026-12-30-deployed-app-skeleton/`. Lesson: —.
- **S-02: user can read the privacy notice, paste a user story and see its quality score, findings and score breakdown, clearly marked as not saved** — Archived 2026-12-30 → `context/archive/2026-12-30-first-scored-review/`. Lesson: —.
- **S-03: user can have a review saved without its story text, then find it in their own list, reopen it and set its status (NEW, IN_PROGRESS or COMPLETED)** — Archived 2026-12-31 → `context/archive/2026-12-31-saved-review-history/`. Lesson: —.
- **S-07: user can permanently delete one of their saved reviews after confirming** — Archived 2026-12-31 → `context/archive/2026-12-31-delete-saved-review/`. Lesson: —.
