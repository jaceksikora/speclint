---
change_id: flaky-sign-out-test
title: Fix the unstable sign-out test for unsaved story text
status: archived
created: 2026-12-31
updated: 2027-01-02
archived_at: 2027-01-02T13:57:04Z
---

## Notes

Follow-up from the `visual-identity` implementation review. Fixed on 2027-01-02, see the result below.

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

### Result, 2027-01-02

**Cause, confirmed with a trace of the page:** the test signed in again before the sign-out had finished. The page is blank for a moment during the redirect to the sign-in page. A sign-in at that moment showed the form, the late redirect removed it, and then it came back. The test sometimes looked for the form in that gap. Waiting for the form, as suggested above, would not have been reliable, because the form could still disappear afterwards.

Real users sign in from the sign-in page with a full page load, so this sequence comes only from the test.

**Fix:** after sign-out or the end of the session, the test waits for the sign-in page before it signs in again. No sleep or retry was added, all privacy checks stay, and the application code is unchanged.

**Evidence**

- Before: 4 of 16 runs of the whole file failed, all in the sign-out case.
- After: 32 of 32 runs passed under the same load, four at a time.
- With a deliberate defect that kept the story after sign-out, all three cases failed, so the test still protects private text.
