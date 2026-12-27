#!/usr/bin/env bash
set -euo pipefail

# Vimivo — Complete Developer & CI Verification Script
# Runs every gate the current host can run, then lists what only CI (or another host) can verify.

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"

cd "${PROJECT_ROOT}"

HOST_OS="$(uname -s)"
CI_ONLY=()
VERIFY_JOBS="${VIMIVO_VERIFY_JOBS:-2}"
if [[ ! "$VERIFY_JOBS" =~ ^[1-9][0-9]*$ ]]; then
    echo "VIMIVO_VERIFY_JOBS must be a positive integer" >&2
    exit 2
fi
export CARGO_BUILD_JOBS="$VERIFY_JOBS"
export VIMIVO_VERIFY_JOBS="$VERIFY_JOBS"
GRADLE=(./gradlew --max-workers="$VERIFY_JOBS" --no-parallel)
echo "Verification workers: $VERIFY_JOBS"

echo "================================================================="
echo "  Vimivo — Unified Quality & Build Verification (host: ${HOST_OS} $(uname -m))"
echo "================================================================="
echo "Target modules: Rust (:vimivo-core, :vimivo-ffi, :vimivo-desktop), :shared, :desktopApp, :androidApp, iosApp"
echo ""

echo "==> Step 0: Testing Rust Core & Desktop (cargo test & build)..."
cargo test --locked --workspace --quiet
cargo build --locked -p vimivo-desktop --release --quiet

echo "==> Step 1: Running static analysis (Detekt)..."
"${GRADLE[@]}" detekt --quiet

echo "==> Step 2: Running shared module tests (:shared:desktopTest)..."
"${GRADLE[@]}" :shared:desktopTest --quiet

echo "==> Step 3: Compiling desktop application (:desktopApp:compileKotlinDesktop)..."
"${GRADLE[@]}" :desktopApp:compileKotlinDesktop --quiet

echo "==> Step 4: Running desktop test suite (:desktopApp:desktopTest)..."
"${GRADLE[@]}" :desktopApp:desktopTest --quiet

echo "==> Step 5: Running Android unit tests (:androidApp:testDebugUnitTest)..."
"${GRADLE[@]}" :androidApp:testDebugUnitTest --quiet

echo "==> Step 6: Assembling Android debug package (:androidApp:assembleDebug)..."
"${GRADLE[@]}" :androidApp:assembleDebug --quiet

echo "==> Step 7: Desktop smoke test (real window, local video + audio playback)..."
SMOKE_MEDIA=(testmedia/video_landscape.mp4 testmedia/video_sample.mkv testmedia/track2_lunar.mp3 testmedia/track1_solaris.flac)
if [ -f "${SMOKE_MEDIA[0]}" ] && { [ "${HOST_OS}" = "Darwin" ] || [ -n "${DISPLAY:-}" ]; }; then
    smoke_args="--smoke-test"
    for media in "${SMOKE_MEDIA[@]}"; do smoke_args="${smoke_args} \"${PROJECT_ROOT}/${media}\""; done
    smoke_log="$(mktemp)"
    if ! "${GRADLE[@]}" :desktopApp:run --quiet --args="${smoke_args}" >"${smoke_log}" 2>&1; then
        cat "${smoke_log}"
        rm -f "${smoke_log}"
        exit 1
    fi
    grep '^VIMIVO_SMOKE' "${smoke_log}" || true
    passed="$(grep -c '^VIMIVO_SMOKE PASS' "${smoke_log}" || true)"
    rm -f "${smoke_log}"
    # Each file, the fullscreen-enter, fullscreen-exit and resize picture checks, the subtitle snapshot check and the always-on-top check.
    expected=$(( ${#SMOKE_MEDIA[@]} + 5 ))
    if [ "${passed}" -ne "${expected}" ]; then
        echo "FAILURE: desktop smoke test passed ${passed}/${expected} checks" >&2
        exit 1
    fi
else
    echo "Skipped: needs a display (the test media is checked in under testmedia/)."
    CI_ONLY+=("Desktop smoke test on this host")
fi

if [ "${HOST_OS}" = "Darwin" ] && command -v xcodebuild >/dev/null 2>&1; then
    echo "==> Step 8: Building the Rust Apple XCFramework..."
    bash "${SCRIPT_DIR}/build_rust_apple.sh"

    echo "==> Step 9: Running iOS unit tests (xcodebuild test)..."
    SIMULATOR="$(xcrun simctl list devices available --json | python3 -c '
import json, sys
devices = json.load(sys.stdin)["devices"]
iphones = [device for runtime, entries in devices.items() if ".iOS-" in runtime
           for device in entries if device["name"].startswith("iPhone ")]
device = next((device for device in iphones if device["state"] == "Booted"), None)
print((device or next(iter(iphones), {})).get("udid", ""))
')"
    if [ -z "${SIMULATOR}" ]; then
        echo "FAILURE: no available iPhone simulator; install one in Xcode > Settings > Components" >&2
        exit 1
    fi
    xcodebuild test -quiet -jobs "$VERIFY_JOBS" \
        -project iosApp/iosApp.xcodeproj \
        -scheme iosApp \
        -parallel-testing-enabled NO \
        -destination "platform=iOS Simulator,id=${SIMULATOR}" \
        CODE_SIGNING_ALLOWED=NO
else
    CI_ONLY+=("iOS framework, Xcode build and unit tests (ios.yml, needs macOS + Xcode)")
fi

echo "==> Step 10: Validating documentation cross-links (./scripts/validate_docs.sh)..."
"${SCRIPT_DIR}/validate_docs.sh"

case "${HOST_OS}" in
    Darwin) CI_ONLY+=("Windows EXE/MSI packaging + packaged smoke test (windows.yml)" "Linux DEB/RPM/AppImage packaging + packaged smoke test (linux.yml)" "macOS x86_64 DMG (macos.yml, macos-15-intel runner)") ;;
    Linux) CI_ONLY+=("macOS DMGs + iOS (macos.yml, ios.yml)" "Windows EXE/MSI packaging + packaged smoke test (windows.yml)") ;;
    *) CI_ONLY+=("macOS DMGs + iOS (macos.yml, ios.yml)" "Linux DEB/RPM/AppImage packaging + packaged smoke test (linux.yml)") ;;
esac
CI_ONLY+=("Android instrumentation tests (need an emulator or device)")

echo ""
echo "================================================================="
echo "  SUCCESS: All verification gates for this host passed."
echo "================================================================="
echo "Not verifiable on this host; confirm in CI or on the named host:"
for item in "${CI_ONLY[@]}"; do echo "  - ${item}"; done
