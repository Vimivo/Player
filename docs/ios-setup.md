# Vimivo — iOS Development & Target Setup

This guide documents the setup, architecture, and verification workflows for the Vimivo iOS target (`iosApp`).

---

## 1. Toolchain

Use an Apple Silicon Mac with Xcode, an iOS Simulator runtime, and Rust. Vimivo deploys to iOS 16 or later.

## 2. Architecture

The iOS app uses SwiftUI and AVFoundation. The `VimivoCoreRust` Swift package links the Rust library and queue through UniFFI. See [iOS architecture](IOS_ARCHITECTURE.md).

## 3. Build the Rust XCFramework

```bash
rustup target add aarch64-apple-ios aarch64-apple-ios-sim aarch64-apple-ios-macabi
bash scripts/build_rust_apple.sh
```

Open `iosApp/iosApp.xcodeproj` after the build. Xcode selects the SDK slice from `iosApp/Frameworks/VimivoCoreRustFFI.xcframework`.

## 4. Building & Running with Xcode

Open the Xcode project located at:
```bash
open iosApp/iosApp.xcodeproj
```

Select the **iosApp** scheme and target an iOS 17+ simulator (e.g., iPhone 17 or iPhone 16 Pro). Press **Cmd + R** to build and run.

### Command Line Build & Simulator Run

1. List available simulator devices:
   ```bash
   xcrun simctl list devices | grep iPhone
   ```

2. Build the app using `xcodebuild`:
   ```bash
   xcodebuild -project iosApp/iosApp.xcodeproj \
     -scheme iosApp \
     -destination 'platform=iOS Simulator,name=iPhone 17' \
     -configuration Debug build
   ```

3. Boot simulator and install:
   ```bash
   xcrun simctl boot <SIMULATOR_UDID>
   xcrun simctl install <SIMULATOR_UDID> <PATH_TO_BUILT_APP>/iosApp.app
   xcrun simctl launch <SIMULATOR_UDID> dev.vimivo.ios
   ```

4. Capture a simulator screenshot:
   ```bash
   xcrun simctl io <SIMULATOR_UDID> screenshot screenshot.png
   ```

---

## 5. Quality Gate

All code must pass the standard quality gate before commits:
```bash
./scripts/verify_all.sh
```

When changing iOS build files, verify compilation directly with:
```bash
./gradlew :shared:linkDebugFrameworkIosSimulatorArm64
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -destination 'platform=iOS Simulator,name=iPhone 17' build
```
