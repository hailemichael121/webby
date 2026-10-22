# Fable & Field — Capacitor host

A minimal Capacitor Android shell for the Fable & Field mock store. The store
is compiled with a relative Vite base and synced into the native project.

## Run

```bash
cd examples/capacitor-app
pnpm sync
cd android && ./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or, from the repository root, `pnpm mock:install` installs it on a physically
connected Android device.

The app ID is `com.webby.mockcommerce`; system status/navigation bars use the
cream surface and edge-to-edge insets are enabled in `capacitor.config.ts`.
This is a web-content shell, not a reusable native Webby plugin.
