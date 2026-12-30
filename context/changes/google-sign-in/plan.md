# Google Sign-In Implementation Plan

## Overview

Let a user sign in with Google, reach a private start page and sign out. This is roadmap item S-01 (FR-001, FR-014, FR-015).

## Current State Analysis

Every `/api` endpoint already returns 401 to signed-out visitors, but there is no way to sign in. There are no accounts, no API endpoints and no product screens.

## Desired End State

A signed-out visitor who opens a protected page is sent to sign-in. After Google sign-in they reach their start page, see their email and can sign out. This works on the user's computer and at the public address.

### Key Discoveries:

- The security setup to extend: `backend/src/main/java/com/speclint/config/SecurityConfig.java`.
- Spring Boot 4.2.1 provides `spring-boot-starter-security-oauth2-client` and a matching test starter.
- Spring Security 7.2.1 has built-in CSRF support for single-page apps: `CsrfConfigurer.spa()`.
- `server.forward-headers-strategy` is deprecated in Boot 4.2; the replacement is `server.request.header.forwarded.strategy`.
- Unknown paths outside `/api` return the React page: `backend/src/main/java/com/speclint/config/SpaWebConfig.java`.

## What We're NOT Doing

- Local passwords or password recovery. FR-015 does not apply without passwords.
- Other sign-in providers, roles or account deletion
- Saving email, name or picture
- Publishing the Google app. It stays in Testing until the user decides otherwise.
- Persistent sessions: users sign in again after a restart or deployment
- Story input or reviews (S-02)

## Implementation Approach

Use Spring Security's standard Google sign-in with server-side sessions. Keep every sign-in address under `/api/auth`, so the development proxy and page routing need no special cases. Tests use a simulated Google user and never contact Google.

## Critical Implementation Details

- **Startup without credentials**: an empty client ID stops Spring from starting. Use a harmless placeholder default, so tests, CI and the deployed app still start before real credentials exist.
- **Development proxy**: Vite must keep the original host. Otherwise Google returns the user to port 8080 instead of the frontend.
- **HTTPS proxy**: Railway ends HTTPS before the app, so forwarded headers must be honoured or Google rejects the `http://` redirect address.

## Phase 1: Backend sign-in

### Overview

Add Google sign-in, sign-out, the current-user endpoint and accounts.

### Changes Required:

#### 1. Dependencies and configuration

**File**: `backend/pom.xml`, `backend/src/main/resources/application.yaml`, `.env.example`

**Intent**: Add the sign-in starters and read the Google credentials from the environment. Set safe session cookie options and honour forwarded headers.

**Contract**: `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET`, with placeholder defaults. Scopes are only `openid`, `email` and `profile`. The session cookie is HTTP-only with SameSite Lax, and Secure over HTTPS. Sessions end after 8 hours without activity (`server.servlet.session.timeout: 8h`). Set `server.request.header.forwarded.strategy: framework` explicitly, because Spring Boot does not recognise Railway.

#### 2. Security rules

**File**: `backend/src/main/java/com/speclint/config/SecurityConfig.java`, `backend/src/test/java/com/speclint/config/WebConfigTests.java`

**Intent**: Turn on Google sign-in and sign-out while keeping 401 for signed-out API calls and CSRF protection for changes.

**Contract**: Sign-in starts at `GET /api/auth/login/google` and returns to `/api/auth/callback/google`. Success redirects to `/`; failure or cancellation redirects to `/sign-in?error`. `POST /api/auth/logout` ends the session and returns 204. `WebConfigTests` loads `SecurityConfig` without a database, so supply any parts it now needs and keep all its existing checks.

#### 3. Accounts

**File**: `backend/src/main/resources/db/migration/V2__app_user.sql`, new package `backend/src/main/java/com/speclint/account/`

**Intent**: Create the account on first sign-in and reuse it afterwards, so later slices can link reviews to an owner.

**Contract**: Table `app_user` with a generated `id`, a unique `google_subject` and `created_at`. Simultaneous first sign-ins must not create duplicates or fail.

#### 4. Current user

**File**: `backend/src/main/java/com/speclint/account/`

**Intent**: Tell the frontend who is signed in.

**Contract**: `GET /api/me` returns `{ "email": string }`, or 401 when signed out. The email comes from the session and is never stored or logged.

### Success Criteria:

#### Automated Verification:

- `.\mvnw.cmd verify` passes in `backend/`
- Tests cover `/api/me` signed in and signed out, sign-out, and a change request rejected without a CSRF token
- Tests show that two sign-ins by one Google user create one account, and that two users get separate accounts
- A test shows that forwarded HTTPS headers produce an `https://` redirect address

---

## Phase 2: Screens

### Overview

Add the sign-in page and the private start page.

### Changes Required:

#### 1. Session handling

**File**: `frontend/src/features/auth/`, `frontend/src/lib/`, `frontend/vite.config.ts`

**Intent**: Load the current user, guard private pages and send the CSRF token with changes. Keep the original host in the development proxy.

**Contract**: 401 from `/api/me` means signed out, and is not shown as an error. Any other failure shows a message with a retry button. Nothing is kept in persistent browser storage.

#### 2. Pages and routes

**File**: `frontend/src/app/AppRoutes.tsx`, `frontend/src/pages/`

**Intent**: Add a `/sign-in` page with a Google button, and make the start page private with the email and a sign-out button.

