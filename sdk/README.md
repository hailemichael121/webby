# sdk/

Webby SDK implementations.

- `android/` — Kotlin core, Phase 1B.
- `ios/` — Swift core, Phase 3; requires macOS with Xcode.
- `react-native/`, `flutter/`, `capacitor/` — thin adapters over the native cores, Phase 4.

Native cores own browser behavior, security policy, and gesture logic. Adapters forward calls and events only.

Phase 0 and the shared fixtures exist. The Kotlin policy core has started; do not present it as the public SDK until the remaining Phase 1B MVP surface and evidence are complete.
