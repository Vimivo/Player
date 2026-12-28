#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export VIMIVO_BENCHMARK=1 VIMIVO_NATIVE_SMOKE=1
for file in video_landscape.mp4 track2_lunar.mp3 track1_solaris.flac; do
    echo "$file"
    macApp/build/VimivoNative.app/Contents/MacOS/VimivoNative --volume=0 "$PWD/testmedia/$file"
done
