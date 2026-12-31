<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: Visual Identity Implementation Plan

- **Plan**: context/changes/visual-identity/plan.md
- **Scope**: Full plan (commits 345759e to dbbb2ea). 14 manual checks in phases 2 to 5 are still pending.
- **Reviewed phases**: 1, 2, 3, 4, 5
- **Date**: 2026-12-31
- **Verdict**: NEEDS ATTENTION
- **Findings**: 0 critical, 3 warnings, 5 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | WARNING |
| Scope Discipline | PASS |
| Safety & Quality | WARNING |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | WARNING |

Rerun for this review: 108 tests, lint and build pass, 53 of 53 screenshots pass, no contrast reading is below its limit, and the built files load nothing external. Backend, API client, CI and the previous change are untouched. No change in behavior, privacy or authentication was found.

## Findings

### F1 — Score text overlaps "Total findings" at 640 to about 735 px

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: frontend/src/features/review/ReviewResult.tsx:62-64
- **Detail**: From 640 px the summary has three equal columns, but the score needs about 211 px and gets about 176 px. "/ 100" breaks onto two lines, crosses the divider and, at 640 px, runs into the findings count. Seen in Chrome on both result views. It affects small tablets, phones in landscape and 200% zoom in a window about 1280 px wide. The screenshot script has no width between 390 and 1280 px, and the zoom check looked only for sideways scrolling and controls outside the window.
- **Fix**: Give the score column its own width below `lg`, keep "/ 100" on one line, add a 640 px size for `opened-review` to `capture.mjs`, and recheck widths from 640 to 1024 px.
- **Decision**: FIXED. No overlap at 13 widths from 320 to 1280 px. The script now checks for it and fails on the old layout.

### F2 — The README misstates some results

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Success Criteria
- **Location**: context/changes/visual-identity/visual-check/README.md:32-92
- **Detail**: The plan accepts four differences: the "Review status" label, the back link text, the colon after "Recommendation" and the visible "Review result" heading. The README lists only the first as accepted, lists the back link as still to review, and omits the other two. The 200% zoom row doesn't mention the overlap in F1. The contrast, keyboard and zoom results cover 26 states, but the README doesn't say they came from temporary scripts that are not stored. There is no result for the mockup comparison.
- **Fix**: Correct the accepted differences and the zoom row, say how the 26 states were measured, and add a mockup comparison row.
- **Decision**: FIXED.

### F3 — The opened review screenshot doesn't use the mockup's findings

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Plan Adherence
- **Location**: context/changes/visual-identity/visual-check/capture.mjs:61-87
- **Detail**: The plan says `opened-review` uses the mockup data. The ID, date, status, score and counts match, but the first finding is a four-line text and the second is another SPEC-004. The mockup shows two short findings, SPEC-004 and SPEC-002. The finding cards therefore can't be compared like for like in checks 4.5 and 5.8.
- **Fix**: Start the list with the mockup's two findings, keep five in total, and retake the two stored images. Long text stays covered by `long-content`.
- **Decision**: FIXED. The first two findings are the mockup's, and the stored images were retaken.

### F4 — Google "G" is a PNG instead of a local SVG

- **Severity**: 🔍 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Plan Adherence
- **Location**: frontend/src/components/ui/google-button.tsx:4
- **Detail**: Google's SVG relies on `foreignObject`, so the "G" was cropped from the PNG in the same official bundle. It is 80 px wide and shown at 28 or 40 px, so it can look soft on a high-density screen when zoomed. The change is not recorded in the plan or README.
- **Fix**: Record the reason in the README.
- **Decision**: FIXED. Recorded in the README.

### F5 — Review links have no visible link cue on phones

- **Severity**: 🔍 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: frontend/src/pages/ReviewsPage.tsx:119-131
- **Detail**: The list links were always underlined. They are now underlined only on hover, as in the mockup, and the document icon is hidden below 640 px. On a phone, only bold text suggests that a review can be opened.
- **Fix**: Underline the review name below 640 px. Desktop stays as in the mockup.
- **Decision**: FIXED.

### F6 — The active tab may be hard to see in Windows high contrast

- **Severity**: 🔍 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: frontend/src/features/auth/SignedInLayout.tsx:68
- **Detail**: Every tab has transparent top and bottom borders. High contrast mode replaces border colors, so all tabs would show the same lines and only bold text would mark the current one. This follows from the CSS and was not rendered.
- **Fix**: Hide the borders of inactive tabs in forced-colors mode, and check it in Chrome with that mode emulated.
- **Decision**: FIXED. Checked in Chrome with forced colors emulated.

### F7 — The ring's partial arc has no test

- **Severity**: 🔍 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Success Criteria
- **Location**: frontend/src/features/review/ReviewResult.test.tsx:17-31
- **Detail**: The planned tests for 0 and 100 are present and useful. The only real calculation, the arc for scores 1 to 99, is not checked, so a wrong arc would pass. The plan asked only for 0 and 100.
- **Fix**: Add one case for a score such as 95, checking that the arc is shorter than a full circle.
- **Decision**: FIXED. The new test fails when the arc length is wrong.

### F8 — Combining a heading size with a text color would drop the size

- **Severity**: 🔍 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: frontend/src/components/ui/page-heading.tsx:10
- **Detail**: `cn` treats the custom size `text-page-title` as a color, so adding a class such as `text-foreground` to a `PageHeading` would remove its size. No current caller does this.
- **Fix**: Add a one-line comment that warns about it.
- **Decision**: FIXED.
