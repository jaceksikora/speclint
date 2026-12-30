---
change_id: deployed-app-skeleton
title: Deploy the app skeleton to a public HTTPS address
status: planned
created: 2026-12-30
updated: 2026-12-30
archived_at: null
---

## Notes

F-01 from @context/foundation/roadmap.md

### Infrastructure status, 2026-12-30

The app was already deployed on 2026-12-29, before this plan was written: https://speclint-production.up.railway.app. Do not create the Railway project again.

Checked:

- The page returns 200 over HTTPS, and `/api/anything` returns 401 when signed out.
- The database runs PostgreSQL 18.7, and its schema is up to date.
- The app uses about 350 MB of memory. Usage was about $0.12 after 21 hours.
- The user verified the Railway account. The dashboard shows Trial Plan with $5 of usage, 2 vCPU and 0.5 GB of memory per service.

Still to check:

- [ ] Memory limit: the dashboard says 0.5 GB per service, but Railway's metrics still show 1 GB for the running app. If 0.5 GB applies after the next deployment, only about 150 MB is spare. Measure again after adding sign-in and AI.
- [ ] Outbound HTTPS from Railway to Anthropic. Not tested yet; check it in S-02. Google works, because the user signed in on the public site.
- [x] Automatic deployment: the push of `cab5a19` deployed by itself. Railway showed `WAITING` while CI ran, then built and deployed.
- [x] Add the Deployment section to the README (plan phase 2).

After deploying `cab5a19` with Google sign-in:

- The page returns 200, `/api/me` returns 401 when signed out, and migration V2 was applied.
- The sign-in address leads to Google with the correct `https://` return address.
- Memory was 368 MB, with a 676 MB peak in the last hour that covers two deployments. Railway still shows a 1 GB limit. After a real sign-in it was 359 MB, with a 377 MB peak over 15 minutes.
