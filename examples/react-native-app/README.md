# Fable & Field — React Native host

A minimal React Native Android app that bundles the Fable & Field mock store
and opens it through `react-native-webview` using a local policy config.

## Run

```bash
cd examples/react-native-app
pnpm install
pnpm test
pnpm bundle
cd android && ./gradlew assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

The release APK is standalone and does not need Metro. The debug build does.

## Integration

```tsx
<WebbyStore config={config} />
```

Config lives in `src/webby.config.json` and covers the bundled store URL,
allowed hosts, auth hosts, external schemes, blocked schemes, and the policy
label. Auth and external links leave for the system handler; unknown
destinations fail closed with an in-app notice. Hardware back closes the store
before leaving the host.

Regenerate the embedded store after changing the mock app:

```bash
pnpm bundle
```

The Android build pins `compileSdkVersion = 36` because Android 37 is not
available in the current SDK installation. This demo is a host integration
example, not a published Webby React Native SDK.
