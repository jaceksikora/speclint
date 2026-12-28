---
project: SpecLint
context_type: greenfield
created: 2026-12-27
updated: 2026-12-28
product_type: web-app
target_scale:
  users: small
timeline_budget:
  mvp_weeks: 2
  hard_deadline: 2027-01-10
  after_hours_only: true
checkpoint:
  current_phase: 8
  phases_completed: [1, 2, 3, 4, 5, 6, 7]
  gray_areas_resolved:
    - topic: "primary persona"
      decision: "Business Analyst; Product Owners, QA Engineers, QA Automation Engineers and Software Developers are secondary"
    - topic: "pain category"
      decision: "missing capability, workflow friction, coordination overhead"
    - topic: "insight"
      decision: "predefined, versioned rule set; every finding traces to a rule; improvement tracked across repeated reviews"
    - topic: "cost estimates"
      decision: "initial assumptions requiring validation, not confirmed metrics"
    - topic: "access"
      decision: "personal accounts with Google sign-in and no local passwords; sign-in required for own history and scores"
    - topic: "roles"
      decision: "one role with identical permissions for all users"
    - topic: "review visibility"
      decision: "private to the creator, who can delete their own reviews"
    - topic: "MVP flow"
      decision: "seven-step paste, review, improve, re-check flow confirmed; users can reopen and delete reviews"
    - topic: "initial rule set"
      decision: "10 versioned rules, SPEC-001 to SPEC-010, context-aware; NOT_APPLICABLE allowed except for SPEC-002, 003, 004 and 006"
    - topic: "review comparison"
      decision: "rule-level resolved, remaining, new; finding count stored per rule"
    - topic: "timeline"
      decision: "10 January 2027 target; about 33 hours of work, remaining days as buffer"
    - topic: "success measurement"
      decision: "golden dataset of 12 synthetic stories; recall and precision >= 80%; repeatability >= 90% status agreement and <= 5 points score variation"
    - topic: "resolution of violations"
      decision: "only a re-check resolves a rule violation; users can dismiss and reopen findings"
    - topic: "rules with previously dismissed findings on re-check"
      decision: "remain visible and labelled"
    - topic: "failed privacy check"
      decision: "display temporarily, do not save, explain why, allow manual retry"
    - topic: "privacy check scope"
      decision: "deterministic detection of copied fragments and recognizable personal data patterns only"
    - topic: "analysis versioning"
      decision: "record model, prompt, rule set and scoring algorithm versions; warn when compared configurations differ"
    - topic: "scoring"
      decision: "start at 100, fixed weight per violated rule, subtracted once; weights are initial assumptions"
    - topic: "overlapping rules"
      decision: "each distinct problem counted once, under the most specific applicable rule"
    - topic: "dismissals and score"
      decision: "dismissing or reopening never changes the original score"
    - topic: "repeatability"
      decision: "both 90% agreement and 5-point limit kept, required simultaneously"
    - topic: "incomplete analysis"
      decision: "never yields a misleading score; missing evaluations are not passes"
    - topic: "classification precedence"
      decision: "006, 008, 009, 010, 007, 005, 002, 004; first match wins; 001 and 003 independent"
    - topic: "product framing"
      decision: "web application, about 1-10 users, after hours, hard deadline 10 January 2027"
    - topic: "rule transitions"
      decision: "full PASSED, FAILED, NOT_APPLICABLE matrix; only FAILED to PASSED is Resolved"
    - topic: "scope cut order"
      decision: "FR-016 simplified to a basic table (applied); next, remove FR-006 if necessary; core workflow, scoring, comparison, privacy, authorization and evaluation are preserved"
    - topic: "analysis validity"
      decision: "exactly one valid evaluation per rule; NOT_APPLICABLE for SPEC-002, 003, 004 or 006 is invalid; invalid analyses are rejected without score or save"
    - topic: "evaluation methodology"
      decision: "(storyId, ruleId) units, FAILED positive, micro-averaged precision, recall, F1; average pairwise agreement for repeatability"
    - topic: "terminology"
      decision: "findings are open or dismissed; evaluation and comparison statuses apply to rules"
  frs_drafted: 15
  quality_check_status: accepted
