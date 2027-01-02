# Test Plan

> Phased test rollout for this project. Strategy is frozen at the top
> (§1–§5); cookbook patterns at the bottom (§6) fill in as phases ship.
> Read before writing any new test.
>
> Refresh: re-run `/10x-test-plan --refresh` when stale (see §8).
>
> Last updated: 2027-01-02

## 1. Strategy

Tests follow three non-negotiable principles for this project:

1. **Cost × signal.** The cheapest test that gives a real signal for the
   risk wins. Do not promote to e2e because e2e "feels safer." Do not put a
   vision model on top of a deterministic visual diff that already catches
   the regression.
2. **User concerns are first-class evidence.** Risks anchored in "the
   team is worried about X, and the failure would surface somewhere in
   this area" carry the same weight as PRD lines or hot-spot data.
3. **Risks are scenarios, not code locations.** This plan documents *what
   could fail* and *why we believe it's likely* — drawn from documents,
   interview, and codebase *signal* (churn, structure, test base). It does
   NOT claim to know which line owns the failure. That knowledge is
   produced by `/10x-research` during each rollout phase. If the plan and
   research disagree about where the failure lives, research is the
   ground truth.

The 181 tests that existed when this plan was written (2026-12-30) are the floor. §4 has the current counts. New tests must close a gap in risk coverage; the number of tests is not a goal.

Hot-spot scope used for likelihood weighting: `backend/src/main`, `frontend/src`. The history starts on 2026-12-28 and is mostly initial creation, so churn is weak evidence here.

## 2. Risk Map

