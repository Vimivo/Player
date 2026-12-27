# Vimivo — Five-Platform Performance Status

## 1. Executive Summary

Vimivo targets five distinct platform ecosystems with zero online account dependencies, no advertising, and no telemetry:
1. **Android (Phone, Tablet, Foldable)**
2. **macOS (Apple Silicon & Intel JVM / Native)**
3. **Windows (x64 / ARM64 JVM / Native)**
4. **Linux (x64 / aarch64 JVM / Native)**
5. **iOS / iPadOS (Embedded Native Swift/AVPlayer)**

This document summarizes the verified performance metrics, graphics surfaces, and decoder architectures across all five platforms.

---

## 2. Platform Architecture & Engine Matrix

| Platform | Rendering Surface | Primary Media Engine | Secondary / Fallback | Hardware Decoder | Storage Engine |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Android** | Jetpack Compose (Vulkan) + SurfaceView | Media3 / ExoPlayer | libmpv | MediaCodec (NDK) | Room / SQLite WAL |
| **macOS** | Compose Desktop (Metal / Skiko) + NSOpenGLView/CALayer | libmpv (v2.x Client API) | Platform Audio | VideoToolbox (HW) | JDBC SQLite WAL |
| **Windows** | Compose Desktop (DirectX / Skiko) + AWT Canvas | libmpv (v2.x Client API) | Platform Audio | D3D11VA (HW) | JDBC SQLite WAL |
| **Linux** | Compose Desktop (Vulkan/OpenGL / Skiko) + AWT Canvas | libmpv (v2.x Client API) | Platform Audio | VAAPI / VDPAU | JDBC SQLite WAL |
| **iOS / iPadOS** | SwiftUI and AVKit | AVPlayer (AVFoundation) | Optional libmpv | VideoToolbox (Native) | Rust / SQLite WAL |

---

## 3. Verified Cross-Platform Performance

### 3.1 Android Performance Verification

The API 26 ARM64 emulator verified startup, navigation, database migrations, and the Rust playback-policy bridge. Ten one-second samples after warm-up measured median app CPU of 1.8% at idle, 17.5% during audio, and 28.4% during 1080p H.264 playback. Median app PSS was 64, 82, and 128 MiB, respectively. These figures describe the guest debug app process. A locally signed copy of the minified release APK also played a local audio fixture on API 26. The macOS emulator process used 162% CPU during startup and 187% during the video run in host snapshots. Sustained playback, battery drain, and hardware decoder performance need measurements on physical Android devices.

The Gradle JVM reached 319% CPU and about 2 GiB RSS in a snapshot during Android release compilation. Those figures include compiler work. Gradle worker limits constrain simultaneous build tasks, while individual tools can still use multiple threads.

In a later run on a disposable API 26 ARM64 emulator, VLC 3.7.2 used 3.4% guest app CPU and 83 MiB PSS at idle, versus 4.0% and 63 MiB for Vimivo debug. With the same 1080p H.264 file, VLC used 5.5% and 189 MiB after the first-run overlay was dismissed, and SurfaceFlinger recorded advancing presentation times. Vimivo used 62.6% and 129 MiB in this run. App CPU excludes Android codec services and the host emulator. VLC used 2.7% and 71 MiB playing MP3 in the background. The foreground VLC audio run did not verify active playback and was excluded from the comparison.

### 3.2 macOS desktop CPU and resident memory

Measured the standalone app on a 10-core Apple M4 with 16 GiB RAM on December 1, 2026. Each scenario used a fresh library, six seconds of warm-up, and ten one-second process samples. Audio used the checked-in MP3 fixture. Video used a local 1080p H.264 clip at 30 fps.

| Scenario | CPU median before → after | Resident memory median before → after | Resident memory peak before → after |
| --- | ---: | ---: | ---: |
| Idle library | 0.5% → 0.0% | 293 → 255 MiB | 293 → 286 MiB |
| Audio player | 36.0% → 13.4% | 328 → 315 MiB | 330 → 324 MiB |
| 1080p video player | 44.0% → 31.6% | 376 → 445 MiB | 449 → 447 MiB |