---

# Shape notes: SpecLint

## Product concept

SpecLint is a web application that evaluates user stories against predefined, versioned quality rules. A Business Analyst pastes a story while writing it and receives findings, a quality score, recommendations and clarification questions. They improve the story, submit the new version in the same review and see what changed, before the story goes to refinement.

- **Primary persona:** Business Analyst.
- **Secondary personas:** Product Owners, QA Engineers, QA Automation Engineers and Software Developers.
- **Goals:** less manual review time, better requirements and earlier defect detection.
- **Rules and scoring:** 10 rules with fixed severity. The AI evaluates the rules and reports findings; application code calculates the score.
- **Privacy:** only synthetic, publicly available or approved anonymised stories may be submitted. The original story is processed temporarily and never persisted by the product.
- **Saved review:** neutral generated identifier, date and time, score, rule evaluation statuses, findings with their open or dismissed state, recommendations, clarification questions and analysis versions.
- **Access:** personal accounts, one role, reviews private to their creator.
- **Builder and capacity:** 1 year of Java development and 11 years of QA automation; about 33 hours of after-hours work, with a hard deadline of 10 January 2027.

## Vision & Problem Statement

Business Analysts lack a convenient, standardized and measurable way to automatically assess the quality of user stories while writing them. Problems such as missing business validation rules and negative scenarios surface later, during backlog refinement, implementation or testing, although they could have been identified while writing the story. Manual review is slow and repetitive, and unclear stories cause repeated clarification rounds between roles. In one example, a story for a new feature lacked clear business validation rules and negative scenarios, which led to multiple clarification rounds.

Requirements quality can be checked in a standardized, measurable way. SpecLint provides a predefined, versioned set of quality rules based on INVEST, QUS, Requirements Smells and software testing techniques. Each finding is associated with a specific rule, severity, explanation and actionable recommendation. Repeated reviews make quality improvement trackable: users can compare quality scores and identify resolved, remaining and newly introduced rule violations. This enables traceability, quality benchmarking and measurable improvement without requiring users to understand prompt engineering or requirements testing methodologies.

Pain categories: missing capability, workflow friction, coordination overhead.

### Assumptions to validate

Initial estimates based on one example, not confirmed metrics:

- An unclear story costs approximately 30-60 minutes of additional discussion.
- An unclear story potentially costs 1-2 days of development and testing rework.

## User & Persona

Primary persona: a Business Analyst, who uses SpecLint while writing a user story, before it goes to refinement. Their needs take precedence when users' needs conflict.

### Secondary personas

Product Owners, QA Engineers, QA Automation Engineers and Software Developers.

## Access Control

Each user has a personal account and signs in to reach their own review history and quality scores.

- One application role: all users have the same permissions, regardless of their professional role.
- Saved reviews are private and accessible only to their creator.
- Users can delete their own reviews.
- Signed-out visitors who open a protected page are sent to sign-in.
- Users sign in with their Google account; the product does not manage passwords.

## Forward: tech-stack

Informational; not part of the PRD schema.

- Use an established authentication provider to minimize implementation complexity. Decided: Google.
- Confirmed technology decisions are in `tech-stack.md`.

## MVP flow

1. The user signs in.
2. They see the privacy notice and paste a user story.
3. They start the review.
4. They see the score and the findings, each with its rule, severity, explanation and recommendation (first real value).
5. They dismiss false alarms or reopen dismissed findings.
6. They improve the story and paste the new version into the same review.
7. They see the new score and how the status of each rule changed.

Users can also reopen and delete their saved reviews.

### Initial rule set (predefined and versioned)

- SPEC-001 Missing business value
- SPEC-002 Ambiguous language
- SPEC-003 Multiple responsibilities
- SPEC-004 Missing acceptance criteria
- SPEC-005 Untestable requirements
- SPEC-006 Logical contradictions
- SPEC-007 Missing negative scenarios
- SPEC-008 Missing boundary conditions
- SPEC-009 Missing validation rules
- SPEC-010 Undefined error handling