The top failure scenarios this project must protect against, ordered by
risk = impact × likelihood. The Source column cites the *evidence that
surfaced this risk*, never a file as "where the failure lives" (see §1
principle #3).

| # | Risk (failure scenario) | Impact | Likelihood | Source (evidence — not anchor) |
|---|---|---|---|---|
| 1 | An analyst trusts a wrong assessment: a serious defect is missed behind a high score, or a valid story is flagged | High | High | interview Q1, Q2; PRD Success Criteria; roadmap S-05; archived S-02 live check |
| 2 | The same story gets different results, or a prompt, rule or model change breaks a case that worked | High | High | interview Q1, Q2; PRD Evaluation methodology; archived S-02 live check |
| 3 | Story text or personal data is kept once reviews are saved | High | High | interview Q1; PRD Guardrails; roadmap S-03; archived S-02 review (F2, F4) |
| 4 | A signed-in user opens, changes or deletes another user's review | High | Medium | interview Q3; PRD Access Control; roadmap S-03, S-07 |
| 5 | Every part passes its tests, but a complete user journey fails | High | Medium | interview Q3; no e2e tests; hot-spot dir `backend/src/main/java/com/speclint/review/` (6 commits/30d) |
| 6 | A migration, failed save or failed re-check damages saved history | High | Medium | interview Q3; PRD Guardrails; infrastructure.md risk register |
| 7 | The screen shows a score for different text, or misleads after an edit, late response, error, expired session or account switch | Medium | High | interview Q2, Q3; archived S-02 review (F4, F7); hot-spot dir `frontend/src/pages/` (4 commits/30d) |

### Risk Response Guidance

| Risk | What would prove protection | Must challenge | Context `/10x-research` must ground | Likely cheapest layer | Anti-pattern to avoid |
|---|---|---|---|---|---|
| #1 | Labelled defects are found, valid stories stay clean, and instructions inside a story do not hide defects | A valid response is a correct one | Confirmed rule definitions; separate development and golden stories | Controlled evaluation with real AI calls | Taking expected results from the AI's own answers |
| #2 | Repeated runs meet the PRD targets, and a changed setup is compared with a recorded baseline | One different result proves a regression | Normal variation between runs; which versions are recorded | The same evaluation, repeated | Judging from a single pair of runs |
| #3 | Marked story text and personal data never reach storage, including on a save retry | Leaving out the story is enough, because findings can quote it | Every generated text field and every save path | Unit tests for detection; integration tests with PostgreSQL | Checking only the story field |
| #4 | A second user is refused on every operation, and nothing changes | Being signed in means being allowed | Every operation on a review, version or finding | Integration tests with two users | Testing only the owner |
| #5 | A user completes the main journey in a real browser against the built app | Passing parts mean a working whole | Test sign-in isolated from deployed code; a fake AI provider | A few e2e journeys | Repeating every error case in e2e |
| #6 | Existing reviews survive an upgrade, and a failure leaves the last saved version unchanged | A migration that works on an empty database is safe | Save boundaries; the previous schema | Integration tests with existing data | Testing only an empty database |
| #7 | A visible result always belongs to the current text, and late responses or errors do not mislead | The last response belongs to the current text | Screen state, response order and behaviour on session changes | Frontend tests with controlled timing | Fixed waits; testing internal state |

### Existing Protected Risks

These need no rollout phase. Keep their tests passing, and add a test only for a specific gap or regression.

- **Usage limits:** a user or the whole product exceeds the daily limit, or parallel submissions get around it. Covered by S-02 integration tests.
- **Duplicate paid requests:** one submission reaches the AI provider twice. Covered by S-02 tests, including regression tests from the implementation review (F1).

### Release Constraint

The app must run within 512 MB. This is an operating limit, so it is a release check in §5 instead of a risk row. Production used 462-473 MB on 2026-12-30, with a 1 GB limit.

## 3. Phased Rollout

Each row is a discrete rollout phase that will open its own change folder
via `/10x-new`. Status moves left-to-right through the values below; the
orchestrator updates Status as artifacts appear on disk.

| # | Phase name | Goal (one line) | Risks covered | Test types | Status | Change folder |
|---|---|---|---|---|---|---|
| 1 | Screen state consistency | Prove that a visible result always matches the current text and the displayed account | #7 | frontend component, backend integration for the account check | complete | context/archive/2026-12-30-testing-critical-journeys-and-screen-state/ |
| 4 | Critical e2e journey | Prove that the review journey works across all layers in a real browser, and run it in CI | #5 | e2e | not started | — |
| 5 | Memory release check | Check that the built app stays within 512 MB during several reviews in a row | release constraint (§2) | light memory and response-time check | not started | — |
| 2 | AI assessment quality | Measure accuracy and repeatability, and record a baseline for later changes | #1, #2 | controlled evaluation outside CI | not started | — |
| 3 | Saved review safety | Prove that saved history stays private, owned and intact | #3, #4, #6 | unit, integration, one e2e journey | not started | — |

**Status vocabulary:** `not started` → `change opened` → `researched` → `planned` → `implementing` → `complete`.

**Order and dependencies:**

- **Phase 1** is complete except for one manual check with two real Google accounts (3.10). It has not been run. The user deferred it to roadmap item S-03. On 2026-12-31 the same steps passed with two simulated users, and the user closed S-03 with the real check still outstanding, as an accepted risk. It is tracked as checks 5.10 and 5.11 of change `saved-review-history` and in roadmap question 9.
- **Phases 4 and 5** were split from Phase 1 on 2026-12-30, at the user's request, so that finishing Phase 1 can't mark them complete. They sit after Phase 1 because they don't depend on Phases 2 and 3. Numbers show identity, not order.
- **Phase 4** is planned in the dedicated E2E lesson (M3L4). Phase 3's e2e journey builds on it.
- **Phase 2** is roadmap item S-05. Use its change ID, `trusted-review-results`, instead of opening a second change. It is blocked until the user confirms the rule definitions (PRD Open Question 6). It covers the highest risks, so once that happens, do Phase 2 next.
- **Phase 3** can start: S-03 and S-07 are built, and both shipped with their own tests. The phase stays `not started`, because its change folder isn't open and the remaining gaps haven't been researched.

### Phase 3: Delivered and Remaining

Reconciled on 2026-12-31. The delivered tests pass, but they don't complete the phase.

| Risk | Delivered with S-03 and S-07 | Remaining |
|---|---|---|
| #3 | Privacy limits, blocked saves, and no story text in tables, logs, session or waiting results, also after a failed save | Research whether any generated field or save path is missed. Repeat for revised versions once S-04 exists. |
| #4 | A second user is refused on opening, changing, deleting and retrying a save, and sees only their own list | Manual check with two real Google accounts (roadmap question 9). New operations on versions and findings, once S-04 and S-06 exist. |
| #6 | All-or-nothing saves and deletions, and an upgrade to V4 that keeps accounts and usage | An upgrade with existing reviews, because V4 created their tables and no later migration exists. A failed re-check, once S-04 exists. |
| #3, #4, #6 | Nothing in a real browser | The planned e2e journey, which builds on Phase 4 |

§6.5 names the delivered tests.

### Product Decision: Results After an Edit

Decided by the user on 2026-12-30. When the user edits a story that already has a result, that result must not appear to represent the current text. Hide it until a new review completes.

- **Implementation:** rollout Phase 1. The change is limited to the review screen and does not depend on saving. S-04 builds on it.
- **Review errors:** an edit also clears an old review error, unless a review is running.
- **After a failed re-check:** the old result stays hidden and the edited text stays available.
- **Not affected:** saved versions stay unchanged and available, as the PRD requires.
- **Unsaved result (decided 2026-12-31, built in S-03):** a completed result that could not be saved stays visible until the user edits the text. Then it is hidden.
- **Session expiry (decided 2026-12-31, built in S-03):** the text and loaded reviews are cleared, and a message explains why.

### Product Decision: Account Switch in Another Tab

Decided by the user on 2026-12-30. A review must not run under a different account than the one displayed. Rollout Phase 1 fixes this, before S-03 starts saving reviews to an account.

- **Check:** the page sends the internal account ID that came with the displayed email. The server compares it with the session's account before it validates the story, counts usage or calls the AI provider. The session alone decides whose review it is.
- **Clearing:** after a refusal, the page clears the previous user's email, text and result at once, even if the new user check fails. A late refusal doesn't clear a newer form or show its message beside a newer review.
- **Message:** "Your account has changed, so the review was not submitted. The previous text was cleared." It disappears when the user submits a review, signs out or reloads the page.

### Research Kept for Phases 4 and 5

From the Phase 1 research of 2026-12-30 (`research.md` in the archived Phase 1 change folder). The trials used temporary containers. Nothing from them is built yet.

**Phase 4, e2e journey:**

- The unmodified production image worked with a fake Google and a fake Claude, using environment variables only. No test profile or test sign-in endpoint is needed. The variable names are in the research.
- The variable that redirects Claude calls must never be set in production. Use made-up keys, and never load the real `.env`.
- Start with Chromium on `localhost`, a new database and a freshly built image for each run.
- Keep the e2e files outside `frontend/`, for example in a root `e2e/` folder.
- One journey is enough to start: sign in, review, see the result, edit and see it disappear, review again, sign out. A lost-session journey is optional.
- CI builds the image but never starts it. That job is the natural place for the e2e step.

**Phase 5, memory check:**

- In a local trial with a 512 MB limit, 286 successful fake reviews peaked at 321 MB, with no out-of-memory kill. Memory still rose by about 10 MB per pass, so this doesn't prove a stable maximum.
- The app added about 20-30 ms to the fake's response time. A fake can't prove the PRD's 30-second target.
- Suggested check: one script with a warm-up review and 95 measured reviews. Every review succeeds, there is no out-of-memory kill, and peak memory stays under a limit. The research suggests 450 MB; the user hasn't confirmed it.
- Local success doesn't replace a check on Railway. Roadmap question 8 stays open.

## 4. Stack

The base is small in files but dense in tests. All tests passed locally on each date. The baseline is the state after Phase 1, before S-03 and S-07. The latest column adds the visual identity change.

Each cell shows test files / tests.

| Part | 2026-12-30 (baseline) | 2026-12-31 | 2027-01-02 |
|---|---|---|---|
| Backend | 9 / 158 | 13 / 287 | 13 / 287 |
| Frontend | 2 / 47 | 3 / 105 | 4 / 109 |
| E2E | 0 / 0 | 0 / 0 | 0 / 0 |
| Total | 11 / 205 | 16 / 392 | 17 / 396 |

| Layer | Tool | Version | Notes |
|---|---|---|---|
| backend unit + integration | JUnit Jupiter, AssertJ, Mockito, MockMvc | managed by Spring Boot 4.2.1 | A fake local AI server and a simulated Google user already exist |
| database | Testcontainers with PostgreSQL 18 | managed by Spring Boot 4.2.1 | Docker must be running |
| frontend component | Vitest, Testing Library | 5.1.2, 16.3.3 | API responses are simulated |
| e2e | none yet — see Phase 4 | — | Playwright is the chosen tool; latest is 1.66.1, checked: 2026-12-30 |
| AI evaluation | none yet — see Phase 2 | — | The Java pipeline runs the analysis and Python calculates the metrics. When NOT to use: in standard CI, or where a fake AI server can catch the failure. checked: 2026-12-30 |

**Stack grounding tools (current session):**

- Docs: Claude API docs — evaluation guidance is available for Phase 2. Context7 is not available in current session; checked: 2026-12-30
- Search: web search — confirmed that Playwright documents reusing a saved sign-in (https://playwright.dev/docs/auth); checked: 2026-12-30
- Runtime/browser: Playwright MCP is not available in current session, and the plan does not need it; checked: 2026-12-30
- Provider/platform: none used. The GitHub CLI is not installed on this computer; checked: 2026-12-30

## 5. Quality Gates

| Gate | Where | Required? | Catches |
|---|---|---|---|
| lint + typecheck | local + CI | required | syntax and type errors |
| unit + integration | local + CI | required | logic, access, privacy and migration regressions |
| image build | CI | required | a broken production image |
| e2e on critical flows | CI | required after §3 Phase 4 | broken journeys across layers |
| 512 MB check | before a release | required after §3 Phase 5 | running out of memory during several reviews in a row, using a fake AI provider |
| AI evaluation | started by hand, never in standard CI | required after §3 Phase 2, before releasing a prompt, rule or model change | lost accuracy or repeatability |

**AI evaluation budget:**

- Someone starts each run explicitly, after seeing the planned number of calls and the estimated cost. Nothing starts it automatically.
- Each run has a fixed maximum number of calls and stays within the $5 monthly limit, which production analyses also use.
- One full evaluation takes at least 24 calls, about $0.03-0.06 based on the live check and the PRD estimate.
- Use development stories while changing prompts. Keep the golden dataset for the final evaluation.

## 6. Cookbook Patterns

How to add new tests in this project. Each sub-section is filled in once
the relevant rollout phase ships.

### 6.1 Testing screen state and late responses

Use this for anything the review screen shows or hides after an edit, a late answer, an error or a session change.

- **Location:** `frontend/src/features/review/ReviewForm.test.tsx`. The tests render the real routes and replace only `fetch`. The server side of the account check is in `backend/src/test/java/com/speclint/review/ReviewTests.java`.
- **Naming:** describe what the user sees or is protected from, for example "hides the old result as soon as the story is edited".
- **Reference tests:**
  - Edit: "hides the old result as soon as the story is edited"
  - Late answer: "never shows a late result to another user who signed in from another tab"
  - Account switch: "refuses a review and clears the old story when the account changed in another tab"
- **Session changes:** `switchAccount()`, `signedIn = false` and `userCheckFails = true` change what the server answers next.
- **Controlled answers:** `holdAnswer()` keeps the next review running until the test answers it. Don't add `setTimeout` or fixed waits.
- **"Processed" signal:** before asserting that a late answer shows nothing, wait until it has been processed. Usually that means an empty mutation cache. An account refusal empties the cache early, so wait for its message as well.
- **Assertions:** check what is visible or sent, not component state. `fireEvent.change` ignores `readOnly`, so check that property directly.
- **Prove the test:** remove the protected behaviour temporarily and check that the test fails. Simulated answers arrive at once, so a brief wrong state can go unnoticed. Hold the answer, or make the next user check fail.
- **Run:** `npm test` in `frontend/`. For this file only: `npx vitest run src/features/review/ReviewForm.test.tsx`.

### 6.2 Adding an e2e journey

- TBD — see §3 Phase 4 for a full review with isolated sign-in and a fake AI provider.
- **Starting point:** `context/archive/2026-12-31-saved-review-history/simulated-accounts/README.md` runs the real app with a local sign-in server and a fake AI, without production code changes. It is not part of the test suite.

### 6.3 Running the 512 MB release check

- TBD — see §3 Phase 5.

### 6.4 Checking a prompt, rule or model change

- TBD — see §3 Phase 2 for the comparison with the recorded baseline.

### 6.5 Testing an operation on saved reviews

Use this for anything that reads or changes a saved review. S-03 and S-07 shipped these tests. §3 Phase 3 lists the remaining gaps.

- **Location, in `backend/src/test/java/com/speclint/review/`:**
  - `SavedReviewTests.java`: listing, opening, changing and deleting a review, with two users
  - `ReviewTests.java`: saving, retrying, and story text in tables, logs, session and memory
  - `ReviewStoreTests.java`: all-or-nothing saves and deletions. `PrivacyCheckTests.java`: the privacy limits
  - `backend/src/test/java/com/speclint/DatabaseMigrationTests.java`: upgrades with existing data
- **Location, screens:** `frontend/src/pages/SavedReviews.test.tsx`. Its simulated server refuses requests for another account, like the real one.
- **Reference tests:**
  - Second user: `anotherUsersReviewLooksLikeAnUnknownOne`
  - Displayed account: `refusesEveryOperationFromAPageThatDisplaysAnotherAccount`
  - Story text: `theStoryLeavesNoTrace`
  - Failed save: `aFailureWhileWritingFindingsLeavesNothingBehind`
  - Deletion: `deletesOnlyTheChosenReview`, `deletesEveryVersionOfAReview`, `aDeletedReviewCannotBeSavedAgain` and `deletingAReviewGivesNoAnalysisBack`
  - Failed deletion: `aFailureWhileDeletingKeepsTheWholeReview`
  - Account switch on screen: "refuses … after an account switch and moves to the new user"
- **New operation:** add it to `operations()` in `SavedReviewTests`. Then the sign-in, CSRF and displayed-account tests cover it too. Add your own second-user test.
- **Shared application:** keep the same annotations and `@MockitoBean` field names as `ReviewTests`, so the classes share one application and database. Clean up after each test.
- **Failed writes:** `breakFindingTable()` makes PostgreSQL refuse findings with an error that contains the row. That also proves that logs stay clean.
- **Failed deletions:** an ordinary table that references `review` makes the last delete fail. A `TEMP` table can't reference a permanent one. Drop it before the cleanup deletes the reviews.
- **Prove the test:** remove the ownership filter, the account check or the privacy check temporarily, and check that a test fails.
- **Run:** `.\mvnw.cmd test "-Dtest=SavedReviewTests"` in `backend/`, and `npx vitest run src/pages/SavedReviews.test.tsx` in `frontend/`.

### 6.6 Per-rollout-phase notes

**Phase 1, screen state consistency (2026-12-30):**

- An edit now clears the old result or error, and a review is refused if the account changed in another tab. Late answers and failed re-checks already worked and now have regression tests.
- Manual check with two real Google accounts: not run. On 2026-12-30 the user deferred it to roadmap item S-03, which lists the steps. It is still outstanding after S-03 was closed on 2026-12-31, as an accepted risk. Automated tests cover the same behaviour with simulated accounts.

## 7. What We Deliberately Don't Test

Exclusions agreed with the user (Phase 2 interview, Q5).

- **Broad visual regression and screenshots** — the UI is still changing. Re-evaluate when the design is stable.
- **Third-party internals, trivial accessors and framework behaviour**, including Google's sign-in screens — test only SpecLint's side. Re-evaluate if an integration fails in a way our tests miss.
- **More scoring and validation unit tests** — already well covered. Re-evaluate for a specific gap or regression.
- **Coverage targets and repeated scenarios across layers** — they add cost without confidence. Re-evaluate if a layer finds failures the others miss.
- **Large load and stress tests** — the MVP serves 1-10 users. The 512 MB and response-time checks stay. Re-evaluate if usage grows.
- **Paid AI calls in standard CI** — real evaluation runs separately (§5). Re-evaluate only with a new budget decision.

## 8. Freshness Ledger

- Strategy (§1–§5) last reviewed: 2026-12-30
- Test counts last verified: 2027-01-02
- Stack versions last verified: 2026-12-30
- AI-native tool references last verified: 2026-12-30

Refresh (`/10x-test-plan --refresh`) when:

- a new top-3 risk surfaces from the roadmap or archive,
- a recommended tool's `checked:` date is older than three months,
- the project's tech stack changes (new framework, new test runner),
- §7 negative-space no longer matches what the team believes.
