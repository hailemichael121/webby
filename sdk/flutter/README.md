# Webby SDK — Flutter

**Status:** Android platform-channel API and reusable Flutter plugin registration implemented; runtime adapter/E2E coverage remains.

Thin Dart API and platform channels over the Android and iOS cores.

- Forward calls and events only.
- No duplicated browser, rules, timer, or security logic.
- Typed models matching the shared public contract.
- Explicit `UNSUPPORTED_PLATFORM_FEATURE` errors.
- Shared adapter contract tests.

The Dart package forwards calls and event envelopes through Android platform
channels. Browser behavior, URL policy, timer accounting, and security remain
in the native SDK. Non-Android platforms fail explicitly until implemented.

```dart
final webby = Webby();
await webby.init(appKey: 'public-app-key');
final result = await webby.open('https://example.com/');
```

The reusable Android plugin registration is in `android/src/main/kotlin/com/webby/flutter/WebbyPlugin.kt`.
The example app retains a direct registration path for its host-specific demo UI.
