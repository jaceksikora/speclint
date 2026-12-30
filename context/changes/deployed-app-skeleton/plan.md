# Deployed App Skeleton Implementation Plan

## Overview

Put the current app skeleton and its database on Railway at a public HTTPS address, with deployments that wait for CI. This is roadmap item F-01.

## Current State Analysis

The Dockerfile, CI workflow and environment variables already suit Railway, but nothing is deployed. No application code needs to change.

## Desired End State

The public address shows the SpecLint page over HTTPS, `/api/anything` returns 401, and a push to `main` deploys only after CI passes.

### Key Discoveries:

- With a 512 MB limit, the local image started in about 8 seconds and used 249 MB after 300 requests (measured 2026-12-30). Recheck after adding sign-in and AI.
- The app reads `PORT` and the `DB_*` variables: `backend/src/main/resources/application.yaml`.
- CI already runs on pushes to `main`, which Wait for CI requires: `.github/workflows/ci.yml:3`.
- Tests expect PostgreSQL 18: `backend/src/test/java/com/speclint/DatabaseMigrationTests.java`. Railway's docs do not state their default version.
- A Limited Trial restricts outbound network access, which would block Google sign-in and Claude later.

## What We're NOT Doing

- Google sign-in, its secrets and the HTTPS proxy setting (S-01)
- The Claude API key (S-02)
- Custom domain, preview deployments, monitoring and automated backups
- Any paid plan, unless the user approves it

## Implementation Approach

The user creates the account and signs in. The agent then runs the setup with the Railway CLI, checking each command's `--help` first, and uses the dashboard steps in `infrastructure.md` for anything the CLI cannot do.

## Critical Implementation Details

- **State sequencing**: create the database and set the variables before the first app deployment, because Flyway needs the database at startup.
- **Debug & observability**: never print variable values. Set `DB_*` as references to the database service, so no password passes through the chat or the shell.

## Phase 1: Deploy the skeleton

### Overview

Create the Railway project, database and app service, then check the public address.

### Changes Required:

#### 1. Account and CLI (user)

**File**: none

**Intent**: Create a Railway account with GitHub connected, install the CLI and sign in with `railway login`. Give Railway access to the `speclint` repository only.

**Contract**: `railway whoami` succeeds, and the account shows a Full Trial. If it shows a Limited Trial, stop and agree on a fallback before continuing.

#### 2. Railway project (agent)

**File**: none (Railway configuration)

**Intent**: Create one project with a PostgreSQL service and an app service connected to the GitHub repository's `main` branch. Use Amsterdam for both if a region choice is available.

**Contract**: The app service has `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` and `DB_PASSWORD` set as references to the database's `PG*` variables. The database runs PostgreSQL 18; if the default differs, use the 18 image before storing any data. The healthcheck path is `/`.

#### 3. Public address (agent)

**File**: none (Railway configuration)

**Intent**: Generate a Railway domain for the app service only. The database stays private.

**Contract**: One public HTTPS address, recorded in the README in Phase 2.

### Success Criteria:

#### Automated Verification:

- The public address returns 200 over HTTPS and serves the SpecLint page
- `/api/anything` on the public address returns 401
- The deployment logs show the migration applied on PostgreSQL 18, with no errors

#### Manual Verification:

- The page opens in the user's browser
- Railway shows a Full Trial and memory use below 512 MB

**Implementation Note**: Pause here for the user's confirmation before Phase 2.

---

## Phase 2: Confirm automatic deployment

### Overview

Turn on Wait for CI, then use a small documentation push to prove it works.

### Changes Required:

#### 1. Wait for CI

**File**: none (Railway configuration)

**Intent**: Turn on Wait for CI for the app service, so a failing build never reaches the public address.

**Contract**: The setting is on. The option may be available only in the dashboard; if so, the user clicks it.

#### 2. Deployment notes

**File**: `README.md`

**Intent**: Add a short Deployment section covering the public address, how deployment is triggered, how to read logs and how to roll back.

**Contract**: No secrets or variable values. Link to `infrastructure.md` for details instead of repeating them. State that a rollback does not reverse database migrations.

### Success Criteria:

#### Automated Verification:

- After the push, the public address still returns 200 and `/api/anything` returns 401

#### Manual Verification:

- Railway shows the deployment waiting for CI, then deploying after CI passes
- The remaining trial credit is visible and the user knows where to check it

---

## Testing Strategy

### Unit Tests:

- None; no application code changes.

### Integration Tests:

- The existing CI workflow covers the backend, frontend and image build.

### Manual Testing Steps:

1. Open the public address in a browser.
2. Reload it on a client-side path such as `/reviews`; the app should load, not a server error.

## Performance Considerations

Trial services get 1 GB of memory and the Free plan gives 0.5 GB. Trial services do not sleep, so they use credit continuously. The upgrade rule in `infrastructure.md` applies.

## Migration Notes

The database starts empty. To undo everything, delete the Railway project, which needs the user's explicit approval.

## References

- Platform research: `context/foundation/infrastructure.md`
- Roadmap item: F-01 in `context/foundation/roadmap.md`
- Railway: [free trial](https://docs.railway.com/pricing/free-trial), [GitHub deployments](https://docs.railway.com/deployments/github-autodeploys)

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Deploy the skeleton

#### Automated

- [x] 1.1 The public address returns 200 over HTTPS and serves the SpecLint page — 7f68736
- [x] 1.2 `/api/anything` on the public address returns 401 — 7f68736
- [x] 1.3 The deployment logs show the migration applied on PostgreSQL 18, with no errors — 7f68736

#### Manual

- [x] 1.4 The page opens in the user's browser — 7f68736
- [x] 1.5 Railway shows a Full Trial and memory use below 512 MB — 7f68736

### Phase 2: Confirm automatic deployment

#### Automated

- [x] 2.1 After the push, the public address still returns 200 and `/api/anything` returns 401 — cab5a19

#### Manual

- [x] 2.2 Railway shows the deployment waiting for CI, then deploying after CI passes — cab5a19
- [x] 2.3 The remaining trial credit is visible and the user knows where to check it — cab5a19
