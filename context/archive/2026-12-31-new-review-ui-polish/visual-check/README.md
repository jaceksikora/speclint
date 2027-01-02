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

## Comparison

Taken on 2026-12-31: "before" at `57db67d`, "after" on the finished Phase 3 code (`0e2f724`). The `running`, `error`, `result-saved` and `result-not-saved` "after" images were retaken the same day, after the fixes from the implementation review.

### Desktop, 1280×800

| State | Before | After | Checked |
|---|---|---|---|
| `empty` | ![empty before](../screenshots/before/empty-desktop.png) | ![empty after](../screenshots/after/empty-desktop.png) | Heading, introduction, notice and form card. Nothing needs scrolling at 1280×800. |
| `too-long` | ![too-long before](../screenshots/before/too-long-desktop.png) | ![too-long after](../screenshots/after/too-long-desktop.png) | The counter and message are red, and the indigo focus ring still shows. |
| `running` | ![running before](../screenshots/before/running-desktop.png) | ![running after](../screenshots/after/running-desktop.png) | Spinner in a box, and the locked text box is grey. |
| `error` | ![error before](../screenshots/before/error-desktop.png) | ![error after](../screenshots/after/error-desktop.png) | Red alert with an icon. It says there is no score and that the text is still here. |
| `result-saved` | ![result-saved before](../screenshots/before/result-saved-desktop.png) | ![result-saved after](../screenshots/after/result-saved-desktop.png) | The score comes first. The save status is green. |
| `result-not-saved` | ![result-not-saved before](../screenshots/before/result-not-saved-desktop.png) | ![result-not-saved after](../screenshots/after/result-not-saved-desktop.png) | The save status is amber, with the retry button. |
| `opened-review` | ![opened-review before](../screenshots/before/opened-review-desktop.png) | ![opened-review after](../screenshots/after/opened-review-desktop.png) | Same result layout. The status select has a visible border. |
| `delete-dialog` | ![delete-dialog before](../screenshots/before/delete-dialog-desktop.png) | ![delete-dialog after](../screenshots/after/delete-dialog-desktop.png) | White dialog. "Delete permanently" has a darker red text. |
| `sign-in` | ![sign-in before](../screenshots/before/sign-in-desktop.png) | ![sign-in after](../screenshots/after/sign-in-desktop.png) | Content in a card. |

### Mobile, 390×844

| State | Before | After | Checked |
|---|---|---|---|
| `empty` | ![empty before](../screenshots/before/empty-mobile.png) | ![empty after](../screenshots/after/empty-mobile.png) | Heading, introduction, notice and form card. |
| `too-long` | ![too-long before](../screenshots/before/too-long-mobile.png) | ![too-long after](../screenshots/after/too-long-mobile.png) | The counter and message are red, and the indigo focus ring still shows. |
| `running` | ![running before](../screenshots/before/running-mobile.png) | ![running after](../screenshots/after/running-mobile.png) | Spinner in a box, and the locked text box is grey. |
| `error` | ![error before](../screenshots/before/error-mobile.png) | ![error after](../screenshots/after/error-mobile.png) | Red alert with an icon. It says there is no score and that the text is still here. |
| `result-saved` | ![result-saved before](../screenshots/before/result-saved-mobile.png) | ![result-saved after](../screenshots/after/result-saved-mobile.png) | The score comes first. The save status is green. |
| `result-not-saved` | ![result-not-saved before](../screenshots/before/result-not-saved-mobile.png) | ![result-not-saved after](../screenshots/after/result-not-saved-mobile.png) | The save status is amber, with the retry button. |
| `opened-review` | ![opened-review before](../screenshots/before/opened-review-mobile.png) | ![opened-review after](../screenshots/after/opened-review-mobile.png) | Same result layout. The status select has a visible border. |
| `delete-dialog` | ![delete-dialog before](../screenshots/before/delete-dialog-mobile.png) | ![delete-dialog after](../screenshots/after/delete-dialog-mobile.png) | White dialog. "Delete permanently" has a darker red text. |
| `sign-in` | ![sign-in before](../screenshots/before/sign-in-mobile.png) | ![sign-in after](../screenshots/after/sign-in-mobile.png) | Content in a card. |

The breakdown table needed 427 px and had 342 px at 390 px width before. Now all five columns fit, also at 375 px and 360 px.

## Measured contrast

Read from the rendered page in Chrome, with tinted backgrounds blended. It covers the nine states above, the Saved reviews list, a result without findings, the account notice and six more errors. Hover and keyboard focus were measured on the main screens. Inactive buttons are exempt.

Minimum: 4.5:1 for text, 3:1 for icons, control borders and focus. The lowest text value is "Delete permanently" on hover.

