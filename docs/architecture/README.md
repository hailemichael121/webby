# Architecture Documentation

**Status:** Android Phase 0 prototype and Phase 1A contracts implemented; Phase 1B runtime foundation in progress.

## Phase 0

- [phase0-report.md](./phase0-report.md) — what was tested, what worked, what failed, and the honest Android/iOS verdict.
- [../testing/test-report.md](../testing/test-report.md) — test ledger and evidence limits.
- [../testing/PLAN.md](../testing/PLAN.md) — permanent test plan and performance budgets.

The system overview lives in [../SPEC.md](../SPEC.md) §7. The current Android prototype lives in `examples/native-android/`.

## Phase 1B foundation

- `sdk/android/webby-core` — pure JVM URL policy, mandatory-auth matching, routing, and redirect evaluation; 62/62 shared fixtures.
- `sdk/android/webby-runtime` — local schemaVersion 1 config validation, timer accounting, typed events, session results, and the public `Webby` interface contract.
- `examples/native-android` — demo integration; it still owns the WebView, state machine, and UI until extraction into the SDK.

The production Android browser controller, remote configuration, and public SDK implementation are not designed as finished architecture yet.

## Planned contents

- Native browser-core and floating-controller architecture.
- Host lifecycle and state-restoration contract.
- Configuration precedence and remote update flow.
- Storage-isolation design with per-platform guarantees.
- Adapter architecture and contract tests.

Do not create diagrams or claims that are not backed by a prototype, implementation, or recorded test evidence.

`TODO(webby)` Document the production Android controller and host-lifecycle architecture after the WebView/UI extraction lands.