CPU percentages use 100% per logical core. Resident memory includes shared and mapped pages. These short runs show lower playback CPU, similar peak video memory, and a higher median video memory sample in the updated build. A separate three-second check of the updated build reported 18.7% for audio and 43.4% for video, so the result varies with the sampling window and system load. Repeat the probe with `scripts/measure_desktop_resources.py` to compare other machines and codecs.

A repeat on the existing Compose macOS build measured median CPU of 1.0% at idle, 14.9% during audio and 33.1% during video. Median RSS was 276, 210 and 323 MiB, respectively. Those samples characterize the shipped desktop stack during the Rust migration.

### macOS comparison with VLC

VLC 3.0.24 arm64 and packaged Vimivo played the same checked-in MP3 and the same local 1080p H.264 clip at 30 fps on the M4. Both ran windowed with muted output. Each measurement used six seconds of warm-up and ten one-second process samples. VLC's remote interface confirmed playback advanced during sampling.

| Scenario | Vimivo median CPU / RSS | VLC median CPU / RSS |
| --- | ---: | ---: |
| Idle, repeat | 1.5% / 273 MiB | 0.0% / 129 MiB |
| MP3 | 15.3% / 240 MiB | 3.0% / 97 MiB |
| 1080p H.264 | 38.6% / 325 MiB | 9.3% / 128 MiB |

Idle RSS varied between runs. The idle repeat also measured median macOS physical footprint at 206 MiB for Vimivo and 60 MiB for VLC. In a separate video comparison, Vimivo used 41.5% CPU and 334 MiB RSS with `videotoolbox-copy` and 33.5% CPU and 291 MiB with direct `videotoolbox`. Libmpv logged hardware decoding for both modes. Direct decoding is a candidate for ordinary playback, with snapshot and filter compatibility still to verify before changing defaults.

A separate MP3 test measured 13.2% median CPU with regular animations and 14.5% with Reduce Animations enabled. That short run did not show a CPU improvement from the setting.

#### macOS playback and renderer lifetime

Native stack samples showed Compose/Skia drawing the foreground MP3 window while libmpv's audio loop largely waited. The video sample showed `glTexSubImage2D` uploads from libmpv into Apple's OpenGL driver. A direct VideoToolbox trial passed the video playback, resize, and fullscreen checks, then failed the snapshot check because the snapshot path passed a VideoToolbox frame to libswscale. The tested default uses copy-back for snapshot support.

The desktop app now opens the player window when needed, draws an untouched audio timeline at up to eight updates per second, and skips native video renderer creation for audio. On macOS a video renderer is freed after the replacement audio file is playing without a video track. AppKit receives at most one queued redraw per render layer. Teardown replaces the OpenJDK drawing layer with an inert layer before releasing the OpenGL context, so the same canvas can attach a new renderer safely.

Opening a file with the library window closed now reads appearance settings without materializing the catalog, recommendations, history, and scan reports. Background playback changes invalidate the catalog cache and defer refreshing it until the library window is visible.

The headless libmpv MP3 test averaged 2.9% CPU for 20 seconds. In a paired packaged-app run, MP3 playback with a synthetic 15,000-item catalog went from 13.9% to 12.4% CPU and 314 to 305 MiB physical footprint. Empty-catalog MP3 playback went from 12.9% to 11.9% CPU and stayed near 299 MiB physical footprint. Video CPU moved from 47.6% to 44.3% in one pair and from 31.1% to 33.5% in another. The tested changes did not establish a consistent video CPU gain.

Across 12 alternating audio and video opens in each build, median audio physical footprint moved from 337 to 320 MiB. The updated libmpv log shows a new OpenGL context on each return to video. In end-of-run audio snapshots, resident graphics-driver mappings moved from 19.3 to 12.3 MiB and IOSurface mappings from 16.3 to 13.5 MiB. Memory fluctuated with playback state and did not rise on every switch in this short test. Physical footprint reflects memory charged to the app on macOS. RSS can change sharply as the OS reclaims resident pages.

