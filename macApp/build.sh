#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export MACOSX_DEPLOYMENT_TARGET=13.0
cargo build --locked --release -p vimivo-ffi
out=macApp/build/VimivoNative.app
mkdir -p "$out/Contents/MacOS" "$out/Contents/Resources"
cp macApp/Info.plist "$out/Contents/"
cp desktopApp/src/desktopMain/resources/macos/icon.icns "$out/Contents/Resources/Vimivo.icns"
swiftc -swift-version 5 -O -parse-as-library -whole-module-optimization \
    -Xcc "-fmodule-map-file=$PWD/iosApp/VimivoCoreRust/vimivo_ffiFFI.modulemap" \
    iosApp/VimivoCoreRust/vimivo_ffi.swift macApp/Sources/*.swift \
    target/release/libvimivo_ffi.a -framework Security -framework SystemConfiguration \
    -o "$out/Contents/MacOS/VimivoNative"
codesign --force --sign - "$out"
codesign --verify --strict "$out"
