# SpecLint

SpecLint reviews user stories against a fixed set of quality rules and gives each story a
deterministic score. Requirements are in [`context/foundation/prd.md`](context/foundation/prd.md),
and technology decisions are in [`context/foundation/tech-stack.md`](context/foundation/tech-stack.md).

**Status:** project setup only. Sign-in, AI analysis and all product features are still to come.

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

## Configuration

| Variable | Default | Purpose |
|---|---|---|
| `DB_HOST` | `localhost` | PostgreSQL host |
| `DB_PORT` | `5433` | PostgreSQL port |
| `DB_NAME` | `speclint` | Database name |
| `DB_USER` | none | Database user |
| `DB_PASSWORD` | none | Database password |
| `PORT` | `8080` | HTTP port of the application |
