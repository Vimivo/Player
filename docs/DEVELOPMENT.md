# Vimivo — Developer Getting Started Guide

This document is the authoritative onboarding guide for developing, testing, and debugging the Vimivo media player across all target platforms.

---

## 1. System Requirements & Toolchains

### General (All Platforms)
- **JDK 17**: Eclipse Temurin or Amazon Corretto 17. Ensure `JAVA_HOME` points to JDK 17.
- **Git**: 2.30+ with CRLF handling set appropriately.
- **Gradle**: Managed via project wrapper (`./gradlew`). Do not use arbitrary global Gradle installations.

### Android

Install Rust and the targets used by the APK before the first Gradle build. Gradle builds the Rust library automatically with the same Android NDK version used by the libmpv bridge.

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo install cargo-ndk --version 4.1.2 --locked
sdkmanager 'ndk;27.1.12297006'
```
- **Android SDK Platform 36**: Compile SDK 36, Target SDK 36, Minimum SDK 26 (Android 8.0 Oreo).
- **Build Tools**: `36.0.0` or higher.
- **Android Studio**: Ladybug / Meerkat or compatible with Android Gradle Plugin 8.13.
- Set `ANDROID_HOME` in your shell environment or create `local.properties` in project root:
  ```properties
  sdk.dir=/Users/username/Library/Android/sdk
  ```

### macOS Desktop & iOS
- **macOS**: macOS 13+ (Ventura, Sonoma, Sequoia) running on Apple Silicon or Intel x86_64.
- **Xcode**: Xcode 15+ with Command Line Tools (`xcode-select --install`).
- **libmpv**: Required for desktop runtime and video rendering bridge. Can be provided via Homebrew (`brew install mpv`) or via custom path: `-Dvimivo.mpv.library=/path/to/libmpv.dylib`.

### Windows Desktop
- **Windows**: Windows 10+ (64-bit).
- **libmpv**: `mpv-2.dll` and dependencies in system PATH or bundled alongside application binaries.

### Linux Desktop
- **Linux**: Ubuntu 20.04+, Fedora 38+, Arch Linux, or Debian 11+ with GLIBC 2.31+.
- **System Libraries**: `libmpv.so.1` or `libmpv.so.2`, `libsecret-1.so.0`, X11 / XCB libraries.

---

## 2. One-Command Developer Validation

Before pushing commits or opening pull requests, always execute the canonical developer quality gate:

```shell
./scripts/verify_all.sh
```

Or via Gradle directly:

```shell
./gradlew verifyAll
```

This runs:
1. `./gradlew detekt` (0 violations required)
2. `./gradlew :shared:desktopTest` (domain contracts & models, 126 tests)
3. `./gradlew :desktopApp:compileKotlinDesktop` (desktop compile check)
4. `./gradlew :desktopApp:desktopTest` (all 227 desktop, database, queue, metadata, and regression tests)
5. `./gradlew :androidApp:testDebugUnitTest` (Android unit tests)
6. `./gradlew :androidApp:assembleDebug` (Android debug APK build)
7. `./scripts/validate_docs.sh` (validates 100% of documentation cross-links)

---

## 3. Platform Build Cheatsheet

### Shared Module (`shared`)
```shell
# Run portable shared unit tests
./gradlew :shared:desktopTest

# Check Kotlin Multiplatform compilation
./gradlew :shared:compileKotlinDesktop :shared:compileDebugKotlinAndroid
```

### Desktop Application (`desktopApp`)
```shell
# Run desktop tests
./gradlew :desktopApp:desktopTest

# Launch desktop app locally
./gradlew :desktopApp:run

# Package installable macOS DMG (requires macOS host)
./gradlew :desktopApp:packageDmg

# Package Windows MSI / EXE (requires Windows host)
./gradlew :desktopApp:packageMsi :desktopApp:packageExe

# Package Linux DEB / RPM (requires Linux host)
./gradlew :desktopApp:packageDeb :desktopApp:packageRpm
```

### Android Application (`androidApp`)
```shell
# Run unit tests
./gradlew :androidApp:testDebugUnitTest

