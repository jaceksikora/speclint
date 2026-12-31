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
