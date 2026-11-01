# Webby — Decision Log

Record every non-trivial product, architecture, security, dependency, or design decision here with the date and reason. Keep entries short. If a decision reverses an earlier one, add a new entry rather than rewriting history.

## Format

```text
### YYYY-MM-DD — Title
- Decision:
- Reason:
- Alternatives considered:
- Impact / follow-up:
```

## Log

### 2026-10-21 — Adopt the approved logo as the brand source
- Decision: Use the supplied app-window artwork as the canonical logo and rebuild it as clean SVG geometry. Adopt its palette as the default Webby theme: navy `#06132F`, background `#070D1F`, page `#F7F6FE`, mark periwinkle `#6E69FC`, and text-safe accent `#8B84FF`. Replace the earlier provisional gold accent. Keep the full logo and mark as SVG plus PNG: root files use a white canvas for download, while `assets/brand/` provides transparent versions.
- Reason: The product owner supplied final artwork, and the logo colors pass the contrast gate: primary text 18.0:1, secondary text 10.8:1, and accent 6.30:1 on the background.
- Alternatives considered: Retain the gold baseline and use the logo as an isolated asset; tint the logo to match gold. Both were rejected because the interface would not match the product identity.
- Impact / follow-up: `docs/DESIGN.md`, the conceptual theme example, and Android resources now use the navy/periwinkle system. The Android host places the mark on a page-white tile rather than recoloring it. No brand asset may be redrawn or recolored without a new decision.

### 2026-10-21 — Rename the product from Portal to Webby
- Decision: The product and all code identifiers are now Webby. Replace Portal naming throughout documentation, repositories, public API symbols, classes, namespaces, event names, configuration keys, and test markers. Use Android package `com.webby.sdk`, npm scope `@webby`, and Swift module `Webby`. Demo store naming becomes "Webby Demo Store" and its adapter becomes `WebbyAdapter`. The repository directory is `/home/yihun/Desktop/webby`.
- Reason: Final product naming direction from the product owner.
- Alternatives considered: Keep the working name Portal or defer renaming until implementation. Both were rejected because mixed naming would leak into contracts and code.
- Impact / follow-up: No new Portal naming is permitted. Historical decision text is not preserved with the old name because no code shipped under it. Re-run repository-wide naming checks before release.

### 2026-10-21 — External and system-auth handoff contract
- Decision: When `Webby.open()` routes to `external` or `system_auth`, it resolves with `completed: false` and does not start a timer. The result reason is `handed_off_external` for an external system handler and `handed_off_auth` for an official authentication session. Because no browser timing session exists, `secondsSpent` and `secondsRequired` are `0`. The handoff result is not a viewing measurement. For official authentication sessions, Webby delivers the callback URL to the host through `onAuthReturn(callbackUrl)`. The host performs the token exchange. Webby never receives, stores, logs, or forwards tokens or credentials.
- Reason: External and authentication handoffs are not in-app browsing sessions, and Webby must not become an authentication broker.
- Alternatives considered: Keep `open()` pending until auth returns; return `blocked`; expose tokens to the SDK. All were rejected because they confuse lifecycle, overstate Webby's role, or create credential exposure.
- Impact / follow-up: Phase 1A public types and the API contract must include the two reason values and the typed `onAuthReturn` event. The host is responsible for validating the callback state and performing the code/token exchange. External handoffs do not emit an auth-return callback.

### 2026-10-21 — Android-only Phase 0 with frame rate UNVERIFIED
- Decision: Proceed with the Android Phase 0 prototype now. iOS Phase 0 waits for macOS and Xcode. Use the available emulators for functional validation. The Phase 0 report must mark the mid-range-device frame-rate criterion UNVERIFIED until the product owner measures it on their physical Android phone.
- Reason: The current development environment is Linux with no Xcode. Blocking Android work on iOS would delay validation, while emulator frame rates are not valid device evidence.
- Alternatives considered: Block all Phase 0 work for a Mac; treat emulator performance as accepted. Both were rejected.
- Impact / follow-up: The report must separate verified functional results from unverified performance. Update the report after physical-device testing.

