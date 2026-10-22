# Webby SDK — Android

**Status:** Phase 1B foundation in progress. The pure Kotlin `webby-core` policy engine and the pure JVM `webby-runtime` config/timer/event/result layer are implemented and integrated into `examples/native-android`. The Android library module now contains the reusable `WebbyNavigationDelegate` security boundary, but the public `Webby` session/controller and production UI extraction remain unfinished.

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
- Public `Webby` interface contract. It is a design contract only until the Android implementation lands.

The runtime intentionally does **not** implement remote precedence, signed configuration, consent, or local/remote source reporting yet. Those remain Phase 2 work.

Run the JVM suites:

```bash
cd sdk/android
./gradlew :webby-core:test :webby-runtime:test
```

The same modules are included by `examples/native-android`:

```bash
cd examples/native-android
./gradlew :webby-core:test :webby-runtime:test :app:testDebugUnitTest
```

## Not implemented yet

- Public `Webby` facade: Android `AndroidWebby` now wires init, suspendable open/close/minimize/expand, typed events/results, and handoff invariants to the lower-level controller. `onAuthReturn` remains a callback seam until an official Android auth-session integration is added.
- Remote configuration, effective-value source reporting, signing, rollback, and precedence.
- Production WebView browser controller and reusable browser UI extracted from the Phase 0 demo.
- Security integration: redirect enforcement in `shouldOverrideUrlLoading`, certificate failures, downloads, permissions, popup policy, and bridge isolation.
- Glass UI productionization, gadget behavior, reduced motion, and accessibility.
- Production instrumentation, physical-device performance evidence, and process-death coverage.

`AndroidWebbyBridge` is the shared method/event dispatcher for framework
bindings. React Native, Capacitor, and Flutter native registrations should
translate their platform envelopes into this dispatcher rather than calling
the controller directly.

## Android library module

`webby-android` is an Android library consumed by the native demo. Its
`WebbyNavigationDelegate` evaluates every WebView navigation through the
shared `PolicyEngine`, routes external and system-auth decisions to the host,
blocks `ask` until explicit host UI decides, and cancels SSL failures. It is a
security boundary component. `WebbyAndroidController` now owns a host-attached
WebView lifecycle, explicit state, timer sampling, session close results, and
teardown. `AndroidWebby` is the public facade over that controller; the demo UI
remains separate until the production presentation layer is fully extracted.

Build verification:

```bash
cd sdk/android
./gradlew :webby-android:assembleDebug :webby-core:test :webby-runtime:test
```

The Phase 0/1B demo lives in `examples/native-android`; it is not the production SDK and uses package `com.webby.phase0`. The SDK package is `com.webby.sdk`.
