# Native Android Example

**Status:** Phase 1B demo host for the SDK-owned browser and gadget, built on the Phase 0 floating-browser prototype and exercised on an emulator. This is validation code, not the production SDK.

## What it demonstrates

- Host screen with a local demo policy evaluated by the shared `webby-core` engine.
- Kotlin URL normalization, strict allowlisting, blocklists, mandatory-auth routing, redirect re-evaluation, and all 62 shared fixtures.
- In-app browser for allowed HTTPS URLs.
- Host snapshot turned into a tilted, draggable corner gadget.
- Drag and snap to top-right or bottom-right, clear of browser chrome.
- Tap the gadget to restore the host; compact browser pill to expand again.
- Close from the toolbar or compact pill with a deterministic session result.
- Blocked, invalid, external, ask, and system-auth policy handling.
- Explicit `WebbyPhase0` state logging.
- Edge-to-edge insets and rotation handling.

## Build and test

Requires JDK 21 and Android SDK 36.

```bash
cd examples/native-android
./gradlew :webby-core:test :app:testDebugUnitTest :app:assembleDebug
```

Debug APK:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Install on a running emulator/device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

State logs:

```bash
adb logcat -s WebbyPhase0:I '*:S'
```

## Verified scope

Manual emulator validation covers allowed navigation, compact/expand, drag/snap, blocked and invalid links, external `mailto:`, rotation, background/foreground, and close. The current automated suites pass:

- 100 / 100 JVM tests across `webby-core` (15, including all 62 shared fixtures plus 14 policy tests), `webby-runtime` (35), `webby-android` (30), and the demo app (20).
- 18 / 18 instrumented tests: smoke, accessibility, stress, and memory, with 0 failures and 0 skips on the API 36 emulator. A separate 200-cycle memory run passed +929 kB growth after 10 warmup + 200 cycles (10 MB budget).
- Debug build and lint: build passes; lint reports 0 errors with non-blocking warnings.

Not verified: physical-device frame rate, battery/thermal behavior, process death, renderer crash, full SSL/popup/download/permission coverage, auth routing, reduced motion, and iOS. See [../../docs/testing/test-report.md](../../docs/testing/test-report.md) and [../../docs/architecture/phase0-report.md](../../docs/architecture/phase0-report.md).

## Prototype limitations

- The app consumes the public `Webby` facade and SDK-owned browser/gadget UI, but it is not the production SDK and does not load remote configuration.
- Static host snapshot; no live host resizing.
- Local timer, session cleanup, and config-driven chrome exist; analytics, auth sheet, and remote config do not.
- Session cleanup is app-wide WebView cleanup, not host-app or per-domain isolation.
- Frame-rate criterion remains `UNVERIFIED` until measured on a physical phone.

## Test standard

All future changes must follow [AGENTS.md](../../AGENTS.md) and the living [test plan](../../docs/testing/PLAN.md). Debug test hooks must never ship in release builds.
