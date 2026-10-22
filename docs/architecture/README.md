# Architecture Documentation

**Status:** Android Phase 0 prototype implemented; Phase 1 architecture not started.

## Phase 0

- [phase0-report.md](./phase0-report.md) — what was tested, what worked, what failed, and the honest Android/iOS verdict.
- [../testing/test-report.md](../testing/test-report.md) — test ledger and evidence limits.
- [../testing/PLAN.md](../testing/PLAN.md) — permanent test plan and performance budgets.

The system overview lives in [../SPEC.md](../SPEC.md) §7. The current Android prototype lives in `examples/native-android/`.

## Planned contents

- Native browser-core and floating-controller architecture.
- Host lifecycle and state-restoration contract.
- Configuration precedence and remote update flow.
- Storage-isolation design with per-platform guarantees.
- Adapter architecture and contract tests.

Do not create diagrams or claims that are not backed by a prototype, implementation, or recorded test evidence.

`TODO(webby)` Document the Phase 1A contracts and Phase 1B Android architecture after those phases begin.
