# Webby Test Plan

**Status:** Living plan. Section 0 standard is active; the harness is being built incrementally.
**Last updated:** 2026-11-01
**Authority:** `AGENTS.md` "Testing standard", `docs/SPEC.md` §18, and this plan.

## 1. Purpose

Prove that the browser, gadget, state machine, timer, rules engine, lifecycle, memory behavior, and accessibility are correct, smooth, and hard to break. A failing test that reveals a real bug is a successful result. Tests are never weakened, deleted, or loosened to make a build pass.

Every result is one of:

- `PASS` — executed in the named environment and met the assertion.
- `FAIL` — executed and did not meet the assertion; linked to a bug.
- `SKIPPED` — not executed here; the reason and command to run it later are recorded.
- `UNVERIFIED` — no trustworthy evidence exists yet; state exactly what is needed.

`SKIPPED` and `UNVERIFIED` are never counted as passes. Emulator frame timings are not physical-device evidence.

## 2. Phase map

| Phase | Required test gate | Current state |
|---|---|---|
| 0 Android | Functional emulator validation, state logs, Phase 0 report, physical frame rate explicitly UNVERIFIED | Functionally verified; JVM and instrumented suites exist; physical evidence still UNVERIFIED |
| 0 iOS | Same functional, snapshot, lifecycle, and performance evidence on iOS | UNVERIFIED — requires macOS/Xcode |
| 1A Contracts | Fixture parity, URL parser fuzz/property tests, mandatory auth-policy invariants, schema/config validation | TypeScript and Kotlin fixture parity PASS; local Kotlin config validation PASS; remote precedence/signing not implemented |
| 1B Android MVP | Unit, instrumented E2E, animation/UX, memory, stress, accessibility, lifecycle, security | In progress; policy, local config, timer/events/results, Android facade, SDK-owned browser/gadget UI, demo-to-SDK migration, timer hardening, session storage cleanup, and config-driven toolbar/error/gadget behavior exist. True host-app isolation evidence, `errors.mode=system`, goldens, process death, and physical evidence remain |
| 1C Gallery | Visual regression and accessibility coverage for every state | Not started |
| 1D Demo store | Adapter contracts, local test sites, redirect/auth/network chaos | Mock store and framework host shells exist; adapter/chaos coverage not implemented |
| 2 Cloud/dashboard | API contracts, signatures, rollback, precedence, offline fallback, dashboard E2E | Not started |
| 3 iOS core | Shared fixtures, XCTest/XCUITest, physical-device animation, memory, lifecycle | Planned |
| 4 Adapters | Contract, integration, lifecycle, and performance tests per adapter | Host demo shells only; production adapters not started |
| 5 Analytics/verification | Privacy invariants, consent, dedupe, ingestion load, verification failures | Planned |
| 6 Docs/release | Docs examples, install smoke tests, CI matrix, release regression | Planned |

## 3. Harness foundations

### 3.1 Debug-only test hooks

`TODO(webby)` Define a `TestHooks` interface in a debug source set, compiled out of release builds. It must expose:

- current state and immutable transition history;
- timestamped in-memory event log with session ID;
- injectable monotonic clock and scheduler;
- controlled failure injection for navigation failure, SSL error, offline state, and renderer crash;
- a network-condition simulator for offline, slow, and flapping conditions;
- a keyframe controller for animation assertions.

Release builds must not expose test hooks, fake clocks, forced errors, or the in-memory event log.

### 3.2 Time

- No `Thread.sleep` or fixed production delays in tests.
- Timer and animation tests use a fake clock and explicit advancement.
- UI tests use idling resources and wait on state/event conditions.
- Completion, pause, background, screen-off, loading, offline, and error accounting are tested at boundary times.

### 3.3 Local test content

`TODO(webby)` Reuse `apps/docs/test-sites/`, plus a local server or MockWebServer for JVM tests. Required pages:

- allowed page, blocked page, slow page, huge page;
- redirect chain, redirect loop, popup, download, cookie;
- JavaScript-heavy page, long article;
- sign-in redirect, blocked redirect target, cleartext target, certificate-error target;
- hostile pages: repeated popups, custom schemes, bridge attempts, infinite loops.

### 3.4 Scripts

Required scripts, all printing a clear summary and exiting non-zero on failure:

- `scripts/test-unit.sh`
- `scripts/test-instrumented.sh`
- `scripts/test-ux-perf.sh` (physical device; emulator runs produce UNVERIFIED results)
- `scripts/test-stress.sh`
- `scripts/test-report`
- `scripts/test-all.sh`

