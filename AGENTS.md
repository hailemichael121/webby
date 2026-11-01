# AGENTS.md — Webby Engineering Guide

Read this file, `docs/SPEC.md`, `docs/DESIGN.md`, and `docs/DECISIONS.md` at the start of every session. If a request conflicts with the product constraints below, stop and explain the conflict instead of inventing behavior.

## Current state

- Repository status: Android Phase 0 is functionally validated on an emulator; Phase 1A shared contracts are implemented in TypeScript. A pure Kotlin `webby-core` URL-policy engine now passes all 62 shared fixtures and is integrated into the native demo. Installable Flutter, Capacitor, and React Native demo shells exercise the mock store, but they are not production adapters.
- Current phase: Phase 1B native Android MVP is in progress. The policy core, local schemaVersion 1 config validation, timer/event/result runtime, public `Webby` facade, SDK-owned WebView controller/browser panel/compact gadget UI, timer pause hardening, session storage cleanup, and config-driven toolbar/error/gadget behavior are implemented; the native demo now consumes the SDK. Remaining: `errors.mode=system`, golden/UX evidence, process-death behavior, true host-app isolation evidence, and physical-device performance. Remote configuration remains Phase 2. iOS remains unbuilt until macOS/Xcode is available.
- Do not treat the demo shells as adapters, and do not build dashboard/cloud/analytics as completed features before their phase gates and evidence exist.
- iOS requires macOS with Xcode. This repository may be developed from Linux, where the Android prototype can be built and the iOS work cannot be validated. Never claim iOS validation that did not happen.
- The permanent testing standard below applies to every phase and every platform.

## Product in one paragraph

Webby is an embeddable in-app browser SDK for mobile applications. A web page fills the main screen while the host app becomes a compact, draggable, slightly tilted "gadget" parked mostly off-screen at a corner. Developers control URL rules, appearance, sessions, timing, lifecycle events, and optional analytics through local configuration and, later, a remote dashboard. The production order is native Android (Kotlin), native iOS (Swift), then thin React Native, Flutter, and Capacitor wrappers.

## Non-negotiable product constraints

These are architectural constraints, not dashboard settings:

- Webby is not a workaround for sites that forbid embedded browsing.
- Webby must never load Google, Apple, Facebook, or other restricted sign-in flows in the embedded WebView. It must not spoof user agents, conceal embedded-browser identity, or bypass a provider's decision to reject an embedded browser.
- Webby is not a general browser: no tabs, bookmarks, password storage, or browsing history.
- Webby has no ad network, ad injection, paywall bypass, or content-blocker bypass.
- A client-side timer is a measurement result, never proof of attention or content consumption.
- Webby must not close other apps or draw system-wide overlays. The default experience needs no overlay permission.
- Webby is not a replacement for native payment, identity, or authentication flows.

## Core architecture rules

- Native cores own browser behavior, security policy, and gesture logic. Framework wrappers are thin call/event forwards and must contain no browser or rules logic.
- Shared behavior is defined once: JSON configuration schema, cross-platform URL rule fixtures, and one API behavioral contract.
- The mandatory security policy (authentication endpoints, unsafe schemes, HTTPS default, redirect re-evaluation) cannot be weakened by local or remote configuration.
- The SDK must start from a cached verified configuration, work offline, and never block browser initialization on a network request.
- The SDK cannot arbitrarily resize the host app. The compact gadget is a host-provided compact view or a snapshot. The host cooperates through lifecycle hooks and restores its own state.
- The browser is an explicit state machine. Animation completion is never evidence of elapsed time or completion.
- Analytics are opt-in and consent-aware. Never collect page content, cookies, form inputs, passwords, or full URL paths/query strings by default.
- Never claim session isolation, reward verification, or security guarantees stronger than what the implementation enforces on each platform.

## Working rules

- Read `AGENTS.md` and `docs/` at the start of every session.
- Plan before coding. Write a short plan, implement in small steps, run the tests, then report.
- Do not leave the repository in a failing state.
- Never commit, amend, push, or open a pull request unless the user explicitly asks. When asked to commit, use small commits with clear messages.
- No placeholder or fake logic presented as real. Mark unfinished work `TODO(webby)` and list it in the final report.
- Every security decision needs a test. Every public API needs a doc comment.
- Prefer boring, well-supported libraries. Add no dependency without a reason recorded in `docs/DECISIONS.md`.
- If a requirement conflicts with platform reality, stop and explain instead of faking it.
- Record non-trivial implementation or product decisions with the date and reason in `docs/DECISIONS.md`.
- Do not update dependencies, generated files, or release metadata unless the current task requires it.
- Keep the shared fixtures as the source of truth. If a native engine and the TypeScript reference disagree, fix the engine, not the fixture, unless the fixture itself is wrong and the change is reviewed.

## Testing standard

Testing is a product requirement, not a cleanup task. It applies to every feature, platform, and phase.

