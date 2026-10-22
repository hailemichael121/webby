#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if [[ -n "${1:-}" ]]; then
    export ANDROID_SERIAL="$1"
fi

mapfile -t DEVICES < <(adb devices | awk '$2 == "device" { print $1 }')
if [[ ${#DEVICES[@]} -eq 0 ]]; then
    echo "FAIL: no Android device or emulator is connected." >&2
    exit 2
fi
if [[ -z "${ANDROID_SERIAL:-}" ]]; then
    if [[ ${#DEVICES[@]} -gt 1 ]]; then
        printf 'FAIL: multiple devices connected; pass a serial or set ANDROID_SERIAL:\n' >&2
        printf '  %s\n' "${DEVICES[@]}" >&2
        exit 2
    fi
    export ANDROID_SERIAL="${DEVICES[0]}"
fi

CYCLES="${WEBBY_MEMORY_CYCLES:-200}"

echo "Memory target: $ANDROID_SERIAL; measured cycles: $CYCLES (plus 10 warmup)"

cd "$ROOT/examples/native-android"
./gradlew :app:connectedDebugAndroidTest \
    "-Pwebby.memoryCycles=$CYCLES" \
    -Pwebby.testClass=com.webby.phase0.Phase0MemoryTest

echo
echo "Memory suite passed ($CYCLES measured cycles) on $ANDROID_SERIAL."
