# Webby SDK — Android

**Status:** Phase 1B foundation started. The pure Kotlin `webby-core` policy engine is implemented and integrated into `examples/native-android`. The public SDK API, configuration loader, WebView controller, timer, events, and UI are not implemented yet.

## Implemented in `webby-core`

- Fail-closed URL normalization for HTTPS, cleartext HTTP, malformed percent encoding, userinfo, Unicode/IDN lookalikes, nonstandard ports, and unsupported schemes.
- Approved `mailto:`, `tel:`, and `sms:` handoffs that can never become in-app targets.
- Exact and explicit `*.subdomain` host patterns plus `includeSubdomains`.
- Segment-aware decoded path prefixes.
- Mandatory Google, Apple, YouTube, and Facebook authentication endpoint matching that application config cannot weaken.
- Blocklist, strict allowlist, routing-rule specificity/restrictiveness, and default-action policy.
- Redirect-chain evaluation that stops at the first non-`in_app` decision.
- Parity with all 62 shared fixtures in `packages/test-fixtures/fixtures.json` plus focused policy tests.

Run the core tests:

```bash
cd sdk/android
./gradlew :webby-core:test
```

The same module is included by `examples/native-android`:

```bash
cd examples/native-android
./gradlew :webby-core:test :app:testDebugUnitTest
```

## Not implemented yet

- Public `Webby` API: init, open, close, minimize, expand, setGadgetPosition, isOpen, typed events, and `onAuthReturn`.
- Validated local/remote configuration loading with safe fallback and effective-value reporting.
- WebView browser controller, state machine, timer, lifecycle hooks, and session results.
- Security integration: redirect enforcement in `shouldOverrideUrlLoading`, certificate failures, downloads, permissions, popup policy, and bridge isolation.
- Glass UI, gadget behavior, reduced motion, and accessibility.
- Production instrumentation, physical-device performance evidence, and process-death coverage.

The Phase 0/1B demo lives in `examples/native-android`; it is not the production SDK and uses package `com.webby.phase0`. The SDK package will be `com.webby.sdk`.
