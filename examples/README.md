# examples/

Runnable integrations used to validate the product and developer experience.

| Directory | Purpose | Verified status |
|---|---|---|
| `native-android/` | Phase 1B demo host using the shared Kotlin policy core; Phase 0 floating interaction | Emulator functional evidence; physical performance `UNVERIFIED` |
| `native-ios/` | Phase 0 floating-interaction prototype; future iOS demo | Not scaffolded; requires macOS/Xcode |
| `mock-commerce/` | Offline-capable “Fable & Field” HTML5 test store | Unit tests and production build pass |
| `capacitor-app/` | Capacitor Android shell around the mock store | Built and installed on emulator |
| `flutter-app/` | Flutter host with config-driven WebView and local bundle | Tests/analyze pass; release APK installed on emulator |
| `react-native-app/` | React Native host with config-driven WebView and local bundle | Tests/typecheck pass; release APK installed on emulator |

The Flutter, Capacitor, and React Native projects are host-integration demos. They do not consume a published production Webby adapter and do not replace the Phase 1B native MVP or Phase 4 adapters.

The demo APKs use debug/demo signing even in release builds. They are suitable for local validation, not distribution. Physical-device installation is handled by `scripts/install-example.sh`; performance and battery evidence on a physical phone remains `UNVERIFIED`.
