---
date: 2026-12-30T11:50:00+01:00
researcher: Claude Code (for Jacek Sikora)
git_commit: cac5d4ff1ffb4644d7afaa300e087bba77940c57
branch: main
repository: speclint
topic: "Codebase and integration points for S-02, the first scored review"
tags: [research, spring-ai, anthropic, structured-outputs, scoring, privacy, usage-limits]
status: complete
last_updated: 2026-12-30
last_updated_by: Claude Code
---

# Research: first scored review (S-02)

## Research Question

What does the codebase already provide for S-02, and how should it call Claude, validate and score the
result, protect the story text, enforce limits and be tested? Scope: FR-002, FR-003, FR-004, FR-005
and FR-016. Saving is S-03, Product Owner questions are S-08 and accuracy measurement is S-05.

## Summary

The decided stack works together: Spring Boot 4.2.1 with Spring AI 2.1.1. The existing code needs no
restructuring. Four defaults would break PRD requirements and must be changed in the first version:

| # | Default behavior | Consequence | Required change |
|---|---|---|---|
| 1 | Spring AI makes 2 automatic retries, each with its own timeout | With a 2-second timeout, a hanging server was called 3 times over 7.4 seconds. With 60 seconds, an analysis could run for over 3 minutes and send the story 3 times | `max-retries: 0` and `timeout: 60s` |
| 2 | Spring MVC logs rejected input as a warning | A story that is too long is **written to the application log** | Never put a size limit annotation on the story; check it in the service |
| 3 | Spring AI's default model is Haiku 4.5, with 4,096 output tokens | Wrong model; thinking shares the output limit, so results can be cut off | Set the model and `max-tokens` explicitly |
| 4 | TanStack Query keeps a finished request's input for 5 minutes, and sign-out clears only queries | The story stays in browser memory after sign-out | `gcTime: 0` on the mutation, and clear the mutation cache on sign-out |

Evidence labels: **[probe]** = observed on 2026-12-30 in a throwaway project outside the repository,
using a fake local server. No request reached Anthropic and no money was spent. **[source]** = read in
the published Spring AI 2.1.1 source. **[docs]** = official documentation, linked at the end.

## Detailed Findings

### 1. Backend conventions to follow

- Packages are by feature (`account`) plus `config`. Classes are package-private unless another package
  needs them, with constructor injection and response records nested in the controller
  (`backend/src/main/java/com/speclint/account/CurrentUserController.java:10-21`).
- SQL goes through `JdbcClient` with named parameters. A single statement handles concurrent requests
  (`account/AccountService.java:20-29`). No JPA entity exists yet.
- `/api/**` already requires sign-in and returns 401, and changes need a CSRF token
  (`config/SecurityConfig.java:28-35`). A new `POST /api/...` endpoint is covered without changes.
- The owner ID is available through `AccountService.findOrCreate(user.getSubject())`.
- There is no error-response convention or `@RestControllerAdvice` yet. S-02 introduces the first.
- The next migration is V3. V1 and V2 are applied in production and must not change.
- `open-in-view` is already off (`application.yaml:12`). The Claude call must also stay outside any
  transaction, or it would hold a database connection for up to 60 seconds.

### 2. Calling Claude through Spring AI

**Versions**

- Spring AI 2.1.x requires Java 17 or later and Spring Boot 4.2.x [docs]. 2.1.1 was the newest
  release on Maven Central when checked.
- Import `spring-ai-bom` 2.1.1 and add `spring-ai-starter-model-anthropic`. It brings
  `anthropic-java-core` 3.18.0. Leave that version to Spring AI; the newest SDK is 3.27.0.
- The SDK uses Jackson 2.21.9 and Spring Boot uses Jackson 3.1.9. They coexist, and the test app
  started and made calls [probe].

**Request**

- These options produced the expected request body, with `model`, `max_tokens`, `system`, and both
  `output_config.effort` and `output_config.format` [probe]:
  `AnthropicChatOptions.builder().model(...).maxTokens(...).effort(...).outputSchema(...)`.
- Don't set `temperature`, `top_p` or `top_k`. Claude Haiku 5.5 rejects other values [docs], and Spring AI
  drops them with a warning [source]. Repeatability must come from the prompt, schema and rule wording.
- Haiku 5.5 thinks by default at `medium` effort. Thinking uses up `max_tokens` and is billed as
  output [docs]. Spring AI has no configuration property for effort, so set it in code [source].
- `ChatModel.call(...)` is the better fit than `ChatClient`'s object mapping, because the stop reason must
  be checked before the JSON is parsed.

**Response**

