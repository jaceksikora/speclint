---
change_id: saved-review-history
title: Save, list and reopen private reviews with an editable status
status: archived
created: 2026-12-31
updated: 2026-12-31
archived_at: 2026-12-31T10:03:22Z
---

## Notes

Implement S-03 from the roadmap.

Include the ability to rename saved reviews to
support the UPDATE operation required for CRUD.

Ensure:
- Reviews belong exclusively to their owner.
- Original user story text is never persisted.
- Saved reviews survive logout and login.
- Cached reviews remain isolated between accounts.
- Include deferred manual check 3.10.
- Follow the existing test plan and architecture.

Keep the scope minimal.
Leave deletion for S-07 and comparison for S-04.

### Update, 2026-12-31: status instead of renaming

This replaces the rename request above.

- An editable review status: `NEW` (default), `IN_PROGRESS`, `COMPLETED`. Only the owner can change it, and it never affects the score, findings or AI evaluation.
- Keep the generated neutral review identifier.
- Update the PRD and roadmap during planning.
- Session expiry: clear sensitive data and explain why.
- Failed new review: keep the current input, but show no outdated result.
- Failed save: keep the result visible until the user edits the input, then hide it.

### Check 3.10 with simulated users, 2026-12-31

The user has no second Google account available, so 5.10 and 5.11 stay pending. As extra evidence, the same steps passed in Chrome with two simulated users:

- **Real:** frontend, backend, sign-in code, sessions, CSRF protection and PostgreSQL (a throwaway database).
- **Simulated:** Google's sign-in and the AI, through configuration only. No production code changed and no paid call was made.
- **Not covered:** Google's own sign-in and account selection, and a person looking at the page.
- **To repeat it:** see `simulated-accounts/README.md`.

### Accepted residual risk, 2026-12-31

The user accepts the simulated run as evidence of how the application behaves. Checks 5.10 and 5.11 with two real Google accounts have not been run. They stay pending and are not marked as passed.

- **Risk:** a problem that appears only with Google's real sign-in or account selection would not have been noticed.
- **To close it:** run both checks when a second Google account is available.

### Deployed and verified, 2026-12-31

`fb1211f` runs in production with migration V4. Check 5.13 passed with one paid review. Details are in `deployment-plan.md`.

- **Backup:** skipped for this deployment by user decision.
- **Still pending, risk accepted by the user:** 5.10 and 5.11, with two real Google accounts.