- **Unit tests ship with every feature.** Every security decision and every state-machine invariant has an explicit test with a failure message that names the rule.
- **Every user-visible transition has a performance budget and a screenshot/golden test.** A transition is not done until its budget and golden are recorded. Golden updates require an explicit command and review.
- **No sleeps and no fixed delays in tests.** Inject clocks and schedulers; use idling resources and waits on state or event conditions. Production time must be injectable everywhere.
- **The full suite must pass before a phase gate.** Unit, instrumented/E2E, animation/UX, memory, stress, and security categories are all in scope. A failing test blocks the gate.
- **Nothing is done with failing, silently skipped, or unexplained unverified tests.** Results are recorded as `PASS`, `FAIL`, `SKIPPED (reason)`, or `UNVERIFIED (what is needed)` in [docs/testing/test-report.md](docs/testing/test-report.md). Emulator performance numbers are never accepted as evidence for physical-device budgets.
- **Failures become bugs and regression tests.** Record the bug, severity, reproduction, and fix status in [docs/testing/bugs.md](docs/testing/bugs.md). Do not weaken, delete, or loosen a test to make it pass.
- **Flakes are defects.** Re-run failures to classify determinism; record flaky tests with a root-cause note in `docs/testing/flaky.md` and fix them instead of hiding them with retries.
- **Test hooks are debug-only.** Test hooks, fake clocks, forced errors, and network simulation must not ship in release builds.
- **The living plan and report are authoritative.** Update [docs/testing/PLAN.md](docs/testing/PLAN.md), the test report, and the PR checklist as tests are added. A skip without a reason is a failure.
- **Device claims require devices.** Mark physical-device frame-rate, battery, and thermal results `UNVERIFIED` until measured on the named physical device and recorded by `scripts/test-ux-perf.sh`.

## Repository map

```text
webby/
├── AGENTS.md
├── docs/                 Product, design, decisions, architecture, security, API, platform limits
├── apps/                 dashboard and api placeholders; docs site (future)
├── packages/             config-schema, public-types, rules-engine, test-fixtures
├── sdk/                  android, ios, react-native, flutter, capacitor (future)
├── services/             config, ingestion, aggregation, verification (future)
├── examples/             native-android, mock-commerce, capacitor-app, flutter-app, react-native-app
└── infrastructure/       containers, migrations, deployment (future)
```

Implemented support areas:

- `docs/testing/` — living test plan, harness notes, test report, bugs, flaky-test log, PR checklist.
- `examples/mock-commerce/` — offline mock test store.
- `examples/capacitor-app/`, `examples/flutter-app/`, `examples/react-native-app/` — installable host demos, not production adapters.
- `.github/workflows/ci.yml` — CI definition; remote execution remains unverified.

Still planned:

- `apps/docs/gallery/` — static HTML screen gallery (Phase 1C).
- `apps/docs/test-sites/` — static test pages (Phase 1D).

## Phase gates

Every phase gate requires the testing evidence described in the Testing standard. The phase-specific testing line is mandatory, not aspirational.

- **Phase 0 — Technical validation:** Android and iOS floating-interaction prototypes, state-machine logging, snapshot behavior, and an honest feasibility report. Testing: Android emulator functional evidence, Phase 0 report, physical-device frame rate `UNVERIFIED`. No dashboard or cloud work.
- **Phase 1A — Shared contracts:** config schema, public types, reference rules engine, cross-platform fixtures. Testing: fixture parity, URL parser fuzz/property tests, mandatory-policy invariants, schema validation.
- **Phase 1B — Android MVP:** Kotlin SDK and demo app meeting the MVP Definition of Done. Testing: unit, instrumented E2E, animation budgets, memory, stress, accessibility, lifecycle and security suites.
- **Phase 1C — HTML gallery:** static visual reference for all screens. Testing: visual regression and accessibility checks for every state.
- **Phase 1D — Demo store:** offline-capable HTML5/Capacitor test app with BaselineAdapter and a WebbyAdapter seam. Testing: adapter contract tests, redirect/auth/network chaos, local test-server pages.
- **Phase 2 — Cloud and dashboard v1:** signed remote configuration, versioning, rollback, dashboard rules/appearance/versions. Testing: API contract, signature/rollback, precedence, offline fallback, dashboard E2E.
- **Phase 3 — iOS core:** Swift parity with the validated Android contract. Testing: shared fixtures, XCTest/XCUITest, animation budgets on physical iOS, memory and lifecycle.
- **Phase 4 — Adapters:** React Native, Flutter, and Capacitor wrappers plus contract tests. Testing: per-adapter contract, integration, lifecycle, and performance suites.
- **Phase 5 — Analytics, privacy, verification:** consent-aware ingestion, aggregation, evidence validation. Testing: privacy invariants, consent, deduplication, ingestion load, verification failure cases.
- **Phase 6 — Docs and release:** documentation site, samples, versioned releases, CI. Testing: docs examples, install smoke tests, CI matrix, release regression suite.

## MVP Definition of Done

See `docs/SPEC.md` §20. When reporting progress, state which items are verified, which are untested, and which remain `TODO(webby)`.