The scripts exist. `test-all.sh` remains the intended phase-gate command; its full matrix has not been rerun on a physical device.

## 4. Unit suites

### 4.1 Rules and URL security

- All shared fixtures from `packages/test-fixtures` (TypeScript and Kotlin parity pass; Swift parity is `UNVERIFIED`).
- Property/fuzz tests: random hostnames, userinfo, punycode, trailing dots, ports, odd schemes, 10,000-character URLs, null bytes, and Unicode lookalikes.
- Invariants: `example.com.attacker.invalid` never matches `example.com`; mandatory auth policy cannot be overridden; unsafe schemes fail closed.
- Phase 0 has router, fuzz, state-machine, and debug-hook JVM tests; see `docs/testing/test-report.md` for current counts.

### 4.2 State machine

- Table-driven legal and illegal transitions; illegal transitions are rejected without crashing.
- Exactly one state at a time; `Closing` always reaches `Idle`; no event after closing completes except `onClosed`.
- Phase 0 currently has five state tests covering the normal lifecycle, errors, close idempotence, illegal transitions, and drag transitions.
- Add randomized transition fuzzing with replayable seeds in Phase 1B.

### 4.3 Timer engine

Implemented in `webby-runtime` and integrated into the Android SDK controller and native demo. Tests use a fake clock:

- counts only in qualifying states; pauses on minimize, background, loading, and while not resumed;
- resumes without double-counting; completion fires exactly once;
- `secondsSpent` never exceeds wall time; no long-run drift;
- results never include page content;
- external/system-auth handoff returns `completed=false`, zero seconds, and no timer.

Timer modes, background, device-lock, loading, compact, and terminal-state rules now have pure policy tests. An instrumented screen-off/resume test verifies the Android host path. Subsequent-load timer state is tracked by the SDK and covered by policy tests; offline-specific pause evidence and long-run soak tests remain `TODO(webby)` before Phase 1B closes.

### 4.4 Config and result contracts

Local schemaVersion 1 config validation and result/handoff invariants are implemented and tested in `webby-runtime`. Remaining work:

- remote precedence and effective-value source reporting (Phase 2);
- signing and rollback (Phase 2);
- `onAuthReturn(callbackUrl)` delivery and token isolation in an Android implementation;
- event dedupe/idempotency across process boundaries.

## 5. Instrumented and E2E suites

Use Espresso and UI Automator, plus Compose testing if Compose is introduced. Run functional scenarios with system animations off.

### 5.1 Navigation and security

- Allowed, blocked, strict-allowlist refusal, sign-in handoff, `tel`/`mailto`/`sms`/`intent` policy, redirect chain ending blocked/auth, popup, download, denied permissions, cleartext, certificate error, offline.
- Assert that restricted auth never loads in the WebView and no security policy can be weakened by config.

### 5.2 Gadget and host lifecycle

- Drag, inertia, snap to each supported corner, tap-to-expand, minimize, expand, toolbar close, compact close, host `close()`, host snapshot restore.
- Host list scroll position and selection identical before and after.
- Rotation in every state, background/foreground, screen off/on, configuration changes, process death/restore, low-memory callbacks, WebView renderer crash.
- Debug-only assertions: removed WebView, recycled snapshot, cancelled animations, unregistered listeners, no live session job/thread.

### 5.3 Insets, accessibility, themes

- Toolbar/gadget clear status bar, navigation bar, gesture area, cutouts, and keyboard on small and large screens.
- Espresso accessibility checks; TalkBack descriptions; 48dp touch targets; large font scales 1.3 and 2.0; reduced motion; reduced transparency; high contrast; non-drag alternative.
- All seven presets in light and dark; contrast assertions including worst-case backdrop for glass.

### 5.4 Config-driven chrome

Implemented and covered by the 14-test smoke suite:

- Toolbar `back`, `forward`, `reload`, `share`, `openExternally`, and `close` visibility follows validated configuration.
- Share and open-externally delegate to host callbacks; the SDK never launches an Intent.
- Error overlay copy and optional stable error code follow `errors` configuration; blocked-dialog title/message are configurable.
- Gadget visible portion, draggable flag, and tilt follow `gadget` configuration; `preferredCorner` is applied at session start.

`errors.mode=system` currently falls back to the inline local error surface. Goldens and reduced-motion variants remain `TODO(webby)`.

