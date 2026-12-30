---
change_id: first-scored-review
title: Review a pasted user story and show its score and findings
status: impl_reviewed
created: 2026-12-30
updated: 2026-12-30
archived_at: null
---

## Notes

S-02 from @context/foundation/roadmap.md

### State on 2026-12-30

Phases 1-3 and the Phase 4 code are implemented, reviewed and committed locally. Nothing is pushed or deployed. The status is `impl_reviewed`, but Phase 4 isn't finished.

| Work | Commit |
|---|---|
| Phase 1: domain and scoring | `dd37ef2`, `c753c7c`, `3ad37e4` |
| Phase 2: AI integration | `9beb1c5` |
| Phase 3: API and safeguards | `e8fb61f` |
| Phase 4: review screen | `3ab95c5` |
| Fixes from the implementation review | `75afcfd` |

Before deploying:

- [x] Local analyses of a complete story, nearly 5,000 characters, a non-requirement and a story containing instructions (4.9-4.11). Six of at most 20 calls are used; see `live-check.md`.
- [ ] The user confirms that the keyboard and readability check included the result view (4.12). The form passed.
- [ ] The Claude account has prepaid credit and auto-reload is off.
- [ ] `ANTHROPIC_API_KEY` is set on Railway, and `ANTHROPIC_LOG` is not.
- [ ] The user approves the push. Anyone with a Google account can then sign in and use up to 100 analyses a day in total.

After deploying:

- [ ] CI passes and Railway runs the pushed commit (4.8).
- [ ] A real review works at the public address (4.13).
- [ ] Memory stays below 512 MB (4.14). It was about 360 MB before the AI library was added.
- [ ] Railway logs contain no story text (4.15).

Before archiving:

- [ ] Results are recorded in `live-check.md` and in the F-01 notes, and the open steps in 4.8-4.15 are ticked in the plan.
- [ ] The Phase 4 release steps are reviewed.
- [ ] F-01 (`deployed-app-skeleton`) is closed with the same deployment.

Moved to later slices: the `low` and `medium` effort comparison and repeatability (S-05), and review finding F7 (S-03 and S-04).
