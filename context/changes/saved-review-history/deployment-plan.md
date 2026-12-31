# Deployment plan: migration V4

Prepared 2026-12-31. The user approved the health check, the push and one paid review on the same day. All three are done. See "Results".

## Results, 2026-12-31

Times are local (UTC+1).

| Check | Result |
|---|---|
| CI for `fb1211f` | Backend, frontend and image jobs passed ([run](https://github.com/jaceksikora/speclint/actions/runs/52943319305)) |
| Deployment | `fb1211f` active at 10:56, started in 7 seconds |
| Migration | V3 to V4 applied, no warnings or errors |
| Availability | 91 of 91 requests to `/` returned 200 between 10:54:02 and 10:58:05, including the switch. No 502 errors |
| Without sign-in | `/api/me` and `/api/reviews` return 401, `POST /api/analyses` returns 403 |
| Sign-in with Google | Works |
| One paid review, submitted by the user at 11:00 | `Review 3C86548F`, score 75, 3 findings, saved. The analysis took 9.9 seconds, with 3,403 input and 1,782 output tokens |
| Reopening and status | The user reopened the review and set it to In progress. The status was still there after a reload |
| Log privacy | The story's marker, SILVERPINE, is in none of the app, HTTP or database logs. After startup the app wrote one line about the review, with only its duration and token counts |
| Memory | 408 MB after the start, 474 MB after the review, with a 1 GB limit. The 653 MB peak was during the switch between versions |

- **Not checked on the live site:** signing out and in again with this review, and direct access to the database. Check 5.12 covers signing out and in, locally with a real account.
- **Finding text:** all app log lines since the start were read, so this doesn't depend on a search word.
- **Memory:** only about 40 MB below 512 MB, similar to the 462-473 MB before S-03. Roadmap question 8 stays open.
- **Quick rollback** to `5d66ba6` is possible until about 10:56 on 2027-01-01.

## Findings before deployment

| Topic | State on 2026-12-31 |
|---|---|
| Production version | `5d66ba6`, database at V3 (V3 from the 2026-12-30 log) |
| Railway backups | **Not available.** The plan limit is 0 backups. No backups or schedules exist, and point-in-time recovery is off |
| Backup method | `pg_dump` inside the PostgreSQL container, over `railway ssh`. The database stays private |
| SSH | No key is registered with Railway, so `pg_dump` isn't possible yet |
| Database | PostgreSQL 18, 103 MB of a 500 MB volume |
| Deployment trigger | A push to `main`, after CI passes |
| Health check | Not set at first, now `/`. The deployment of `32315f8` returned two 502 errors for this reason |
| Memory | 448 MB of a 1 GB limit, before this change |
| Rollback | Railway keeps the old image for only 24 hours after it is replaced (Trial and Free) |

## Risk

V4 only creates four tables. It doesn't change existing rows, and PostgreSQL undoes the whole migration if it fails.

Rehearsed locally on 2026-12-31 with PostgreSQL 18, both production images and three synthetic accounts:

| Check | Result |
|---|---|
| `5d66ba6` on an empty database, then `pg_dump` | V3, dump created |
| `751641b` on that database | V4 applied, accounts unchanged |
| Dump restored into a second database, then `751641b` | V4 applied, accounts unchanged |
| `5d66ba6` on the V4 database (rollback) | Starts and answers. Flyway only warns that the database is newer |

Not rehearsed: `pg_dump` through `railway ssh`, real data, and sign-in or reviews in these containers.

## Decision: no backup for this deployment

On 2026-12-31 the user decided to skip the production backup and accepted the residual risk.

- **Reason:** the product is an early MVP, and V4 only adds tables and was verified locally.
- **Risk:** if production data were damaged, it could not be restored. Today that means account IDs and usage times. No saved reviews exist yet.
- **Scope:** this deployment only. Decide again before the next migration, because saved reviews will exist by then.

The backup method, for later use, needs an SSH key registered with `railway ssh keys add`. Run it in Git Bash, because PowerShell 5.1 damages binary output, and keep the file outside the repository. It has not been tested on Railway:

```bash
railway ssh --service Postgres 'pg_dump -U "$PGUSER" -d "$PGDATABASE" -Fc --no-owner --no-privileges' > ~/speclint-backups/<name>.dump
```

## Before deployment

1. **Health check: done on 2026-12-31.** `/` returned 200 without sign-in. The path is now `/` with a 300 second timeout. Railway didn't redeploy, so the next deployment is the first to use it.

## Deployment

2. **Push (approved).** Check that the working tree is clean and `origin/main` is still `5d66ba6`. Then run `git push origin main`. This starts CI and then the deployment. It makes no AI call.
3. Wait until CI passes and the active deployment shows the pushed commit. Signed-in users must sign in again, because sessions are kept in memory.

## Afterwards

Without a paid call:

4. `/` returns 200, `/api/me` and `/api/reviews` return 401.
5. The log shows that V4 was applied, and no errors.
6. After signing in, the saved reviews page shows an empty list. This needs the user.
7. Record memory use. Above 512 MB, the app may not fit the Free plan after the trial (roadmap question 8).

With **one paid AI call (separate approval)**, for check 5.13:

8. Review one synthetic story. Check that it says "Saved", reopen it, change its status, then sign out and in again.
9. Check that the logs contain no story or finding text. Record memory use again.

Checks 5.10 and 5.11 with two real Google accounts stay open. Deploying doesn't close them.

## If something goes wrong

| Problem | Action |
|---|---|
| CI fails | Nothing is deployed. Fix it locally |
| V4 or the start fails | With the health check, the old version stays active. The database stays at V3 if V4 failed, or is at V4 if a later step failed. Both work with the old version. Read the log before trying again |
| The new version misbehaves | Roll back to `5d66ba6` in the Railway dashboard. V4 stays, and the old version works with it |
| More than 24 hours later | Use **Redeploy** on the old deployment, which rebuilds it, or revert the commits and push |
| Existing data is damaged | Stop using the app and ask the user. There is no backup to restore. Keep the damaged database as it is |

Never edit V4 after it has run in production, and never drop its tables to undo it.

## Sources

- [Backups](https://docs.railway.com/volumes/backups), [plans and image retention](https://docs.railway.com/pricing/plans), [health checks](https://docs.railway.com/deployments/healthchecks), [SSH](https://docs.railway.com/cli/ssh)
- The backup limit comes from Railway's API (`maxBackupsCount: 0`), because the documentation doesn't list it by plan.
