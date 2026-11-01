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

## BUG-0006 — Android facade collapsed every error to NAVIGATION_FAILED

- **Severity:** High (hosts could not branch on SSL/auth/config failures)
- **Status:** Fixed; regression covered
- **Found:** 2026-10-31, code audit
- **Symptom:** `AndroidWebby.emitError()` accepted a code but always emitted `WebbyErrorCode.NAVIGATION_FAILED`; SSL failures reported the generic navigation code, and mid-session auth used a non-contract string.
- **Reproduction:** Open an in-app page, trigger `onReceivedSslError`, and inspect `WebbyErrorEvent.code`.
- **Cause:** The facade ignored its `code` argument and hard-coded `NAVIGATION_FAILED`.
- **Fix:** Pass the caller's `WebbyErrorCode` through; map SSL to `SSL_ERROR`, page failures to `NAVIGATION_FAILED`, and mid-session auth to `REQUIRES_SYSTEM_AUTH`.
- **Verification:** `AndroidWebbyContractTest.ssl failure emits SSL_ERROR instead of NAVIGATION_FAILED` and `mid session auth navigation notifies the host and emits REQUIRES_SYSTEM_AUTH`.

## BUG-0007 — Initial blocked open emitted no blocked event

- **Severity:** Medium (hosts missed the blocked event for the first URL)
- **Status:** Fixed; regression covered
- **Found:** 2026-10-31, code audit
- **Symptom:** Opening a blocked URL resolved with a blocked result but emitted no `WebbyBlockedEvent`; only later blocked navigations emitted one.
- **Reproduction:** Call `open()` with a URL refused by the strict allowlist and subscribe to `WebbyBlockedEvent`.
- **Cause:** `pendingSessionId` was assigned after `controller.open()` returned, but the blocked callback fires synchronously inside that call.
- **Fix:** Set `pendingSessionId` before evaluating the URL, and clear it for handoff/blocked outcomes after the synchronous event has fired.
- **Verification:** `AndroidWebbyContractTest.blocked initial open emits a blocked event with the pending session id`.

## BUG-0008 — Host destroy reported CLOSED_BY_USER

- **Severity:** Medium (incorrect session result for host teardown)
- **Status:** Fixed; regression covered
- **Found:** 2026-10-31, code audit
- **Symptom:** `onHostDestroy()` called `controller.close()` with the default user-close reason.
- **Reproduction:** Open a session, call `onHostDestroy()`, and inspect the closed result.
- **Cause:** The facade did not pass `WebbyCloseReason.CLOSED_BY_APP`.
- **Fix:** Pass `CLOSED_BY_APP` explicitly.
- **Verification:** `AndroidWebbyContractTest.host destroy closes the session as closed by app`.

## BUG-0009 — External and auth handoffs were silently dropped

- **Severity:** High (external links and sign-in did nothing)
- **Status:** Fixed; regression covered
- **Found:** 2026-10-31, code audit
- **Symptom:** Initial `external`/`system_auth` opens returned a handoff result without notifying the host; mid-session external navigations were cancelled with no event or callback; mid-session auth emitted an error only.
- **Reproduction:** Open an in-app page, navigate to `mailto:` or a Google sign-in URL, and observe the host.
- **Cause:** The controller cancelled handoff navigations, but the facade had no host handoff callback and only handled `SYSTEM_AUTH` with an error.
- **Fix:** Add `WebbyAndroidHost.onExternalHandoff(url, isAuth)` and call it for initial and mid-session handoffs; emit `REQUIRES_SYSTEM_AUTH` only for mid-session auth.
- **Verification:** `AndroidWebbyContractTest.initial external open notifies the host and returns a handoff result`, `mid session external navigation notifies the host and cancels the load`, and `mid session auth navigation notifies the host and emits REQUIRES_SYSTEM_AUTH`.

## BUG-0010 — Lifecycle calls threw and could crash the host

- **Severity:** Medium (host integration crash risk)
- **Status:** Fixed; regression covered
- **Found:** 2026-10-31, code audit
- **Symptom:** `open()`, `minimize()`, and `expand()` used `check(...)`; an invalid call threw instead of returning a deterministic result.
- **Reproduction:** Call `open()` while a session is active, or call `minimize()`/`expand()` while idle.
- **Cause:** Controller and facade used Kotlin `check` for lifecycle rejection.
- **Fix:** Return `null` from the controller when busy, return a deterministic `ERROR` result plus `SESSION_CLOSED` from the facade, and make invalid minimize/expand no-ops. `open()` before `init()` now returns an error result instead of throwing.
- **Verification:** `AndroidWebbyContractTest.minimize and expand outside a session are safe no-ops`, `open while a session is active returns an error result without throwing`, and `open before init returns an error result without throwing`.

## BUG-0011 — ASK decision resolves as a blocked session

- **Severity:** Medium (host cannot distinguish a pending ask from a final refusal)
- **Status:** Open `TODO(webby)`
- **Found:** 2026-10-31, SDK extraction code audit
- **Symptom:** `AndroidWebby.open()` shows the ask dialog but immediately resolves the session as `BLOCKED` with `completed=false`; the host may treat the URL as finally refused while the dialog is still visible.
- **Reproduction:** Open a URL that routes to `ask`, then inspect the returned `WebbySessionResult` while the dialog is shown.
- **Cause:** The facade clears `pendingSessionId` and resumes the continuation for both `BLOCK` and `ASK`; the controller owns the dialog but not the pending result.
- **Fix:** Not implemented. Decide the contract: either keep `open()` pending until the user chooses, or return a distinct non-final result and complete the session after the choice. Add a regression test for both allow and deny.
- **Verification:** Pending.

## Test-process findings (not product bugs)

- An upward swipe was initially reported as a failed top snap because it occurred while the page was still `LOADING` and therefore produced no `dragging` log. The correct fix was the interaction gating in BUG-0002, not a snap-coordinate change. A final-position update on `ACTION_UP` was also added as defensive input handling.
- Manual ADB taps after an external `mailto:` handoff landed in the mail app, not Webby. Test procedures must bring Webby to the foreground before continuing. This is a test-harness coordination issue, not a product defect.
- Moving browser layouts into `webby-android` removed `browser_*` and `compact_*` IDs from the demo app's non-transitive `R` class, so `:app:compileDebugAndroidTestKotlin` failed after the extraction. The instrumented tests now import `com.webby.sdk.android.R as WebbyR` for SDK-owned IDs and strings. This is a harness migration issue, not a product defect; the full 12-test suite passed after the change.
- `CookieManager.setCookie()` and `getCookie()` must run on a thread with a running Looper. The session-cookie tests wrap those calls in `InstrumentationRegistry.getInstrumentation().runOnMainSync`; this is a test-harness requirement, not a product defect. The isolated-clear and persistent-retain tests pass in the 18-test suite.
- `WebbyGadgetConfigTest` initially hung because Robolectric tried to fetch the API 36 `android-all` artifact in an offline environment. Pinning the test to `@Config(sdk = [34])` avoids that download; this is a test-environment constraint, not a product defect.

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