A standalone Swift AVKit window measured 6.0% app CPU and 95 MiB RSS during the MP3. The video fixture did not sustain verified playback at the expected rate for the sampling interval. The probe covers a native window and playback without the full library and player features.

#### Desktop playback controls refresh

The redesigned control surfaces use static color and gradient fills. Interaction animations are brief and honor Vimivo's Reduce Animations preference. The windowed and fullscreen controls use a solid surface when Reduce Transparency or high contrast is active.

| Scenario | Previous CPU / RSS | Redesigned CPU / RSS |
| --- | ---: | ---: |
| Idle | 3.0% / 249 MiB | 0.0% / 260 MiB |
| MP3, first run | 15.2% / 278 MiB | 23.6% / 262 MiB |
| MP3, repeat | 9.9% / 284 MiB | 9.9% / 285 MiB |
| 1080p H.264, first run | 45.7% / 324 MiB | 30.6% / 341 MiB |
| 1080p H.264, repeat | 29.2% / 327 MiB | 32.6% / 323 MiB |

Each entry is the median of ten one-second app process samples on the same M4 after six seconds of warm-up. The audio and video repeats reversed build order. The playback results varied across runs. VLC's earlier values remain lower for both playback fixtures.

#### Timeline and media-session audit

The desktop timeline interpolates at up to ten times per second during passive video playback and eight times per second for passive audio. Pointer interaction retains the faster cadence. Hiding the player shows the library without running the player's timeline. The preview cache holds up to 24 images at 160 pixels wide, previously 120 at 320 pixels, and releases its decoder and cache when leaving local video. For 16:9 RGBA frames that reduces the cache's maximum raw pixel payload from approximately 26 MiB to 1.3 MiB.

| Apple M4 scenario | Previous CPU / RSS | Updated CPU / RSS |
| --- | ---: | ---: |
| Idle | 0.5% / 238 MiB | 29.0% / 275 MiB |
| MP3 | 13.4% / 278 MiB | 19.9% / 299 MiB |
| 1080p H.264 | 41.7% / 343 MiB | 37.2% / 334 MiB |

These macOS medians used eight one-second app samples after six seconds of warm-up. Other workloads were active on the host. The idle and MP3 repeats reversed build order and extended warm-up to 12 seconds. Both builds settled at 0.0% median idle CPU, with RSS at 282 → 286 MiB. MP3 fell from 17.7% to 13.8% CPU and from 302 to 282 MiB RSS. The results varied across runs.

Android stops the UI's position timer while playback is idle and there is no pending seek. Media3 position ticks reuse the MediaSession timeline and avoid rebuilding track metadata. The session reports volume in its supported 0–100% range while the audio engine manages boost.

| Android API 26 scenario | Previous CPU / PSS | Updated CPU / PSS |
| --- | ---: | ---: |
| MP3 | 20.5% / 81 MiB | 20.1% / 82 MiB |
| 1080p H.264 | 39.5% / 127 MiB | 44.2% / 127 MiB |

The Android values are app process medians from eight one-second CPU samples and four PSS samples after warm-up. Both app builds ran on a two-core ARM emulator with software graphics. The media session confirmed playback advanced in all four measurements. The short run showed similar memory use and higher video CPU. Physical Android decoder and battery measurements remain open.

### 3.3 Windows Desktop Performance Verification
- **Graphics Output**: Skiko renders via DirectX 12; smooth window resizing with adaptive breakpoint layouts (`WindowSizeClass`).
- **Decoder Efficiency**: libmpv can use D3D11VA when the installed GPU and codec support it. CPU and memory measurements are pending on native Windows hardware.

### 3.4 Linux Desktop Performance Verification
- **Integrations**: MPRIS D-Bus player controls, XDG desktop entries, and system dark/light theme detection.
- **Audio Architecture**: Direct ALSA/PulseAudio/PipeWire routing through libmpv with bit-perfect PCM output and ReplayGain clip prevention.
- **Resource use**: CPU and memory measurements are pending on native Linux hardware.

