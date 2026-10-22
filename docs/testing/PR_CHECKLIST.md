# Pull Request Test Checklist

Copy this checklist into the PR description. A checked box means evidence exists, not only intent.

## Tests

- [ ] New or changed behavior has unit tests.
- [ ] Every security decision or invariant has an explicit test with a named failure rule.
- [ ] User-visible transitions have performance-budget coverage and screenshot/golden coverage.
- [ ] Instrumented/E2E coverage exists for changed lifecycle, navigation, or gesture behavior.
- [ ] Memory and teardown coverage exists for new views, bitmaps, WebViews, listeners, threads, or coroutines.
- [ ] No test uses `Thread.sleep`, a fixed delay, automatic retry, or a weakened assertion.
- [ ] No failing, skipped, or unverified test is hidden. Reasons and follow-up commands are recorded.
- [ ] A failing test that found a bug is linked to its bug entry and regression test.

## Budgets and visual review

- [ ] Animation budgets are unchanged, or the change and evidence are recorded in `docs/testing/PLAN.md` and `docs/DECISIONS.md`.
- [ ] Golden updates were generated with the explicit update command and reviewed.
- [ ] Emulator performance results are labeled `UNVERIFIED`, not `PASS`.
- [ ] Physical-device evidence includes device model, Android version, refresh rate, and trace/report.

## Report and phase gate

- [ ] `docs/testing/test-report.md` is updated with PASS/FAIL/SKIPPED/UNVERIFIED totals.
- [ ] `docs/testing/bugs.md` is updated for every found bug.
- [ ] `docs/testing/flaky.md` is updated and the flake is fixed or explicitly tracked.
- [ ] The full phase suite passes, or the PR is explicitly marked as not phase-gate ready.
- [ ] No secret, token, page content, cookie, form value, or full sensitive URL is in logs, tests, screenshots, or artifacts.
