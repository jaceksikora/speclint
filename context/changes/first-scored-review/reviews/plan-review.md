<!-- PLAN-REVIEW-REPORT -->
# Plan Review: First Scored Review

- **Plan**: `context/changes/first-scored-review/plan.md`
- **Mode**: Deep
- **Date**: 2026-12-30
- **Verdict**: SOUND after fixes (first review: REVISE)
- **Findings**: 0 critical, 4 warnings, 1 observation; all fixed on 2026-12-30

## Verdicts

From the first review, before the fixes.

| Dimension | Verdict |
|-----------|---------|
| End-State Alignment | PASS |
| Lean Execution | PASS |
| Architectural Fitness | WARNING |
| Blind Spots | WARNING |
| Plan Completeness | WARNING |

## Grounding

9/9 existing paths ✓, brief↔plan ✓, 36/36 success criteria match Progress ✓ (40/40 after the fixes)

Checked in a throwaway project against a fake local server, with no request to Anthropic:

- The planned settings reach the request when it is built from the configured options. A fresh options object falls back to Haiku 4.5, 4,096 tokens and no timeout, as the plan warns.
- The app starts with an empty API key.
- The JSON parser can reject duplicate keys.
- The API key is sent as `Authorization: Bearer`, which the [Claude docs](https://platform.claude.com/docs/en/manage-claude/api-keys) support.

## Findings

### F1 — A test can't mock the review service

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Architectural Fitness
- **Location**: Implementation Approach; Phase 3, change 3
- **Detail**: The plan makes every class in `com.speclint.review` package-private, but also mocks `ReviewService` in `WebConfigTests`, which is in `com.speclint.config`. That would not compile.
- **Fix**: Make `ReviewService` public, like `AccountService`, and keep the other classes package-private.
- **Decision**: FIXED differently: no class becomes public. `WebConfigTests` is limited to load no product controllers, so it doesn't need the review service. Checked in a scratch copy: all its existing tests pass with a package-private review controller and service present.

### F2 — An offline submission waits and then sends itself

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Blind Spots
- **Location**: Phase 4, change 1; manual testing step 3
- **Detail**: By default, TanStack Query pauses a submission while the browser is offline and sends it on reconnection (`query-core/src/retryer.ts:96-100`). The user would see endless progress instead of an error, and a paid analysis could start later without a new click.
- **Fix**: Set `networkMode: 'always'` on the review mutation, so it fails at once and offers a retry. Add a test.
- **Decision**: FIXED. The user also requires an explicit action before any retry. The plan now says that only a click can start an analysis, with a test for reconnecting.

### F3 — Logs won't show why an analysis failed

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Blind Spots
- **Location**: Phase 2, change 3; Phase 4, change 3
- **Detail**: Only the failure kind, duration and token counts are logged. During the live check, a rejected schema, a bad key and missing credit would all look like "unavailable", and every validation failure like "invalid". The planned schema fallback depends on telling these apart.
- **Fix**: Also log the provider's HTTP status and error type, and our own fixed validation reason code. None of them contains story text. Never log the provider's message.
- **Decision**: FIXED. The log is limited to a fixed list of safe fields. Story text, prompts, raw AI responses, API keys, exception messages and stack traces are never logged. Anthropic's spending cap is also recognised by its error code, because it otherwise looks like a busy service.

### F4 — No rule for choosing or versioning the effort level

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Plan Completeness
- **Location**: Phase 4, change 3
- **Detail**: The live check compares `low` and `medium` effort but doesn't say how to choose. Effort can change results, yet no recorded version covers it, so two analyses with different effort would look comparable. S-04 relies on these versions to warn users.
- **Fix**: Keep `low` unless `medium` gives clearly better findings on the three stories and stays within 30 seconds. The user makes the final choice. The prompt version covers the prompt, schema and effort, and increases whenever one of them changes after the live check.
  - Strength: Gives a clear decision and keeps the PRD's four version fields.
  - Tradeoff: Three stories are only a first indication; S-05 measures quality properly.
  - Confidence: HIGH — it needs no extra code.
  - Blind spot: How much effort affects quality for these rules is unknown until the live check.
- **Decision**: FIXED differently: S-02 ships with `low` effort, and the live comparison is exploratory. S-05 makes the final quality assessment. The prompt version covers the prompt, schema and effort.

### F5 — The plan doesn't say where tests get their fake key

- **Severity**: 👁️ OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Blind Spots
- **Location**: Critical Implementation Details; Phase 2, change 1
- **Detail**: Existing full-application tests also read `.env`, so they will load the real API key once it is there. No current test calls Claude, but one missing mock later could make a paid call.
- **Fix**: Add `backend/src/test/resources/config/application.yaml` with a fake key and an unreachable local address, so every backend test is covered by default.
- **Decision**: FIXED. The test settings replace the key and address with fixed fake values, and a guard test checks them. Checked in a scratch copy with a made-up key in both `.env` and the environment: the fake values were used. Fake-server tests set their own local address.
