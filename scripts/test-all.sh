#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

echo "== Contracts and Android JVM =="
"$ROOT/scripts/test-unit.sh"

echo
echo "== Android build and lint =="
cd "$ROOT/examples/native-android"
./gradlew :app:assembleDebug :app:lintDebug

echo
echo "== Android instrumented functional suite =="
"$ROOT/scripts/test-instrumented.sh" "${1:-}"

echo
echo "== JUnit report =="
"$ROOT/scripts/test-report"

echo
echo "Physical-device UX/perf is not run by this command."
echo "Run scripts/test-ux-perf.sh on the named physical phone and record the result in docs/testing/test-report.md."
echo "Emulator evidence is functional only; it does not satisfy frame-rate budgets."