Rules are context-aware. SPEC-001, SPEC-005, SPEC-007, SPEC-008, SPEC-009 and SPEC-010 support a NOT_APPLICABLE state; SPEC-002, SPEC-003, SPEC-004 and SPEC-006 always apply to analyzable requirements.

### Review comparison

- Matching is at rule level, based on stable rule identifiers.
- The number of findings per rule is stored, so partial improvements are visible.
- Resolved, remaining, new and no longer applicable statuses apply at rule level, following the matrix below.
- Each new version is compared with the previous saved version in the same review.

#### Rule-level transition matrix

| Previous state | Current state | Shown as |
|---|---|---|
| PASSED | PASSED | Unchanged: passed |
| PASSED | FAILED | New |
| PASSED | NOT_APPLICABLE | No longer applicable |
| FAILED | PASSED | Resolved |
| FAILED | FAILED | Remaining, with the change in finding count |
| FAILED | NOT_APPLICABLE | No longer applicable; never Resolved |
| NOT_APPLICABLE | PASSED | Newly applicable: passed |
| NOT_APPLICABLE | FAILED | New |
| NOT_APPLICABLE | NOT_APPLICABLE | Unchanged: not applicable |

Only FAILED to PASSED counts as Resolved. A rule without an evaluation has none of these states; it makes the analysis incomplete, so that analysis is not saved or compared.

### Timeline

Target remains 10 January 2027. Scope must be achievable within approximately 33 hours of work, with the remaining days reserved for unexpected issues.

If time becomes limited, reduce scope in this order:

1. Already applied: FR-016 is simplified to a basic table of rules and penalties.
2. Next, if necessary: remove FR-006 (Product Owner questions).

Always preserve: the core analysis workflow, deterministic scoring, review comparison, privacy requirements, authorization and LLM evaluation criteria.

## Success Criteria

All thresholds are initial targets to be validated experimentally.

### Primary

- A user successfully completes all seven workflow steps.
- On the golden dataset, detection accuracy reaches recall >= 80% and precision >= 80%, evaluated as described in "Evaluation methodology".

### Secondary

- Stretch goal: a real Business Analyst validates the product by improving a story using the findings without help.
- Then, if possible: preliminary evidence of time savings compared with manual reviews.

### Guardrails

- The original story is never stored in database records, application logs, analytics, error reports or persistent storage on the user's device.
- No review is saved with detected copied story text or recognizable personal data patterns. Remaining risk: paraphrased confidential details may not be detected; the privacy notice and the approved-stories rule reduce this risk.
- No user can open another user's reviews.
- Reviewing an unchanged story is repeatable: at least 90% average pairwise agreement in rule evaluation statuses and a maximum quality score variation of 5 points, measured as described in "Evaluation methodology".
- A failed or unsaved re-check never changes or removes the previous successfully saved review version.

### Golden dataset

- 10 synthetic user stories with predefined defects, plus 2 valid user stories without known defects.
- Covers all 10 quality rules.
- Each story has a predefined expected status (PASSED, FAILED or NOT_APPLICABLE) for each of the 10 rules. SPEC-002, SPEC-003, SPEC-004 and SPEC-006 are never expected to be NOT_APPLICABLE.
- It is used only for the final evaluation. Prompt development and calibration use separate examples, and no story appears in both sets.
- Examples from the rule definitions count as development examples and are not reused in the golden dataset.

### Evaluation methodology

- The evaluation unit is (storyId, ruleId): 12 stories x 10 rules = 120 units.
- FAILED is the positive class. PASSED and NOT_APPLICABLE both count as negative for violation detection.
- Precision, recall and F1 are micro-averaged over all units. Targets apply to precision and recall; F1 is reported without a separate target.
- Per-rule performance is reported separately. With so few examples per rule, it is diagnostic and has no target.
- If a story yields no valid analysis, this is reported, and its expected violations count as missed.
- Repeatability uses three representative, unchanged stories, each analysed five times with the same model, prompt, rule set and scoring algorithm versions. For each story:
  - Agreement: for each of the 10 pairs of runs, the share of the 10 rules with the same evaluation status, averaged over the pairs. Target: at least 90%.
  - Score variation: highest score minus lowest score across the five runs. Target: at most 5 points.
