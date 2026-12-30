# Google Sign-In — Plan Brief

> Full plan: `context/changes/google-sign-in/plan.md`

## What & Why

Let users sign in with Google, reach a private start page and sign out. Reviews are private, so every later feature needs to know who is signed in.

## Starting Point

The API already rejects signed-out visitors, but there is no way to sign in and no product screens exist.

## Desired End State

Opening the app signed out leads to a sign-in page. After signing in with Google, users see their start page with their email and a sign-out button.

## Key Decisions Made

| Decision | Choice | Why |
| --- | --- | --- |
| Stored account data | Google ID and creation date only | Enough to link reviews to an owner, with the least personal data |
| Sessions | In server memory, ending after 8 hours without activity | Simplest option; users sign in again after a deployment |
| Google app | Stays in Testing, with `openid`, `email` and `profile` only | The user decides on publishing after external access is tested |
| Sign-in addresses | All under `/api/auth` | No special routing or proxy rules |
| Tests | Simulated Google user | No secrets or network needed in CI |

## Scope

**In scope:**

- Google sign-in, sign-out and accounts
- Sign-in page, private start page and redirects

**Out of scope:**

- Passwords, other providers, roles and account deletion
- Publishing the Google app
- Story input and reviews (S-02)

## Architecture / Approach

Browser → `/api/auth/login/google` → Google → `/api/auth/callback/google` → server session and account → start page, which reads `/api/me`.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Backend sign-in | Sign-in, sign-out, accounts and tests | Weakening the existing API protection |
| 2. Screens | Sign-in page and private start page | Showing private content before the check finishes |
| 3. Real Google check | Proof that it works locally and publicly | Railway may block outbound connections or run short of memory |

**Prerequisites:** Docker running for phase 1; Google credentials from the user for phase 3
**Estimated effort:** one session for phases 1 and 2, plus a short check together

## Open Risks & Assumptions

- Outbound HTTPS from Railway to Google is untested.
- The last push was not deployed, so the deployment settings need checking first.
- While the Google app is in Testing, people who are not listed as test users may be unable to sign in.
- Railway may limit the app to 0.5 GB, and it already uses about 350 MB.

## Success Criteria (Summary)

- A real Google account can sign in and out, locally and at the public address.
- Signed-out visitors never see private pages or data.
