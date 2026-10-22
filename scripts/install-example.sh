#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

TARGET="${1:-capacitor}"

if ! command -v adb >/dev/null 2>&1; then
    echo "FAIL: adb is required." >&2
    exit 2
fi

flutter_bin() {
    local direct="$HOME/snap/flutter/common/flutter/bin/flutter"
    if [[ -x "$direct" ]]; then
        printf '%s\n' "$direct"
        return
    fi
    command -v flutter
}

bundle_store() {
    local destination="$1"
    node "$ROOT/scripts/bundle-mock-store.mjs" "$destination"
}

choose_serial() {
    if [[ -n "${WEBBY_ANDROID_SERIAL:-}" ]]; then
        printf '%s\n' "$WEBBY_ANDROID_SERIAL"
        return
    fi

    local serial
    serial="$(adb devices -l | awk '/ usb:/ && $2 == "device" { print $1; exit }')"
    if [[ -z "$serial" ]]; then
        echo "FAIL: no physical Android device is connected. Connect the phone with USB debugging, or set WEBBY_ANDROID_SERIAL." >&2
        adb devices -l >&2
        exit 3
    fi
    printf '%s\n' "$serial"
}

SERIAL="$(choose_serial)"
adb -s "$SERIAL" get-state >/dev/null
MODEL="$(adb -s "$SERIAL" shell getprop ro.product.model | tr -d '\r')"
echo "Installing on $MODEL ($SERIAL)..."

install_apk() {
    local apk="$1" package="$2" activity="$3"
    adb -s "$SERIAL" install -r "$apk" >/dev/null
    echo "Installed $package."
    adb -s "$SERIAL" shell am start -W -n "$package/$activity" >/dev/null
    echo "Launched $package/$activity."
}

case "$TARGET" in
    capacitor)
        pnpm --filter @webby/capacitor-example sync
        (
            cd examples/capacitor-app/android
            ./gradlew :app:assembleDebug
        )
        install_apk \
            "examples/capacitor-app/android/app/build/outputs/apk/debug/app-debug.apk" \
            "com.webby.mockcommerce" \
            ".MainActivity"
        ;;
    native)
        (
            cd examples/native-android
            ./gradlew :app:assembleDebug
        )
        install_apk \
            "examples/native-android/app/build/outputs/apk/debug/app-debug.apk" \
            "com.webby.phase0" \
            ".MainActivity"
        ;;
    flutter)
        FLUTTER="$(flutter_bin || true)"
        if [[ -z "$FLUTTER" ]]; then
            echo "FAIL: Flutter is not installed." >&2
            exit 2
        fi
        pnpm --filter @webby/mock-commerce build
        bundle_store "examples/flutter-app/assets/store.html"
        (
            cd examples/flutter-app
            "$FLUTTER" pub get
            "$FLUTTER" build apk --release
        )
        install_apk \
            "examples/flutter-app/build/app/outputs/flutter-apk/app-release.apk" \
            "com.webby.flutterexample" \
            ".MainActivity"
        ;;
    react-native)
        pnpm --filter @webby/mock-commerce build
        bundle_store "examples/react-native-app/android/app/src/main/assets/store.html"
        (
            cd examples/react-native-app/android
            ./gradlew assembleRelease
        )
        install_apk \
            "examples/react-native-app/android/app/build/outputs/apk/release/app-release.apk" \
            "com.webby.rnexample" \
            ".MainActivity"
        ;;
    all)
        for target in capacitor flutter react-native; do
            if [[ "$target" == "capacitor" ]]; then
                bash "$0" capacitor
            elif [[ "$target" == "flutter" ]]; then
                if [[ -n "$(flutter_bin || true)" ]]; then bash "$0" flutter; else echo "SKIPPED: Flutter is not installed."; fi
            else
                if [[ -d examples/react-native-app/android ]]; then bash "$0" react-native; else echo "SKIPPED: React Native example is not scaffolded."; fi
            fi
        done
        ;;
    *)
        echo "Usage: $0 [capacitor|native|flutter|react-native|all]" >&2
        exit 2
        ;;
esac
