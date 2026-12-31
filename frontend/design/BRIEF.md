# SpecLint · Visual identity

## Goal
Give SpecLint a distinctive, consistent dark violet identity for QA engineers reading long analyses. Read the four PNG references next to this brief. They show the design direction at 1536 × 1024. The running app and its tests define functionality. Keep the 10x change separate from new-review-ui-polish. Follow the repository workflow and check its actual status first.

## Shared visual system
- Use the existing frontend stack, tokens in frontend/src/index.css and shared UI components. Inspect the actual code before choosing files. Target one dark appearance for this change. A theme switcher is outside scope.
- Build the background with CSS radial gradients. Start near black (#080617), add ultramarine and violet toward the upper right, then a soft lavender highlight. Keep the left heading area dark. Fade to solid ink below the summary. Keep gradients out of paragraphs and tables.
- Use solid midnight cards, fine lavender borders, restrained shadows and bright off-white text. Use sans-serif for prose and compact mono for dates, counters and rule IDs. Define shared spacing, readable line lengths and fluid heading sizes. Align authenticated pages to one centered container.
- Create a reusable local SVG folded-document checkmark and favicon. Keep the signed-in header consistent across pages. Underline the active tab and handle long addresses. Use existing icons where possible. No stock images or remote assets. Do not embed mockups as UI.

## Screen references
1. 01-sign-in.png — Two-column desktop layout, distinctive headline and a focused Google sign-in card. Stack on mobile with sign-in easy to reach. Preserve the existing authentication flow and errors. Use the approved Google button artwork if available.
2. 02-new-review.png — Put the existing privacy notice inside the form above the textarea. Keep its exact wording. Use the shield, outlined field, live character count and primary action. Start empty. The invoice story is example input only. Keep the empty form and button visible at 1280 × 800.
3. 03-saved-reviews.png — Four-column semantic table with linked review IDs, dates, scores and labeled status pills. Keep actual data, existing order and navigation. Include empty, loading and error states.
4. 04-review-detail.png — Back link, review ID, date and status select. Use a decorative SVG score ring driven by the existing score. Preserve the accessible score text once, including 0 and 100. Keep counts secondary. Use the same result component for new and saved reviews. Show every finding in its original order, with labeled High, Medium and Low badges, rule IDs and recommendations. The mockup shows just the first two findings. Retain the score disclaimer, all ten breakdown rows, delete action and confirmation dialog below the fold.

## Guardrails
Keep the backend, API, scoring, privacy checks, sign-in, session changes, routing and persistence unchanged. Never hardcode sample data. Preserve validation, pending state, reduced motion, retry without re-analysis, Saved and Not saved messages, sign-out errors, live regions, keyboard focus and duplicate-submit protection. Avoid new dependencies unless justified. Do not weaken existing tests or replace accessible text with icons.

## Verification
- Run the existing frontend tests, lint, type check and build using the project commands. Add focused tests for new behavior if introduced. Record actual results.
- Compare real rendered screens against all four references at desktop and mobile widths. Check 1280 × 800 and 1536 × 1024, plus 390, 375 and 360 px. All five breakdown columns should fit at 360 px. At 320 px contain any necessary scrolling within the table. Check long findings, long email, empty list, failed save and deletion dialog.
- Verify contrast against the brightest relevant gradient area, hover, keyboard focus and error states. Target 4.5:1 for normal text and 3:1 for large text and meaningful control boundaries. Check keyboard navigation, reduced motion and Chrome page zoom at 200%. Distinguish observed results from simulations.
- Use synthetic data and fake services. No paid AI calls, production actions, pushes or deployments. Report remaining gaps. Use real application screenshots for certification.
