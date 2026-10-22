# Flaky Test Log

No flaky automated tests are recorded yet. The Phase 0 suite is small and deterministic.

## Policy

- No automatic retries to hide failures. Re-run a failure up to five times and classify it as deterministic or flaky.
- A flaky test is a defect. Record the test, seed/device/environment, observed frequency, root cause, and fix status here.
- Randomized tests must print their seed on failure and support deterministic replay.
- Manual ADB timing mistakes are test-process findings, not flaky-test evidence.

## Entries

None.