### 2026-10-21 — Android baseline and edge-to-edge
- Decision: Android targets `minSdk 26` and `targetSdk 36`. Handle edge-to-edge window insets from the first prototype, including status/navigation bars, cutouts, keyboard, and rotation.
- Reason: Product owner approval and a desire to validate the real modern Android presentation model early.
- Alternatives considered: Older target SDK to simplify behavior; defer edge-to-edge until Phase 1B. Both were rejected.
- Impact / follow-up: The Phase 0 prototype and all later Android work must apply window insets explicitly and test rotations and both gesture and three-button navigation.

### 2026-10-21 — Theme presets and contrast gate
- Decision: Add the provisional token sets for Midnight, Frost, Ember, Mono, and Contrast from the product brief. Approve Midnight, Ember, Mono, and Contrast as provisional after WCAG contrast checks. Keep Clear conditionally approved with its accent restricted to non-text UI. Do not approve Frost until its accent is adjusted; its supplied accent measures 2.93:1 on background, below the 3:1 UI threshold.
- Reason: Required preset coverage with measured accessibility evidence rather than visual assumption.
- Alternatives considered: Approve all presets visually; silently replace failing colors. Both were rejected because they would hide an accessibility failure or change supplied design values without approval.
- Impact / follow-up: Full token values and measured ratios live in `docs/DESIGN.md` §4. Candidate Frost accent `#087A74` measures 4.64:1 on background and 4.98:1 on surface but is not adopted without design approval. Re-run contrast checks if any token changes.

### 2026-10-21 — Testing is a permanent phase gate
- Decision: Adopt the testing standard in `AGENTS.md` and `docs/SPEC.md` §18. Every feature ships with unit tests; every security decision has a test; every user-visible transition has a performance budget and screenshot/golden test; every phase must pass the full suite before its gate. Maintain `docs/testing/PLAN.md`, `docs/testing/test-report.md`, `docs/testing/bugs.md`, and `docs/testing/PR_CHECKLIST.md`. Use injected clocks, idling resources, and explicit condition waits instead of sleeps. Record `SKIPPED` and `UNVERIFIED` with reasons and do not count them as passes.
- Reason: The product depends on security-sensitive URL policy, animation quality, lifecycle correctness, and memory safety. Ad-hoc manual checks cannot prevent regressions, and emulator data cannot substitute for physical-device performance evidence.
- Alternatives considered: Test only at release time; rely on manual emulator checks; allow skipped tests without records. All were rejected because they hide failures and make phase gates meaningless.
- Impact / follow-up: Test harness work is required before Phase 1A closes. Any physical-device performance claim remains `UNVERIFIED` until measured. Failing or flaky tests block phase gates.

### 2026-10-22 — Framework examples are demo hosts, not adapters
- Decision: Keep the Flutter, React Native, and Capacitor projects under `examples/` as installable host-integration demos. They load the bundled mock store and apply a local config, but they do not implement a reusable Webby SDK surface or native browser core. Phase 1B and Phase 4 remain the owners of the production Android core and adapters.
- Reason: The product owner requested real, installable examples with simple configuration-driven integration before the full SDK is available. Labeling them adapters would overstate readiness and break the phase gates.
- Alternatives considered: Treat the examples as Phase 4 adapters; keep them as non-installable snippets. Both were rejected because they either overstate the implementation or fail the requested validation experience.
- Impact / follow-up: Do not publish these packages as SDK adapters or claim adapter parity. Replace their host logic with calls into the native core when Phase 1B/4 land.

### 2026-10-22 — Mobile WebView rendering choices in the demos
- Decision: Flutter uses Android hybrid composition (`AndroidWebViewWidgetCreationParams(displayWithHybridComposition: true)`); React Native sets `scalesPageToFit={false}`. Both load the same bundled store at mobile width.
- Reason: Flutter's Texture Layer Hybrid Composition produced duplicated/dim WebView content in screenshots, while React Native scaled the page like a desktop viewport. Hybrid composition removed the visible ghosting, and disabling page scaling produced a mobile layout consistent with Flutter.
- Alternatives considered: Keep the default Flutter platform view and accept the artifacts; keep React Native's automatic scaling. Both were rejected because they make the examples look broken or inconsistent.
- Impact / follow-up: Re-run emulator screenshot checks after WebView/framework upgrades. These are demo-specific settings, not claims about the future native core.

