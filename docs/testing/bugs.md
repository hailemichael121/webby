# Webby Bug Log

Real bugs found by testing or validation. Each entry includes reproduction, severity, status, and the regression test. Do not close a bug without a regression test or an explicit reason why automation is impossible.

## BUG-0001 — Stale progress line remained visible after page load

- **Severity:** Low (visual defect)
- **Status:** Fixed locally; regression test pending `TODO(webby)`
- **Found:** 2026-10-21, Android emulator
- **Symptom:** A gold indeterminate progress line stayed visible above the WebView after `example.com` finished loading.
- **Reproduction:** Open `https://example.com`; wait for `page_finished`; inspect the top of the browser content area.
- **Cause:** The progress view was changed to `GONE` while still drawn or was not reset consistently with visibility changes.
- **Fix:** Keep the progress bar in the layout with `alpha = 0f` and drive visibility by alpha; remove the stale visual without changing inset geometry.
- **Verification:** Screenshot after rebuild (`/tmp/opencode/webby-open4.png` during the session) showed no residual line.
- **Follow-up:** Add a golden test for the loaded browser state and an instrumented assertion that progress alpha is zero after completion.

## BUG-0002 — Gadget accepted drags during LOADING without state transitions

- **Severity:** Medium (state-machine integrity / interaction consistency)
- **Status:** Fixed locally; regression test pending `TODO(webby)`
- **Found:** 2026-10-21, Android emulator
- **Symptom:** A swipe during page loading moved the snapshot gadget to the top-right, but the state log stayed at `loading` and never emitted `dragging`; after loading it became `expanded` with the gadget already moved. The UI and state log disagreed.
- **Reproduction:** Open `https://example.com`, then immediately swipe the gadget upward before `page_finished`.
- **Cause:** `GadgetView` was touchable for every state, while `SessionController` only transitions to `DRAGGING` when the state is `EXPANDED`.
- **Fix:** Enable gadget input only in `EXPANDED` and `DRAGGING`; disable it in opening/loading/error/compact/closing/idle. This is applied through `handleTransition`.
- **Verification:** Rebuilt; normal drags while expanded still log `expanded → dragging → expanded`. The loading-interaction scenario now has no drag path.
- **Follow-up:** Add an instrumented test that attempts a drag while `LOADING` and asserts the state and gadget position do not change.

## BUG-0003 — Top-right gadget covered browser toolbar controls

- **Severity:** Medium (usability / accessibility)
- **Status:** Fixed locally; regression test pending `TODO(webby)`
- **Found:** 2026-10-21, Android emulator
- **Symptom:** Snapping the gadget to the top-right placed it over the browser chrome, obscuring the toolbar and close/minimize controls.
- **Cause:** Park position used only system insets and a fixed margin, unaware of browser chrome height.
- **Fix:** Pass `browser.chromeBottom() + 12dp` as `topClearancePx`; use it as the minimum parked Y and drag clamp.
- **Verification:** Top snap screenshot showed the gadget below the toolbar.
- **Follow-up:** Add an insets test on small/large screens and with the keyboard open, plus a golden for the top-right parked state.

## BUG-0005 — Rotation smoke test clicked before the window was touchable

- **Severity:** Low (test harness; no product behavior defect)
- **Status:** Fixed; no separate regression test is needed because the smoke test itself is the regression
- **Found:** 2026-10-22, Android emulator
- **Symptom:** `rotationAndBackgroundingPreserveTheExpandedSession` timed out waiting for `idle` after clicking `browser_close`; transition logs stayed at `expanded`.
- **Reproduction:** Run the test repeatedly on the API 36 emulator after the timer integration.
- **Cause:** Espresso injected the close click while the window was still rotating after resume. `InputDispatcher` logged `No new touched window at (2325.5, 147.5)` and dropped the event. A failed injection also left a stale pointer down on the emulator, which made every later click fail until reboot.
- **Fix:** Wait for the expected display rotation and a window update before clicking, and close while still in landscape before restoring orientation.
- **Verification:** The isolated test and the full 12-test instrumented suite pass on `AppSnap_Pixel(AVD) - 16`. The emulator was rebooted once to clear the stale injected pointer.

## Test-process findings (not product bugs)

- An upward swipe was initially reported as a failed top snap because it occurred while the page was still `LOADING` and therefore produced no `dragging` log. The correct fix was the interaction gating in BUG-0002, not a snap-coordinate change. A final-position update on `ACTION_UP` was also added as defensive input handling.
- Manual ADB taps after an external `mailto:` handoff landed in the mail app, not Webby. Test procedures must bring Webby to the foreground before continuing. This is a test-harness coordination issue, not a product defect.

## BUG-0004 — Flutter WebView rendered duplicated and dimmed content

- **Severity:** Medium (visual defect; host demo looked broken)
- **Status:** Fixed locally; automated golden pending `TODO(webby)`
- **Found:** 2026-10-22, Android emulator
- **Symptom:** In the Flutter host, the bundled store appeared with duplicate/dim text and imagery after opening the WebView. Functional interaction and hardware-back behavior still worked.
- **Reproduction:** Install the Flutter host release APK on the API 36 emulator, open the mock store, and inspect the page.
- **Cause:** The default Android platform-view composition path (Texture Layer Hybrid Composition) produced visual artifacts under the emulator/WebView combination.
- **Fix:** Construct the Android WebView with `AndroidWebViewWidgetCreationParams(displayWithHybridComposition: true)` and wrap it with `WebViewWidget.fromPlatformCreationParams`.
- **Verification:** After rebuilding and reinstalling, `/tmp/opencode/flutter-final-store-2.png` showed clean, single-page content; hardware back returned to the landing screen.
- **Follow-up:** Add a reviewed screenshot/golden test and re-check after Flutter/WebView upgrades. Confirm on a physical device before claiming this is a general platform fix.
