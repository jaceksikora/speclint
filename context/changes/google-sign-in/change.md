---
change_id: google-sign-in
title: Sign in and out with a Google account
status: implemented
created: 2026-12-30
updated: 2026-12-30
archived_at: null
---

## Notes

S-01 from @context/foundation/roadmap.md

### Phase 3 status, 2026-12-30

- Passed, tested by the user: signing in and out locally, and signing in, staying signed in and signing out on the public site.
- Passed, measured on Railway: 359 MB of memory in use, with a 377 MB peak over 15 minutes. The target is below 512 MB.
- Postponed as accepted risks: cancelling at Google (3.6) and external user access (3.8). See "Accepted Risks" in `plan.md`.
- The Google app stays in Testing. No decision on publishing has been made.
