# Webby Phase 0 Feasibility Report

**Date:** 2026-10-21
**Scope:** Android floating-browser interaction prototype
**Verdict:** Android feasibility is **proven on an emulator for the core interaction**. Production readiness is **not** proven. Physical-device performance, accessibility, memory/stress behavior, and iOS remain unverified.

## 1. What Phase 0 had to prove

- A page can open above the host in the same app hierarchy.
- The host can be represented as a mostly off-screen snapshot gadget.
- The gadget can be dragged, snapped to top-right or bottom-right, tapped to restore the host, and kept clear of browser chrome.
- The browser can minimize to a compact pill, expand again, and close deterministically.
- State transitions are explicit, logged, and independent of animation completion.
- URL decisions fail closed and external schemes leave the app.
- The interaction is feasible enough to justify the SDK architecture in Phase 1.

## 2. Environment

| Item | Value |
|---|---|
| Device | `AppSnap_Pixel` emulator, `sdk_gphone64_x86_64` |
| OS | Android 16, API 36 |
| Display | 1080 × 2400, 420 dpi |
| Host machine | Linux, JDK 21 |
| Build | Gradle 8.14.3, AGP 8.13.0, Kotlin 2.1.20 |
| App ID | `com.webby.phase0` |
| Physical device | Not connected; performance remains UNVERIFIED |

At Phase 0 acceptance the prototype used a fixed URL policy rather than the shared rules engine. Phase 1B has since replaced that policy with `sdk/android/webby-core`, which passes all 62 shared fixtures. The app remains validation code, not the production SDK.

## 3. Implemented behavior

- Edge-to-edge host activity with explicit status/navigation/IME insets.
- Snapshot capture of the host before browser presentation, capped at 840 px wide for the prototype.
- Browser panel with secure WebView settings, local error overlay, retry, progress, toolbar, back handling, and explicit insets.
- Dedicated gadget view with a center-cropped snapshot, rounded card, grabber, slight 4° resting tilt, drag constraints, corner snap, elevation, tap-to-restore, and accessibility action.
- Compact pill with domain, expand, and close actions.
- Explicit state machine: `IDLE`, `EVALUATING`, `BLOCKED`, `EXTERNAL`, `OPENING`, `LOADING`, `EXPANDED`, `COMPACT`, `DRAGGING`, `ERROR`, `CLOSING`.
- `WebbyPhase0` logs for route decisions, transitions, page events, handoffs, session start/end, and duration.
- Fixed policy: allow `example.com`/`example.org`; block non-HTTPS, userinfo, nonstandard ports, malformed URLs, and `*.webby.test`; allow `mailto:`, `tel:`, and `sms:` as external handoffs.
- Gadget input is enabled only while `EXPANDED` or `DRAGGING`, preventing untracked interaction during loading.
- Top clearance keeps a top-right gadget below the browser toolbar.

## 4. Verified results

| Scenario | Result | Evidence |
|---|---|---|
| Build and unit tests | PASS | 12 JVM tests at Phase 0 acceptance; current app suite is 20 plus 15 Kotlin-core tests; debug APK built |
| Allowed page (`https://example.com`) | PASS | `idle → evaluating → opening → loading → expanded`; `page_finished`; snapshot 840×1867 |
| Gadget tap → compact | PASS | `expanded → compact`; browser paused; compact pill visible |
| Compact expand | PASS | Pill expands browser and refreshes snapshot |
| Drag up/down | PASS | `expanded → dragging → expanded` with top-right/bottom-right targets |
| Top clearance | PASS | Top-right gadget sits below the toolbar in portrait |
| Compact close | PASS | `compact → closing → idle`; `session_end` with `closed_by_user` |
| Toolbar close | PASS | `expanded → closing → idle`; host result shown |
| Blocked link | PASS | `evaluating → blocked`; dialog; dismiss returns to `idle` |
| Invalid URL | PASS | Fails closed as blocked with `Missing URL scheme` |
| External `mailto:` | PASS | `external`, system mail app opened, then `external → idle` |
| Rotation | PASS | Landscape and back without crash; UI remained usable |
| Background/foreground | PASS | Session retained on return |

