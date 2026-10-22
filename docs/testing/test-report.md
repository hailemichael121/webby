# Webby Test Report

**Last updated:** 2026-10-22
**Phase:** Phase 1B Kotlin policy-core foundation, Phase 0 Android validation, Phase 1A contracts, framework demo shells
**Environment:** Android emulator `AppSnap_Pixel`, `sdk_gphone64_x86_64`, Android 16 (API 36), 1080×2400 at 420 dpi, Linux/JDK 21. Physical Android device: not connected.

Results use `PASS`, `FAIL`, `SKIPPED`, or `UNVERIFIED`. Manual checks are labeled as manual and are not counted as automated E2E coverage. The framework examples are integration demos, not production adapters.

## Summary

| Group | Result | Evidence |
|---|---|---|
| TypeScript workspace suites | PASS 126 / 126 | `pnpm test`; public types 3, config 14, fixtures 4, rules 94, mock commerce 11 |
| TypeScript typecheck | PASS | `pnpm run typecheck` |
| Android JVM unit tests | PASS 35 / 35 | `:webby-core:test` 15 + `:app:testDebugUnitTest` 20; 0 failures, 0 errors, 0 skipped |
| Native fixture parity | PASS 62 / 62 | Kotlin `FixtureParityTest` drives every shared fixture, including redirect chains and normalized URLs |
| Android debug build | PASS | Gradle `:app:assembleDebug` |
| Android lint | PASS 0 errors | Gradle `:app:lintDebug`; non-blocking warnings remain |
| Android instrumented suite | PASS 11 / 11 on emulator | Smoke 7, accessibility 2, stress 1, memory 1; 0 failures, 0 skipped |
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
| Production React Native/Flutter/Capacitor adapters | UNVERIFIED | Example shells only; no published adapter package |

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

Result: `PASS` 11 / 11, 0 failures, 0 skipped, 284.603 s on `AppSnap_Pixel(AVD) - 16` after the core integration.

| Suite | Tests | Coverage |
|---|---:|---|
| `Phase0SmokeTest` | 7 | open/minimize/expand/close, blocked dialog, invalid URL, injected offline error/retry, rotation/backgrounding, one-shot failure injection, host actions |
| `Phase0AccessibilityTest` | 2 | host/browser/compact surfaces, error state, touch targets |
| `Phase0StressTest` | 1 | repeated open/minimize/expand/close cycles (default 25) |
| `Phase0MemoryTest` | 1 | warm sessions; the 11-test suite used 40 cycles; a separate 200-cycle run also passed |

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
| Process death and renderer crash | UNVERIFIED | Not covered by the current instrumented suite |
| SSL, popup, download, and permission policy | UNVERIFIED | Local test pages and instrumented cases not implemented |
| Mandatory auth system session | UNVERIFIED | Kotlin policy routes to `system_auth`; the actual official auth session and `onAuthReturn` flow are not implemented |
| Config validation and safe fallback in Kotlin | UNVERIFIED | Native config loader not implemented |
| TalkBack manual pass and large-font suite | UNVERIFIED | Current accessibility checks are automated view checks only |
| CI matrix execution | UNVERIFIED | Workflow has not run on GitHub |
| Production adapters | UNVERIFIED | Flutter/React Native/Capacitor examples are demos, not adapters |
| Dashboard, signing, rollback, analytics | UNVERIFIED | Phase 2/5 not started |

## Recommended next test work

1. Implement the remaining Phase 1B SDK surface: public API, config validation, WebView controller, timer, lifecycle results, security integration, and UI.
2. Add process-death, renderer-crash, SSL-error, popup, download, and permission tests.
3. Implement the Macrobenchmark/Perfetto module and capture a named physical phone.
4. Run the GitHub Actions workflow and record its actual result.
