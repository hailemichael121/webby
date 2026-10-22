# Webby SDK — iOS

**Status:** Not started. Planned for Phase 3.
**Prerequisite:** macOS with Xcode. iOS cannot be built or validated from the current Linux environment.

Planned Swift core:

- WKWebView with UIViewController containment.
- The same public contract, state machine, rules fixtures, timer semantics, error codes, and events as Android.
- CryptoKit configuration verification.
- Safe-area, keyboard, rotation, multiple-scene, and application-lifecycle handling.
- Snapshot or host-provided mini view for the compact gadget; no assumption that the live host UI can be resized.
- `ASWebAuthenticationSession` or the supported system flow for restricted sign-in.
- `WKWebsiteDataStore.nonPersistent()` for isolated sessions, with precise documentation of persistent and per-domain limitations.
- iOS demo app and parity tests.

TODO(webby): implement after the Android contract is validated. Do not claim iOS parity until tests run on real iOS hardware or an approved simulator matrix.