**Contract**: Signed-out visitors to private pages go to `/sign-in`, and signed-in visitors to `/sign-in` go to `/`. A failed sign-in shows a clear message. Signing out clears cached data.

### Success Criteria:

#### Automated Verification:

- `npm run lint`, `npm test` and `npm run build` pass in `frontend/`
- Tests cover the signed-out redirect, the signed-in start page, the load error with retry, and sign-out

---

## Phase 3: Real Google check

### Overview

Prove sign-in with a real Google account, locally and at the public address.

### Changes Required:

#### 1. Google credentials (user)

**File**: `.env` (git-ignored) and Railway service variables

**Intent**: Create a Google web client and set its ID and secret in both places. The user enters the values; they never pass through the chat. Keep the Google app in Testing, with the user's own account as a test user.

**Contract**: Never publish the Google app automatically. Allowed redirect addresses:

- `http://localhost:5173/api/auth/callback/google`
- `https://speclint-production.up.railway.app/api/auth/callback/google`

#### 2. Setup notes

**File**: `README.md`

**Intent**: Document the two variables and redirect addresses, and update the project status.

**Contract**: No secret values.

#### 3. Deployment

**File**: none (Railway)

**Intent**: Before the push, check that automatic deployment from `main` and Wait for CI are on, because commit `32c2b4e` passed CI but was not deployed. Push after the user approves, confirm that Railway runs the pushed commit, then check the public address. This also tests outbound HTTPS from Railway to Google and the memory limit.

**Contract**: Record the results in `context/changes/deployed-app-skeleton/change.md`.

#### 4. External user access

**File**: none (Google Cloud Console)

**Intent**: Find out whether someone other than the user can sign in while the app is in Testing, then let the user decide whether publishing is necessary.

**Contract**: Try a second Google account that is not a listed test user, then add it as a test user and try again. Record both results and the user's decision in `context/changes/google-sign-in/change.md`.

### Success Criteria:

#### Automated Verification:

- Railway runs the pushed commit
- After deployment, the public page returns 200 and `/api/me` returns 401 when signed out
- The sign-in address on the public site redirects to Google with an `https://` return address

#### Manual Verification:

- The user can sign in and out locally with a real Google account
- The user can sign in and out at the public address
- Cancelling at Google returns to the sign-in page with a message
- Railway memory use after sign-in stays below 512 MB
- External user access is tested and the user's decision on publishing is recorded

---

## Testing Strategy

### Unit Tests:

- Frontend route guards and error states, with simulated API responses

### Integration Tests:

- Security rules and accounts, using a simulated Google user and a real PostgreSQL container

### Manual Testing Steps:

1. Open `/` signed out and confirm that the sign-in page appears.
2. Sign in, reload the page and confirm that you stay signed in.
3. Sign out, press Back and confirm that the private page does not load.

## Performance Considerations

The app uses about 350 MB on Railway before this change. Measure it again after deployment.

## Migration Notes

`V2__app_user.sql` only adds a table, so the previous app version still runs if a rollback is needed.

## References

- Roadmap item: S-01 in `context/foundation/roadmap.md`
- Requirements: FR-001, FR-014, FR-015 and Access Control in `context/foundation/prd.md`
- Open infrastructure checks: `context/changes/deployed-app-skeleton/change.md`

## Accepted Risks

The user postponed these checks on 2026-12-30. They have not passed, so they stay unchecked below.

| Check | Risk accepted | What is known | When to check |
| --- | --- | --- | --- |
| 3.6 Cancelling at Google | A real cancellation might not show the expected message | A simulated cancellation returns to `/sign-in?error`, locally and on the public site | Before the project is submitted |
| 3.8 External user access | People who are not listed as test users, such as a course reviewer, may be unable to sign in | Not tested. The Google app stays in Testing, and no decision on publishing has been made | Before anyone else needs access |

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Backend sign-in

#### Automated

- [x] 1.1 `.\mvnw.cmd verify` passes in `backend/` — 8060edf
- [x] 1.2 Tests cover `/api/me` signed in and signed out, sign-out, and a change request rejected without a CSRF token — 8060edf
- [x] 1.3 Tests show that two sign-ins by one Google user create one account, and that two users get separate accounts — 8060edf
- [x] 1.4 A test shows that forwarded HTTPS headers produce an `https://` redirect address — 8060edf

### Phase 2: Screens

#### Automated

- [x] 2.1 `npm run lint`, `npm test` and `npm run build` pass in `frontend/` — f4f22ff
- [x] 2.2 Tests cover the signed-out redirect, the signed-in start page, the load error with retry, and sign-out — f4f22ff

### Phase 3: Real Google check

#### Automated

- [x] 3.1 Railway runs the pushed commit — cab5a19
- [x] 3.2 After deployment, the public page returns 200 and `/api/me` returns 401 when signed out — cab5a19
- [x] 3.3 The sign-in address on the public site redirects to Google with an `https://` return address — cab5a19

#### Manual

- [x] 3.4 The user can sign in and out locally with a real Google account — cab5a19
- [x] 3.5 The user can sign in and out at the public address — cab5a19
- [ ] 3.6 Cancelling at Google returns to the sign-in page with a message
- [x] 3.7 Railway memory use after sign-in stays below 512 MB — cab5a19
- [ ] 3.8 External user access is tested and the user's decision on publishing is recorded
