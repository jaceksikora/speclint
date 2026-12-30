<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: Google Sign-In, phases 1 and 2

- **Plan**: context/changes/google-sign-in/plan.md
- **Commits**: 8060edf (phase 1), f4f22ff (phase 2)
- **Date**: 2026-12-30
- **Method**: manual review by the agent that wrote the code. `/10x-impl-review` is not installed.
- **Verdict**: APPROVED; the recommended fixes are applied
- **Findings**: 0 critical, 1 warning, 2 observations

## Plan check

| Planned item | Result |
|---|---|
| Google sign-in, sign-out and 401 for signed-out API calls | Done |
| CSRF protection for changes | Done; `/api/me` also sends the token cookie, which the plan did not foresee |
| Accounts without duplicates | Done; a single database statement |
| Only the Google ID and creation date stored | Confirmed in the local database after a real sign-in |
| Session ends after 8 hours; cookie HTTP-only, SameSite Lax and Secure | Done; Secure is always on, because Tomcat cannot see HTTPS behind Railway |
| Sign-in page, private start page, redirects, error and retry | Done |
| Items under "What We're NOT Doing" | None were built |

## Evidence

- Backend: 18 tests passed. Frontend: 8 tests, lint and build passed, including the F1 fix.
- Tests failed when the protected behaviour was broken on purpose, in both phases.
- The user signed in locally with a real Google account. No email address, warning or error appeared in the backend log.

## Findings

### F1 — Signing out can get stuck in a second tab

- **Severity**: WARNING
- **Location**: `frontend/src/features/auth/session.ts`, `useSignOut`
- **Detail**: Signing out in one tab removes the CSRF cookie. Signing out in another open tab then returns 403, and "Try again" keeps failing until the app next rechecks the session. The user is already signed out, but the page says otherwise.
- **Fix**: After a failed sign-out, check the session again. A signed-out user then goes to the sign-in page. Add a test.
- **Decision**: FIXED

### F2 — Sign-in does not work in the local production image

- **Severity**: OBSERVATION
- **Location**: `README.md`, "Build the production image"
- **Detail**: That image runs on port 8080, but only the port 5173 address is registered with Google, so Google refuses the sign-in.
- **Fix**: Say so in the README.
- **Decision**: FIXED

### F3 — Unfinished sign-ins stay in memory for 8 hours

- **Severity**: OBSERVATION
- **Location**: `backend/src/main/resources/application.yaml`, session timeout
- **Detail**: Each click on "Sign in with Google" creates a small session, even if the visitor never finishes. Heavy automated traffic could use up memory on Railway. This is unlikely for a demo.
- **Fix**: None now. Watch memory use in check 3.7.
- **Decision**: ACCEPTED by the user
