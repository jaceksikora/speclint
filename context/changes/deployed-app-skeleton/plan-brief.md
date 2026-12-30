# Deployed App Skeleton — Plan Brief

> Full plan: `context/changes/deployed-app-skeleton/plan.md`

## What & Why

Put the current app skeleton and its database on Railway at a public HTTPS address. Doing this before building features exposes hosting problems while they are cheap to fix, and it unblocks the first scored review (S-02).

## Starting Point

The Dockerfile, CI and environment variables are ready, but nothing is deployed. No application code needs to change.

## Desired End State

The SpecLint page opens at a public address. A push to `main` deploys by itself, but only after CI passes.

## Key Decisions Made

| Decision | Choice | Why | Source |
| --- | --- | --- | --- |
| Platform | Railway | No payment card, and the app and database sit in one place | Research |
| Setup | The agent, using the CLI after the user signs in | Less clicking for the user | Plan |
| Memory | No tuning now | 249 MB used under a 512 MB limit | Plan |
| Database version | PostgreSQL 18 | Matches the tests | Plan |
| HTTPS proxy setting | Left to S-01 | Only sign-in redirects need it | Plan |

## Scope

**In scope:**

- Railway project, database, app service, variables and public address
- Wait for CI and a short README section

**Out of scope:**

- Google sign-in, the Claude API key and a custom domain
- Preview deployments, monitoring, automated backups and paid plans

## Architecture / Approach

GitHub `main` → CI passes → Railway builds the Dockerfile → one app service with a public address → private PostgreSQL service.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Deploy the skeleton | A working public address | The account gets a Limited Trial with restricted network access |
| 2. Confirm automatic deployment | Deployments that wait for CI, and README notes | The setting may need the dashboard |

**Prerequisites:** a Railway account connected to GitHub, and the CLI installed and signed in by the user
**Estimated effort:** one session across two phases

## Open Risks & Assumptions

- Memory use will grow when sign-in and AI are added, so measure it again then.
- The app does not sleep during the trial, so the $5 credit runs down continuously.
- Railway's default PostgreSQL version is not documented and must be checked.

## Success Criteria (Summary)

- The page opens at the public address, and the API rejects signed-out calls.
- Railway waits for CI before deploying a push to `main`.
