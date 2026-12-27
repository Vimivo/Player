#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
: "${sdk:?Set ANDROID_HOME to the Android SDK directory}"
workers="${VIMIVO_VERIFY_JOBS:-2}"

case "$(uname -m)" in
    arm64|aarch64) abi=arm64-v8a ;;
    x86_64) abi=x86_64 ;;
    *) echo "Unsupported emulator host architecture" >&2; exit 1 ;;
esac

sdk_image="system-images;android-26;google_apis;$abi"
"$sdk/cmdline-tools/latest/bin/sdkmanager" "$sdk_image"
./gradlew --max-workers="$workers" --no-parallel :androidApp:assembleDebug :androidApp:assembleDebugAndroidTest

adb="$sdk/platform-tools/adb"
port=5580
serial="emulator-$port"
if "$adb" devices | grep -q "^$serial[[:space:]]"; then
    echo "$serial is already in use" >&2
    exit 1
fi

export ANDROID_AVD_HOME
ANDROID_AVD_HOME="$(mktemp -d "${TMPDIR:-/tmp}/vimivo-api26.XXXXXX")"
emulator_pid=
cleanup() {
    if [ -n "$emulator_pid" ]; then
        kill "$emulator_pid" 2>/dev/null || true
        wait "$emulator_pid" 2>/dev/null || true
    fi
    rm -rf "$ANDROID_AVD_HOME"
}
trap cleanup EXIT

printf 'no\n' | "$sdk/cmdline-tools/latest/bin/avdmanager" create avd -n vimivo-api26 -k "$sdk_image"
"$sdk/emulator/emulator" -avd vimivo-api26 -port "$port" -no-window -no-audio -no-boot-anim \
    -no-snapshot -gpu swiftshader -cores "$workers" -memory 2048 >"$ANDROID_AVD_HOME/emulator.log" 2>&1 &
emulator_pid=$!

ready=
for _ in $(seq 1 90); do
    kill -0 "$emulator_pid" 2>/dev/null || break
    if [ "$("$adb" -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" = 1 ]; then
        ready=1
        break
    fi
    sleep 2
done
if [ -z "$ready" ]; then
    cat "$ANDROID_AVD_HOME/emulator.log" >&2
    echo "Android API 26 emulator did not boot" >&2
    exit 1
fi

"$adb" -s "$serial" install androidApp/build/outputs/apk/debug/androidApp-debug.apk
"$adb" -s "$serial" install androidApp/build/outputs/apk/androidTest/debug/androidApp-debug-androidTest.apk
test_classes=(
    dev.vimivo.platform.android.ui.AppNavigationTest
    dev.vimivo.platform.android.ui.PlaybackTimelineTest
    dev.vimivo.platform.android.database.DatabaseMigrationTest
    dev.vimivo.platform.android.playback.VideoResumePolicyTest
    dev.vimivo.platform.android.playback.SessionPlayerAdapterGaplessTest
)
tests="$(IFS=,; printf '%s' "${test_classes[*]}")"
"$adb" -s "$serial" shell am instrument -w -e class "$tests" \
    dev.vimivo.app.debug.test/androidx.test.runner.AndroidJUnitRunner | tee "$ANDROID_AVD_HOME/results.log"
grep -Eq '^OK \([1-9][0-9]* tests?\)' "$ANDROID_AVD_HOME/results.log"