- Accept only the finish reason `end_turn`. Observed mappings [probe]: `max_tokens` → `TRUNCATED`,
  `refusal` → `FILTERED`. Both can still carry text that parses as JSON, so the check is essential.
- An empty response makes `getResult()` return null [probe]. Handle it as an invalid analysis.
- `getMetadata().getModel()` returns the model that answered; record it as the model version.
- Haiku 5.5 can refuse a request, for example a story it reads as related to cyber attacks. It has no
  server-side fallback model, and a refusal is billed for the tokens generated [docs].

**Startup without a key**

- The app starts with no key and with a placeholder key [probe]. The existing Google pattern
  (`${GOOGLE_CLIENT_ID:not-configured}`, `application.yaml:22`) therefore works for `ANTHROPIC_API_KEY`.
- `spring.ai.model.chat: none` removes the model bean completely [probe], which suits tests.

### 3. Structured output and validation

- Claude Haiku 5.5 supports JSON output that follows a schema [docs]. The schema can't express everything:
  - `minItems` accepts only 0 or 1, so "exactly 10 evaluations" can't be required of an array [docs].
  - Text length limits aren't enforced [docs].
  - "FAILED needs a finding" must be checked in Java.
  - On this model, enum values can come back with different capitalization [docs]. Normalize case
    before checking them.
- **Recommended shape:** an object with ten required keys instead of an array. The schema then
  asks for each rule exactly once, which should prevent paid but unusable results.

  ```text
  analyzable: boolean
  rejectionReason: string | null
  evaluations: null | { "SPEC-001": Evaluation, ... "SPEC-010": Evaluation }
  Evaluation: { findings: [ { explanation, recommendation } ], status: PASSED | FAILED | NOT_APPLICABLE }
  ```

- Mark every property as required. An optional property that Claude skips is lost [docs].
- Java validation is still required, because the PRD demands it and the schema is not a guarantee. Reject:
  a missing, unknown or duplicate rule; an invalid status; FAILED without findings; findings on another
  status; NOT_APPLICABLE for SPEC-002, 003, 004 or 006; and blank text. Turn on duplicate-key detection
  in the JSON parser, because a parser may otherwise keep only the last value.
- `analyzable: false` is a separate outcome with an explanation and no score.
- **Known risk:** the docs say an array can stop after its first item when each item ends with long
  text. `findings` has that shape. Look for it in the first live calls; the documented fix is a short
  required property at the end of each item.

### 4. Keeping AI findings separate from scoring

| Part | Responsibility | Depends on Spring or AI? |
|---|---|---|
| Rule catalog | Ten rules with name, severity, "can be not applicable" and definition text; rule set version | No |
| Validator | Turns the raw response into a valid analysis or a rejection reason | No |
| Scorer | 100 minus the weight of each failed rule, once per rule; scoring version | No |
| Analyzer interface | Story text in, raw result out | Interface only |
| Claude adapter | Prompt, schema, call and error translation; prompt version | Yes, the only such class |
| Review service | Limits → call → validate → score | Spring |

- The schema has no severity, weight or score field, so Claude can't supply them.
- Weights are High 15, Medium 10 and Low 5. The rules add up to 3×15 + 4×10 + 3×5 = 100, so ten failures
  give 0 (`context/foundation/prd.md`, "Initial scoring model").
- Build the prompt's rule section from the catalog, so the rule text exists in one place.
- S-05 can call the same service code for its evaluation and skip the web and usage-limit layers.

### 5. Prompt injection

- The strongest protection is structural: Claude gets no tools, secrets or user data, its answer is limited
  by the schema, and Java calculates the score.
- Put the rules in the system prompt. Send the story as a JSON value (`{"story": "..."}`) in the user
  message, built with a JSON library. JSON escaping separates data from instructions [docs]. State in
  the system prompt that instructions inside the story are text to review.
- Anthropic recommends tool results for third-party content [docs]. That needs a simulated tool
  call, and here the user submits the text directly, so it isn't recommended for S-02.
- **Remaining risk:** a story could still persuade Claude to report PASSED. S-02 can test that such output
  can't change the rules, weights or format. Real resistance needs live adversarial tests in S-05.
- React escapes text by default. Never use `dangerouslySetInnerHTML` for findings.

### 6. Keeping story text out of logs and storage

- **Confirmed leak** [probe]: with `@Size` on a request field, Spring MVC logged
  `Field error ... rejected value [<the full text>]` at WARN. Malformed JSON also logged the unreadable
  token. The HTTP response contained neither.
  - Accept the story as a plain string and check its length in the service, without quoting it in errors.
  - Handle `HttpMessageNotReadableException` in the new `@RestControllerAdvice` and return a plain 400.