### 5.5 Session isolation

Implemented for Android WebView storage:

- `isolated` and `per_domain` sessions clear WebView cookies, web storage, cache, history, form data, and HTTP auth on close.
- `persistent` sessions with `clearOnClose=false` retain data and record a wall-clock last-used timestamp; `retentionDays` cleanup runs at the next session start.
- Instrumented smoke tests prove isolated cookie cleanup and persistent cookie retention.

Limitations: Android WebView storage is app-wide, so cleanup also affects host WebViews. `per_domain` falls back to isolated cleanup because Android has no per-domain store. Retention-expiry cleanup cannot clear cache without a WebView. True host-app isolation, per-domain isolation, process death, and hostile-page storage behavior remain `TODO(webby)` and must not be claimed.

## 6. Animation and transition UX

Use Jetpack Macrobenchmark `FrameTimingMetric` and `StartupTimingMetric`, with Perfetto traces on a physical device. Cover browser open, compaction, drag, snap, expand, minimize, close/restore, theme switch, and menu sheets.

### 6.1 Budgets

| Metric | Target | Current evidence |
|---|---|---|
| Janky/dropped frames per transition | < 5% | UNVERIFIED |
| Worst frame | < 2× frame interval | UNVERIFIED |
| p90 frame time at 60 Hz | < 16.6 ms | UNVERIFIED |
| p90 frame time at 90 Hz | < 11.1 ms | UNVERIFIED |
| p90 frame time at 120 Hz | < 8.3 ms | UNVERIFIED |
| Browser open transition | ≤ 450 ms + 50 ms | UNVERIFIED |
| Touch-to-motion during drag | < 1 frame | UNVERIFIED |

Detect the display refresh rate; do not assume 60 Hz. Record the device model, Android version, refresh rate, and trace. Emulator results are `UNVERIFIED` even when the numbers look good.

### 6.2 Keyframes, screenshots, and interruption

- Inject the animator clock and assert scale, rotation, translation, and corner radius at 0%, 50%, and 100% of each animation.
- Golden screenshots for every state in light, dark, and reduced motion. Fail on unreviewed diffs; update only via explicit command.
- Interrupt every animation with tap, drag, close, rotate, and back. Assert no stuck state, orphaned view, or visual glitch.
- Reduced motion replaces springs with short fades and removes tilt animation.

## 7. Memory, stress, and chaos

### 7.1 Memory

- Add debug-only LeakCanary; fail if Webby Activity, WebView, gadget bitmap, listener, animator, or coroutine leaks.
- Run 200 open/minimize/expand/close cycles with forced GC. Record PSS, Java heap, native heap, and graphics memory over time.
- Initial budget: < 10 MB total growth after 200 cycles; tune only with evidence and a decision-log entry. Current emulator evidence: +929 kB after 10 warmup + 200 cycles (see test report).
- Verify WebView destroyed/removed, snapshot recycled, timers/handlers cancelled, listeners unregistered, no thread/job outlives a session.
- Large page, ten sequential sessions, `onTrimMemory` levels, process death, CPU/battery idle/drag/timer sampling.

### 7.2 Stress and fuzz

- Open/close 500 times; drag 2 minutes; minimize/expand 300 times; switch themes during transitions.
- Seeded randomized state fuzzing with 5,000 actions and invariant checks after every action; print the seed on failure and document replay.
- Concurrency: second open while loading, open from multiple threads, close during open. Define and test the policy.
- Network chaos: flapping, slow responses, timeouts, redirect storms (50 hops), huge headers, interrupted loads, DNS failure.
- Hostile pages: repeated popups, blocked/auth navigation after load, custom schemes, bridge probes, infinite stalls/CPU spins.
- Soak: configurable 60-minute run with periodic actions, memory and frame-time trends.

## 8. CI

- Unit tests on every push.
- Instrumented tests on an emulator matrix (API 26, 30, 34, 36) for every pull request.
- Nightly stress, memory, and soak jobs.
- Upload reports, traces, screenshots, and heap summaries.
- Physical-device Macrobenchmarks are local-only and appear as `UNVERIFIED` in CI.
- Add a clearly disabled macOS job placeholder for future iOS tests.

`.github/workflows/ci.yml` now covers contracts, framework examples, and the Android jobs. The workflow has not run remotely yet, so CI remains `UNVERIFIED`; do not add a green badge until it passes.

## 9. Definition of done for a test group

