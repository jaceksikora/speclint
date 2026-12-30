---
date: 2026-12-30T14:52:03+01:00
researcher: Claude (for Jacek Sikora)
git_commit: 310c2ea6f9a575d79246902fd4090146da58c6ea
branch: main
repository: speclint
topic: "Rollout Phase 1: critical journeys and screen state (risks #5 and #7)"
tags: [research, codebase, review-form, session, e2e, memory]
status: complete
last_updated: 2026-12-30
last_updated_by: Claude (for Jacek Sikora)
---

# Research: Critical journeys and screen state

Code references are to commit `310c2ea`. Application code had no uncommitted changes.

- **[read]**: seen in the code.
- **[probe]**: observed on 2026-12-30 in throwaway copies and containers, now removed.
- **[inferred]**: follows from the code but was not run.

## Research question

Ground rollout Phase 1 of `context/foundation/test-plan.md`:

- Where do risks #5 and #7 really fail, and what is the cheapest useful test?
- What does the review screen do today, compared with the product decision of 2026-12-30?
- How can an e2e test sign in and use a fake AI provider without test code in the deployed app?
- How can the 512 MB and response-time check run against the built image?

Open S-03 questions are out of scope.

## Summary

1. **Risk #7 is real, in one place.** After a successful review, editing the text leaves the old score, findings and "Review complete" message on screen. The fix belongs in `ReviewForm.tsx`.
2. **The other half of the decision already works, but has no test.** After a failed re-check, the old result is hidden and the edited text stays.
3. **No existing test asserts the old behaviour**, so none needs rewriting.
4. **The obvious fix has a trap.** Calling `review.reset()` on every change, including during a review, blocks all later submissions. Reset only when no review is running.
5. **Risk #5 can be tested on the unmodified production image.** Settings alone point it at a fake Google and a fake Claude. In a real Chrome, sign-in, review, failed re-check and lost session all worked. No test profile or test endpoint is needed.
6. **512 MB looks safe locally.** After 286 successful fake reviews, peak memory was 321 MB of 512 MB, with no out-of-memory kill. This doesn't replace a check on Railway.
7. **No blocker**, and no correction that must go back to `/10x-test-plan` first.

## Risk #7: a result that doesn't match the text

### What the screen does today

The text and the result are stored separately, and nothing connects them [read]:

- `ReviewForm.tsx:12`: `const [story, setStory] = useState('')`
- `ReviewForm.tsx:49`: `onChange={(event) => setStory(event.target.value)}`
- `ReviewForm.tsx:87`: ``{review.isSuccess && `Review complete. Score: ${review.data.score} out of 100.`}``
- `ReviewForm.tsx:91`: `{review.isSuccess && <ReviewResult review={review.data} />}`

| Situation | Today | Evidence | Existing test |
|---|---|---|---|
| Edit after a success | **Old result and status message stay** | [probe], component and Chrome | None |
| Failed re-check after a success | Old result hidden, edited text kept | [probe], component and Chrome | None. The error tests start without a result |
| Edit after a failure | The error and "Try again" stay | [probe] for the error | None |
| Edit during a review | The browser blocks it: `readOnly={review.isPending}` (`ReviewForm.tsx:50`) | [read] | None checks `readOnly` |
| Late answer after an account switch | Ignored. The new user has an empty form | [probe] | Only for a finished review (`ReviewForm.test.tsx:286`) |
| Sign-out during a review | Form removed and story forgotten | [read] | `ReviewForm.test.tsx:273`, but the answer never arrives |
| Session lost, then submit | Goes to sign-in and the text is lost | [probe], Chrome | `ReviewForm.test.tsx:226` |
| Account switched in another tab, then submit within 60 s | **The review runs, but the page still shows the first email** | [probe] with simulated responses | None |

### Response order

"The last response belongs to the current text" holds during one review for two reasons:

- The text can't be edited while it runs (`ReviewForm.tsx:50`).
- A second submission is refused (`ReviewForm.tsx:22`).

Two answers therefore can't race within one form. A test for out-of-order answers would be speculative. The `readOnly` attribute is what protects this, so test that instead. `fireEvent.change` ignores `readOnly`, so check the attribute itself.

### Session changes

- The user check is reused for 60 seconds (`session.ts:17`). A 401 or 403 from a review repeats it (`review.ts:48-49`).
- The form is tied to the email (`HomePage.tsx:27`), so a different user gets a new form.
- **Remaining gap:** after a switch in another tab, a submission can succeed for user B while the page says user A. The request uses the browser's current cookies (`api.ts:30`), so it would count against B's limit [inferred]. The result still matches the text. Nothing is saved today, but after S-03 the review would be saved to B's account.

### Implementing the product decision

