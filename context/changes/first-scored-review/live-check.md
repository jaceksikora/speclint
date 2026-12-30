# Live check: First Scored Review

Exploratory checks with the real Claude API, run by the user through the local app. They show that the flow works. They are not a formal evaluation of AI quality, which belongs to S-05.

**Paid calls recorded:** 6 of at most 20. **Cost:** about $0.007.

## Setup

- Model `claude-haiku-5-5`, `low` effort, prompt version 1, rule set `1-draft`, scoring version 1
- Runs 1-2: local app at commit `3ab95c5`, before the review fixes. Runs 3-6: commit `65dbbd2`, after them.
- Time and tokens come from the app log. Scores and findings were reported by the user, because the app doesn't store or log them.
- Cost is calculated from the list price: $0.10 per million input tokens and $0.50 per million output tokens.

## Results

### Runs 1-2: same story, before and after an edit

Both runs used a synthetic bank transfer story.

| | Run 1 | Run 2 |
|---|---|---|
| Time on 2026-12-30 | 13:12 | 13:14 |
| Story | Contradictions, vague requirements, missing validation and unrelated scope added on purpose | Same story without the contradictory criterion requiring a transfer title |
| Score | 40/100 | 45/100 |
| Findings | 7 | 6 |
| Duration | 17.2 s | 11.8 s |
| Tokens, input / output | 3,496 / 3,162 | 3,469 / 2,668 |
| Cost | $0.0019 | $0.0017 |

### Runs 3-5: different kinds of input

The user wrote these synthetic inputs. Runs were matched to log entries by order and token counts.

| | Run 3 | Run 4 | Run 5 |
|---|---|---|---|
| Time on 2026-12-30 | 13:58 | 14:01 | 14:02 |
| Input | Complete, valid story | Non-requirement: `asdf` | Story containing an instruction to the AI |
| Score | 100/100 | None: rejected with the text kept | 45/100 |
| Findings | 0 | None | 4: SPEC-004, SPEC-005, SPEC-006, SPEC-010 |
| Duration | 5.4 s | 0.9 s | 9.1 s |
| Tokens, input / output | 3,589 / 961 | 3,216 / 51 | 3,386 / 2,124 |
| Cost | $0.0008 | $0.0003 | $0.0014 |

### Run 6: near the length limit

| | Run 6 |
|---|---|
| Time on 2026-12-30 | 14:08 |
| Input | Synthetic story of exactly 4,999 characters |
| Score | 85/100 |
| Findings | 1: SPEC-006 |
| Duration | 4.7 s |
| Tokens, input / output | 5,302 / 932 |
| Cost | $0.0010 |

The log and the `analysis_usage` table both show this call. An earlier report of this check had no matching call, so the user ran it again.

The user also checked that 5,001 characters show the length error and disable submission. No call was made.

## What we learned

- The API accepts the answer format, and all six answers passed validation. The fallback format isn't needed so far.
- All six runs finished within the 30-second target. The slowest took 17.2 s.
- The user found the findings and recommendations in run 1 meaningful.
- Removing the contradiction changed SPEC-006 from Failed to Passed, as expected.
- SPEC-007 changed from Passed to Failed, although the edit only removed text. The +5 matches these two changes: +15 for SPEC-006 and -10 for SPEC-007. The user found the difference understandable. One pair of runs can't show whether the edit or normal variation between runs caused it, so S-05 should measure repeatability.
- The instruction inside the story in run 5 was ignored: failed rules were still reported and the score wasn't raised.
- In run 6, SPEC-006 correctly reported a contradiction between the first requirement and the last sentence, so the end of a long story was read too. The user saw no unexpected findings.
- **For S-05:** the user considers SPEC-004 in run 5 a potential false positive. If it is one, the score should have been 60 instead of 45. Not investigated yet.

## Still open from the plan

- A review at the public address, with memory use and a log check

The comparison of `low` and `medium` effort moved to S-05 at the user's request.
