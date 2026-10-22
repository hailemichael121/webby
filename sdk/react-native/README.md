# Webby SDK — React Native

**Status:** Android bridge and native registration implemented and builds with the React Native example; runtime adapter/E2E coverage remains.

The package declares its Android source directory for React Native autolinking.

Thin TypeScript API and native module over the Android and iOS cores.

- Forward calls and events only.
- No browser, rules, timer, or security logic in the wrapper.
- Strongly typed event payloads from `packages/public-types`.
- Explicit `UNSUPPORTED_PLATFORM_FEATURE` errors.
- Shared adapter contract tests.

The adapter forwards every operation and event to `WebbyAndroid`. It contains
no URL rules, WebView, timer, or security logic. iOS is intentionally reported
as unsupported until the native iOS core exists.

```ts
import { Webby } from "@webby/react-native";

await Webby.init({ appKey: "public-app-key" });
const unsubscribe = Webby.on("closed", event => console.log(event.result));
await Webby.open("https://example.com/");
unsubscribe();
```

The Android native registration source is in
`android/src/main/java/com/webby/reactnative/WebbyReactNativeModule.java`.
