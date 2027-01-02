# SpecLint

SpecLint helps Business Analysts improve a user story before refinement. Claude checks the story against 10
fixed quality rules, and SpecLint calculates the score itself with fixed, versioned penalties.

**Live app:** <https://speclint-production.up.railway.app> (sign in with a Google account)

| Document | Contents |
|---|---|
| [PRD](context/foundation/prd.md) | Requirements, quality rules and scoring model |
| [Roadmap](context/foundation/roadmap.md) | What is done, what is planned and open questions |
| [Test plan](context/foundation/test-plan.md) | Risks, test rollout and how to add tests |
| [Tech stack](context/foundation/tech-stack.md) | Technology decisions |
| [Infrastructure](context/foundation/infrastructure.md) | Hosting decision and its risks |
| [AGENTS.md](AGENTS.md) | Engineering rules for AI agents and people |
| [Archived changes](context/archive/) | Plans, research, reviews and verification of completed work |

## Problem and users

Business Analysts have no standardized, measurable way to check a user story while writing it. Missing
validation rules and negative scenarios then surface later, in refinement, implementation or testing, and cause
repeated clarification rounds.

SpecLint is for **Business Analysts** who want to check a story before refinement. Product Owners, QA Engineers
and Software Developers are secondary users.

## How it works

1. Sign in with a Google account.
2. Read the privacy notice and paste an English user story.
3. Start the review. Claude evaluates the story against the 10 rules.
4. SpecLint validates the answer, calculates the score and shows the findings, each with a recommendation.
5. The review is saved without the story, if it passes the privacy check.
6. Reopen the review later, set its status or delete it.

To check an improved story, start a new review. Comparing versions within one review is planned.

### AI analysis and scoring

The AI decides only whether each rule is passed, failed or not applicable, and writes the findings. An answer
is rejected without a score unless it has exactly one valid result for each rule. The same rule results
always give the same score:

- The score starts at 100. Each failed rule costs its points once, however many findings it has.
- High severity costs 15 points, medium 10 and low 5. If all 10 rules fail, the score is 0.
- Severities and points are fixed in the code, never taken from the AI.
- Each saved review records the model, prompt, rule set and scoring versions.

The AI's own results can differ between runs, so the same story can get a different score.

## Scope

### Implemented

- **Account:** sign in with Google and sign out. Every user sees only their own reviews.
- **Review:** read the privacy notice, paste a story of up to 5,000 characters, and get a score, a breakdown
  by rule, and findings with their severity, explanation and recommendation.
- **Saved reviews:** each review is saved without the story. Users can list and reopen their reviews, set a
  status and delete them.
- **Safeguards:** daily usage limits, a 60-second timeout, a privacy check before saving, and checks that
  reject incomplete AI answers.

### Planned, not built yet

These are PRD requirements that the current version doesn't meet.

| Feature | PRD | Roadmap |
|---|---|---|
| Submit a revised story in the same review and compare the versions | FR-009, FR-010 | S-04 |
| Dismiss a finding and reopen it | FR-008 | S-06 |
| Questions to clarify with the Product Owner | FR-006 | S-08 |
| Measured accuracy and repeatability of the AI's findings | Success criteria | S-05, waiting for confirmed rule definitions |

### Known limitations

- The rule definitions are still a draft, and the AI's accuracy hasn't been measured. A score of 100 means
  only that no violations were found.
- There are no automated browser tests of a complete user journey yet.
- The privacy check finds copied text, email addresses and phone numbers. It can't recognize paraphrased
  confidential details.
- Sessions are kept in memory, so a restart or deployment signs everyone out.
- Reliable operation with 512 MB of memory isn't proven.

Risks accepted for the MVP:

