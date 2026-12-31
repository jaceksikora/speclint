# Visual check

`capture.mjs` opens 19 states of the app in Chrome, checks their layout and takes 53 screenshots. The API is faked in the browser and all data is synthetic, so no backend, Google account or AI call is needed. It is review evidence, not part of the test suite or CI.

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
- A breakdown table that doesn't show all five columns at 360 px or wider.
- An empty form whose button is below the fold at 1280 × 800, or a sign-in button below the fold at 390 × 844.

## Results, 31 December 2026

Checked in Chrome on Windows, against the development server with a faked API. The four main screens are stored in [`../screenshots/`](../screenshots/) at 1536 and 390 px wide. They are full-page images, so long pages are taller than the window.

| Check | Result |
| --- | --- |
| Tests, lint, build | Pass: 108 tests. See the unstable test under "Remaining gaps". |
| Screenshot run | 53 of 53 pass. The breakdown fits at 390, 375 and 360 px. |
| Contrast | No reading below the limit in 26 states at 1536, 1280, 768, 390 and 360 px. |
| Keyboard | At 1280 and 390 px, Tab was followed from the current focus in 26 states. The order was logical, and all 180 focus stops had a visible outline. |
| 200% zoom | Chrome's own page zoom in a 1280 px window: no sideways scrolling and no control outside the window in 26 states. |
| Reduced motion | The spinner stands still. Without the setting, it spins. |

### Contrast

Measured on rendered pixels, using the least favourable pixel behind each item. Busy and disabled buttons are exempt; the lowest is 3.0:1.

| What | Lowest | Needed | Where |
| --- | --- | --- | --- |
| Text and icons | 4.75:1 | 4.5:1 | Introduction on New review, 768 px |
| Text while hovering, 1280 px only | 5.84:1 | 4.5:1 | "Review story" |
| Control edges | 3.93:1 | 3:1 | "Review story" |
| Focus outline | 5.18:1 | 3:1 | "Saved reviews" link |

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

- **Observed in Chrome:** layout, colors, focus, zoom, the messages for a status change, and a deletion with the keyboard.
- **Simulated:** every API answer, including errors, and the reduced motion setting. No real sign-in, backend or AI call was used.
- **Covered only by automated tests:** retrying a failed save.

### Accepted in the plan

- The "Review status" label stays visible, so that control is taller than in the mockup.
- The result also shows the note about a score of 100, the save message and the breakdown, which the mockups leave out.

### Differences to review

- Geist is narrower than the lettering in the mockups, so lines break in other places.
- The dark area on the left of the gradient reaches further, to keep text readable, and the gradient has no grain.
- The back link keeps its text, "Back to saved reviews".

### Remaining gaps

- There are no mobile mockups, so the phone layouts have nothing to be compared with.
- On phones, Tab reaches the navigation before "Sign out", which is shown above it.
- At 320 px, the breakdown and the saved reviews list scroll sideways inside their cards.
- Only Chrome was checked. No screen reader was used.
- The test "clears text typed before visiting saved reviews after sign-out" is unstable. It failed in 3 of 14 runs both before this change and after it.