- Both repeatability targets must be met for each of the three stories.

## User Stories

### US-01: Business Analyst reviews and improves a user story

- **Given** a signed-in Business Analyst who has seen the privacy notice
- **When** they paste a user story, run a review, revise the story and submit the new version in the same review
- **Then** they see the quality score and findings for each version, and which rules are resolved, remaining, new or no longer applicable

#### Acceptance Criteria

- Each finding shows its rule, severity, explanation and recommendation.
- The comparison shows both scores and the number of findings per rule.
- Only a re-check determines whether a rule violation is resolved.
- Rules with previously dismissed findings remain visible and are labelled as having previously dismissed findings.

## Functional Requirements

### Account

- FR-001: User can create a personal account and sign in, using their Google account. Priority: must-have
  > Socrates: Counter-argument considered: "people may leave before seeing any value." Resolution: kept; private history needs it.
- FR-014: User can sign out. Priority: must-have
  > Socrates: Counter-argument considered: "rarely used." Resolution: kept; it matters on shared computers.
- FR-015: User can recover their password, if password-based authentication is used. Priority: must-have
  > Socrates: Counter-argument considered: "not needed without passwords." Resolution: kept as conditional. The MVP has no local passwords, so this requirement does not apply to it.

### Review

- FR-002: User can see the privacy notice before submitting a story. Priority: must-have
  > Socrates: Counter-argument considered: "people ignore notices." Resolution: kept; short and beside the input.
- FR-003: User can paste a user story and start a review. Priority: must-have
  > Socrates: Counter-argument considered: "copying from another tool interrupts writing." Resolution: kept; importing costs too much for the MVP.
- FR-004: User can see the overall quality score. Priority: must-have
  > Socrates: Counter-argument considered: "it could be used to judge the author, not the story." Resolution: kept; always shown with findings.
- FR-005: User can see findings by rule and severity, each with an explanation and recommendation. Priority: must-have
  > Socrates: Counter-argument considered: "too many findings can overwhelm." Resolution: kept; most severe first.
- FR-006: User can see questions to clarify with the Product Owner. Priority: must-have
  > Socrates: Counter-argument considered: "they may repeat the recommendations." Resolution: kept; only when a business decision is needed.
- FR-016: User can see a basic score breakdown table showing each rule, its status (including not applicable) and its penalty. Priority: must-have
  > Socrates: Counter-argument considered: "more detail may confuse." Resolution: kept; simplified to a basic table to fit the available time. Includes the former FR-007 (not applicable rules), merged because it added noise on its own.

### Improve

- FR-008: User can dismiss a finding and reopen a dismissed finding. Priority: must-have
  > Socrates: Counter-argument considered: "users could dismiss findings to raise the score." Resolution: kept; dismissing or reopening a finding never changes the score.
- FR-009: User can submit a revised story in the same review. Priority: must-have
  > Socrates: Counter-argument considered: "users could just start a new review." Resolution: kept; comparison depends on it.
- FR-010: User can compare scores, finding counts and rule-level status changes (resolved, remaining, new, no longer applicable) between versions. Priority: must-have
  > Socrates: Counter-argument considered: "the change may come from a new model, prompt or rule version." Resolution: kept; the user is warned when analysis configurations differ.

### History

- FR-011: User can see a list of their own reviews. Priority: must-have
  > Socrates: Counter-argument considered: "generic titles look alike." Resolution: kept; each review shows a generated neutral identifier, date and score.
- FR-012: User can reopen a saved review. Priority: must-have
  > Socrates: Counter-argument considered: "findings may be unclear without the original story." Resolution: kept; findings must make sense on their own.
- FR-013: User can delete a saved review. Priority: must-have
  > Socrates: Counter-argument considered: "an accidental delete can't be undone." Resolution: kept; the user is asked to confirm.