# Assemble debug APK
./gradlew :androidApp:assembleDebug
# Output: androidApp/build/outputs/apk/debug/androidApp-debug.apk

# Assemble release bundle (unsigned without signing credentials)
./gradlew :androidApp:bundleRelease
```

### iOS Application (`iosApp`)
```shell
# Build the local XCFramework used by the current Xcode project
rustup target add aarch64-apple-ios-sim aarch64-apple-ios aarch64-apple-ios-macabi
bash scripts/build_rust_apple.sh

# Open the native SwiftUI project
open iosApp/iosApp.xcodeproj
```

The Rust XCFramework is generated locally and in `ios.yml`. Build it before opening Xcode from a clean checkout. Xcode loads it through the `VimivoCoreRust` Swift package. The Swift app uses AVFoundation by default. Install the optional VimivoMedia framework when testing fallback codecs such as MKV and AVI.

### Release candidate packaging

The release candidate workflow calls the Android, macOS, Windows and Linux quality workflows and stages their installer artifacts. The desktop packages build from `desktopApp`. Their application versions come from the app build settings. Set those versions before staging a candidate with a new version. The iOS unsigned archive is produced separately by `ios.yml`. Candidate publication is opt-in and the official publish workflow verifies the staged manifest version and checksums.

---

## 4. Code & Architecture Rules

- **Platform Neutrality in Common Code**: Keep `shared/src/commonMain/` 100% free of platform-specific imports (`java.io.*`, `java.sql.*`, `android.*`, `UIKit.*`, `AVFoundation.*`).
- **Immutable UI State**: Expose immutable UI state via `StateFlow<T>`; keep `MutableStateFlow` strictly private inside state holders or controllers.
- **Authoritative Playback Queue**: The application has exactly one authoritative playback queue managed by `UnifiedPlaybackQueue`. Never create duplicate or parallel queue implementations.
- **Two Metadata Modes**:
  - *Mode A (Overrides)*: Store metadata corrections in SQLite (`user_metadata_overrides`), leaving original file bytes intact.
  - *Mode B (Embedded Writes)*: Modify file tags with `DesktopMetadataEditorService` only for verified audio containers (MP3, FLAC, OGG, M4A, WAV), with automatic backup and post-write verification.
- **Non-Destructive Defaults**: Never silently delete duplicate files or relocate user media without explicit in-app user confirmation.
- **Accessibility**: All interactive elements (sliders, playback buttons, navigation items) must supply accessible semantics (`contentDescription`, `stateDescription`, VoiceOver accessibility labels).

---

## 5. Troubleshooting & Diagnostics

### CPU and memory during verification

`scripts/verify_all.sh` runs checks sequentially with two Gradle, Cargo, and Xcode build workers by default. Set `VIMIVO_VERIFY_JOBS=1` for a quieter run or select a higher number on a dedicated build host. Run `scripts/verify_android_min_sdk.sh` separately for the API 26 emulator gate.

Measure idle and steady playback with a packaged desktop app and local audio and video fixtures at least 20 seconds long. The script gives each run fresh application data and reports the player process's CPU and resident memory.

```shell
python3 scripts/measure_desktop_resources.py \
  --binary desktopApp/build/compose/binaries/main/app/Vimivo.app/Contents/MacOS/Vimivo \
  --audio testmedia/mpris_check.mp3 --video /path/to/long-local-test-video.mp4
