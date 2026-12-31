# SpecLint

SpecLint reviews user stories against a fixed set of quality rules and gives each story a
deterministic score. Requirements are in [`context/foundation/prd.md`](context/foundation/prd.md),
and technology decisions are in [`context/foundation/tech-stack.md`](context/foundation/tech-stack.md).

**Status:** signed-in users can paste a user story and get a score with findings from Claude. Reviews are
saved without the story, and users can reopen them, set their status and delete them. The rule definitions
are still a draft.

## Structure

| Path | Contents |
|---|---|
| `backend/` | Spring Boot application (Java 25, Maven) |
| `frontend/` | React application (TypeScript, Vite) |
| `context/` | Product and planning documents |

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

## Deployment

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