A group is done only when:

1. Tests are automated and deterministic.
2. Failure messages name the broken rule.
3. Results are recorded in `docs/testing/test-report.md`.
4. Any failure has a bug entry and a regression test.
5. Any skip/unverified item has a reason and exact follow-up command or environment.
6. The full suite still passes.

## 10. Current phase 0 scope

Verified on the Android emulator:

- allowed navigation and state logging;
- gadget tap-to-minimize and compact expand;
- upward/downward drag and snap;
- top-right gadget clears the toolbar;
- blocked link dialog and dismissal;
- invalid URL fails closed;
- external `mailto:` handoff leaves Webby;
- compact close returns to host with a session result;
- rotation and background/foreground do not crash.

Not yet verified:

- physical-device frame rate, jank, latency, battery, and thermal behavior;
- TalkBack and full accessibility behavior;
- reduced motion and reduced transparency;
- process death, WebView renderer crash, low-memory callbacks;
- network error, SSL error, offline behavior beyond code inspection;
- host list scroll/selection restoration with real scrolling data;
- popup/download/permission/cookie-isolation policy;
- iOS behavior.

## 11. Android and framework completion plan (iOS excluded)

This is the active delivery plan for the current product request. iOS remains
outside this effort and must continue to be reported as `UNVERIFIED`; no iOS
implementation or validation is implied by completion of these gates.

### Gate A — Android production SDK extraction

Move the browser controller, explicit state machine, gadget interaction,
configuration loading, timer, event bus, and session results out of the demo
package into `sdk/android`. The Android SDK must own all WebView navigation and
security decisions. The demo becomes a host that supplies its compact surface
and lifecycle callbacks.

Required evidence: JVM policy/runtime tests, Android unit tests, instrumented
navigation and lifecycle tests, accessibility checks, teardown/leak checks,
and golden coverage for every user-visible state. No demo-owned security path
may remain when this gate closes.

Status 2026-11-01: the SDK owns the controller, browser panel, compact pill,
gadget snapshot, insets, UI state machine, session cleanup, and config-driven
chrome; the demo is a host. The full 100-test JVM suite and 18-test
instrumented suite pass, including the 200-cycle emulator memory run after the
config changes. Golden coverage, process-death evidence, and physical-device
performance remain open, so Gate A is not closed.

### Gate B — Android security and lifecycle hardening

Cover mandatory authentication handoff, unsafe schemes, redirects,
certificate errors, popups, downloads, permissions, cleartext refusal, offline
errors, renderer failure, process death, rotation, background/foreground, and
session cleanup. Add regression entries for every discovered defect.

Required evidence: named failure messages for each policy rule, no credential
or page-content logging, deterministic fake-clock tests, and instrumented
tests that prove WebView teardown and listener cancellation.

### Gate C — Android UX and device evidence

Add reduced-motion behavior, large text, TalkBack labels and actions, contrast
checks, insets/cutouts/keyboard coverage, screenshot goldens, Macrobenchmark
frame metrics, and 200-cycle memory evidence. Emulator results remain useful
for functional coverage but never satisfy physical-device performance claims.

Required evidence: device model, Android version, refresh rate, traces, and
the exact command/output recorded in `test-report.md`.

### Gate D — Thin production adapters

Implement React Native, Flutter, and Capacitor APIs as call/event bridges to
the Android SDK. They must contain no URL rules, WebView policy, timer, or
gesture logic. Each adapter gets typed models, lifecycle forwarding, explicit
unsupported-platform errors, install smoke tests, and contract tests against
the shared public types. The existing example apps remain demos until they
consume these bridges.

### Gate E — Cross-platform release readiness (Android scope)

Run the complete TypeScript, JVM, Android unit/instrumented, adapter, stress,
memory, accessibility, security, and build matrix. Update the SDK and adapter
README files, API contract, test report, bug log, flaky log, and PR checklist.
Anything requiring iOS, macOS/Xcode, or a physical device unavailable in the
environment must remain explicitly `UNVERIFIED`, never silently passed.

### Implementation order

1. Extract the Android SDK public Android module and WebView controller.
2. Replace demo routing/UI ownership with the SDK and preserve host callbacks.
3. Add security, lifecycle, accessibility, teardown, and golden tests.
4. Add Android benchmark/stress/memory harnesses and record honest evidence.
5. Implement React Native, Flutter, and Capacitor Android bridges.
6. Convert example apps to bridge consumers and run the full matrix.