### Acceptance criteria for FR-002

- The notice says that content is sent to an external AI provider and that only synthetic, publicly available or approved anonymised stories may be submitted.

### Acceptance criteria for FR-003 and FR-009

Input:

- Empty input and input over 5,000 characters are rejected before analysis.
- Meaningless input and content that cannot reasonably be interpreted as a software requirement are rejected with an explanation. This outcome is separate from an analysis: it has no rule evaluations or score, and nothing is saved.
- No strict user story template is required.
- Analysis progress is indicated.

Valid analysis:

- An analysis is valid only if it contains exactly one evaluation for each of the 10 predefined rules, each with the status PASSED, FAILED or NOT_APPLICABLE.
- Missing, duplicate or unknown rule identifiers, invalid statuses and inconsistent findings make the whole analysis invalid.
- FAILED rules have at least one finding. PASSED and NOT_APPLICABLE rules have none.
- Severity, weights and score never come from the analysis response.
- SPEC-002, SPEC-003, SPEC-004 and SPEC-006 always apply to analyzable requirements. NOT_APPLICABLE for any of them makes the whole analysis invalid. An analysis with all rules NOT_APPLICABLE is therefore always invalid and never produces a score.
- Each analysis records the model version, prompt version, rule set version and scoring algorithm version.

Untrusted content:

- Instructions embedded in a story do not change the rules, scoring or system instructions; they are treated as story text.

Privacy check before saving:

- A deterministic check looks for copied story fragments and recognizable personal data patterns, such as email addresses and phone numbers.
- A copied fragment is detected when, ignoring case, punctuation and extra spaces, the review contains 8 or more consecutive words from the story, or a passage in quotation marks of 4 or more consecutive words from the story. (Initial thresholds.)
- If anything is detected, the review is displayed temporarily, not persisted, the user is told why it was not saved, and they can retry manually.

Errors (none of these produce a score unless stated):

- Timeout: an analysis taking longer than 60 seconds is stopped, and the user can retry manually.
- Rate limit: the user is told that the service is busy or that a usage limit was reached, and when to try again if known.
- Invalid or incomplete analysis: it is not scored or saved, the user is told why, and they can retry manually.
- Duplicate submission: submitting again while an analysis is running does not start a second one or create a second saved version.
- Failed persistence: a completed result stays visible with its score, is clearly marked as not saved, and saving can be retried without a new analysis.
- Failed re-check: for any of the reasons above, or if the privacy check blocks saving, the previous successfully saved version stays unchanged and available.
- Story text stays available for a manual retry only while the page is open. After a reload, the user pastes it again.

## Business Logic

SpecLint evaluates user stories against predefined, versioned quality rules, identifies requirement defects, calculates a quality score using a deterministic scoring algorithm and provides actionable recommendations and clarification questions to improve requirements before refinement.

**Input and output.** The user supplies the text of one user story. They receive findings, a score, recommendations and clarification questions. The total number of findings, findings per rule and number of applicable rules appear alongside the score, so partial improvements are visible.

**Scoring.** Severity, weights and score follow fixed, versioned definitions. The score starts at 100. Each violated rule subtracts its weight once, regardless of the number of findings. Rules that are not applicable subtract nothing. If all ten rules are violated, the score is 0. Dismissing or reopening findings does not affect the original score; the number of dismissed findings is shown beside it. The Quality Score is an indicator of requirement quality and does not guarantee implementation readiness; a score of 100 means only that no rule violations were detected.

**Classification and completeness.** Each distinct underlying problem is counted only once, under the most specific applicable rule, using a defined precedence for overlapping rules. An incomplete or failed analysis is neither scored nor saved, and missing rule evaluations are not interpreted as passed rules.

### Terminology

| Term | Applies to | Values |
|---|---|---|
| Finding | One individual problem reported under one rule | Open or dismissed, set by the user |
| Rule evaluation status | One rule in one analysis | PASSED, FAILED, NOT_APPLICABLE |
| Rule comparison status | One rule across two successive saved versions | Resolved, Remaining, New, No longer applicable, Newly applicable, Unchanged |

