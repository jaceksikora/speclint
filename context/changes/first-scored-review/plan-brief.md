# First Scored Review — Plan Brief

> Full plan: `context/changes/first-scored-review/plan.md`
> Research: `context/changes/first-scored-review/research.md`

## What & Why

A signed-in user pastes a user story and sees its quality score, findings and score breakdown. This is the first point where SpecLint does its real job (roadmap item S-02).

## Starting Point

Google sign-in, accounts, the database and deployment work. There is no AI integration, rule set, scoring or review screen yet.

## Desired End State

The user reads a short privacy notice, pastes a story and usually gets a result within 30 seconds, clearly marked as not saved. If something fails, they see why, get no score and can retry. The story is never stored or logged.

## Key Decisions Made

| Decision | Choice | Why | Source |
|---|---|---|---|
| Phases | Domain, AI, API with safeguards, frontend | Each can be tested and committed separately | User |
| Daily limits | Reset at midnight UTC | Simple, with a clear retry time | User |
| Rule definitions | PRD draft, version `1-draft` | Confirmation is needed only before S-05 | User |
| Budget | $5 a month, enforced by prepaid credit | The daily limits alone could cost $7.50-13 a month | User / Research |
| Live AI endpoint | Appears only in Phase 3, with all safeguards | Avoids exposing cost and privacy risks | User |
| Retries | Only after a user's click, 60-second limit | One analysis is one paid call, even after reconnecting | User / Research |
| Thinking effort | `low` in S-02 | The first comparison is exploratory; S-05 decides | User |
| Test safety | Fake key and unreachable address in all backend tests | A real key in the environment can't cause paid calls | User / Plan |
| Logging | Only error categories, codes, times and token counts | Explains failures without exposing content or keys | User |
| Response format | One required entry per rule | Avoids missing or duplicate rules | Research |
| AI class | One concrete class, no interface | Tests can replace it, so an interface adds nothing | Plan |
| API key missing | Analysis is unavailable and nothing is sent | Also works as an off switch | Plan |

## Scope

**In scope:** privacy notice, story input, ten rules, scoring, findings, breakdown table, usage limits, error handling, log privacy, a small live check and release.

**Out of scope:** saving reviews, comparing versions, accuracy measurement, dismissing findings, Product Owner questions and a spending counter in the app.

## Architecture / Approach

Check input → reserve usage in PostgreSQL → call Claude once → validate → score in Java → respond.

Claude returns only statuses and findings. Java owns the rules, severities and score. The usage table holds account IDs and times, never story text.

## Phases at a Glance

| Phase | What it delivers | Key risk |
|---|---|---|
| 1. Domain and scoring | Ten rules, response validation and the score | A rule or point value that differs from the PRD |
| 2. AI integration | A tested Claude call against a fake server | The real API may behave differently; checked in Phase 4 |
| 3. API and safeguards | The endpoint, limits and privacy protection | Parallel requests getting past a limit |
| 4. Frontend and end-to-end verification | The review screen, live check and release | Memory use on Railway, and result quality |

**Prerequisites:** Docker for Phases 2-4. For Phase 4, a Claude API key with prepaid credit and auto-reload off.
**Estimated effort:** about 30-60 minutes of Claude's working time across the four phases, including test runs. Your reviews, manual checks and API key setup come on top.

## Open Risks & Assumptions

- The API might reject the response format as too complex. The fallback is a list with the same validation.
- The draft rules may give weak findings. S-02 checks that the flow works; S-05 measures quality.
- The app used about 359 MB before Spring AI, and the target is under 512 MB.
- A story could still persuade Claude to report PASSED. It can't change the rules, the points or the format.

## Success Criteria (Summary)

- A real story gets a score and useful findings, locally and on the public site.
- No failure ever shows a score, and the user can always retry.
- Tests find no story text in logs, the database or browser storage.