- Java records print all fields in `toString()`. Override it on any record that holds a story.
- Spring AI logs the entire prompt at DEBUG when a response has no content [source:
  `AnthropicChatModel.java:700`]. Keep `org.springframework.ai` at INFO and never set `ANTHROPIC_LOG`.
- Spring AI doesn't record prompts or answers in its observations by default [docs]. Leave the
  `log-prompt` and `log-completion` settings off.
- Parser and provider exceptions can quote content. Log only an error category, the duration and
  token counts, without the exception message or stack trace.
- Never put the story in the session, a URL or a database row.
- In the browser, keep the story in component state only. Set `autoComplete="off"` on the text area to
  discourage the browser from saving it.
- The check for copied text and personal data runs before saving, so it belongs to S-03. S-02 must show
  results as "not saved".

### 7. Timeout, retries, concurrency and usage limits

**Timeout and retries**

- Spring AI's timeout covers the entire HTTP call, including a response that arrives slowly [probe].
  With `max-retries: 0`, both a hanging and a trickling server were stopped at 2.0 seconds for a
  2-second limit, after one request.
- With 2 retries, errors 429, 500 and 529 were each sent 3 times, and 400 once [probe]. The PRD asks for a
  manual retry, so zero automatic retries fits and keeps "one analysis = one paid call".
- Railway allows 5 minutes without data [docs], so a 60-second request fits. Streaming isn't needed.

**Provider errors** (exceptions observed [probe]; HTTP codes are a proposal)

| Situation | Seen as | API response |
|---|---|---|
| Empty or over 5,000 characters | Service check | 400 |
| Not a software requirement | `analyzable: false` | 422 with the reason |
| Analysis already running | Usage check | 409 |
| Usage limit reached | Usage check | 429 with the time it resets |
| Refused, cut off or invalid result | Finish reason or validator | 502 |
| Claude busy or rate limited | `RateLimitException`, `OverloadedException`, `InternalServerException` | 503 |
| Timeout | `AnthropicIoException` caused by `InterruptedIOException` | 504 |
| Bad key, no credit, bad request | Other `AnthropicServiceException` | 503; log the category as an error |

**Usage limits**

- Keep them in PostgreSQL. A counter in memory would reset with every deployment and could be wrong
  while two versions overlap.
- A V3 table needs only the user ID, start time and finish time, with no story or result.
- Reserve in one short transaction: take a PostgreSQL advisory lock, check for a running analysis, count
  the user's and the product's analyses for the day, then insert. Call Claude after it commits, then set
  the finish time in a `finally` block.
- If the app stops during an analysis, its row stays unfinished. Ignore unfinished rows older than
  about 90 seconds, or that user would be locked out.
- Input rejected before the call doesn't count. Everything sent to Claude counts, including failures.
- Use an injected `Clock`, so the day boundary can be tested.

### 8. Cost

- Haiku 5.5 costs $0.10 per million input tokens and $0.50 per million output tokens, for prompts of up to
  100,000 tokens [docs].
- Upper estimate for one analysis: a 5,000-character story is about 2,000 tokens. With about 2,000 more for
  instructions (an assumption) and a full 8,000 output tokens, it costs about **$0.0044**. The
  roadmap's estimate is $0.0025 (`context/foundation/roadmap.md:217`).
- **The daily limits alone don't enforce the $5 budget.** 100 analyses a day for 30 days would cost about
  $7.50 at the roadmap's estimate and $13 at the upper one. Prepaid credit with auto-reload off is the real cap, so the "no credit" error needs a
  clear message.

### 9. Tests

| Level | What it covers | Existing pattern |
|---|---|---|
| Plain JUnit | Scoring (0, 100, each weight), each validation rule, rule catalog | New; no Spring needed |
| Adapter against a local fake HTTP server | Request body, one attempt only, timeout, finish reasons, error mapping | New; JDK `HttpServer` worked in the probe |
| `@SpringBootTest` + Testcontainers, fake analyzer | 20th/21st and 100th/101st analysis, parallel submissions, stale rows, 401 and CSRF, two users | `GoogleSignInTests.java:44-49`, parallel calls at `:136-152` |
| Log capture | A marker word in the story never reaches the logs, on success and on each error | New; `OutputCaptureExtension` |
| Vitest | Notice, loading, each error, retry keeps the text, no double submission | `AppRoutes.test.tsx:8-31` |

- Input limits to test: empty, 5,000 and 5,001 characters. Java and JavaScript both count UTF-16 units, so
  the browser and server agree if both check the text in the same form (trimmed or not).
