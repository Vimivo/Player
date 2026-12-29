#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export MACOSX_DEPLOYMENT_TARGET=13.0
sdk=/Applications/VLC.app/Contents/MacOS
if [[ ! -f "$sdk/lib/libvlc.5.dylib" || ! -f "$sdk/include/vlc/vlc.h" ]]; then
    echo "Install VLC 3 in /Applications to build this local preview." >&2
    exit 1
fi
cargo build --locked --release -p vimivo-ffi
out=macApp/build/VimivoLibVLC.app
mkdir -p "$out/Contents/MacOS" "$out/Contents/Resources"
cp macApp/Info.plist "$out/Contents/"
/usr/libexec/PlistBuddy -c 'Set :CFBundleIdentifier dev.vimivo.native.libvlc' "$out/Contents/Info.plist"
/usr/libexec/PlistBuddy -c 'Set :CFBundleName Vimivo LibVLC' "$out/Contents/Info.plist"
cp desktopApp/src/desktopMain/resources/macos/icon.icns "$out/Contents/Resources/Vimivo.icns"
swiftc -swift-version 5 -O -parse-as-library -whole-module-optimization -D VIMIVO_LIBVLC \
    -import-objc-header macApp/LibVLC.h -I "$sdk/include" -L "$sdk/lib" -lvlc -Xlinker -rpath -Xlinker "$sdk/lib" \
    -Xcc "-fmodule-map-file=$PWD/iosApp/VimivoCoreRust/vimivo_ffiFFI.modulemap" \
    iosApp/VimivoCoreRust/vimivo_ffi.swift macApp/Sources/*.swift \
    target/release/libvimivo_ffi.a -framework Security -framework SystemConfiguration \
    -o "$out/Contents/MacOS/VimivoNative"
codesign --force --sign - "$out"
codesign --verify --strict "$out"