These are manual emulator checks, not an automated E2E suite. See `docs/testing/test-report.md` for the test ledger and evidence limitations.

## 5. Problems found and resolved

1. **Stale progress indicator** stayed visible after page load. Fixed by keeping the progress view laid out with zero alpha instead of removing it abruptly. Needs a golden and instrumented regression test.
2. **Gadget interaction during `LOADING`** moved the snapshot without emitting a drag state. This initially looked like a top-snap coordinate bug. Fixed by enabling gadget input only in `EXPANDED`/`DRAGGING`; the state log and UI now agree.
3. **Top-right gadget covered chrome.** Fixed with a browser-chrome clearance passed into the gadget park/drag bounds.
4. **Input release hardening.** Drag position is now applied on `ACTION_UP` as well as `ACTION_MOVE`, so the released pointer position is authoritative.

## 6. Performance and resource findings

- No valid frame-rate evidence exists. Emulator timings are not physical-device evidence.
- Cold launch from `am start -W` measured 1349 ms. This is launch latency only, not a transition budget and not a frame metric.
- Snapshot capture dimensions and memory cost must be measured on a physical device under repeated opens.
- No LeakCanary, 200-cycle memory trend, renderer-crash, process-death, low-memory, battery, or thermal testing has been performed.
- Animation duration values are design targets, not measured performance budgets.

**Frame-rate criterion: UNVERIFIED.** Required follow-up: run the future `scripts/test-ux-perf.sh` on the product owner’s physical Android phone with animations enabled and record device model, OS version, refresh rate, traces, and measured p90/jank/latency.

## 7. Security findings

- HTTPS is enforced by the integrated Kotlin policy core; cleartext and malformed URLs fail closed.
- Lookalike hosts and userinfo tricks are rejected by the prototype parser tests.
- WebView file/content access is disabled, mixed content is rejected, third-party cookies are disabled, multiple windows are blocked, and SSL errors cancel loading.
- The policy core routes restricted authentication endpoints to `system_auth` with fixture coverage. The demo does not launch an official auth session or implement `onAuthReturn`; no auth-session claim is made.
- Redirect, popup, download, permission, cookie-isolation, certificate-error, and subframe-navigation behavior are not fully validated.
- No analytics or native JS bridge is present.

## 8. Platform and product conclusions

**Feasible:** the core Android interaction—host snapshot, gadget drag/snap, compact pill, expand/close, explicit state logging, and in-app browsing—is technically viable on the tested emulator.

**Not yet proven:**

- smoothness on a mid-range physical phone;
- long-session memory safety;
- process-death and renderer-crash recovery;
- full accessibility and reduced-motion behavior;
- real host scroll/selection restoration;
- mandatory authentication handoff and redirect policy;
- iOS parity, because no Mac/Xcode is available.

The snapshot gadget is viable as a visual stand-in, but the host-app state contract still matters: the prototype captures a static image and returns a session result; it does not guarantee that the host’s live view retains scroll or selection without explicit host cooperation. Phase 1B should test both a host-provided compact view and a snapshot path.

## 9. Recommendations before Phase 1B

1. Build the debug-only test hooks, fake clock, event log, and local test server.
2. Add instrumented E2E tests for open, close, drag/snap, compact/expand, rotation, backgrounding, process death, and renderer crash.
3. Add golden screenshots for every state and budgeted Macrobenchmark transitions.
4. Add LeakCanary, bitmap/WebView teardown assertions, and the 200-cycle memory trend.
5. Implement and test the shared rules engine, mandatory auth policy, and timer before claiming those behaviors.
6. Keep the product name Webby and do not carry Phase 0 prototype identifiers into the SDK.
7. Do not claim physical performance or iOS validation until measured.

## 10. Verdict

Phase 0 passes its **functional Android interaction gate** with an honest emulator-only verdict. It does **not** pass a production gate. Proceeding to Phase 1A and the permanent test harness is justified; shipping the interaction is not.
