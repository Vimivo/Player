# Vimivo store preparation

These files are drafts for review. Nothing here uploads, signs, publishes or opens a developer account. This folder supersedes the Android and Windows marketing copy in the older store listing draft. Do not use predicted age ratings or claims of universal format support.

## Play

Use the first paragraph of each listing as title, the second as short description and the remaining paragraphs as the full description. The master art is the existing Vimivo mark. The original illustrated lake is a demo media cover. It is not bundled with the app. Android photos of playback use local synthetic noise and a still picture video, so they demonstrate controls rather than concert audio or moving video performance.

- Follow [Google Play graphic guidelines](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en). Review phone screenshots against the release build and check localized copy in the console.
- The debug APK has an application ID suffix and is only for testing. Build the [Android App Bundle](https://developer.android.com/guide/app-bundle) with the intended production ID, increasing version code and private upload credentials. Confirm the pinned native package, license notices and [16 KB compatibility](https://developer.android.com/guide/practices/page-sizes) on the actual delivered splits.
- Verify public support and privacy URLs, declared media permissions, account testing eligibility, content rating questionnaire, target audience, Data safety, ads declaration, background playback and app access. Review console warnings and test internal delivery before requesting production.

## Windows

This repository’s Windows workflow builds MSI and EXE. Follow the [MSI/EXE listing requirements](https://learn.microsoft.com/en-us/windows/apps/publish/publish-your-app/msi/screenshots-and-images) and [installer rules](https://learn.microsoft.com/en-us/windows/apps/publish/publish-your-app/msi/app-package-requirements). Use the square box art and portrait poster. The small square tile is an alternate asset. Confirm upload slots and the reserved product name in Partner Center.

Run the packaged Windows app with the demo library. In Windows PowerShell, run `./source/capture-windows.ps1 -Scene library` from this folder, then repeat in audio, video, queue and settings views with the corresponding scene argument. Inspect all PNGs at actual size, especially GPU video surfaces. Replace blank captures with the Windows Snipping Tool. Keep notifications, unrelated windows, private paths and personal media out of frame. No Windows images can be approved until the Windows build is run.

Check signature chains on the installer and included PE binaries, install silently, test first launch, playback, update and uninstall on clean Windows machines. Keep a versioned immutable HTTPS installer URL. Verify app identity, publisher, privacy URL and licensing before certification.

## Reproduce artwork

From the repository root run `node docs/store/source/render.mjs` with Node 20+, local Chrome and FFmpeg. Override CHROME for other installations. Source PNGs are unmodified emulator captures. Replace them with like-named screenshots of the final release before the last render. The render overwrites derived artwork. Run `node docs/store/source/check.mjs --art-only` to validate artwork dimensions and listing lengths. Omit the flag to require Windows capture evidence too. These checks cannot certify usability, accessibility, metadata accuracy or rights.

## Android implementation notes

Media3’s existing DSP processor measures a bounded sample of decoded 16-bit or float PCM when the Now Playing meter has subscribers. It uses absolute reads and publishes only a scalar peak. The lifecycle-aware UI samples at 80 ms intervals and keeps 40 values. No microphone permission, audio recording, database schema, network access or new dependency is required. The graph shows recent amplitude, not frequency or calibrated output loudness. Playback buffering can offset the meter from the audible output. No live meter is promised on libmpv or paths bypassing the processor. Reduced motion, a paused player and lyrics view disable the meter.

Listen as audio disables video decoding on the supported engine. Returning to video enables the track again. Extract audio is a different command. It remuxes the first compatible audio track without changing codecs. Output stays inside Vimivo’s app-specific extracted_audio directory and is indexed in Music. This is not an export to the public Music folder. Unsupported media can fail. Choose a public export destination before promising independent file backups. Duplicate output names receive a suffix.

The Windows Compose implementation currently animates the spectrum and wave views from a clock. They are decorative. Actual signal sampling on Windows and iPhone has not been verified. The closest existing alternatives are artwork and playback controls. Windows requires separate validation of installer, decoder, audio device handling and album art. These Android changes do not establish cross-platform parity.
