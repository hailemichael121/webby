# Webby SDK — Android

**Status:** Phase 1B in progress. The pure Kotlin `webby-core` policy engine, the pure JVM `webby-runtime` config/timer/event/result layer, and the Android `webby-android` facade/controller/UI are implemented and integrated into `examples/native-android`. Toolbar/error/gadget configuration is active; `errors.mode=system`, goldens, process-death behavior, true host-app/per-domain isolation, and physical-device performance remain unfinished.

## Implemented in `webby-core`

- Fail-closed URL normalization for HTTPS, cleartext HTTP, malformed percent encoding, userinfo, Unicode/IDN lookalikes, nonstandard ports, and unsupported schemes.
- Approved `mailto:`, `tel:`, and `sms:` handoffs that can never become in-app targets.
- Exact and explicit `*.subdomain` host patterns plus `includeSubdomains`.
- Segment-aware decoded path prefixes.
- Mandatory Google, Apple, YouTube, and Facebook authentication endpoint matching that application config cannot weaken.
- Blocklist, strict allowlist, routing-rule specificity/restrictiveness, and default-action policy.
- Redirect-chain evaluation that stops at the first non-`in_app` decision.
- Parity with all 62 shared fixtures in `packages/test-fixtures/fixtures.json` plus focused policy tests.

## Implemented in `webby-runtime`

- Strict local schemaVersion 1 JSON config loading with unknown-key rejection, host/range/enum validation, and fail-closed fallback to `SAFE_DEFAULT_CONFIG`.
- Config-to-policy conversion used by the native demo.
- Injectable monotonic `SessionTimer` with qualifying-state pause/resume, exactly-once completion, and no drift.
- Typed `WebbyEvent`/`WebbyEventName` bus with isolated listener failures and unsubscribe handles.
- `WebbyCloseReason` and `WebbySessionResult` factories with handoff invariants.
- Public `Webby` interface contract with the Android `AndroidWebby` implementation.

The runtime intentionally does **not** implement remote precedence, signed configuration, consent, or local/remote source reporting yet. Those remain Phase 2 work.

Run the JVM suites:

```bash
cd sdk/android
./gradlew :webby-core:test :webby-runtime:test :webby-android:testDebugUnitTest
```

The same modules are included by `examples/native-android`:

```bash
cd examples/native-android
./gradlew :webby-core:test :webby-runtime:test :webby-android:testDebugUnitTest :app:testDebugUnitTest
```

## Not implemented yet

- `onAuthReturn`: remains a callback seam until an official Android auth-session integration is added.
- Remote configuration, effective-value source reporting, signing, rollback, and precedence.
- `errors.mode=system` (currently falls back to the inline local error surface) and golden/UX evidence.
- True host-app and per-domain storage isolation. Android WebView cleanup is app-wide.
- Physical-device performance evidence and process-death coverage.

`AndroidWebbyBridge` is the shared method/event dispatcher for framework
bindings. React Native, Capacitor, and Flutter native registrations should
translate their platform envelopes into this dispatcher rather than calling
the controller directly.

## Android library module

`webby-android` is an Android library consumed by the native demo. Its
`WebbyNavigationDelegate` evaluates every WebView navigation through the
shared `PolicyEngine`, routes external and system-auth decisions to the host,
blocks `ask` until explicit host UI decides, and cancels SSL failures. It is a
security boundary component. `WebbyAndroidController` owns the host-attached
WebView lifecycle, explicit state, timer sampling, session cleanup, close
results, and teardown. `AndroidWebby` is the public facade over that controller;
the SDK owns the browser/gadget UI and the demo is a host.

Build verification:

```bash
cd sdk/android
./gradlew :webby-android:assembleDebug :webby-core:test :webby-runtime:test :webby-android:testDebugUnitTest
```

The Phase 0/1B demo lives in `examples/native-android`; it is not the production SDK and uses package `com.webby.phase0`. The SDK package is `com.webby.sdk`.