Findings are never resolved individually: "Resolved" is only a rule comparison status. Dismissing a finding changes neither the rule evaluation status nor the score. New versions start with open findings; rules with previously dismissed findings are labelled as such.

### Initial scoring model

Severity is fixed per rule. Weights are assumptions subject to future evaluation and calibration.

| Severity | Points | Rules |
|---|---|---|
| High | 15 | SPEC-004, SPEC-005, SPEC-006 |
| Medium | 10 | SPEC-002, SPEC-007, SPEC-009, SPEC-010 |
| Low | 5 | SPEC-001, SPEC-003, SPEC-008 |

### Classification precedence

For each distinct underlying problem, the first matching rule wins. Multiple independent problems within the same story are all reported.

1. SPEC-006: two statements conflict
2. SPEC-008: limits are missing or unclear, such as minimum or maximum
3. SPEC-009: no rule for what input is valid
4. SPEC-010: no defined behaviour for a meaningful business or user-facing failure
5. SPEC-007: another unwanted or alternative path is missing
6. SPEC-005: a criterion exists but can't be measured
7. SPEC-002: other wording with several meanings
8. SPEC-004: acceptance criteria exist but are incomplete, and nothing above fits

Exception: if a story has no acceptance criteria at all, SPEC-004 is always reported, regardless of this order.

SPEC-008 precedes SPEC-009 because missing boundary conditions are a more specific case of missing validation rules. SPEC-001 and SPEC-003 are evaluated independently.

### Rule definitions

Draft for confirmation. Every rule must have applicability conditions, pass and failure criteria, precedence, and positive and negative examples.

| Rule | Applies when | Passes when | Fails when | Precedence | Example that passes | Example that fails |
|---|---|---|---|---|---|---|
| SPEC-001 | The story describes a user or business need; not a purely technical task | It says who benefits and why | The benefit is missing or only repeats the feature | Independent | "...so that I can send monthly totals to accounting" | "As a user, I want an export button" |
| SPEC-002 | Always, for analyzable requirements | Terms that affect behaviour have one reasonable meaning | A term that affects behaviour has several reasonable meanings | 7 | "Show orders from the last 30 days" | "Show recent orders" |
| SPEC-003 | Always, for analyzable requirements | It describes one deliverable capability | It combines capabilities that could be delivered separately | Independent | "Reset a password using an email link" | "Register, manage invoices and export reports" |
| SPEC-004 | Always, for analyzable requirements | Criteria cover the story's main behaviour | There are no criteria, or main behaviour is not covered | 8; always reported if there are none | Every stated behaviour has a criterion | Only an "As a... I want..." sentence |
| SPEC-005 | At least one acceptance criterion exists | Every criterion has an observable result | A criterion can't be objectively checked | 6 | "Results appear within 2 seconds" | "The page is user-friendly" |
| SPEC-006 | Always, for analyzable requirements | All statements can be true together | Two statements can't both be true | 1 | "Email is required and must be confirmed" | "Email is optional" and "every user must confirm their email" |
| SPEC-007 | The behaviour can be refused or follow an unwanted path | At least the main unwanted paths are described | A main unwanted path is missing | 5 | "If funds are insufficient, the transfer is refused" | A transfer story with only the successful path |
| SPEC-008 | The story involves amounts, lengths, dates or ranges | Relevant limits are stated | A relevant limit is missing or unclear | 2 | "Password has 8 to 64 characters" | "Password must be long enough" |
| SPEC-009 | The user or another system supplies data | It says which data is valid | Validity rules are missing | 3 | "Tax number has exactly 10 digits" | "User enters a tax number" |
| SPEC-010 | The story has a meaningful business or user-facing failure scenario that requires explicitly defined behaviour; not every possible technical failure | It defines the behaviour for that failure | The behaviour for that failure is missing or undefined | 4 | "If payment times out, the order stays unpaid and the user is told" | "The payment is sent to the provider" |

## Non-Functional Requirements