### 2026-10-22 — Use pnpm across the workspace and examples
- Decision: Use pnpm `12.11.2` for the root workspace, mock store, Capacitor example, and React Native example. Keep the existing pnpm lockfiles and add direct devDependencies for RN Gradle/codegen/Hermes packages that pnpm does not hoist.
- Reason: npm was explicitly rejected by the product owner. pnpm's isolated layout exposed missing direct dependencies in the React Native build, which must be declared rather than relying on transitive hoisting.
- Alternatives considered: npm workspaces; Yarn; relying on pnpm's hoisted transitive packages. The first two were rejected by the product owner, and the last was rejected because builds failed reproducibly.
- Impact / follow-up: Use `pnpm install` and `pnpm test`. If RN dependencies change, verify `@react-native/gradle-plugin`, `@react-native/codegen`, and `hermes-compiler` remain resolvable.

### 2026-10-22 — Port the URL policy to a pure Kotlin core first
- Decision: Start Phase 1B with a pure JVM `webby-core` in `sdk/android/webby-core`, not an Android library. Port URL normalization, host/path matching, mandatory auth, routing, and redirect evaluation from `@webby/rules-engine`; include the module from `examples/native-android` and replace the fixed `PrototypeRouter` policy.
- Reason: The security-sensitive behavior must be identical on every platform. A pure JVM module lets the full fixture table run quickly without an emulator, while the existing demo provides the integration path.
- Alternatives considered: Build the Android WebView controller first and add rules later; keep a fixed demo policy until the full SDK API exists. Both were rejected because they would delay or duplicate the highest-risk policy work.
- Impact / follow-up: `FixtureParityTest` must stay at 62 / 62 for every policy change. The public `Webby` API, config loader, WebView controller, timer, UI, and security integration are still pending before Phase 1B can close.

### 2026-10-22 — React Native Android API level for the demo
- Decision: Build the React Native example with `compileSdkVersion 36`, `buildToolsVersion "36.1.0"`, and `targetSdkVersion 36`. Do not require Android API 37.
- Reason: The installed Android SDK has no `platforms;android-37` package, so the build failed with `Failed to find package 'platforms;android-37'`; API 36 is installed and sufficient for the demo.
- Alternatives considered: Download API 37 (unavailable in this environment); lower target SDK without checking the RN template. Both were rejected.
- Impact / follow-up: Revisit when API 37 is available and the RN toolchain requires it. This decision is limited to the demo app.

### 2026-10-22 — Add a pure JVM `webby-runtime` beside `webby-core`
- Decision: Add `sdk/android/webby-runtime` as a pure JVM module for local schemaVersion 1 config validation, timer accounting, typed events, session results, and the public `Webby` interface contract. Integrate it into `examples/native-android` through the demo config asset and `SessionController`.
- Reason: Config, timing, events, and result invariants are security- and measurement-sensitive and must be testable without an emulator. Keeping them separate from the policy core avoids conflating URL decisions with session behavior and gives the future Android SDK a stable contract.
- Alternatives considered: Put config/timer/events into `webby-core`; implement them directly in the demo. Both were rejected because they would merge unrelated responsibilities or leave the behavior untestable as a reusable unit.
- Impact / follow-up: Local config validation is implemented, but remote precedence, signing, consent, and source reporting remain Phase 2. The `Webby` interface has no Android/WebView implementation yet; the demo still owns the WebView and UI until extraction is complete.

