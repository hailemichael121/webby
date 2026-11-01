<p align="center">
  <img src="logo.svg" alt="Webby" width="360">
</p>

# Webby

Webby is an embeddable in-app browser SDK for mobile applications. A page fills the main screen while the host app becomes a compact, draggable, slightly tilted gadget parked mostly off-screen at a corner.

**Any supported link. Inside your app. On your terms.**

## Status

Android Phase 0 is validated on an emulator for the core floating interaction. Phase 1A shared contracts are implemented in TypeScript. Phase 1B is in progress: a shared Kotlin URL-policy core passes all 62 cross-platform fixtures, and the native demo consumes the public `Webby` facade with SDK-owned browser/gadget UI, timer, session cleanup, and config-driven chrome. Installable Flutter, Capacitor, and React Native demo shells exercise the bundled mock store and config-driven link policy on Android. These examples validate the integration experience; they are not the production SDK or reusable adapter packages.

- Current focus: close the remaining Phase 1B evidence: `errors.mode=system`, goldens, process death, true host-app isolation, and physical-device performance. The public SDK API and browser UI exist.
- Phase 0 report: [docs/architecture/phase0-report.md](./docs/architecture/phase0-report.md).
- Test ledger: [docs/testing/test-report.md](./docs/testing/test-report.md).
- Physical-device frame rate, battery, and thermal behavior: **UNVERIFIED**. Emulator numbers are not accepted as evidence.
- iOS: **UNVERIFIED**; it requires macOS and Xcode and cannot be built on this Linux machine.
- Dashboard, cloud services, analytics, and native SDK adapters remain `TODO(webby)`. The framework examples above are host-integration demos.

## Try the examples

```bash
pnpm install
pnpm test
pnpm --filter @webby/mock-commerce build
```

Flutter, Capacitor, and React Native instructions live in their example READMEs. `scripts/install-example.sh` installs a release Flutter or React Native app, or the Capacitor demo, on a connected physical Android phone.

- [Flutter example](./examples/flutter-app/README.md)
- [Capacitor example](./examples/capacitor-app/README.md)
- [React Native example](./examples/react-native-app/README.md)

## Start here

- [AGENTS.md](./AGENTS.md) — engineering rules, testing standard, and phase gates.
- [docs/SPEC.md](./docs/SPEC.md) — product, requirements, architecture, security, and MVP definition.
- [docs/DESIGN.md](./docs/DESIGN.md) — brand, design tokens, and UI rules.
- [docs/DECISIONS.md](./docs/DECISIONS.md) — dated decision log.
- [docs/testing/PLAN.md](./docs/testing/PLAN.md) — living test plan and performance budgets.
- [examples/native-android](./examples/native-android/README.md) — build and run the Phase 0 prototype.
- [assets/brand](./assets/brand/README.md) — logo files, palette, and usage rules.

## Repository layout

```text
apps/           dashboard and API host placeholders; docs site (future)
packages/       config schema, public types, rules engine, fixtures
sdk/            native cores and framework wrappers; Kotlin policy core started
services/       config, ingestion, aggregation, verification (future)
examples/       native Android, mock store, Capacitor, Flutter, React Native
infrastructure/ containers, migrations, deployment (future)
docs/           specification, design, architecture, security, API, platform limits
```

## Delivery order

1. Phase 0 — technical validation of the floating interaction: **Android emulator PASS; physical performance UNVERIFIED**.
2. Phase 1A — shared contracts and URL fixtures: **TypeScript PASS; Kotlin fixture parity PASS**.
3. Phase 1B — Android MVP: **in progress; policy core integrated, SDK surface/config/UI pending**.
4. Phase 1C — static HTML screen gallery: **not started**.
5. Phase 1D — mock store and framework host examples: **demo shells installed on an emulator; not production adapters**.
6. Phase 2 — signed remote config and dashboard v1: **not started**.
7. Phase 3 — iOS core: **UNVERIFIED** until macOS/Xcode is available.
8. Phase 4 — production React Native, Flutter, and Capacitor adapters: **not started**.
9. Phase 5 — analytics, privacy, and evidence validation: **not started**.
10. Phase 6 — docs and release: **not started**.

## Product constraints

Webby is not an OAuth workaround, a general-purpose browser, an ad network, a paywall bypass, a system-wide overlay, or a replacement for native authentication and payment flows. A client-side timer is a measurement, never proof of attention. See [docs/SPEC.md](./docs/SPEC.md) §3.

## Working agreement

Read [AGENTS.md](./AGENTS.md) before changing the repository. No dependency, public API, security claim, or platform limitation should exist without tests or documentation.
