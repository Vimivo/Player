# Vimivo Rust Core and Platform Migration

The target architecture uses Rust for portable business logic. Android uses Kotlin and Compose, iOS and macOS use SwiftUI, and Windows and Linux use a Rust UI. Native adapters own decoding, rendering, filesystem access, permissions, and OS media controls.

| Platform | Current production app | Remaining migration |
|---|---|---|
| Android | Kotlin/Compose with Media3 and a libmpv fallback. Resume decisions and speed presets call Rust. | Move queue policy, library indexing and search, playlists, settings, and persistence into Rust. Import existing Room and DataStore data with a versioned migration. |
| iOS | SwiftUI with AVPlayer and optional libmpv. Rust handles library storage, queue, resume decisions, speed presets, and media utilities. | Move remaining portable logic from Swift, including playlist import and library classification. Keep security-scoped URLs and playback services in the Apple adapter. |
| macOS | Compose Desktop and libmpv. The SwiftUI/Rust Mac Catalyst configuration builds for Apple Silicon. | Validate the Swift app at runtime, implement desktop feature parity, migrate the desktop library, and verify Apple Silicon and Intel packaging. |
| Windows and Linux | Compose Desktop and libmpv. | Connect the Rust/Slint prototype to actual playback, implement library and desktop integration parity, and run native installer and upgrade checks. |

The Rust workspace contains `crates/vimivo-core` for portable logic, `crates/vimivo-ffi` for Kotlin and Swift bindings, and `crates/vimivo-desktop` for the Slint prototype. The prototype uses a simulated playback timer. The signed or installable desktop artifacts continue to come from `desktopApp`.

## 3. Core Modules in `vimivo-core`

### 3.1 Database & Migrations (`src/db.rs`)
- Embeds full SQLite engine (zero external C library dependencies).
- Authoritative forward migrations (Versions 1 through 7):
  - v1: `media_items`, `playlists`, `playlist_items`, `favorites`, `playback_history`, `bookmarks`, `settings`
  - v2: `lyrics` storage
  - v3: `playback_positions` resume checkpoints
  - v4: `user_metadata_overrides` non-destructive tag overrides
  - v5: Performance indexes (`idx_media_artist`, `idx_media_album`, `idx_media_folder`)
  - v6: `smart_playlists`
  - v7: security-scoped media bookmark data

### 3.2 Playback Queue (`src/queue.rs`)
- Pure-logic queue state machine (`PlayQueue`).
- Seamless support for:
  - Shuffle-behind-current (preserves previous track history while randomizing upcoming tracks).
  - Repeat modes: `Off`, `All`, `One`.
  - Next, previous, jump to index, and jump to media ID.
  - Dynamic queue modification: `insert_next`, `append`, `remove`.

### 3.3 Audio DSP (`src/audio.rs`)
- **10-Band Graphic Equalizer**:
  - Exact standard centres: `31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz`.
  - Robert Bristow-Johnson (RBJ) audio EQ cookbook peaking biquad filters per band per channel.
  - In-place float PCM processing with `is_flat` zero-overhead bypass.
- **ReplayGain**:
  - Parses Track and Album gain (dB) and peak tags.
  - Automatic peak-clipping safety calculations.

### 3.4 Media Parsers (`src/parser.rs`)
- **TitleParser**: 100% offline regex-based title cleaner. Strips release-group noise (`1080p, BluRay, x264, HDR, AAC`) and parses `SxxEyy` or release years.
- **LrcLyricsParser**: Synchronized LRC parser supporting millisecond tags `[mm:ss.xx]`, offset adjustments, and binary-search active line lookup.
- **PlaylistFormats (M3U, PLS, XSPF)**:
  - M3U / M3U8 unicode-safe parser and exporter.
  - PLS (Winamp/Shoutcast) numbered key parser.
  - XSPF XML parser with entity-expansion/DTD injection defenses.

### 3.5 Video Tools & Cropping (`src/video.rs`)
- **BlackBarDetector**: 8-bit luma plane scanner detecting letterbox / pillarbox bars with noise-fraction thresholds.
- **VideoCropMath**: Centered ratio calculation, chroma-even alignment, and content-bounds cropping.
- **IntroSkip**: Chapter title heuristics (`intro, opening, recap, prologue, cold open`) or short first chapter detection with 85s fallback jump.

### 3.6 Universal Streaming & Reconnection (`src/streaming.rs`)
- **StreamValidator**: URL validation (length limits, forbidden control characters), protocol allowlist (`http`, `https`, `rtsp`, `rtsps`, `rtp`, `udp`, `mms`, `smb`, `sftp`, `ftp`, `nfs`, and capture devices). Rejects non-stream web pages (YouTube, TikTok, Instagram, Reddit).
- **StreamReconnectionPolicy**: Exponential backoff with bounded retries.

### 3.7 Smart Playlists & Template Renaming (`src/smart_playlist.rs`, `src/rename.rs`)
- **SmartPlaylistEvaluator**: AST condition evaluator matching media items across Title, Artist, Album, Genre, Duration, Favorite, and Year.
- **RenameTemplate**: Template-based file renaming (`{artist}`, `{album}`, `{title}`, `{track}`, `{year}`) with Windows/Linux forbidden character sanitization.

### 3.8 Playback Engine & libmpv Mapping (`src/engine.rs`)
- State machine contracts: `PlaybackStatus`, `PlaybackState`, and `PlayerCommand`.
- `MpvCommandMapper`: Direct property and command string formatting for `libmpv` C API integration.

---

## 4. Building the platform bindings

- Android Gradle builds and packages `libvimivo_ffi.so` for arm64-v8a, armeabi-v7a, and x86_64 using the pinned Android NDK. The API 26 emulator gate exercises the Rust bridge. See [development setup](DEVELOPMENT.md#android).
- `scripts/build_rust_apple.sh` builds the device, simulator, and Catalyst slices into `iosApp/Frameworks/VimivoCoreRustFFI.xcframework`. The Swift package selects the active slice.
- To regenerate bindings after changing the Rust FFI, build the host cdylib and bindgen with `cargo build --locked -p vimivo-ffi --features bindgen`. Invoke `target/debug/uniffi-bindgen generate --library <host cdylib> --language <kotlin or swift> --out-dir <directory> --no-format` for both languages. Update the Kotlin file under `androidApp/src/main/java` and the Swift file and C header under `iosApp/VimivoCoreRust`.
