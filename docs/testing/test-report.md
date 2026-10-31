# Webby Test Report

**Last updated:** 2026-10-22
**Phase:** Phase 1B Android runtime foundation (local config, timer, events, results), Phase 0 validation, Phase 1A contracts, framework demo shells
**Environment:** Android emulator `AppSnap_Pixel`, `sdk_gphone64_x86_64`, Android 16 (API 36), 1080×2400 at 420 dpi, Linux/JDK 21. Physical Android device: not connected.

Results use `PASS`, `FAIL`, `SKIPPED`, or `UNVERIFIED`. Manual checks are labeled as manual and are not counted as automated E2E coverage. The framework examples are integration demos, not production adapters.

## Summary

| Group | Result | Evidence |
|---|---|---|
| TypeScript workspace suites | PASS 126 / 126 | `pnpm test`; public types 3, config 14, fixtures 4, rules 94, mock commerce 11 |
| TypeScript typecheck | PASS | `pnpm run typecheck` |
| Android JVM unit tests | PASS 70 / 70 | `:webby-core:test` 15 + `:webby-runtime:test` 35 + `:app:testDebugUnitTest` 20; 0 failures, 0 errors, 0 skipped |
| Native fixture parity | PASS 62 / 62 | Kotlin `FixtureParityTest` drives every shared fixture, including redirect chains and normalized URLs |
| Android debug build | PASS | Gradle `:app:assembleDebug` |
| Android SDK library module | PASS | `:webby-android:assembleDebug` and `:webby-android:testDebugUnitTest`; navigation/SSL boundary, host-attached controller, timer sampling, teardown, and public facade compile and test |
| Flutter adapter API analysis | PASS | `flutter analyze` in `sdk/flutter` |
| Android framework bridge dispatcher | PASS | `:webby-android:testDebugUnitTest` and `:webby-android:assembleDebug`; shared method/event mapping compiles |
| Framework native registrations | PASS (build) | React Native, Flutter, and Capacitor Android registrations compile in their example applications; runtime adapter contract/E2E coverage remains unverified |
| Capacitor Android plugin build | PASS | `examples/capacitor-app/android/gradlew :webby-capacitor:assembleDebug :app:assembleDebug` |
| Flutter Android bridge build | PASS | `examples/flutter-app/android/gradlew :app:assembleDebug`; Flutter MethodChannel/EventChannel registration links `webby-android` |
| React Native Android bridge build | PASS | `examples/react-native-app/android/gradlew :webby-reactnative:assembleDebug :app:assembleDebug` |
| Cached local config injection | PASS | Optional schemaVersion 1 `configJson` is forwarded through the public API, Flutter/Capacitor bridges, and Android bridge; invalid input remains fail-closed via `ConfigLoader` tests |
| Direct Kotlin cached config initialization | PASS (build/test) | `WebbyInitOptions.configJson` now applies validated local configuration through `AndroidWebby.init()` as well as framework bridges |
| Android main-frame error state | PASS (build) | Main-frame and SSL failures now stop timing and transition the controller to explicit `ERROR`; Android unit/build checks pass |
| Android navigation event emission | PASS (build) | Completed main-frame navigations emit typed `WebbyNavigatedEvent` payloads to framework bridges; Android runtime/build checks pass |
| Deterministic Android error result | PASS (build) | Main-frame/SSL failures resolve the pending session with `WebbyCloseReason.ERROR` after emitting the error event |
| Adapter teardown cleanup | PASS (build) | React Native, Flutter, and Capacitor host destruction synchronously tears down the Android WebView before detaching bridge references |
| Android completion event uniqueness | PASS (build) | Facade guards timer sampling so each session emits `WebbyCompletedEvent` at most once |
| Injectable Android timer clock | PASS (build) | `AndroidWebby` now passes its injected clock into controller/session timers; runtime and Android SDK suites pass |
| Host snapshot cleanup | PASS (build) | Snapshot handles are released in `finally` even when host restoration throws; Android SDK tests/build pass |
| Android renderer-crash handling | PASS (build) | WebView renderer termination routes through the explicit error/result path; Android SDK unit/build checks pass |
| Adapter package discovery metadata | PASS (typecheck/build) | React Native and Capacitor packages declare their Android native source directories; adapter builds remain green |
| Compact browser surface and corner snap | PASS (build); UX UNVERIFIED | Android controller uses configured visible portion, draggable flag, and bounded tilt for the compact surface; it supports drag, tap-to-expand, accessibility labeling, and corner snapping; screenshot/performance validation remains required |
| React Native event payload forwarding | PASS | Native lifecycle payloads are recursively converted to React Native maps; Android bridge/app build and React Native example tests/typecheck pass |
| Per-session timer overrides | PASS (build) | Android `open()` applies `requiredSeconds` and `pauseWhenMinimized` overrides through the shared bridge; runtime unit suite and React Native/Capacitor Android builds pass |
| WebView popup and permission boundary | PASS (build) | Explicit chrome policy rejects popup windows, runtime permissions, and geolocation prompts; Android SDK unit/build checks pass; hostile-page instrumentation remains unverified |
| Framework host lifecycle forwarding | PASS (build) | React Native lifecycle listener, Flutter activity pause/resume, and Capacitor plugin lifecycle callbacks forward to the Android SDK; all three Android builds pass |
| Reusable Flutter Android plugin | PASS (build) | `sdk/flutter` declares an Android plugin and its `WebbyPlugin` registration compiles into the Flutter example; runtime plugin integration tests remain unverified |
| Capacitor listener cancellation | PASS (typecheck) | Unsubscribe now removes a listener that resolves after cancellation; workspace TypeScript checks pass |
| Flutter adapter contract tests | PASS 2 / 2 | `sdk/flutter/flutter test`; deterministic result decoding and explicit unsupported-platform behavior |
| React Native adapter contract tests | PASS 2 / 2 | Unsupported-platform guards and event unsubscribe surface pass in the example Jest suite |
| React Native open-option forwarding | PASS (build/test) | Native module now forwards the optional `open()` map into the shared Android bridge; React Native tests/typecheck and Android build pass |
| Android lint | PASS 0 errors | Gradle `:app:lintDebug`; non-blocking warnings remain |
| Local Kotlin config validation | PASS | 13 runtime tests cover valid, partial, malformed, unknown-key, host-pattern, range, enum, duplicate, and fail-closed fallback cases |
| Kotlin timer/events/results | PASS | 22 runtime tests cover pause/resume, exactly-once completion, listener isolation, close reasons, and handoff invariants |
| Android instrumented suite | PASS 12 / 12 on emulator | Smoke 8, accessibility 2, stress 1, memory 1; 0 failures, 0 skipped |
| Flutter example tests | PASS 2 / 2 | `flutter test` |
| Flutter static analysis | PASS | `flutter analyze`, no issues |
| React Native example tests | PASS 2 / 2 | `pnpm test --runInBand` |
| React Native typecheck | PASS | `pnpm exec tsc --noEmit` |
| Mock store production build | PASS | `pnpm --filter @webby/mock-commerce build` |
| Scaffold/install smoke | PASS (manual) | Capacitor debug, Flutter release, and React Native release installed on the emulator |
| Animation/UX performance | UNVERIFIED | Macrobenchmark/Perfetto module not implemented |
| 200-cycle memory budget | PASS on emulator | 10 warmup + 200 cycles; PSS 125774 kB → 126270 kB, growth +496 kB (<10 MB); 734.6 s |
| Physical-device frame rate/battery/thermal | UNVERIFIED | No physical phone connected |
| CI workflow | UNVERIFIED | `.github/workflows/ci.yml` exists but has not run remotely |
| iOS Phase 0 | UNVERIFIED | Requires macOS/Xcode |
| Production React Native/Flutter/Capacitor adapters | UNVERIFIED | Thin API wrappers now exist; native module/plugin registration and adapter contract/integration tests remain |

