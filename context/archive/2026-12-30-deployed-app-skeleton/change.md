---
change_id: deployed-app-skeleton
title: Deploy the app skeleton to a public HTTPS address
status: archived
created: 2026-12-30
updated: 2026-12-30
archived_at: 2026-12-30T13:24:56Z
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

- [x] Memory limit: still 1 GB in Railway's metrics. The 0.5 GB limit is an open risk, tracked in the risk register of `context/foundation/infrastructure.md` and as roadmap question 8.
- [x] Outbound HTTPS from Railway to Anthropic. Real reviews worked on 2026-12-30. Google works, because the user signed in on the public site.
- [x] Automatic deployment: the push of `cab5a19` deployed by itself. Railway showed `WAITING` while CI ran, then built and deployed.
- [x] Add the Deployment section to the README (plan phase 2).

After deploying `cab5a19` with Google sign-in:

- The page returns 200, `/api/me` returns 401 when signed out, and migration V2 was applied.
- The sign-in address leads to Google with the correct `https://` return address.
- Memory was 368 MB, with a 676 MB peak in the last hour that covers two deployments. Railway still shows a 1 GB limit. After a real sign-in it was 359 MB, with a 377 MB peak over 15 minutes.

After deploying `7f68736` with story analysis (S-02):

- `/` and `/reviews` return the SpecLint page over HTTPS, and `/api/anything` returns 401 when signed out.
- PostgreSQL is 18.7, and migration V3 was applied without errors.
- Railway waited for CI: the last CI job passed at 13:16:21 UTC, and the build started at 13:16:30.
- Memory was 462-473 MB after two real reviews, below 512 MB. Railway still shows a 1 GB limit, so the 0.5 GB limit of the Free plan remains untested in production.

Acceptance, 2026-12-30: all eight steps are ticked.

- Phase 1 was checked again on `7f68736`. Phase 2 closed with the documentation push `cab5a19`, and `7f68736` confirmed it.
- 1.5: the account is verified and shows Trial Plan. Calls to Google and Anthropic work, so it isn't a Limited Trial.
- 2.3: the user can see the remaining trial credit and knows where to check it.
