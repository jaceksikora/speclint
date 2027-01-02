---
starter_id: spring
package_manager: maven
project_name: speclint
hints:
  language_family: multi
  team_size: solo
  deployment_target: railway
  ci_provider: github-actions
  ci_default_flow: auto-deploy-on-merge
  bootstrapper_confidence: verified
  path_taken: custom
  quality_override: false
  self_check_answers:
    typed: true
    from_official_starter: true
    conventions: true
    docs_current: true
    can_judge_agent: false
  has_auth: true
  has_payments: false
  has_realtime: false
  has_ai: true
  has_background_jobs: false
---

## Why this stack

SpecLint is a solo, after-hours MVP due 10 January 2027, for 1-10 users, with sign-in, an external AI provider and private review history. Spring Boot leads because the developer can confidently review Java, and its explicit types suit the deterministic scoring and rule validation at the core of the product. React with strict TypeScript was chosen over the cheaper Thymeleaf + HTMX option for its educational and portfolio value; the developer accepts the added delivery risk. React experience is basic, so frontend work relies on strict typing, static analysis, automated tests and focused reviews. Both parts ship as one modular monolith on Railway to keep operations simple. Python is used only to calculate evaluation metrics, never in production.

## Confirmed decisions

This section goes beyond the standard hand-off format, which can name only one starter.

**Scaffolding:** do not run `/10x-bootstrapper` for this project. It supports one starter in the repository root. Use Spring Initializr for `backend/` and `npm create vite` (`react-ts` template) for `frontend/`, and preserve `context/`, `.claude/`, `.agents/` and `CLAUDE.md`.

| Area | Decision |
|---|---|
| Backend | Java 25, Spring Boot 4.2.1, Spring AI 2.1.1, Maven Wrapper, Spring Web, Spring Security, Spring Data JPA, PostgreSQL, Flyway, Bean Validation |
| Authentication | Google Sign-In (OAuth2 / OpenID Connect), server-side sessions, no local passwords |
| Frontend | React, strict TypeScript, Vite, Tailwind CSS, shadcn/ui, Lucide, React Router, TanStack Query, Oxlint (the Vite template's default) |
| AI provider | Anthropic Claude API, Claude Haiku 5.5 (`claude-haiku-5-5`), set through configuration. Sonnet 5.6 is the first alternative if Haiku misses the PRD's accuracy targets. Spending limit: $5 a month. |
| Architecture | Modular monolith, one Git repository, one production deployment; Spring Boot serves the compiled React application |
| Testing | JUnit Jupiter, AssertJ, Mockito, Testcontainers, Spring MockMvc, Playwright for critical workflows, a limited number of Vitest tests |
| AI evaluation | Separate Python module with pytest, pandas and scikit-learn. Java runs the production analysis pipeline on the datasets and exports JSON; Python calculates and reports the metrics. Evaluation datasets stay independent. |
| Infrastructure | Docker, Docker Compose for local PostgreSQL, GitHub Actions, Railway; automatic deployment only after CI succeeds |
| Hosting plan | Start on Railway Free if resource limits permit; monitor actual usage before upgrading |
| Deferred until after the MVP | REST Assured, Jupyter, Matplotlib, React Hook Form, Zod |

**Implementation status, 2027-01-02:** the table records decisions, and some are not built yet.

- **In use:** everything in the table except the items below. Database access uses Spring's `JdbcClient`, not JPA entities, and input is checked in the service instead of with Bean Validation annotations.
- **Not built yet:** Playwright tests (Phase 4 in `test-plan.md`) and the Python evaluation module (roadmap item S-05).
- **Hosting:** the app runs on Railway's Trial plan. See `infrastructure.md`.

**Implementation constraints:**

- Domain logic, scoring, rule definitions and validation stay independent of the AI provider and web controllers.
- AI retries, timeouts and usage limits are configured explicitly.
- Docker and Testcontainers compatibility is verified before feature work.
- Privacy, authorization and AI evaluation tests are preserved.

**First deployment milestone, 3 January 2027:** a user can sign in, paste a story and receive an AI-generated review with a deterministic quality score. Reached on 2026-12-30 with roadmap item S-02.
