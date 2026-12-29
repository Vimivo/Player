# Android video controls review · 29 December 2026

[MX Player’s Android listing](https://play.google.com/store/apps/details?id=com.mxtech.videoplayer.ad) describes pinch zoom, subtitle gestures and hardware decoding. This comparison uses published features and a Vimivo emulator walkthrough. MX Player was not installed or timed. The arrangement below is a Vimivo design decision.

| Task | Android change or finding | Remaining coverage |
| --- | --- | --- |
| Watch while adjusting playback | The center stays clear. Transport sits under the timeline. Single files omit unavailable queue buttons. | Verify tablets, large fonts and TalkBack on hardware. |
| Seek | Tap or release to commit. No thumbnail. Paused demo moved from 81.427 s to 71.427 s and back with the ten-second controls. Dragging landed at 31.474 s. | This measures position, not latency. |
| Change tracks or orientation | Rotation and available subtitles are in the header. Audio appears for multiple tracks. Speed moves to the header on wide screens. | Multi-track and external caption selection need an end-to-end pass. |
| Control the picture | Pinch zoom, horizontal seek, brightness and volume swipes already exist. Lock and aspect remain in reach. | Independent pan and direct subtitle gestures still need evaluation. Subtitle appearance and delay use the settings panel when supported. |
| Open a local file | A denied MediaStore metadata query can indicate an expired temporary grant. Offer the system picker to reselect the item. | Later decoder errors can have other causes. |
| Platform coverage | Android video overlay only. iPhone retains its SwiftUI video controls, playback gestures and subtitle settings. | The new Android layout has not been ported to iPhone. Audio-only screens and library navigation were outside this pass. |

The emulator used a 720 × 1440 API 37 display and a repeated local test pattern. Validate the same interactions on a real phone with bright and dark footage before drawing performance or usability conclusions.

## Follow-up on responsive controls and branding

The latest Android player allows two-finger panning while zoomed. Pinching or dragging with two fingers starting in the lower 28% adjusts selected subtitles when the playback engine supports caption appearance. Changes use the same bounds as the settings sliders and save on release. Elsewhere, two fingers zoom and pan the picture. The aspect control also resets the transform. The next section covers line navigation for external captions. Real multi-touch needs phone verification.

On narrow screens the audio selector remains accessible from Video options when multiple audio tracks exist. On larger screens it has a header shortcut. Speed and play use tinted gradients. No live blur was added to the video surface. At large type sizes or in compact windows, content reserves the space above bottom navigation. Tab labels yield to named icons when the measured strings cannot fit.

The transparent mark in `assets/logo.png` is the source for `python3 scripts/generate_app_icons.py` on macOS with a JDK. It generates the opaque store icon, adaptive foreground, round fallback, packaged macOS ICNS, Windows ICO and Linux hicolor icons. Android themed icons use a separate single-color vector. Windows and Linux packages still require their respective build hosts. iPhone retains its native video overlay and subtitle settings. The gesture changes apply to Android.

## Subtitle navigation and video bookmarks

MX Player lists subtitle scrolling, movement and resizing. Vimivo now offers Previous line and Next line in the subtitle panel for a selected external SRT or WebVTT file matched by a unique candidate label. Timestamp indexing uses the Rust parser on demand off the main thread, with a 1,048,576-character limit. Only one timestamp index is cached. Embedded tracks, ambiguous matches and ASS/SSA have no line navigation. On engines with caption styling, a two-finger horizontal swipe originating in the lower 28% changes lines. Pinches and vertical drags retain their separate controls.

In the Android emulator, a paused local SRT demo moved from 4.445 s to 15 s and back to 1 s using the buttons. Direction, delay, gesture separation and limits have JVM tests. A real phone is still required for two-finger usability testing.

Video options now opens Bookmarks & repeat, including save, seek, rename, delete, loop and A–B repeat. The Android library uses the existing bookmark repository. Temporary files opened via ACTION_VIEW have no library foreign key. Their marks stay in memory until switching items or ending the session. The sheet shows this limitation. The emulator displayed a new 0:01 bookmark for an externally opened MP4. Persistence after reopening a library item was not tested here. The iPhone counterpart retains its existing controls and subtitle settings without this new Android sheet.
