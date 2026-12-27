#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "${SCRIPT_DIR}/.."
ndk_dir="${1:?Pass the installed Android NDK directory as the first argument}"
output_dir="${2:?Pass the output directory as the second argument}"

if ! command -v cargo >/dev/null && [ -d "${CARGO_HOME:-$HOME/.cargo}/bin" ]; then
    export PATH="${CARGO_HOME:-$HOME/.cargo}/bin:$PATH"
fi
if [ ! -d "$ndk_dir" ]; then
    echo "Install Android NDK at $ndk_dir" >&2
    exit 1
fi
if ! cargo ndk --version >/dev/null; then
    echo "Install the Android Rust toolchain described in docs/DEVELOPMENT.md" >&2
    exit 1
fi

# Align 64-bit ELF segments for Android devices with a 16 KiB page size.
export RUSTFLAGS="${RUSTFLAGS:+$RUSTFLAGS }-C link-arg=-Wl,-z,max-page-size=16384"
export CARGO_BUILD_JOBS="${CARGO_BUILD_JOBS:-2}"
ANDROID_NDK_HOME="$ndk_dir" cargo ndk -P 26 -t arm64-v8a -t armeabi-v7a -t x86_64 \
    -o "$output_dir" build --locked --release --lib -p vimivo-ffi