### 2026-10-31 — Host-owned external handoff notification
- Decision: Add `WebbyAndroidHost.onExternalHandoff(url, isAuth)` with a default no-op and call it for initial and mid-session `external` / `system_auth` decisions. The SDK never launches an `Intent` and never validates authentication callbacks itself.
- Reason: The SDK must not guess a host's navigation policy or receive auth tokens. The host owns the system launch, callback-state validation, and token exchange; the SDK only reports the policy decision. A default method keeps existing Java/Kotlin host implementations source-compatible.
- Alternatives considered: Launch `ACTION_VIEW` from the SDK; add an abstract host method. The first takes control away from the host and bypasses callback validation, while the second breaks every existing host implementation. Both were rejected.
- Impact / follow-up: Compile `webby-android` with `-Xjvm-default=all` so Java adapters inherit the no-op. The demo and framework hosts must implement this callback before external/auth handoffs are considered complete.

### 2026-10-31 — Robolectric and Mockito for Android SDK contract tests
- Decision: Add Robolectric 4.16 and Mockito 5.14.2 as test-only dependencies of `webby-android`, with Android resources enabled for unit tests.
- Reason: The facade and controller contract must be tested without an emulator: blocked-event ordering, error codes, host lifecycle, handoff callbacks, and safe state rejection. Robolectric provides a real Android runtime on the JVM, and Mockito supplies the package-private `SslErrorHandler` instance needed to exercise the SSL path.
- Alternatives considered: Instrumented-only tests; extract every Android dependency behind a pure interface. Instrumented tests are too slow for the per-change loop, and the extraction would be a larger refactor than Phase 1B currently needs. Both were rejected for this step.
- Impact / follow-up: Robolectric downloads its Android runtime on first use; CI must allow Maven access. Keep these dependencies test-only so they never ship in release builds. Add controller/UI tests as the SDK presentation layer lands.

### 2026-10-31 — Android SDK owns browser and compact-gadget UI
- Decision: Move the browser panel, compact pill, gadget snapshot view, window-inset handling, and explicit UI state machine from the demo into `webby-android`. The SDK inflates its own `view_browser` and `view_compact_pill` resources and owns toolbar, URL pill, progress, error overlay, compact surface, and gadget behavior. The host supplies an optional compact `View` through `WebbyAndroidHost.hostContent` and an optional `Bitmap` through `HostSnapshotHandle.bitmap`; the SDK takes ownership of the bitmap. The demo becomes a host that forwards lifecycle, insets, configuration, and back events and owns external `Intent` launches. `AndroidWebby` exposes `onHostConfigurationChanged()`, `setHostInsets()`, `onBackPressed()`, and `onHostDestroy()`.
- Reason: Gate A requires the SDK to own all WebView, policy, and gesture behavior. Leaving the UI in the demo would preserve two implementations, keep a demo-owned security path, and leave the public API untestable as a product surface.
- Alternatives considered: Keep the demo UI and wrap it from the SDK; have the SDK own only the WebView; duplicate the layouts. All were rejected because they either preserve demo ownership or create resource drift between host and SDK.
- Impact / follow-up: Instrumented tests must reference `com.webby.sdk.android.R` because non-transitive R classes no longer expose SDK resources through the app R class. Toolbar forward/reload were hidden until Step 5 config activation. The `ASK` path still returns a blocked result while the dialog is shown (`TODO(webby)`). Golden coverage and performance budgets for the extracted UI remain `UNVERIFIED`.

### 2026-10-31 — Timer modes and device-interactive pause
- Decision: Move qualifying-time rules into a pure `WebbyTimerPolicy` used by the Android controller. Both modes pause when the host is backgrounded or the device is not interactive/locked. `VISIBLE_TIME` may count during `OPENING`/`LOADING` when `pauseWhenLoading` is false; `ACTIVE_VISIBLE` never counts before the page is loaded. `COMPACT` honors `pauseWhenMinimized` in both modes. Track subsequent main-frame loads with a `pageLoading` flag so `pauseWhenLoading` applies after the initial session as well. Detect device lock through `PowerManager.isInteractive`, `KeyguardManager.isKeyguardLocked`, and a `DisplayManager` display listener that re-evaluates the timer on display changes.
- Reason: The spec requires pause on minimize, background, device lock, loading, offline, and unrecoverable error. The previous controller ignored `timer.mode` and did not observe screen state.
- Alternatives considered: Treat both modes identically; rely only on host `onPause`; poll `PowerManager` from the tick handler. The first leaves the configured mode meaningless, the second misses hosts that remain resumed over a lock screen, and the third wastes wakeups. All were rejected.
- Impact / follow-up: Unit tests cover background, lock, compact, initial/subsequent loading, mode, and terminal states. The instrumented smoke suite now includes a screen-off/resume timer test. Instrumented subsequent-load and offline-specific pause evidence remain `UNVERIFIED`.