### 3.5 iOS / iPadOS Performance Verification
- **Swift/SwiftUI Frontend**: Native Apple HIG styling with glass material, widget extensions, Lock Screen Live Activities, and Control Center Now Playing integration.
- **Background Mode**: Audio, AirPlay, and Picture in Picture background modes strictly conform to App Store review guidelines.
- **Idle**: The iPhone 17 simulator app had 0.0% median CPU both before and after switching the playback policies to Rust. Median RSS was 214 MiB before and 208 MiB after. The short simulator samples do not establish a memory reduction on physical devices.

### 3.6 Playback updates and thumbnail memory

- Android scopes playback ticks to the visible player and mini player. The mini seek indicator updates in the draw phase. Queue state excludes position, retains its Media3 list across position and control events, and creates lazy-list keys in one pass. API level 27 and later request a thumbnail-sized video frame directly. API 26 retains the full-frame fallback. [Android MediaMetadataRetriever reference](https://developer.android.com/reference/android/media/MediaMetadataRetriever#getScaledFrameAtTime(long,%20int,%20int,%20int))
- iOS publishes one SwiftUI state change for each changed AVPlayer sample, reuses bounded Now Playing artwork, and lets the system advance the elapsed clock between updates. Artwork loads off the UI thread into a 12 MiB cost-limited cache. The decoded video thumbnail cache has a 16 MiB cost limit. The iOS libmpv renderer coalesces pending draw requests and uses automatic extended buffering based on the media source.
- The desktop engine wakes its poll immediately for transport, seeking, speed, and track commands. It polls faster while a seek is in progress and reduces repeated native calls for stable file metadata.

The macOS packaged app passed nine playback and rendering smoke checks. The desktop build also passed nine smoke checks and eight player input checks under Linux with Xvfb and llvmpipe. Android passed 63 unit tests and 15 API 26 instrumentation tests. All 16 selected iOS Simulator tests passed across two runs after the first run timed out. The optional iOS libmpv renderer was type-checked against the libmpv headers and still needs runtime verification with the media framework. Native Windows package verification and GPU and battery measurements on physical mobile and desktop hardware remain open.

The packaged apps were compared twice on the same M4, with build order reversed in the second run. Each entry is the process median. The first run used ten seconds of warm-up and eight one-second samples. The second used 17 seconds of warm-up and six samples after a slow launch exceeded the first warm-up. Video was local 1080p H.264 at 30 fps and audio was the checked-in MP3.

| Scenario | First run CPU / RSS before → after | Reverse-order run CPU / RSS before → after |
| --- | ---: | ---: |
| Idle | 0.0% / 41 MiB → 0.0% / 221 MiB | 0.0% / 125 MiB → 0.0% / 76 MiB |
| MP3 | 11.3% / 179 MiB → 15.3% / 261 MiB | 6.9% / 222 MiB → 7.9% / 207 MiB |
| 1080p video | 22.6% / 357 MiB → 14.8% / 288 MiB | 33.6% / 329 MiB → 28.2% / 166 MiB |

Both video comparisons reported lower CPU and RSS. MP3 CPU rose in both comparisons, and idle and audio RSS varied in direction. Other workloads were active during sampling. The figures use 100% CPU per logical core, and the operating system can reclaim pages counted in RSS between samples.

### 3.7 Rust queue CPU and resident memory

On the same M4, 50 shuffle-and-restore cycles of a 100,000-entry queue took a median of 0.216 s before and 0.105 s after (three optimized standalone runs per version). Peak process RSS fell from about 29 MiB to 10 MiB. The queue now stores an integer rank per entry while shuffled and restores the order in place. Run the same workload with the workspace release build below. Decoder and rendering costs are outside this workload.

The Rust/Slint prototype now runs its preview timer only during simulated playback. The earlier idle path woke at 30 Hz and rebuilt the spectrum model on every tick.

```bash
cargo build --locked --jobs 2 -p vimivo-core --release --example profile_queue
/usr/bin/time -l target/release/examples/profile_queue
```
