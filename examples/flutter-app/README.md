# Fable & Field — Flutter host

A minimal Flutter Android app that bundles the Fable & Field mock store and
opens it through a policy-driven WebView. No network is required for the store
itself.

## Run

```bash
cd examples/flutter-app
flutter pub get
flutter test
flutter build apk --release
adb install -r build/app/outputs/flutter-apk/app-release.apk
```

In this environment the snap launcher is broken; `scripts/install-example.sh`
prefers `/home/yihun/snap/flutter/common/flutter/bin/flutter` when it exists.
From the repository root, `pnpm examples:install` installs all three framework
apps on a physical device.

This host uses Android hybrid composition for the WebView; see
`docs/DECISIONS.md` for why.

## Integration

```dart
final config = await WebbyConfig.load();
runApp(WebbyApp(config: config));
```

Inside the host, the only store entry point is:

```dart
WebbyStore(config: config)
```

`assets/webby.config.json` controls the app name, bundled store asset, allowed
hosts, auth hosts, external schemes, blocked schemes, and the policy label.
Matching is host-boundary aware: `example.com` also permits
`shop.example.com`, but never `example.com.attacker.invalid`.

Regenerate the embedded store after changing the mock app:

```bash
node scripts/bundle-mock-store.mjs examples/flutter-app/assets/store.html
```

This demo is a host integration example, not a published Webby Flutter SDK.
