# SpecLint

SpecLint reviews user stories against a fixed set of quality rules and gives each story a
deterministic score. Requirements are in [`context/foundation/prd.md`](context/foundation/prd.md),
and technology decisions are in [`context/foundation/tech-stack.md`](context/foundation/tech-stack.md).

**Status:** users can sign in and out with Google. Story reviews and AI analysis are still to come.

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
- `src/features/<feature>/`: code used by one feature, such as `auth`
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
| `PORT` | `8080` | HTTP port of the application |

### Google sign-in

The application starts without Google credentials, but sign-in then fails. To set it up:

1. In the [Google Cloud Console](https://console.cloud.google.com/), create an OAuth client of type
   **Web application** with these authorized redirect URIs:
   - `http://localhost:5173/api/auth/callback/google`
   - `https://speclint-production.up.railway.app/api/auth/callback/google`
2. Put the client ID and secret in `.env`, and in the service variables on Railway. Never commit them.
3. Restart the backend.

Only the `openid`, `email` and `profile` scopes are requested. While the Google app is in **Testing**,
add each person who needs to sign in as a test user.