### 2026-10-31 — Debug-only page interceptor seam in the Android SDK
- Decision: Add an internal `WebbyPageLoadInterceptor` constructor seam to `AndroidWebby`/`WebbyAndroidController` for deterministic local test pages and forced offline/error behavior. The demo supplies it only from debug-only `TestHookBridge`; it is not part of the public API and release builds expose no test hooks.
- Reason: Instrumented tests need deterministic page failure and local content without sleeps or network dependence, while the production SDK must not ship test hooks.
- Alternatives considered: Put forced failures in public configuration; use real network and timing in instrumented tests. The first weakens the public contract, and the second makes tests flaky and slow. Both were rejected.
- Impact / follow-up: Keep the seam internal and debug-only; never document it as a production extension point.

### 2026-10-31 — Android session storage cleanup and retention
- Decision: Add `WebbySessionPolicy` and `WebbySessionData`. `isolated` and `per_domain` sessions clear WebView cookies, web storage, cache, history, form data, and HTTP auth on close. `persistent` sessions with `clearOnClose=false` retain data, record a wall-clock last-used timestamp, and clear at the next session start when `retentionDays` has elapsed. `per_domain` falls back to isolated cleanup because Android WebView exposes no per-domain store.
- Reason: The default session mode must not retain browsing data, while persistent mode needs an explicit retention path. Android's WebView storage is app-wide, so the implementation must clear what it can and describe that limitation honestly.
- Alternatives considered: `WebView.setDataDirectorySuffix` (process-wide, must run before any WebView, and can disrupt host WebViews); a dedicated WebView process (a larger host-integration change outside Phase 1B); no cleanup for isolated mode (violates the default privacy contract). All were rejected.
- Impact / follow-up: Cleanup is app-wide WebView cleanup, not host-app isolation; do not claim per-domain or host isolation. Cache is not cleared during retention-expiry cleanup at session start because no WebView exists yet. Isolated cookie clearing and persistent cookie retention are covered by instrumented tests; retention expiry, process death, and hostile-page storage behavior remain `UNVERIFIED`. Hosts that use WebView outside Webby must expect SDK cleanup to affect app-wide WebView data.

### 2026-11-01 — Config-driven Android chrome
- Decision: Pass validated `toolbar`, `errors`, and `gadget` configuration into the SDK panel/controller. Toolbar controls hide or show from `ToolbarConfig`; share and open-externally delegate to new default `WebbyAndroidHost` callbacks so the host owns system Intents. Error overlay copy, optional stable error code, and blocked-dialog title/message come from `ErrorsConfig`. Gadget visible portion, drag enablement, and tilt come from `GadgetConfig`.
- Reason: Parsed configuration is not effective configuration. Gate A requires the SDK-owned chrome to honor the same local contract that the dashboard will later edit.
- Alternatives considered: Let the SDK launch share/external Intents (rejected because the host owns system navigation and auth callbacks); keep toolbar fields as no-ops until the dashboard exists (rejected because it leaves user-visible configuration meaningless); implement `errors.mode=system` as a WebView default error page (rejected because it is not a local, branded, deterministic error surface).
- Impact / follow-up: `errors.mode=system` currently falls back to the inline local surface and remains `TODO(webby)`. Share/open-external host callbacks default to no-ops for source compatibility. Goldens, reduced-motion variants, and physical-device UX evidence remain `UNVERIFIED`.
