# Vimivo — iOS & iPadOS Development Guide

This guide details the native iOS and iPadOS architecture, SwiftUI integration, Rust framework dependencies, and build workflows.

---

## 1. Toolchain

Use an Apple Silicon Mac with Xcode, an iOS Simulator runtime, and Rust. Vimivo deploys to iOS 16 or later.

## 2. Architecture

The iOS app uses SwiftUI and AVFoundation. The `VimivoCoreRust` Swift package links the Rust library and queue through UniFFI. See [iOS architecture](../IOS_ARCHITECTURE.md).

## 3. Build the Rust XCFramework

```bash
rustup target add aarch64-apple-ios aarch64-apple-ios-sim aarch64-apple-ios-macabi
bash scripts/build_rust_apple.sh
```

Open `iosApp/iosApp.xcodeproj` after the build. Xcode selects the SDK slice from `iosApp/Frameworks/VimivoCoreRustFFI.xcframework`.

## 4. Running in Xcode

1. Open the Xcode project:
   ```shell
   open iosApp/iosApp.xcodeproj
   ```
2. Select scheme `iosApp` and choose an iOS Simulator (e.g., iPhone 17 Pro, iPad Pro 13-inch).
3. Press `Cmd + R` to build and launch.
4. Run automated XCTest unit tests:
   ```shell
   xcodebuild test -project iosApp/iosApp.xcodeproj -scheme iosApp -destination 'platform=iOS Simulator,name=iPhone 17 Pro'
   ```

---

## 5. Sandboxed Document Access & Security-Scoped Bookmarks

iOS sandboxing prohibits direct arbitrary filesystem path access:
1. User selects media folders or files via native `UIDocumentPickerViewController`.
2. The app obtains temporary security-scoped access via `startAccessingSecurityScopedResource()`.
3. Permanent access across app launches is preserved using `bookmarkDataWithOptions(.withSecurityScope)`.
4. When accessing media during playback, `startAccessingSecurityScopedResource()` must be held active until playback stops or the player releases the asset.

---

## 6. Distribution & TestFlight Preparation

- **Archive Generation**:
  ```shell
  xcodebuild archive -project iosApp/iosApp.xcodeproj -scheme iosApp -archivePath build/VimivoApp.xcarchive
  ```
- **Signing & Team ID**: Set your Apple Developer Team ID in Xcode build settings under `Signing & Capabilities`.
- Unsigned CI verification pipeline is implemented in `.github/workflows/ios.yml`.
