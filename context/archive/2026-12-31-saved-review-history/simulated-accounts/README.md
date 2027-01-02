# Account checks with two simulated users

Repeats check 3.10 (5.10 and 5.11 in `plan.md`) without Google or paid AI calls. It is evidence and a starting point for the e2e journey in `test-plan.md` §3 Phase 4. It is not part of the test suite or CI.

| File | Purpose |
|---|---|
| `fakes.mjs` | Local stand-ins for Google sign-in (port 9100) and the Claude API (port 9101) |
| `run.mjs` | Drives Chrome with two tabs, then checks the page, the API and the database |

The real frontend, backend, sign-in code, sessions, CSRF protection and PostgreSQL are used. Only configuration points to the stand-ins, so production code needs no bypass.

## Run it

You need Docker running, Google Chrome installed, and ports 8080, 5173, 9100 and 9101 free. Use PowerShell, and start each terminal in the repository root.

1. Stand-ins:

   ```powershell
   node context/archive/2026-12-31-saved-review-history/simulated-accounts/fakes.mjs
   ```

2. Backend, with a throwaway database:

   ```powershell
   $env:GOOGLE_CLIENT_ID = 'simulated-client'
   $env:GOOGLE_CLIENT_SECRET = 'simulated-secret'
   $env:ANTHROPIC_API_KEY = 'test-key'
   $env:SPRING_AI_ANTHROPIC_API_KEY = 'test-key'
   $env:SPRING_AI_ANTHROPIC_BASE_URL = 'http://127.0.0.1:9101'
   $google = 'SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_GOOGLE'
   Set-Item "env:${google}_AUTHORIZATIONURI" 'http://127.0.0.1:9100/authorize'
   Set-Item "env:${google}_TOKENURI" 'http://127.0.0.1:9100/token'
   Set-Item "env:${google}_JWKSETURI" 'http://127.0.0.1:9100/jwks'
   cd backend
   .\mvnw.cmd spring-boot:test-run
   ```

   Close this terminal afterwards. Otherwise a later normal start would use these values too.

3. Frontend: `cd frontend`, then `npm run dev`.

4. When the backend has started, run the checks from a temporary folder, so nothing is added to the project:

   ```powershell
   $dir = New-Item -ItemType Directory "$env:TEMP\speclint-accounts-$(Get-Random)"
   Copy-Item context/archive/2026-12-31-saved-review-history/simulated-accounts/run.mjs $dir
   cd $dir
   npm init -y
   npm install playwright-core@1.66.1
   node run.mjs
   ```

It should end with `ALL PASSED`, and it saves one screenshot for each check in that folder. Restart the backend before another run, because the checks expect an empty database. After archiving, use the folder's new path.

## For the later Playwright integration

- **Reuse:** the provider settings above, the ID token in `fakes.mjs`, and two tabs in one browser context for the account switch.
- **Issuer:** the token must keep `https://accounts.google.com` as its issuer, because Spring's built-in Google settings check it.
- **Wrong email:** `run.mjs` records every page change, so it also notices a wrong state that lasts only a moment.
- **Replace:** the hard-coded ports, the database lookup through `docker`, and the one-run-per-database limit.

## Not covered

Google's own sign-in and account selection, and a person looking at the page.
