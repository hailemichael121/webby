#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

mkdir -p artifacts/test-results
pnpm test

cd "$ROOT/examples/native-android"
rm -rf app/build/test-results/testDebugUnitTest
rm -rf ../../sdk/android/webby-runtime/build/test-results/test
./gradlew :webby-core:test :webby-runtime:test :app:testDebugUnitTest

echo
echo "Unit suites passed."
