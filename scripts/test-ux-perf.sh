#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if [[ -n "${1:-}" ]]; then
    export ANDROID_SERIAL="$1"
fi

mapfile -t DEVICES < <(adb devices | awk '$2 == "device" { print $1 }')
if [[ ${#DEVICES[@]} -eq 0 ]]; then
    echo "UNVERIFIED: no Android device is connected; physical-device UX/perf was not measured."
    exit 3
fi
if [[ -z "${ANDROID_SERIAL:-}" ]]; then
    if [[ ${#DEVICES[@]} -gt 1 ]]; then
        printf 'FAIL: multiple devices connected; pass a serial or set ANDROID_SERIAL:\n' >&2
        printf '  %s\n' "${DEVICES[@]}" >&2
        exit 2
    fi
    export ANDROID_SERIAL="${DEVICES[0]}"
fi

if [[ "$ANDROID_SERIAL" == emulator-* ]]; then
    echo "UNVERIFIED: $ANDROID_SERIAL is an emulator."
    echo "Emulator frame timings are not physical-device evidence; connect the named physical phone."
    exit 3
fi

MODEL="$(adb -s "$ANDROID_SERIAL" shell getprop ro.product.model | tr -d '\r')"
SDK="$(adb -s "$ANDROID_SERIAL" shell getprop ro.build.version.sdk | tr -d '\r')"
REFRESH="$(adb -s "$ANDROID_SERIAL" shell dumpsys display | awk -F'fps=' '/fps=/{print $2; exit}' | awk -F, '{print $1}')"

echo "Physical device: $MODEL (API $SDK, refresh=${REFRESH:-unknown} Hz), serial=$ANDROID_SERIAL"
echo "UNVERIFIED: the Macrobenchmark/Perfetto module does not exist yet."
echo "The Phase 0 gate records physical frame rate, jank, battery, and thermal behavior as UNVERIFIED."
echo "Do not mark these budgets PASS until the benchmark module runs on this device and the trace is recorded."
exit 3
