<!-- PLAN-REVIEW-REPORT -->
# Plan Review: Google Sign-In

- **Plan**: context/changes/google-sign-in/plan.md
- **Mode**: Deep
- **Date**: 2026-12-30
- **Verdict**: REVISE; SOUND after the fixes below
- **Findings**: 0 critical, 4 warnings, 1 observation

## Verdicts

Before the fixes:

| Dimension | Verdict |
|-----------|---------|
| End-State Alignment | WARNING |
| Lean Execution | PASS |
| Architectural Fitness | PASS |
| Blind Spots | WARNING |
| Plan Completeness | WARNING |

## Grounding

8/8 paths ✓, symbols ✓, brief↔plan ✓, Progress ✓. The code was checked directly, without a sub-agent.

## Findings

### F1 — A push may not deploy the app

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: End-State Alignment
- **Location**: Phase 3 — Deployment
- **Detail**: Phase 3 relies on a push reaching Railway, but commit `32c2b4e` passed CI and was not deployed. Checks could run against the old version.
- **Fix**: Check the deployment settings before the push, then confirm that Railway runs the pushed commit.
- **Decision**: FIXED

### F2 — The HTTPS proxy setting has no value

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Plan Completeness
- **Location**: Phase 1 — Dependencies and configuration
- **Detail**: Spring Boot picks a default by hosting platform, and Railway is not in its `CloudPlatform` list. Without an explicit value, Google would probably get an `http://` address and refuse sign-in.
- **Fix**: Set `server.request.header.forwarded.strategy: framework`.
- **Decision**: FIXED

### F3 — Only listed test users can sign in

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Blind Spots
- **Location**: Phase 3 — Google credentials
- **Detail**: While the Google app is in Testing, only listed accounts are expected to be able to sign in, which could block a course reviewer. This comes from general knowledge and was not checked in Google's current docs.
- **Proposed fix**: Publish the Google app before others need access, once usage limits work.
- **Decision**: FIXED differently, as the user chose. The app stays in Testing with only the `openid`, `email` and `profile` scopes. Phase 3 tests external user access, and the user then decides whether publishing is necessary. The app is never published automatically.

### F4 — An existing test will probably break

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Plan Completeness
- **Location**: Phase 1 — Security rules
- **Detail**: `WebConfigTests` loads `SecurityConfig` without a database. Once sign-in creates accounts, its setup will probably lack the parts it needs.
- **Fix**: Add the file to phase 1, supply the missing parts and keep all of its existing checks.
- **Decision**: FIXED

### F5 — Session length is not decided

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Blind Spots
- **Location**: Phase 1 — Dependencies and configuration
- **Detail**: The plan sets no limit, so the framework default applies, normally 30 minutes without activity.
- **Fix**: Set the inactivity limit to 8 hours.
- **Decision**: FIXED
