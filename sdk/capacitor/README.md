# Webby SDK — Capacitor

**Status:** Android bridge and native plugin registration implemented and builds with the Capacitor example; runtime adapter/E2E coverage remains.

The package declares its Android source directory for Capacitor plugin discovery.

Thin TypeScript plugin and native bridge over the Android and iOS cores.

- Forward calls and events only.
- No browser, rules, timer, or security logic in the plugin.
- Typed API consistent with `packages/public-types`.
- Explicit `UNSUPPORTED_PLATFORM_FEATURE` errors.
- Shared adapter contract tests.

This adapter is the eventual integration for `examples/demo-store`.

The plugin forwards operations and typed events to the Android native SDK. It
does not implement browser, URL-policy, timer, or security logic. Web targets
and iOS fail explicitly until their native implementations exist.

```ts
import { Webby } from "@webby/capacitor";

await Webby.init({ appKey: "public-app-key" });
await Webby.open("https://example.com/");
```

The Android registration source is in `android/src/main/java/com/webby/capacitor/WebbyPlugin.java`.
It is intentionally kept separate from the example app; the host app must
include the Android SDK module and provide its normal root view hierarchy.