Recommended: call `review.reset()` in the change handler, but only when `review.isSuccess`.

- It clears the result and the status message together [probe].
- Undoing the edit doesn't bring the result back [probe]. This matches "hide it until a new review completes". Comparing the current text with the reviewed text would bring it back, so that option doesn't fit.
- A later review works normally, and the story leaves the mutation cache [probe].

**The trap:** `reset()` detaches the form from the running request (`mutationObserver.ts:188-195` in `@tanstack/query-core` 5.109.0). The `onSettled` callback that clears `submitting.current` (`ReviewForm.tsx:27-29`) then never runs. In the probe, the next click on "Review story" sent nothing.

The note at `ReviewResult.tsx:37-38` says that the result disappears "when you leave or reload the page". It must also mention editing.

### Cheapest useful tests

Component tests in `ReviewForm.test.tsx`. Its `analyze` mock can already hold an answer back (lines 133-145), so no fixed waits are needed.

1. After a success, an edit removes the result region and the "Review complete" message and keeps the new text. Undoing the edit doesn't restore them. A new review shows its result.
2. After a success, an edit and a failed re-check, there is no result and the edited text is still there.
3. While a review runs, the text field is read-only.
4. An answer that arrives after an account switch shows nothing to the new user.

Test 1 should fail before the change. Tests 2-4 describe behaviour that already works, so they are regression tests.

## Risk #5: the whole journey

### What isn't covered today

- Frontend tests replace `fetch` (`ReviewForm.test.tsx:58`).
- `ReviewTests` replaces the analyzer and the clock (lines 87-91) and simulates the user with `oidcLogin()` (line 404).
- `GoogleSignInTests` calls the user service directly (lines 180-192). It never completes a sign-in through the callback address.
- CI builds the image but never starts it (`ci.yml:50-55`).

So no automated test covers these together: the sign-in callback, session and CSRF cookies in a browser, the built React files served by Spring, and the real JSON between the two sides.

### Sign-in without test code in the app

The application reads its Google addresses from Spring settings, and environment variables override them. `GoogleUserService` uses only the ID token (`GoogleUserService.java:31-39`), so the fake needs three endpoints. This worked with the production image [probe]:

| Variable | Value in the probe | Called by |
|---|---|---|
| `SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_GOOGLE_AUTHORIZATIONURI` | `http://localhost:19000/authorize` | Browser |
| `SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_GOOGLE_TOKENURI` | `http://<fake>:19000/token` | App container |
| `SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_GOOGLE_JWKSETURI` | `http://<fake>:19000/jwks` | App container |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Made-up values | - |

The fake signed an RS256 ID token with a key created at startup. It used issuer `https://accounts.google.com`, the made-up client ID as audience, and the `nonce` from the authorization request. The real security checks stayed on.

This is safer than a test profile or test sign-in endpoint, because nothing in the deployed app can skip Google. It also makes a saved sign-in unnecessary: signing in through the fake is quick and part of the journey.

### Fake AI provider

`SPRING_AI_ANTHROPIC_BASEURL` overrides the fixed address in `application.yaml:37` [probe]. The comment there is still right that `ANTHROPIC_BASE_URL` can't redirect stories, but this Spring variable can. It must never be set in production.

- `FakeClaude.java` can't be reused as it is. It is package-private test code that listens only on the loopback address (line 38), so a container can't reach it. Its answer format (lines 84-98) is a good model.
- One small Node script served both fakes, and a control address changed the user, delay and failure mode.
- Pass a made-up `ANTHROPIC_API_KEY`. Don't use `--env-file .env`, as the README command does, because that file may hold the real key.

### Practical constraints

- Open the app at `localhost`. The session cookie is `Secure` (`application.yaml:68`). Chrome accepted it over HTTP on `localhost` [probe]. Safari's engine may not [inferred], so start with Chromium.
- Allow for the limits: 20 reviews per user and 100 in total each UTC day (`UsageLimiter.java:18-20`). Use a new database for each run.
- Keep the e2e files outside `frontend/`, for example in a root `e2e/` folder:
  - `.dockerignore` excludes everything except `backend/` and `frontend/`, so the fakes can't enter the image.
  - Vitest has no `include` setting (`vite.config.ts:17-19`), so it might pick up Playwright `*.spec.ts` files inside `frontend/` [inferred].
- Rebuild the image before each run. The local `speclint:latest` was from 2026-12-29, before the S-02 code.

### Cheapest useful tests

One e2e journey, in Chromium against the built image: open the app signed out, sign in, submit a story, see the score and a finding, edit and see the result disappear, review again, sign out.