- Test the 60-second rule with a short configured timeout, plus a check that the real setting is 60 seconds.
- `WebConfigTests` loads all controllers through `@WebMvcTest` (`WebConfigTests.java:21`). A new
  controller's service must be added there as a `@MockitoBean`, as was done for sign-in.
- No routine test needs an API key. Live calls are a separate manual step within the $5 budget.

### 10. Frontend

- Replace the placeholder text in `HomePage.tsx:12`. The page is already behind the sign-in check
  (`AppRoutes.tsx:11-13`), so no new route is required.
- Put the feature in `src/features/review/`. Only `button.tsx` exists in `components/ui`; a plain
  `<textarea>`, `<label>` and `<table>` are enough and add no dependency.
- Use `useMutation`. It doesn't retry by default. Disable the button while it runs; the server's 409 remains
  the real protection.
- `ApiError` carries only the status (`lib/api.ts:1-10`). Extend it with an optional error code, message
  and reset time from the response body.
- On 401, refresh the `current-user` query, which leads to sign-in (as in `session.ts:34`). That
  unmounts the page, so the pasted story is lost. The PRD allows this.
- Sign-out removes cached queries but not mutations (`session.ts:31`); see row 4 in the Summary.

## Code References

- `backend/src/main/java/com/speclint/account/AccountService.java:20` - owner ID for usage limits
- `backend/src/main/java/com/speclint/config/SecurityConfig.java:28-35` - protection for new endpoints
- `backend/src/main/resources/application.yaml:20-23` - placeholder pattern for credentials
- `backend/src/test/java/com/speclint/account/GoogleSignInTests.java:44-49` - full-application test setup
- `frontend/src/lib/api.ts:12-27` - API calls with the CSRF header
- `frontend/src/features/auth/session.ts:23-36` - mutation and sign-out pattern
- `frontend/src/pages/HomePage.tsx:12` - where the review form goes

## Architecture Insights

- One interface between the review service and Claude serves three needs: the domain stays independent of
  the provider, tests cost nothing, and S-05 can reuse the pipeline.
- Most of S-02 can be built and tested without an API key.

## Historical Context

- `context/archive/2026-12-30-google-sign-in/plan.md` - sign-in decisions; the account ID was built for S-02.
- `context/changes/deployed-app-skeleton/change.md:27-28` - two open checks affect S-02. The app used about
  359 MB, and the dashboard shows 0.5 GB per service. Spring AI adds libraries (including Kotlin and OkHttp),
  so memory must be measured again. The connection from Railway to Anthropic is untested.

## Related Research

None. This is the first `research.md` in the repository.

## Open Questions

**For the user, during planning**

1. **When does the "day" for usage limits start?** Recommended: midnight UTC, which is simple and gives a
   clear reset time. Block: no.
2. **Are the draft rule definitions good enough for S-02?** Recommended: use them as written and mark the
   rule set version as a draft. Confirmation is still required before S-05. Block: no.

**Answered by the first live calls, within the $5 budget**

3. Does the API accept the ten-key schema, or is it too complex? Fallback: an array of evaluations, with
   the same Java validation.
4. Which effort level is right? Start with `low`, compare it with `medium`, and record time, tokens and
   result quality.
5. Is `max-tokens: 8000` enough, and does the `findings` array stop early (section 3)?
6. What does an analysis really cost, and does it finish within 30 seconds?

**Checked after deployment**

7. Does the app stay below 512 MB with Spring AI added?
8. Can Railway reach Anthropic?

## Sources

- [Spring AI: project setup](https://docs.spring.io/spring-ai/reference/get-started/project-setup.html),
  [Anthropic chat](https://docs.spring.io/spring-ai/reference/integrations/models/anthropic/chat.html) and
  [observability](https://docs.spring.io/spring-ai/reference/observability/index.html)
- Claude: [structured outputs](https://platform.claude.com/docs/en/build-with-claude/structured-outputs),
  [schema rules](https://platform.claude.com/docs/en/build-with-claude/structured-outputs/schema-rules),
  [Claude 5.5 and earlier](https://platform.claude.com/docs/en/build-with-claude/structured-outputs/earlier-models) and
  [troubleshooting](https://platform.claude.com/docs/en/build-with-claude/structured-outputs/troubleshooting)
- Claude: [Haiku 5.5](https://platform.claude.com/docs/en/models/haiku-5-5/overview),
  [prompt injection](https://platform.claude.com/docs/en/test-and-evaluate/strengthen-guardrails/mitigate-jailbreaks) and
  [Java SDK](https://platform.claude.com/docs/en/cli-sdks-libraries/sdks/java)
- [Railway: networking limits](https://docs.railway.com/networking/public-networking/specs-and-limits)