- The production database has no automatic backups.
- Switching between two real Google accounts hasn't been tested, only between two simulated users.
- Some manual checks of the visual design were skipped, such as the phone header and keyboard use. Scripts covered
  part of them. Only Chrome was checked, without a screen reader. See the
  [results](context/archive/2026-12-31-visual-identity/visual-check/README.md#manual-results-2-january-2027).

Open checks are in the roadmap's [open questions](context/foundation/roadmap.md#open-roadmap-questions), and hosting
risks in the [risk register](context/foundation/infrastructure.md#risk-register).

## How CRUD works

The main resource is a **review**: the score, the result of each rule and the findings.

| Operation | What the user does | API |
|---|---|---|
| Create | Submits a story. The completed review is saved automatically if it passes the privacy check. | `POST /api/analyses` |
| Read | Opens the list of saved reviews, or one review | `GET /api/reviews`, `GET /api/reviews/{id}` |
| Update | Sets the status to New, In progress or Completed | `PATCH /api/reviews/{id}` |
| Delete | Confirms the permanent deletion of a review and all its findings | `DELETE /api/reviews/{id}` |

Only the status can be edited. The score and findings record what the analysis found, so they never change.
If saving fails, `POST /api/reviews/{id}/save` tries again without another analysis.

Every operation requires sign-in and works only on the user's own reviews. Another user's review gets the
same "not found" answer as one that doesn't exist.

## Structure

| Path | Contents |
|---|---|
| `backend/` | Spring Boot application (Java 25, Maven) |
| `frontend/` | React application (TypeScript, Vite) |
| `context/foundation/` | Product, planning and test documents |
| `context/archive/` | Plans, research and reviews of completed changes |

In production, Spring Boot serves the compiled React application, so there is one deployment.

Frontend conventions:

- `src/app/`: application setup and routes
- `src/pages/`: one component per route
- `src/features/<feature>/`: code used by one feature, such as `auth` or `review`
- `src/components/ui/`: shadcn/ui components
- `src/lib/`: shared helpers
- Tests sit next to the code they cover, as `*.test.tsx`.

## Prerequisites

- JDK 25
- Node.js 24 (22.22 or later also works)
- Docker, running

Maven doesn't need to be installed; use the wrapper. Commands below work in PowerShell. On macOS,
Linux or Git Bash, use `sh mvnw` instead of `.\mvnw.cmd`.

## Run locally

1. Create your local configuration, then replace the placeholders in `.env`:

   ```
   cp .env.example .env
   ```

2. Start PostgreSQL on `localhost:5433`:

   ```
   docker compose up -d --wait
   ```

3. Start the backend on <http://localhost:8080>. Flyway applies the migrations at startup.

   ```
   cd backend
   .\mvnw.cmd spring-boot:run
   ```

4. In a second terminal, start the frontend on <http://localhost:5173>. It forwards `/api` to the backend.

   ```
   cd frontend
   npm ci
   npm run dev
   ```

Stop the database with `docker compose down`. Adding `-v` also deletes its data.

## Test and check

| Where | Command | What it does |
|---|---|---|
| `backend/` | `.\mvnw.cmd verify` | Runs all tests and builds the JAR. Docker must be running, because Testcontainers starts a real PostgreSQL. |
| `frontend/` | `npm run lint` | Runs Oxlint |
| `frontend/` | `npm test` | Runs the Vitest tests |
| `frontend/` | `npm run build` | Type-checks and builds |

If Windows blocks Oxlint with an "Application Control policy" error, run the lint in Docker from the
repository root instead:

```
docker build -t speclint-lint --target frontend .
docker run --rm speclint-lint npm run lint
```

### Testing strategy

Tests follow the risks in the [test plan](context/foundation/test-plan.md), not a coverage target. Each risk
is tested at the cheapest level that gives a reliable answer.

All 396 tests passed locally on 2 January 2027: 287 backend tests in 13 files and 109 frontend tests in 4 files.

| Risk | Main tests |
|---|---|
| The screen shows a result for different text or another account (#7) | `ReviewForm.test.tsx`, which checks what the user sees |
| A user reaches another user's review (#4) | `SavedReviewTests`, with two users and a real PostgreSQL |
| Story text or personal data is stored (#3) | `PrivacyCheckTests` and `ReviewTests` |
| A failed save, deletion or migration damages saved data (#6) | `ReviewStoreTests` and `DatabaseMigrationTests` |

Google and Claude are simulated, so tests are free and repeatable.

Three things aren't covered yet: complete journeys in a real browser (#5), and the accuracy (#1) and
repeatability (#2) of the AI's findings. The test plan shows what remains for each risk.

## AI-assisted development

SpecLint is developed with Claude Code and the 10xDevs workflow. The developer makes the product decisions,
accepts risks and approves deployments.

1. **Foundation:** the PRD, technology choice, hosting research, roadmap and test plan come first. They are in
   `context/foundation/`.
2. **Each change:** plan, implement in phases with tests, review the result against the plan, then archive.
   Larger changes also start with research.
3. **Rules:** [`AGENTS.md`](AGENTS.md) sets the boundaries for architecture, privacy, access and testing.

The evidence is in the repository:

- [`context/archive/`](context/archive/) keeps the plans, research, reviews and verification results.
  [Saved review history](context/archive/2026-12-31-saved-review-history/) is a complete example.
- Commits made with Claude have a `Co-Authored-By` line.

The course's own skills and `CLAUDE.md` aren't in the repository, because they are course materials.

## Build the production image

```
docker build -t speclint .
```

To run it against the local database:

```
docker run --rm -p 8080:8080 --env-file .env -e DB_HOST=host.docker.internal speclint
```

Google sign-in doesn't work in this local container, because only the port 5173 address is registered
with Google. Use the development setup to test sign-in.

## CI/CD and deployment

[GitHub Actions](.github/workflows/ci.yml) runs three jobs on every pull request and every push to `main`:

| Job | Checks |
|---|---|
| `backend` | All backend tests, with a real PostgreSQL, and the JAR build |
| `frontend` | Lint, tests, type check and build |
| `image` | Production Docker image build |

Railway deploys `main` by itself after all jobs pass. GitHub Actions has no deployment step or production secrets.

The app runs on Railway at <https://speclint-production.up.railway.app>, next to a private PostgreSQL
service. Platform details are in [`infrastructure.md`](context/foundation/infrastructure.md).

The `speclint` service needs these variables:

| Variable | Value |
|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | References to the PostgreSQL service |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | From the Google Cloud Console |
| `ANTHROPIC_API_KEY` | From the Claude Console. Without it, story analysis is off. |

Railway sets `PORT` itself. Don't set it by hand.

To deploy:

1. In the service settings, check that `main` is the deployment branch and that automatic deployment and
   **Wait for CI** are on.
2. Push to `main`. Railway should build the Dockerfile after CI passes, and Flyway applies new migrations
   at startup.
3. Check that the active deployment shows the pushed commit. Then open the public address and sign in.

Build and application logs are on each deployment's page in Railway. To undo a bad release, roll back to
an earlier deployment there. A rollback does not reverse database migrations.

## Configuration

| Variable | Default | Purpose |
|---|---|---|
| `DB_HOST` | `localhost` | PostgreSQL host |
| `DB_PORT` | `5433` | PostgreSQL port |
| `DB_NAME` | `speclint` | Database name |
| `DB_USER` | none | Database user |
| `DB_PASSWORD` | none | Database password |
| `GOOGLE_CLIENT_ID` | `not-configured` | Google OAuth client ID |
| `GOOGLE_CLIENT_SECRET` | `not-configured` | Google OAuth client secret |
| `ANTHROPIC_API_KEY` | `not-configured` | Claude API key. Every analysis is a paid call. |
| `PORT` | `8080` | HTTP port of the application |

### Story analysis

Stories are sent to Anthropic's Claude API, so use only synthetic, public or approved anonymised stories.
SpecLint doesn't store or log them.

- **Limits:** 20 analyses a day for each user and 100 in total, counted from midnight UTC. Failed analyses
  count too. A user can run one analysis at a time, and each stops after 60 seconds.
- **Budget:** in the Claude Console, use prepaid credit with auto-reload off. That is the hard spending limit.
- **Setup:** put the key in `.env`, and in the service variables on Railway. Never commit it. Then restart
  the backend.
- **Switching it off:** remove the variable and restart or redeploy.

Never set `ANTHROPIC_LOG`: it makes the Anthropic library print stories to the log. While it is set,
SpecLint keeps story analysis off.

Automated tests never call the real API, even if a key is set.

### Saved reviews

Each completed review is saved for the signed-in user, who alone can open it, change its status (New,
In progress or Completed) or delete it. The story itself is never saved.

- **Privacy check:** a result that contains copied story text, an email address or a phone number is shown
  but not saved. The page says why.
- **Failed save:** the user can try again for 30 minutes without another analysis. The result waits in the
  server's memory, so a restart or signing out removes it. If the user signs out while the
  analysis is still running, a failed save stays there until the 30 minutes end.
- **Deletion:** after a confirmation, the review is deleted permanently with all its findings. It can't be
  restored, and the daily analysis limits stay the same.
- **Account changes:** saved review requests name the account that the page displays. If another account is
  signed in, the server refuses them and the page clears the previous user's data.

### Google sign-in

The application starts without Google credentials, but sign-in then fails. To set it up:

1. In the [Google Cloud Console](https://console.cloud.google.com/), create an OAuth client of type
   **Web application** with these authorized redirect URIs:
   - `http://localhost:5173/api/auth/callback/google`
   - `https://speclint-production.up.railway.app/api/auth/callback/google`
2. Put the client ID and secret in `.env`, and in the service variables on Railway. Never commit them.
3. Restart the backend.

Only the `openid`, `email` and `profile` scopes are requested. With only these scopes, Google
doesn't enforce the test user list, even while the app is in **Testing**
([Google's documentation](https://support.google.com/cloud/answer/15549945?hl=en)). Expect that anyone with a
Google account can sign in and use the shared daily limit.