A second short journey is optional: lose the session, submit, and arrive at sign-in. It checks that the real 401 and the real screen agree. Removing the `JSESSIONID` cookie simulates this without waiting 8 hours [probe].

Leave error variants in the component and backend tests.

## Memory and response time

### Method that worked

Throwaway network with PostgreSQL 18, the fake server and the built image, started with `--memory=512m --memory-swap=512m`. A script signed in five users through the fake Google and sent 5,000-character stories. The fake answered after 200 ms. Memory came from the container's own counters (`memory.current`, `memory.peak`, `memory.events`).

### Results [probe]

| Step | Successful reviews in the step | Response time p50 / p95 / max | Peak memory so far |
|---|---|---|---|
| After start | 0 | - | 243 MB |
| Browser journey | 1 | - | 289 MB |
| 5 users x 19, one at a time | 95 | 219 / 223 / 230 ms | 304 MB |
| 5 users x 19, 5 at once, longer findings | 95 | 220 / 230 / 246 ms | 312 MB |
| Same again | 95 | 219 / 224 / 236 ms | 321 MB |

- There were no failed reviews in the three measured passes, no out-of-memory kill and no `ERROR` in the log.
- The app added about 20-30 ms to the fake's 200 ms. The first review after startup took 1,351 ms, so do one warm-up review or report it separately.
- The app started in 8.1 s.
- One user's 21st review returned 429, as expected. That separate run added 20 reviews after the last memory reading, so 286 of the 306 successful reviews happened before it.
- Memory still rose by about 10 MB per pass, so these runs don't prove a stable maximum.

### What this does and doesn't show

- Production used 462-473 MB with a 1 GB limit. The heap may use 70% of the container's memory (`Dockerfile:23`), so a larger limit allows a larger heap. The production figure therefore doesn't show how much the app needs [inferred].
- Local success is good evidence, not proof for Railway. Roadmap question 8 stays open until the app runs there with 512 MB.
- A fake can't prove the PRD target of 30 seconds, because Claude takes most of that time. It shows only the time that the app adds.

### Suggested check

One script: start the containers, do a warm-up review, run 95 reviews, then report memory and times. The 95 reviews took 23 s one at a time. Suggested pass criteria: every review succeeds, `oom_kill` is 0, and peak memory stays under an agreed limit. No change to `MaxRAMPercentage` is justified by these results.

## Response guidance: verified or corrected

| Guidance in the test plan | Verdict |
|---|---|
| #5: a few e2e journeys against the built app | Confirmed. One is enough to start, with one optional |
| #5: test sign-in isolated from deployed code | Confirmed, and simpler than expected: settings only |
| #7: frontend tests with controlled timing | Confirmed |
| #7: challenge "the last response belongs to the current text" | Partly speculative. Answers can't race within one form. The real failure is an edit after the answer |
| Hot spot `frontend/src/pages/` | Misleading. The fault is in `frontend/src/features/review/`, which has 2 commits against 4 for `pages/` |
| Hot spot `backend/.../review/` | Weak evidence. No backend fault was found. The gap is between the parts |

## Historical context

- `context/archive/2026-12-30-first-scored-review/reviews/impl-review.md`, F7:
  - "After editing the text, the old score stays": still true.
  - "A new review removes the previous result, even if the new one fails": still true, and now the chosen behaviour.
  - "The text is lost without a message" when a session expires: still true, and left to S-03.
- Same file, F4 (story visible after an account switch): the fix works, also for a late answer [probe].
- Same file, R3: reloading and pressing Back after sign-out still have no test. Not examined here.

## Code references

- `frontend/src/features/review/ReviewForm.tsx:49` - where an edit must hide the result
- `frontend/src/features/review/ReviewForm.tsx:85-91` - status message and result
- `frontend/src/features/review/ReviewResult.tsx:36-39` - note to update
- `frontend/src/features/review/review.ts:37-53` - request, session check, forgetting the story
- `frontend/src/features/auth/session.ts:12-38` - user check and sign-out
- `backend/src/main/resources/application.yaml:24-45` - Google and Claude settings
- `backend/src/main/java/com/speclint/config/SecurityConfig.java:36-42` - sign-in addresses
- `.github/workflows/ci.yml:50-55` - image job that never starts the image

## Open questions for the plan

1. **Error after an edit:** should editing also clear an old error message? The decision covers only results. Recommendation: leave the error, because it says that there is no score.
2. **Wrong email after an account switch in another tab:** recommendation: don't fix it in this phase, but record it for S-03, where it would affect saved data.
3. **Memory limit for the release check:** recommendation: fail above 450 MB, which leaves about 60 MB spare.
4. **CI:** test plan §5 requires e2e in CI after this phase, so the plan needs a step for it. The existing image job is the natural place, because it already builds the image.