| Kind | Contrast | Colors | Example |
|---|---|---|---|
| Control border | 4.34 | `#64748b` on `#f1f5f9` | muted surface (`running`) |
| Control border | 4.55 | `#64748b` on `#f8fafc` | page (`empty`) |
| Control border | 4.59 | `#64748b` on `#fffbeb` | warning box (`result-not-saved`) |
| Control border | 4.76 | `#64748b` on `#ffffff` | white surface (`empty`) |
| Control border | 6.47 | `#b91c1c` on `#ffffff` | white surface (`too-long`) |
| Focus ring | 5.90 | `#4f46e5` on `#f5f8fb` | hovered row in the list (`reviews-list focus`) |
| Focus ring | 6.01 | `#4f46e5` on `#f8fafc` | page (`error focus`) |
| Focus ring | 6.06 | `#4f46e5` on `#fffbeb` | warning box (`result-not-saved focus`) |
| Focus ring | 6.29 | `#4f46e5` on `#ffffff` | white surface (`too-long`) |
| Icon | 5.19 | `#b91c1c` on `#f1e3e5` | error box on the page (`load-error`) |
| Icon | 5.45 | `#b91c1c` on `#f8e8e8` | error box or red badge on white (`error`) |
| Icon | 5.74 | `#4f46e5` on `#f1f5f9` | muted surface (`running`) |
| Icon | 6.84 | `#92400e` on `#fffbeb` | warning box (`result-not-saved`) |
| Icon | 7.29 | `#065f46` on `#ecfdf5` | success box (`result-saved`) |
| Icon | 16.30 | `#0f172a` on `#f1f5f9` | muted surface (`empty`) |
| Text | 4.59 | `#b91c1c` on `#f1d2d2` | "Delete permanently", hover (`delete-dialog hover`) |
| Text | 5.19 | `#b91c1c` on `#f1e3e5` | error box on the page (`load-error`) |
| Text | 5.45 | `#b91c1c` on `#f8e8e8` | error box or red badge on white (`error`) |
| Text | 6.01 | `#4f46e5` on `#f8fafc` | page (`empty`) |
| Text | 6.18 | `#b91c1c` on `#f8fafc` | page (`opened-review hover`) |
| Text | 6.24 | `#b91c1c` on `#fffbeb` | warning box (`retry-error`) |
| Text | 6.29 | `#ffffff` on `#4f46e5` | primary button (`error`) |
| Text | 6.47 | `#b91c1c` on `#ffffff` | white surface (`too-long`) |
| Text | 6.84 | `#92400e` on `#fffbeb` | warning box (`result-saved`) |
| Text | 6.92 | `#475569` on `#f1f5f9` | muted surface (`empty`) |
| Text | 7.19 | `#475569` on `#ecfdf5` | success box (`result-saved`) |
| Text | 7.24 | `#475569` on `#f8fafc` | page (`empty`) |
| Text | 7.29 | `#065f46` on `#ecfdf5` | success box (`result-saved`) |
| Text | 7.31 | `#475569` on `#fffbeb` | warning box (`result-not-saved`) |
| Text | 7.58 | `#475569` on `#ffffff` | white surface (`empty`) |
| Text | 7.90 | `#ffffff` on `#4338ca` | primary button, hover (`error hover`) |
| Text | 15.05 | `#0f172a` on `#f8e8e8` | error box or red badge on white (`error`) |
| Text | 16.30 | `#0f172a` on `#f1f5f9` | muted surface (`empty`) |
| Text | 16.75 | `#0f172a` on `#f5f8fb` | hovered row in the list (`reviews-list hover`) |
| Text | 16.95 | `#0f172a` on `#ecfdf5` | success box (`result-saved`) |
| Text | 17.06 | `#0f172a` on `#f8fafc` | page (`empty`) |
| Text | 17.22 | `#0f172a` on `#fffbeb` | warning box (`result-not-saved`) |
| Text | 17.85 | `#0f172a` on `#ffffff` | white surface (`empty`) |

## Other checks

- **200% zoom:** checked with Chrome 159's own page zoom in a 1280×900 window, on the nine states and the Saved reviews list. No text or control is cut off or overlapping.
- **Keyboard:** the focus ring shows on every Tab stop of the form, the opened review and the delete dialog. After the review fixes, it also keeps its full color on a busy button ("Reviewing…", "Saving…" and "Deleting…").
- **Spinner:** it turns normally and stands still when reduced motion is requested.

## Remaining issues

- Below about 357 px, the breakdown table scrolls sideways inside its card.
- In greyscale, the High and Low badges look similar, so the text label tells them apart.
- Not checked: other browsers and a screen reader.
