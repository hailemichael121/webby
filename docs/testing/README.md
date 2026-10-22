# Webby Testing

The permanent testing standard is in [AGENTS.md](../../AGENTS.md) and [SPEC.md](../SPEC.md) §18. This directory holds the living plan, results, bugs, and replay instructions.

- [PLAN.md](./PLAN.md) — scope, suites, budgets, harness design, and phase gates.
- [test-report.md](./test-report.md) — latest recorded results. `SKIPPED` and `UNVERIFIED` are not passes.
- [bugs.md](./bugs.md) — real bugs found by testing, with severity and fix status.
- [flaky.md](./flaky.md) — flaky-test classifications and root causes.
- [PR_CHECKLIST.md](./PR_CHECKLIST.md) — required checks for every pull request.

## Current commands

Android unit tests and debug build:

```bash
cd examples/native-android
./gradlew :webby-core:test :app:testDebugUnitTest :app:assembleDebug
```

Install on the running emulator:

```bash
cd examples/native-android
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
```

State logs:

```bash
adb -s emulator-5554 logcat -s WebbyPhase0:I '*:S'
```

The harness scripts now exist: `scripts/test-unit.sh`, `scripts/test-instrumented.sh`, `scripts/test-stress.sh`, `scripts/test-report`, and `scripts/test-all.sh`. `scripts/test-ux-perf.sh` intentionally exits `3` until a physical device and Macrobenchmark/Perfetto module exist.

## Running on a physical Android phone

The performance script exists but cannot produce valid evidence until the Macrobenchmark/Perfetto module is implemented. Intended flow:

1. Enable Developer options and USB debugging (or wireless debugging).
2. Connect the phone and confirm it appears in `adb devices`.
3. Disable system animations for functional runs, then re-enable them for UX/perf runs.
4. Run `scripts/test-ux-perf.sh <serial>` and record the device model, Android version, and detected refresh rate.
5. Treat emulator performance results as `UNVERIFIED`; only the named physical device can satisfy the frame-rate budget.

## Replaying a fuzz seed

The state fuzzer prints its seed on failure. Replay with the documented seed argument, for example:

```bash
./gradlew :app:testDebugUnitTest --tests '*StateFuzzTest*' -Pwebby.fuzzSeed=<seed>
```

Do not silently rerun a failed fuzz case or reduce its action count. A failure is a bug until proven otherwise.

## Honesty rules

- Do not mark a test `PASS` if it did not execute.
- Do not use an emulator frame-rate result as physical-device evidence.
- Do not delete, loosen, or skip a failing assertion to make a build green.
- Do not ship debug test hooks in release builds.
- Update the report in the same change that adds, fixes, or removes a test.
