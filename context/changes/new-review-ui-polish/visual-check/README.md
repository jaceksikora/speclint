# Before and after screenshots

`capture.mjs` takes the same 18 screenshots before and after the visual change: nine states, each at 1280×800 and 390×844. Images show the full page, except `delete-dialog`, which shows the window that the dialog covers. They are review evidence, not part of the test suite or CI.

The API is faked in the browser and all data is synthetic, so no backend, Google account or AI call is needed.

## Run it

You need Google Chrome installed and port 5173 free. Use PowerShell, and start each terminal in the repository root.

1. Frontend: `cd frontend`, then `npm run dev`.

2. Screenshots. The browser driver is installed in a temporary folder, so nothing is added to the project:

   ```powershell
   $script = Resolve-Path context/changes/new-review-ui-polish/visual-check/capture.mjs
   $dir = New-Item -ItemType Directory "$env:TEMP\speclint-shots-$(Get-Random)"
   cd $dir
   npm init -y
   npm install playwright-core@1.66.1
   node $script after
   ```

It should end with `ALL PASSED: 18 screenshots`. After archiving, use the folder's new path.

- `before` and `after` write to `../screenshots/before` and `../screenshots/after`. To keep those images, add another output folder as the last argument.
- The baseline was taken at commit `57db67d`. To repeat it, run the frontend from a separate worktree at that commit.
- Set `APP_URL` if the frontend uses another address.

## What it checks

- Any API request that a state doesn't expect is a failure.
- Any browser console error is a failure, except one failed response in `error` and one in `sign-in`, which the script fakes itself.
- It reports whether all five columns of the breakdown table fit. A cut-off table is a failure only for `after`, because the old look is known to cut it off at 390 px.

Animations are stopped, so the images are repeatable. The spinner's movement needs a manual check.