## Shared TypeScript suites

Command:

```bash
pnpm test
```

| Suite | Tests | Pass | Fail | Skip |
|---|---:|---:|---:|---:|
| `packages/public-types` | 3 | 3 | 0 | 0 |
| `packages/config-schema` | 14 | 14 | 0 | 0 |
| `packages/test-fixtures` | 4 | 4 | 0 | 0 |
| `packages/rules-engine` | 94 | 94 | 0 | 0 |
| `examples/mock-commerce` | 11 | 11 | 0 | 0 |

The rules suite includes a deterministic seeded URL fuzz run. Config tests cover fail-closed defaults, unknown-key rejection, remote precedence, locked fields, and consent gating. Mock tests cover checkout routing, mandatory auth, external schemes, strict allowlisting, lookalike hosts, and cleartext rejection.

## Android Kotlin core

The pure JVM `sdk/android/webby-core` module ports the reference policy pipeline and is included by `examples/native-android`.

```bash
cd examples/native-android
./gradlew :webby-core:test
```

| Suite | Tests | Pass | Fail | Skip |
|---|---:|---:|---:|---:|
| `FixtureParityTest` | 1 (62 fixtures) | 1 | 0 | 0 |
| `PolicyEngineTest` | 14 | 14 | 0 | 0 |