```

### Missing `libmpv` on macOS

Use the pinned LGPL package when the system libmpv or one of its dependencies is missing.

```shell
python3 scripts/build_media/fetch_media.py --target macos-universal --dest "$PWD/build/vimivo-media"
VIMIVO_MPV_PREFIX="$PWD/build/vimivo-media" ./gradlew :desktopApp:run
```

The same prefix works with `scripts/verify_all.sh`, desktop tests and macOS packaging.

### Android SDK Missing or Wrong Version
Ensure `ANDROID_HOME` or `local.properties` is configured correctly:
```shell
echo "sdk.dir=$ANDROID_HOME" > local.properties
```

### SQLite Schema Migration Errors in Tests
If developing new database tables or columns:
1. Always update `DesktopDatabase.SCHEMA_VERSION`.
2. Add non-destructive migration statements in `DesktopDatabase.migrate()`.
3. Update `DesktopDatabaseMigrationTest` with forward-upgrade tests preserving user data and foreign keys.
4. Never delete or alter previous version migration blocks.

### Diagnostic Log Export
Vimivo includes privacy-safe logging via `SafeLogger` and `PrivacySafeDiagnostics`. Sensitive file paths (e.g., `/Users/username/...`) and credentials are automatically redacted with `[REDACTED]`.
Export diagnostic reports directly from Desktop Settings or via `./gradlew verifyAll`.

### Smaller Android APK for one CPU architecture

For a direct installation on a known device, use `./gradlew :androidApp:assembleDebug -Pvimivo.apkAbi=arm64-v8a`. The other supported values are `armeabi-v7a` and `x86_64`. The normal APK output path is reused, so copy the APK before building another ABI. Leave the property unset for the universal package and for Play bundles. All builds retain the same engine choices. ABI selection changes the native files packaged and does not reduce playback memory by the size difference.

### Comparing local playback on macOS

With the installed VLC 3 GUI, a Vimivo binary built from this revision and long local media, run the following from the repository root.

```sh
python3 scripts/compare_macos_vlc.py --binary /path/to/Vimivo.app/Contents/MacOS/Vimivo \
  --audio /path/to/long.mp3 --video /path/to/long.mp4 --runs 2 --warmup 6 --samples 10
```

Use a reference video with visible detail at the start. Leave the video window unobstructed and avoid interacting with the players. Each run alternates the player order. Run without other builds, simulator boot or memory pressure. Compare like hardware, scale, window size, output route, engine, codec and thermal state. Both players need at least the warmup plus sample duration and startup margin before the end of each clip. For sustained results, use five runs with 30 seconds warmup, 300 samples and media over six minutes.

The CSV contains process CPU (100% per core) and resident memory (MiB). VLC's private Unix socket reports clock progress. Vimivo checks an initial picture and samples the clock plus native frame counts where available. The startup trace reads screen pixels inside the video surface only when explicitly enabled. Keep VIMIVO_SMOKE_CAPTURE_DIR unset to avoid saving a screenshot. The tests do not measure device power, GPU work, hidden codec services or audio fidelity.

### Desktop icon packaging

The three desktop bundlers run [trim_icons.py](../desktopApp/scripts/trim_icons.py) on the application image before signing. It scans compiled JVM class references from every other packaged JAR and follows references inside the extended Material icon JAR. The Gradle cache and source dependencies stay unchanged. Signed JARs and archives without recognizable roots are skipped. Resources and notices are retained. Use static icon references, since runtime construction of icon class names is outside this scan. When adding dynamic loading, update the packager or leave that archive intact. Run `python3 -B desktopApp/scripts/test_trim_icons.py` and check the packaged app on each desktop OS.

### Real media lifecycle measurements

With the pinned media package configured for your OS, run this headless desktop check from the repository root. The explicit task rerun also prevents an earlier short test result from satisfying the longer measurement.

```sh
VIMIVO_LIFECYCLE_ROUNDS=100 ./gradlew :desktopApp:desktopTest --tests '*MediaLifecycleTest' --rerun
```

The test alternates MP3 and MP4 and waits for playback progress with a fresh engine each time. Every tenth close prints `VIMIVO_LIFECYCLE` with completed iterations, JVM thread count and open descriptors (unavailable on Windows). Look for trends in the JUnit XML system output. Without the variable, the normal suite runs two iterations when libmpv is available. The explicit run requires libmpv. To investigate native allocations or GPU retention, record a separate windowed session with the platform profiler.
