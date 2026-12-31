---
change_id: flaky-sign-out-test
title: Fix the unstable sign-out test for unsaved story text
status: new
created: 2026-12-31
updated: 2026-12-31
archived_at: null
---

## Notes

Follow-up from the `visual-identity` implementation review. Nothing is fixed yet.

**Test:** "clears text typed before visiting saved reviews after sign-out" in `frontend/src/pages/SavedReviews.test.tsx`.

**Symptoms**

- It sometimes fails with `TestingLibraryElementError: Unable to find a label with the text of: User story`.
- It failed in 3 of 14 runs before the visual identity change (`345759e~1`), and in 3 of 14 runs with it. The redesign did not cause it.
- On 2026-12-31 it passed in 6 runs of only this test group, so it may need several attempts to reproduce.
- The same test's other two cases, the end of the session and an account change, were not seen failing.

**Where it fails**

In the last step, after the next sign-in. The test waits for "Signed in as", then looks for the story field at once, without waiting for it. The checks that the first user's text and reviews are gone run earlier and pass.

**Likely cause, not confirmed**

The field is not on the page yet when the test looks for it. A possible fix is to wait for it, for example with `await screen.findByLabelText('User story')`. First confirm that this is only a timing problem in the test, because the test protects private text from the next user. Keep all its privacy checks.

**Done when** the cause is confirmed and the test passes in at least 30 runs of the whole file in a row.