The fixture test asserts action, reason, error code, and normalized URL for every shared case. Focused tests cover fail-closed defaults, IDN lookalikes, wildcard/apex behavior, path-prefix decoding, mandatory-auth precedence, routing specificity, redirect stopping, malformed URLs, external handoffs, invalid patterns, and blocklist precedence.

## Android runtime JVM tests

The pure JVM `sdk/android/webby-runtime` module implements local config validation, timer accounting, typed events, and session results. It depends on `webby-core` and uses an injected clock.

```bash
cd examples/native-android
./gradlew :webby-runtime:test
```

| Suite | Tests | Pass | Fail | Skip |
|---|---:|---:|---:|---:|
| `ConfigLoaderTest` | 13 | 13 | 0 | 0 |
| `SessionTimerTest` | 8 | 8 | 0 | 0 |
| `WebbyEventBusTest` | 7 | 7 | 0 | 0 |
| `WebbyResultTest` | 7 | 7 | 0 | 0 |

Config tests mirror the local portion of the TypeScript config contract: safe defaults, partial overlays, unknown keys, malformed host patterns, duplicate/unbounded lists, enums, numeric ranges, invalid routing rules, and fail-closed fallback. They do not cover remote precedence or signing. Timer tests assert qualifying-state boundaries, pause/resume, exactly-once completion, and no drift using a fake clock.

## Android app JVM tests

Command:

```bash
cd examples/native-android
./gradlew :app:testDebugUnitTest
```

| Suite | Tests | Pass | Fail | Skip |
|---|---:|---:|---:|---:|
| `BrowserStateMachineTest` | 5 | 5 | 0 | 0 |
| `PrototypeRouterTest` | 7 | 7 | 0 | 0 |
| `DebugHooksTest` | 3 | 3 | 0 | 0 |
| `RouterFuzzTest` | 2 | 2 | 0 | 0 |
| `StateFuzzTest` | 3 | 3 | 0 | 0 |

These cover the integrated core policy, illegal transitions, close idempotence, drag transitions, debug-only hooks, seeded router fuzzing, and seeded state fuzzing.

## Android instrumented suite

Command:

```bash
cd examples/native-android
./gradlew :app:connectedDebugAndroidTest
```

Result: `PASS` 12 / 12, 0 failures, 0 skipped, 5m12s on `AppSnap_Pixel(AVD) - 16` after the runtime integration.

| Suite | Tests | Coverage |
|---|---:|---|
| `Phase0SmokeTest` | 8 | open/minimize/expand/close, blocked dialog, invalid URL, injected offline error/retry, rotation/backgrounding, one-shot failure injection, host actions, timed session completion |
| `Phase0AccessibilityTest` | 2 | host/browser/compact surfaces, error state, touch targets |
| `Phase0StressTest` | 1 | repeated open/minimize/expand/close cycles (default 25) |
| `Phase0MemoryTest` | 1 | warm sessions; the 12-test suite used 40 cycles; a separate 200-cycle run also passed |

A separate targeted run executed the required 200-cycle memory budget:

