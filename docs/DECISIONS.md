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
