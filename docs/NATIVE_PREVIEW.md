# Native desktop preview

The Compose application remains the shipping desktop player. These previews use separate executables. Keep existing libraries backed up and run previews against isolated test data. No migration of the Compose library has been verified.

## macOS

Build with `bash macApp/build.sh` on macOS 13+ with Xcode and Rust. The script links the current host Rust static library using the generated Swift bindings. Open `macApp/build/VimivoNative.app` or pass local file paths to its executable. The package has an ad-hoc signature and an independent bundle ID. The SwiftUI window uses AVKit, with a Rust playback queue and a separate Rust SQLite store under Application Support/Vimivo Native Preview. System-supported formats only. For Matroska, advanced filters, external subtitles, streaming and the full library, use the current Compose app.

Run `bash macApp/smoke.sh` for muted playback, pause, seek and resume with a test database in memory. The [local smoke](evidence/native-preview/mac-smoke.txt) checked MP4 display readiness and progress for MP4, MP3 and FLAC. It did not validate video pixels, audio fidelity or GPU energy.

Run `python3 -B macApp/compare.py /path/to/long.mp3 /path/to/long.mp4` with VLC 3 installed. [One preliminary pair per clip](evidence/native-preview/mac-quick.csv) used 6 s warm-up and 10 one-second process samples. AVKit vs VLC median process CPU and RSS were 1.48% / 57.95 MiB vs 4.96% / 71.74 MiB for H.264, and 4.93% / 80.64 MiB vs 2.97% / 72.89 MiB for MP3. Other builds and a Compose soak were active. Window sizes were uncontrolled. Codec services outside the process are excluded. Repeat on quiet hardware before drawing conclusions.

## Windows and Linux

The experimental Rust/Slint client loads libmpv strictly from the executable directory. Place the appropriate pinned package and dependencies next to the binary. The expected names are libmpv-2.dll for Windows and libmpv.so.2 for Linux. The worker uses the mpv client API. Supply a local media path as an argument. The player controls issue actual commands. Rendering depends on the output supported by the installed library, with no embedded video surface in Slint yet. The current Compose release supplies integrated rendering, full DSP and platform media controls. The Rust UI is not ready for distribution.

Run `cargo check --locked -p vimivo-desktop` and the desktop tests. To exercise the native engine, place the library next to the test executable (use the executable path from cargo test --no-run) and set VIMIVO_NATIVE_TEST_CLIP to the absolute path of a local MP3. Then run `cargo test --locked -p vimivo-desktop native_playback_advances_and_seeks`. This uses a null audio sink. It tests advancing playback and seeking without a speaker or display.

## Soak

Run `caffeinate -di python3 -B scripts/soak_macos.py --binary /path/to/Vimivo --video /path/to/long.mp4 --output new.csv` on macOS with the Compose executable and a local clip longer than two hours. Leave the window visible and unobstructed. The script samples every 15 seconds, rejects a stopped clock or frame counter and requires a new output path. The first run was rejected after the clock went from 607389 to 622692 ms while the renderer remained at 16198. The cause is unconfirmed. RSS, thread and descriptor counts do not measure retained GPU textures.

## December 29 verification

Linux ARM64 in a Debian Bookworm container passed 76 core tests and the [MP3 clock and seek test](evidence/native-preview/linux-test.txt) with libmpv.so.2 and a null audio sink. Cargo placed the test runner under build/.../out on this host. Initial library loading failed until libmpv was placed alongside that runner. UI wakeups now come from worker updates instead of an always-running Slint timer.

A development executable linked for x86_64-pc-windows-gnu. Windows playback, Linux desktop video presentation, installers, hardware decoder selection, GPU memory, physical phones and a full keyboard and screen reader walkthrough remain unverified.

The second Compose run also stopped after the playback position advanced from 682137 to 697374 ms while the frame count remained 19501. The updated collector continues collecting memory samples across frame stalls and reports failure at completion. A stopped playback clock aborts the run.

## Release blockers from the two-hour test

**Failed.** The packaged macOS Compose app with VIMIVO_HWDEC=videotoolbox ran for 7200.05 seconds. The [direct run](evidence/native-preview/direct.csv) reached 7178.213 seconds of media time but 455 of 477 intervals had no frame progress. Only 6624 presentations were counted. Window visibility was uncontrolled. The evidence cannot distinguish occlusion from a renderer failure or confirm that the requested decoder stayed active.

RSS peaked at 250.12 MiB and ended at 79.38 MiB. The first and last 40 samples had median RSS of 149.54 and 76.44 MiB. Threads ranged from 50 to 57 and numeric file descriptors stayed at 99. No sustained RSS growth was apparent under this workload. Continuous rendering and GPU resource retention remain unverified.

The [default run](evidence/native-preview/full.csv) recorded 1491 seconds before a fatal SIGBUS in bundled libmpv. The JVM native stack included mp_image_pool_get_no_alloc, mp_image_pool_get, mp_image_hw_download and receive_frame. The sampler's lsof failure followed process loss. The stack identifies the crash site only. Keep the release blocked pending reproduction with decoder and window visibility logging, a software decoder control, and continuous foreground rendering for two hours after a fix. Neither run tested the separate SwiftUI preview.

## Desktop timeline follow-up

The Compose timeline cancels lost presses, applies a density-aware drag threshold, suppresses thumbnail decoding while dragging and sends one exact target at release. The Rust preview delays consecutive seek requests by 220 ms and flushes pending work on release. A pause during dragging can also commit a seek. Unknown durations disable the Rust slider. Long durations use hours.

Visible macOS playback now requests direct VideoToolbox in Auto. Headless decoding and snapshot capture can still use copy mode. The earlier crash and stall require fresh long-session verification. No GPU utilization or VRAM measurement was obtained.

Desktop compilation, Detekt and 444 tests passed on the final run with the packaged libmpv. A preceding gapless control test timed out once. The Homebrew installation lacked libplacebo.360. Use VIMIVO_MPV_PREFIX pointing to build-media/macos-lgpl when building the bridge locally. The current desktop jar with the local LGPL library and matching bridge passed [nine smoke checks](evidence/native-preview/desktop-timeline-smoke.txt). Rust time formatting passed a focused host test. Windows and Linux interaction tests for these changes remain open.

[One paired run](evidence/native-preview/desktop-timeline.csv) measured the updated Compose desktop jar and VLC with ten one-second process samples per scenario after warmup. Playback CPU and RSS were higher than VLC for both formats. This is a development classpath run using release heap settings. Window sizes and external decoder services were uncontrolled. The separate SwiftUI preview numbers do not describe this build. Next profile audio UI updates and renderer callbacks separately, then repeat paired tests with matched windows and verify frame progress.
