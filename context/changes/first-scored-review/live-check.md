# Live check: First Scored Review

Exploratory checks with the real Claude API, run by the user through the local app. They show that the flow works. They are not a formal evaluation of AI quality, which belongs to S-05.

**Paid calls recorded:** 2 of at most 20. **Cost:** about $0.004.

## Setup

- Model `claude-haiku-5-5`, `low` effort, prompt version 1, rule set `1-draft`, scoring version 1
- Local app at commit `3ab95c5`, before the review fixes
- Time and tokens come from the app log. Scores and findings were reported by the user, because the app doesn't store or log them.
- Cost is calculated from the list price: $0.10 per million input tokens and $0.50 per million output tokens.

## Results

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

## What we learned

- The API accepts the answer format, and both answers passed validation. The fallback format isn't needed so far.
- Both runs finished within the 30-second target.
- The user found the findings and recommendations in run 1 meaningful.
- Removing the contradiction changed SPEC-006 from Failed to Passed, as expected.
- SPEC-007 changed from Passed to Failed, although the edit only removed text. The +5 matches these two changes: +15 for SPEC-006 and -10 for SPEC-007. The user found the difference understandable. One pair of runs can't show whether the edit or normal variation between runs caused it, so S-05 should measure repeatability.

## Still open from the plan

- A complete story, a story of nearly 5,000 characters, a non-requirement and a story containing instructions
- A review at the public address, with memory use and a log check

The comparison of `low` and `medium` effort moved to S-05 at the user's request.