```text
warmup=10 measured=200 baseline=125774kB final=126270kB growth=496kB
samples=[125774, 125448, 125418, 125746, 126078, 125854, 126198, 126338, 126270]
```

Result: `PASS` on the emulator, 734.6 s. Emulator functional and memory evidence does not satisfy physical-device animation or battery/thermal requirements.

## Framework example validation

Manual emulator checks on 2026-10-22 after rebuilding the current mock-store bundle:

| Example | Build/install | Check | Result |
|---|---|---|---|
| Capacitor | Debug APK, 3.9 MB | Store renders latest bundle | PASS (manual) |
| Flutter | Release APK, 44 MB | Store renders; hybrid composition removes the prior duplicate/ghosted WebView artifacts; hardware back returns to landing | PASS (manual) |
| React Native | Release APK, 32 MB | Landing and store render; mobile viewport matches Flutter; hardware back returns to landing | PASS (manual) |

Screenshots:

- `/tmp/opencode/capacitor-final-store.png`
- `/tmp/opencode/flutter-final-home.png`
- `/tmp/opencode/flutter-final-store-2.png`
- `/tmp/opencode/rn-final-home.png`
- `/tmp/opencode/rn-final-store-2.png`

The Flutter WebView uses `displayWithHybridComposition: true`. React Native sets `scalesPageToFit={false}` so both hosts render a mobile-width store instead of a desktop-scaled page.

## Performance budgets

| Metric | Target | Actual | Result |
|---|---|---|---|
| Janky/dropped frames per transition | < 5% | Not measured | UNVERIFIED |
| Worst frame | < 2× frame interval | Not measured | UNVERIFIED |
| p90 frame time (60/90/120 Hz) | 16.6 / 11.1 / 8.3 ms | Not measured | UNVERIFIED |
| Browser open | ≤ 500 ms | Not measured | UNVERIFIED |
| Drag touch-to-motion | < 1 frame | Not measured | UNVERIFIED |
| 200-cycle memory growth | < 10 MB total | +496 kB after 10 warmup + 200 cycles | PASS (emulator) |

What is needed: a connected physical Android phone with animations enabled, a Macrobenchmark/Perfetto module, and `scripts/test-ux-perf.sh` updated to capture traces and device metadata.

## Skipped and unverified items

| Item | State | Reason / what is needed |
|---|---|---|
| iOS Phase 0 prototype | UNVERIFIED | macOS/Xcode unavailable |
| Physical frame rate, jank, battery, thermal | UNVERIFIED | Connect the product owner’s Android phone and implement the benchmark module |
| Process death and renderer crash | UNVERIFIED | Renderer-crash handling is implemented; process-death and hostile-page instrumentation are still missing |
| SSL, popup, download, and permission policy | UNVERIFIED | SSL/popup/permission boundaries are implemented; local hostile-page and download instrumentation is still missing |
| Mandatory auth system session | UNVERIFIED | Kotlin policy routes to `system_auth`; the actual official auth session and `onAuthReturn` flow are not implemented |
| Remote configuration precedence, signing, and rollback | UNVERIFIED | Local config validation exists; remote transport and precedence are Phase 2 |
| Public `Webby` Android implementation and production WebView controller | UNVERIFIED | Public Android facade, policy-aware controller, compact surface, lifecycle, teardown, and error paths exist; toolbar, host snapshot implementations, and full production UX evidence remain |
| TalkBack manual pass and large-font suite | UNVERIFIED | Current accessibility checks are automated view checks only |
| CI matrix execution | UNVERIFIED | Workflow has not run on GitHub |
| Production adapters | UNVERIFIED | Reusable React Native, Flutter, and Capacitor Android packages and native registrations exist; runtime integration, host UX, and device performance evidence remain |
| Dashboard, signing, rollback, analytics | UNVERIFIED | Phase 2/5 not started |

## Recommended next test work

1. Finish the public SDK toolbar/host snapshot UX and add the remaining Phase 1B security, lifecycle, and process-death coverage.
2. Add process-death, renderer-crash, SSL-error, popup, download, and permission tests.
3. Implement the Macrobenchmark/Perfetto module and capture a named physical phone.
4. Run the GitHub Actions workflow and record its actual result.
