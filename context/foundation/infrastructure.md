---
project: speclint
researched_at: 2026-12-29
recommended_platform: Railway
runner_up: Fly.io
context_type: mvp
tech_stack:
  language: Java 25
  framework: Spring Boot 4.2.1
  runtime: JVM in a Docker container, PostgreSQL
---

## Current State

Added 2027-01-02. The sections below are the research of 2026-12-29, kept as the record of the decision. Only the risk register is updated.

- **Running:** the app and a private PostgreSQL 18 on Railway, at <https://speclint-production.up.railway.app>. On 2027-01-02, `/` returned 200 and `/api/reviews` returned 401 without sign-in.
- **Deployment:** a push to `main` runs `.github/workflows/ci.yml`. Railway waits for CI, then builds the Dockerfile. The health check path is `/`.
- **Last recorded deployment check:** `fb1211f` with migration V4, on 2026-12-31. See `context/archive/2026-12-31-saved-review-history/deployment-plan.md`.
- **Plan:** Railway Trial. The 30 days end around 28 January 2027 if they started with the first deployment on 2026-12-29. Check the exact date in Railway.
- **Setup and variables:** the README has the current list. "Getting Started" below was written before Google sign-in and the Claude API were added.

## Recommendation

**Deploy on Railway.**

Railway runs the existing Dockerfile and PostgreSQL in one project, for $0 and without a payment card. This matches `tech-stack.md` and the interview answers: lowest cost, a training project, no platform experience, one region and the database on the same platform.

Fly.io scored slightly higher (5 against 4.5) because it allows 1 GB of memory on its free plan. The user chose Railway after seeing the risks. Railway needs no card, and on the Free plan services stop when the credit runs out, so there is no surprise bill.

Nothing was deployed or tested during this research. Prices and limits were checked on 2026-12-29 and can change.

## Platform Comparison

Pass = 1, Partial = 0.5, Fail = 0.

| Platform | CLI-first | Managed | Agent-readable docs | Stable deploy API | MCP / integration | Total |
|---|---|---|---|---|---|---|
| Fly.io | Pass | Pass | Pass | Pass | Pass | 5 |
| Railway | Partial | Pass | Pass | Pass | Pass | 4.5 |
| Render | Partial | Pass | Pass | Pass | Pass | 4.5 |
| Vercel | Partial | Pass | Pass | Partial | Pass | 4 |
| Cloudflare | Partial | Partial | Pass | Partial | Pass | 3.5 |
| Netlify | - | - | - | - | - | Dropped |

