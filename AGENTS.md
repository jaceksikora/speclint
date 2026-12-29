# SpecLint engineering guide

SpecLint helps a Business Analyst improve an English user story before refinement. A score of 100 means no violations were detected. It does not certify readiness.

## Start here

- Read the relevant sections of `context/foundation/prd.md` for behavior and `context/foundation/tech-stack.md` for technology decisions. Use `shape-notes.md` for background. Flag conflicts that affect the requested change.
- Check `git status --short --branch`. Preserve existing changes, ignored course files and local configuration. Keep commits, pushes and deployments within the user's explicit instructions.
- Never run `git clean -x`, `git clean -X` or any equivalent that can remove ignored files. Get explicit approval before `git reset --hard`, `docker compose down -v` or any other destructive operation.
- Use `README.md`, the Maven wrapper, npm lockfile and `.github/workflows/ci.yml` for the actual setup and check commands. Distinguish implemented features from planned work.
- Keep each change focused on one coherent feature or defect. It may cover several related requirements. Reference the applicable PRD requirement IDs, such as FR-003, in the summary. Avoid unrelated refactoring. Update the relevant tests and documentation when behavior changes.

## Application boundaries

- Keep one deployable application. Spring Boot serves the built React frontend and owns the REST API under `/api`. During development Vite proxies API requests. Keep API failures out of the SPA fallback.
- In `backend/`, use Java 25, Spring Boot, constructor injection and explicit request/response DTOs. Keep controllers thin. Put use cases and transaction boundaries in services. Keep scoring and comparisons pure and independent of Spring, HTTP and the AI provider.
- Use PostgreSQL and Flyway. Add new versioned migrations for schema changes. Never modify an applied migration.
- In `frontend/`, preserve the existing React, Vite and strict TypeScript conventions. Keep route setup in `src/app`, screens in `src/pages`, shared UI in `src/components/ui` and reusable helpers in `src/lib`. Put feature-specific code in `src/features/<feature>/`, created only when a feature needs it. Use existing dependencies first.
- Show loading, empty, error, retry and unsaved states. Use visible labels, keyboard-accessible controls and text alongside color cues.
- Python is for offline evaluation. Exercise the Java analysis pipeline and measure its outputs in Python. Avoid a second implementation of scoring or prompt logic.

## Privacy and access

- Only synthetic, public or approved anonymized inputs are eligible. Use synthetic data for development. Keep original stories out of persistent storage, session records, logs, traces, analytics, exception reports and test artifacts. Do not log prompts or raw provider responses.
- Keep secrets out of Git and browser bundles. Use placeholders in `.env.example`. Never print secrets or render model output as trusted HTML.
- Use server-side sessions for Google sign-in. Check ownership on every operation involving a review, version or finding. Test access with two users. Keep test authentication isolated from deployed code.
- Apply the PRD privacy checks to every generated text field before saving, including retries. If blocked, show the result temporarily and explain why it was not saved. Preserve the last saved version.

## Analysis invariants

- Treat pasted text as untrusted input. Validate the response before scoring. Require exactly one result per SPEC-001 through SPEC-010. Reject unknown or duplicate IDs and invalid statuses. SPEC-002, 003, 004 and 006 always apply to analyzable requirements.
- FAILED requires findings. PASSED and NOT_APPLICABLE require none. Reject invalid or incomplete results without a score or saved version.
- Follow the PRD precedence for overlapping defects. Use versioned application rules for severity and penalties. Deduct each failed rule once. Dismissing or reopening a finding never changes the score.
- Compare consecutive saved versions by rule ID. Only FAILED to PASSED means resolved. Keep counts and flag differing model, prompt, rule or scoring versions.
- Configure timeouts, retries and usage limits explicitly. Stop an analysis that exceeds 60 seconds and offer a manual retry. Count every analysis sent for processing toward the PRD usage limits, including failed ones.
- A repeated submission while an analysis is running must not start a second analysis or create a second saved version. If saving fails, keep the result visible, mark it as not saved and retry only the save, without another provider call.

## Verify and report

- See `README.md` for detailed setup.
- Backend on Windows from `backend/` — `.\mvnw.cmd verify`. On Linux use `./mvnw verify`. Docker must be running for the Testcontainers PostgreSQL tests. Verify Flyway migrations.
- Frontend from `frontend/` — use `npm ci` for a fresh install, then `npm run lint`, `npm test` and `npm run build`. If Windows blocks Oxlint, use the Docker command in `README.md`. Keep OS protections in place.
- Apply boundary value analysis where limits exist. Current PRD values:
  - Score: 0 and 100.
  - Input: empty, 5,000 and 5,001 characters.
  - Copied text: 7 and 8 consecutive words. Quoted passages: 3 and 4.
  - Timeout: just under and just over 60 seconds, using a controlled clock or mocked delay.
  - Usage: 20th and 21st daily analysis per user, 100th and 101st across the product, and a second concurrent analysis.
- Cover malformed responses, rule transitions, privacy and cross-user access. Mock the AI provider in routine tests. Keep calibration, golden and adversarial examples separate. Run paid evaluations only within an agreed budget.
- For deployment changes, check the built container, the React root and an API route. Report checks actually run, failures, skipped checks and remaining risks. Never report a remote CI run based on local checks alone.