- 95% of analyses show a result within 30 seconds of submission. Test conditions: at least 40 analyses in the release environment, one at a time, using stories of up to 5,000 characters, at least 5 of them longer than 4,500 characters. Failed analyses count as over the limit.
- Usage is limited to control external costs: one running analysis per user, 20 analyses per user per day and 100 per day across the product. Every analysis sent for processing counts, including failed ones. (Initial limits.)
- Stories of up to 5,000 characters are accepted.
- Stories in English are supported.
- The product works in current versions of the main desktop browsers.
- Deleted reviews cannot be recovered.
- The original story leaves no trace in application logs, analytics, error reports, database records or persistent storage on the user's device. The external AI provider's own retention is covered by an open question.
- Across five repeated analyses of an unchanged story with the same configuration, average pairwise agreement is at least 90% and the score varies by at most 5 points. Both conditions must hold simultaneously. These are intentionally strict initial targets, because consistency is a core differentiator; reassess them on experimental evidence if necessary.
- Instructions embedded in a submitted story do not change the evaluation rules, scoring or system behaviour.
- An incomplete or failed analysis is never presented with a quality score that could be mistaken for a complete result.

## Non-Goals

- Team workspaces, review sharing, administrative roles and organization-level permissions: reviews are private and one role is enough for the MVP.
- Individual finding matching and semantic similarity: comparison is at rule level.
- Semantic detection of confidential business information: only deterministic checks are in scope.
- Locally hosted AI models: may be considered in future versions.
- PDF export: outside the MVP scope.
- Importing from Jira or other external tools: stories are pasted in.
- Automatically rewriting entire user stories: findings carry recommendations instead.
- User-defined rules, configurable weights, industry-specific rule sets and custom quality gates: core rules stay consistent for all users; organizations may need these later.
- Cross-story comparison: each review covers one story. Comparing successive revisions of the same story remains in scope.
- Languages other than English: the MVP supports English only.

## Open Questions

1. **Which AI provider will process stories?** Owner: user. Resolve before implementing the analysis.
2. **How long does the provider retain submitted content, and is that acceptable?** Owner: user. Resolve before choosing the provider, and before anyone submits a non-synthetic story.
3. **What are the operating costs, including repeated evaluation runs, and what monthly spending limit applies?** Owner: user. Resolve before implementing the analysis.
4. **Are the severity weights and the accuracy and repeatability targets right?** Owner: user. Calibrate on the separate development examples, then confirm on the golden dataset before release.
5. **Are the cost estimates (30-60 minutes of discussion, 1-2 days of rework) accurate?** Owner: user. Initial assumptions; does not block release.
6. **Are the draft rule definitions and examples right?** Owner: user. Confirm before labelling the golden dataset.
7. **Are the initial limits right (60-second timeout, 20 analyses per user and 100 in total per day, 8-word and 4-word copy detection)?** Owner: user. Check against test results before release.

## Quality cross-check

All required elements are present. Remaining uncertainties are listed in Open Questions.

## Forward: technical-roadmap

Informational; not part of the PRD schema.

- Privacy and authorization requirements must be covered by dedicated automated tests.
- Keep rule definitions and scoring configuration versioned and separate from application logic where practical.
- Prompt injection needs dedicated automated tests, separate from the golden dataset. Cases: asking to pass all rules, set a score or severity, add or remove rules, reveal system instructions, or break the response format. Expected result: the analysis is either valid with the known violations still detected, or rejected; the score always comes from application code. Tests reduce the risk but can't prove full resistance.
- Validate the AI response in application code before scoring or saving.
- Error handling needs automated tests for timeout, rate limit, invalid response, duplicate submission, failed persistence and failed re-check. These can use simulated AI responses to avoid API costs.
- Privacy tests should place unique marker text in a story and confirm it is absent from logs, analytics, error reports, database records and persistent client-side storage.
- One full evaluation takes at least 24 AI analyses: 12 golden stories plus 4 more runs of the 3 repeatability stories. The performance test needs at least 40, and can reuse those 24.
- Evaluation runs are outside the per-user usage limits, but count towards the spending limit.