- **Fly.io:** deploys, rolls back and shows logs from the CLI. $5 of monthly usage is free with a card; managed PostgreSQL uses $4 of it. Going over $5 bills the whole month. [Free plan](https://docs.fly.io/about/free-plan.md), [PostgreSQL plan](https://docs.fly.io/postgres/developer-plan.md)
- **Railway:** $5 of monthly usage without a card. No CLI rollback command was found, but the dashboard and API support it. [Free plan](https://docs.railway.com/pricing/free-plan), [rollback API](https://docs.railway.com/integrations/api/manage-deployments)
- **Render:** the free app has 0.1 CPU and 512 MB. The free database becomes inaccessible after 30 days; keeping it costs $6.30 a month with a free app. No CLI rollback command was found. [Free tier](https://render.com/docs/free.md), [pricing](https://render.com/pricing)
- **Vercel:** Java runs only through the container runtime (**beta**). Users report Spring Boot missing an undocumented startup limit of about 25-29 seconds. PostgreSQL comes from partners. [Container runtime](https://vercel.com/docs/functions/runtimes/container)
- **Cloudflare:** containers need the $5 paid plan, extra proxy code and an external PostgreSQL provider, about $10 a month in total. The replacement scheduling option is in **public beta**. [Pricing](https://developers.cloudflare.com/containers/platform/pricing/)
- **Netlify:** dropped, because it has no documented Java or Docker runtime. [Functions](https://docs.netlify.com/build/functions/get-started.md)

### Shortlisted Platforms

#### 1. Railway (Recommended)

One place for the app and database, no card, and a hard stop instead of overage charges on the Free plan. The main weakness is memory: 0.5 GB per service on the Free plan.

New accounts first get a 30-day trial with a one-time $5 credit and 1 GB of memory per service. It covers the 10 January 2027 deadline if the credit lasts.

| Stage | Memory per service | Price | Notes |
|---|---|---|---|
| Trial | 1 GB | $0 | $5 once, 30 days, region choice available |
| Free | 0.5 GB | $0 | $5 a month, forced sleep when idle, no region choice for services without a volume |
| Hobby | Higher limits | $5 minimum | Includes $5 of usage; needs payment |

Estimated usage at [published rates](https://docs.railway.com/pricing/plans), assuming 0.25 GB for PostgreSQL and light CPU use:

| Setup | Usage per month | How long $5 lasts |
|---|---|---|
| Always awake, 1 GB app | about $13 | about 11 days |
| Always awake, 0.5 GB app | about $8 | about 18 days |
| Awake about 60 hours, 1 GB app | about $1 | the whole month |

#### 2. Fly.io

More memory on the free plan, a Frankfurt region and a full CLI. It ranked second in the final choice because it needs a card, and exceeding the $5 allowance bills the whole month (about $12 if always on at 1 GB).

#### 3. Render

Easy to start and allows long requests. The slow free CPU, 512 MB limit and 30-day database make it the weakest of the three.

## Anti-Bias Cross-Check: Railway

### Devil's Advocate — Weaknesses

1. **Memory:** the Free plan's 0.5 GB may be too small. Users report Spring Boot using [350-500 MB](https://station.railway.com/questions/higher-ram-usage-with-spring-boot-b45b07a8) and [crashing at 0.5 GB](https://station.railway.com/questions/issue-on-springboot-project-memory-usage-e1f21742). The Dockerfile lets the heap use 70% of memory, which leaves only about 150 MB for everything else.
2. **The app may never sleep:** an open database connection counts as activity. Spring's default connection pool keeps connections open, so the $5 could run out in the middle of the month.
3. **Blocked deployments:** in summer 2026, Railway [confirmed a peak-hours restriction](https://station.railway.com/questions/free-tier-singapore-peak-hours-restricti-d6a9e7b0) on free-tier deployments, shown to one user as 8 AM-8 PM. Whether it still applies, or affects the trial, is unknown.
4. **Short rollback window:** images are kept for [24 hours](https://docs.railway.com/pricing/plans#image-retention-policy) on Free and Trial.
5. **No automatic backups by default** below the Pro plan. Availability on the Free plan was not confirmed.

### Pre-Mortem — How This Could Fail

The app was deployed to the trial and worked well, so nobody looked further. The trial's 1 GB of memory hid how much the app really needed. The connection pool kept the database busy, nothing slept, and the $5 credit disappeared in eleven days. Both services stopped while a reviewer was trying to open the link.

The project moved to the Free plan. With half the memory, the app crashed during its first analyses, because the AI and sign-in libraries had been added after the last memory check. The fix was ready in the afternoon, but free deployments were blocked until the evening.

A rushed migration then damaged the saved reviews. Rolling back restored the old application, but not the database. No backup had been made, because everyone assumed that a managed platform created them automatically.

Upgrading to the $5 plan would have solved most of this, but nobody had decided when to upgrade. The mistake was not choosing Railway. It was treating the trial as proof that the Free plan would work, and never checking usage, memory, sleep behaviour or backups before the deadline.

### Unknown Unknowns

- **The trial and Free plan behave differently.** Trial services do not sleep by default and get twice the memory. When the trial ends, services stop until you switch plans and redeploy.
- **An unverified account has restricted outbound network access.** That could block Google sign-in and the AI provider. Verification is automatic and uses the connected GitHub account; Railway does not accept manual requests.
- **The first request after sleep may return a 502 error** while the app starts.
- **Sleeping and redeploying end in-memory sessions.** Users must sign in again unless sessions are stored in PostgreSQL. Never put story text in a session.
- **Spring Boot 4.2 renamed the proxy setting.** Google sign-in redirects need `server.request.header.forwarded.strategy`. Older guides use `server.forward-headers-strategy`. Boot sets it automatically only on cloud platforms it recognises; Railway was not confirmed as one.

## Operational Story

- **Preview deploys**: off by default; can be enabled per pull request in Project Settings > Environments. Keep them off for the MVP, because each one uses credit. Sealed variables are not copied to them.
- **Secrets**: stored as service variables in Railway. Seal the Google client secret and AI provider key: sealed values cannot be read back in the dashboard, API or CLI. To rotate one, create a new key at the provider, update the variable, redeploy, then revoke the old key.
- **Rollback**: Deployments tab > three dots > Rollback, or the `deploymentRollback` API mutation. It restores the image and variables, within 24 hours on Free and Trial. **Database migrations are not reversed**, so keep each migration compatible with the previous app version.
- **Approval**: a human approves the first production deployment, plan changes, secret rotation, database restore and any deletion. An agent may read logs, status and usage. Deployments follow the user's explicit instructions.
- **Logs**: `railway logs` streams the app logs, `railway logs --build` shows the build, and `railway logs --lines 100` returns recent lines. Add `--json` for structured output. Logs must never contain story text.

## Risk Register

| Risk | Source | Likelihood | Impact | Mitigation |
|---|---|---|---|---|
| **Open:** app runs out of memory at 0.5 GB | Devil's advocate | H | H | Measured on 2026-12-30: 462-473 MB after two production reviews, but with a 1 GB limit. With a 512 MB limit, only the start was tested. **Before the trial ends**, run the image with a 512 MB limit and do several reviews in a row. Lower `MaxRAMPercentage` if needed. Fallback: Hobby. |
| **Open:** connection pool prevents sleep and uses up the credit | Devil's advocate | H | M | Not configured yet (2027-01-02). Let the pool release idle connections (`minimum-idle: 0` with a short `idle-timeout`), then confirm in Railway that both services sleep. |
| **Open:** trial credit runs out before or during the certification review | Pre-mortem | M | H | Check usage daily during the trial. Upgrade to Hobby if less than $2 remains before submission. Projects due on 10 January 2027 are reviewed for up to two weeks, so the app should stay up until about 24 January. |
| Free deployments blocked during the day | Research finding | M | H | Deploy the skeleton early to find out. Do not leave a deployment for the last day. Fallback: Hobby. |
| **Resolved 2026-12-30:** account not verified, outbound calls restricted | Unknown unknowns | M | H | The account is verified, and calls to Google and Anthropic work. |
| Data loss after a faulty migration | Pre-mortem | L | H | Take a `pg_dump` before each migration. Railway's own backups aren't available on the current plan (checked 2026-12-31). Skipped for V4 by user decision. Test migrations with Testcontainers. |
| Slow or failed first request after sleep | Unknown unknowns | H | M | Open the app a few minutes before a demo. Measure the 30-second analysis target on an awake app. |
| **Resolved 2026-12-30:** Google sign-in redirects to `http://` | Unknown unknowns | M | M | `server.request.header.forwarded.strategy` is set, and sign-in works on the deployed address. |
| Health checks keep the app awake | Research finding | L | M | Railway repeats health checks after deployment; their effect on sleep was not verified. Check it during the first deployment. |
| **Open:** secrets can be read back from Railway | S-02 release review | L | H | `ANTHROPIC_API_KEY` isn't sealed, so anyone with access to the Railway project can read it. Seal it in the dashboard, then check `GOOGLE_CLIENT_SECRET` too. |
| **Resolved 2026-12-31:** short outage during each deployment | Deployment of `32315f8` | H | M | No health check was set on Railway, although the F-01 plan required `/`. Railway sent traffic to the new version before it was ready, and two requests returned 502. The path is `/` since 2026-12-31. Confirmed with the deployment of `fb1211f`: 91 of 91 requests returned 200. |
| Prices or limits change | Research finding | M | L | Check the plan page again before the trial ends. |

**Upgrade rule:** move to Hobby ($5 minimum) if the app fails at 0.5 GB, a deployment is blocked close to a deadline, or credit will not last until submission.

## Getting Started

These steps use the existing root `Dockerfile` and the variables in `application.yaml`. The application already reads `PORT`.

1. Run the image locally with `--memory=512m` and confirm that it starts and stays up.
2. Create a Railway account and connect GitHub, then check that it is a **Full Trial**.
3. Install the CLI with `npm i -g @railway/cli`, then run `railway login` and `railway init`.
4. Add the database with `railway add --database postgres`, then add the GitHub repository as a second service. If region choice is available, select Amsterdam for both.
5. Set these variables on the app service, assuming the database service is named `Postgres`:

   | Variable | Value |
   |---|---|
   | `DB_HOST` | `${{Postgres.PGHOST}}` |
   | `DB_PORT` | `${{Postgres.PGPORT}}` |
   | `DB_NAME` | `${{Postgres.PGDATABASE}}` |
   | `DB_USER` | `${{Postgres.PGUSER}}` |
   | `DB_PASSWORD` | `${{Postgres.PGPASSWORD}}` |

6. Turn on **Wait for CI** in the service settings. The existing workflow already runs on pushes to `main`. Then create the public address with `railway domain`, and check `/` and one `/api` route.

## Out of Scope

The following were not evaluated in this research:

- Docker image configuration
- CI/CD pipeline setup
- Production-scale architecture (multi-region, HA, DR)
