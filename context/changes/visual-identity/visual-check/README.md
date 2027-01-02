# Visual check

`capture.mjs` opens 19 states of the app in Chrome, checks their layout and takes 54 screenshots. The API is faked in the browser and all data is synthetic, so no backend, Google account or AI call is needed. It is review evidence, not part of the test suite or CI.

## Run it

You need Google Chrome installed and port 5173 free. Use PowerShell, and start each terminal in the repository root.

1. Frontend: `cd frontend`, then `npm run dev`.

2. Screenshots. The browser driver is installed in a temporary folder, so nothing is added to the project:

   ```powershell
   $script = Resolve-Path context/changes/visual-identity/visual-check/capture.mjs
   $dir = New-Item -ItemType Directory "$env:TEMP\speclint-shots-$(Get-Random)"
   cd $dir
   npm init -y
   npm install playwright-core@1.66.1
   node $script shots
   ```

Images are written to the given folder. Add state names to take only those, for example `node $script shots list score-0`. Set `APP_URL` if the frontend uses another address. After archiving, use the folder's new path.

## What fails

- An API request that the state doesn't expect, or a browser console error that the script didn't fake.
- A page that scrolls sideways, at any size.
- A score that reaches into the findings count beside it.
- A breakdown table that doesn't show all five columns at 360 px or wider.
- An empty form whose button is below the fold at 1280 × 800, or a sign-in button below the fold at 390 × 844.

## Automated results, 31 December 2026

Checked in Chrome on Windows, against the development server with a faked API. The four main screens are stored in [`../screenshots/`](../screenshots/) at 1536 and 390 px wide. They are full-page images, so long pages are taller than the window.

| Check | Result |
| --- | --- |
| Tests, lint, build | Pass: 109 tests. One of them was unstable then and was fixed on 2 January 2027, see "Fixed since then". |
| Screenshot run | 54 of 54 pass. The breakdown fits at 390, 375 and 360 px. |
| Mockups | All four main screens were compared side by side at 1536 × 1024. The differences are listed below. |
| Contrast | No reading below the limit in 26 states at 1536, 1280, 768, 390 and 360 px. |
| Keyboard | At 1280 and 390 px, Tab was followed from the current focus in 26 states. The order was logical, and all 180 focus stops had a visible outline. |
| 200% zoom | Chrome's own page zoom in a 1280 px window: no sideways scrolling, no control outside the window and no score overlap in 26 states. The review found that overlap at 640 to about 735 px, and it was fixed. |
| High contrast | With Chrome's emulated forced colors, only the active tab is underlined. No other element was checked in this mode. |
| Reduced motion | The spinner stands still. Without the setting, it spins. |

The contrast, keyboard, zoom and high contrast checks used temporary scripts that are not stored. Their 26 states are those of `capture.mjs`, except `score-0` and `long-content`, plus the status change, deletion, loading, load error and missing review states.

## Manual results, 2 January 2027

The user tested in Chrome with the real frontend, backend, sessions and a throwaway PostgreSQL database. Google sign-in and the AI were simulated, so there were no paid calls. The user accepted the MVP and the visual identity.

| Check | Result |
| --- | --- |
| 2.5 Sign-in page and header against the mockups | Pass |
| 2.7 Google button | Pass |
| 3.6 New review against the mockup | Pass |
| 3.7 Score, including 0 and 100 | Pass |
| 3.9 Running, error, saved and not-saved states, and retrying a failed save | Pass |
| 4.5 List and opened review against the mockups | Pass |
| 5.8 All four screens accepted | Pass |
| 4.6 Status change messages | Partially verified: the change worked, but the clarity of the messages was not confirmed. |
| 4.7 Deletion with the keyboard | Skipped: deletion worked, but the keyboard path and the focus afterwards were not checked by hand. |
| 2.6 Header on phones | Skipped |
| 2.8 Header with the keyboard | Skipped |
| 3.8 Severity labels, also in greyscale | Skipped |
| 5.9 Keyboard, 200% zoom and reduced motion | Skipped |
| 5.10 Review of this README | Skipped |

The user accepted the residual risk of the skipped checks. They are not passes. The automated results above cover parts of them, but don't replace a person's check.

- **Save retry:** the backend log shows that one review failed to save twice. The database then contained that review, so a later retry worked.
- **Separate accounts:** simulated user B could not see simulated user A's saved reviews. Two real Google accounts were not tested.
- **Interruption:** the computer ran low on memory and the test frontend was stopped. SpecLint showed its connection error and kept the story. Testing continued after a restart.

## Details

### Contrast

Measured on rendered pixels, using the least favourable pixel behind each item. Busy and disabled buttons are exempt; the lowest is 3.0:1.

| What | Lowest | Needed | Where |
| --- | --- | --- | --- |
| Text and icons | 4.75:1 | 4.5:1 | Introduction on New review, 768 px |
| Text while hovering, 1280 px only | 5.84:1 | 4.5:1 | "Review story" |
| Control edges | 3.93:1 | 3:1 | "Review story" |
| Focus outline | 5.20:1 | 3:1 | "Saved reviews" link |

Chrome's red spell-check underline was turned off for the text box, because it is not part of the design.

### Main colors

| Use | Value |
| --- | --- |
| Page, card, finding card | `#080617`, `#100e2b`, `#17162d` |
| Text, secondary text | `#f7f5ff`, `#bdb7dc` |
| Main button, highlight, score ring | `#8948fc`, `#b68cff`, `#9e5ff5` |
| Control border, focus outline | `#a48bdc`, `#d3bdff` |
| High, Medium, Low | `#fa827a`, `#fabb63`, `#9eacfb` |

`frontend/src/index.css` holds all values.

### Observed and simulated

- **Observed in Chrome by scripts, 31 December:** layout, colors, focus, zoom, the messages for a status change, and a deletion with the keyboard.
- **Simulated in those script runs:** every API answer, including errors, the reduced motion setting and high contrast mode.
- **Observed by the user, 2 January:** the manual results above, with the real backend and database.
- **Simulated in the manual run:** Google sign-in, the AI answers and the save failure.
- **Never used:** real Google sign-in or a real AI call.

### Accepted in the plan

- The "Review status" label stays visible, so that control is taller than in the mockup.
- The back link says "Back to saved reviews".
- "Recommendation" is followed by a colon.
- New review shows a visible "Review result" heading.

### Other differences, accepted on 2 January 2027

- Geist is narrower than the lettering in the mockups, so lines break in other places.
- The dark area on the left of the gradient reaches further, to keep text readable, and the gradient has no grain.
- The result also shows the note about a score of 100, the save message and the breakdown. The plan requires them, but the mockups leave them out.
- On phones, the sign-in card has no logo, because the page already shows it above the headline.
- On phones, the names in the list are underlined, so they look like links.
- The Google "G" is a PNG from Google's official files, not an SVG as planned, because Google's SVG relies on `foreignObject`. It can look soft on a high-density screen when zoomed.

### Remaining gaps

- Seven manual checks were skipped or only partially verified. See the manual results.
- There are no mobile mockups, so the phone layouts have nothing to be compared with.
- On phones, Tab reaches the navigation before "Sign out", which is shown above it.
- At 320 px, the breakdown and the saved reviews list scroll sideways inside their cards.
- Only Chrome was checked. No screen reader was used.

### Fixed since then

- The test "clears text typed before visiting saved reviews after sign-out" was unstable. It failed in 3 of 14 runs both before this change and after it. It was fixed on 2 January 2027 in a separate change, `flaky-sign-out-test`, and then passed in 32 of 32 runs.
