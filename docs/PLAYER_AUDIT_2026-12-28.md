# Vimivo player audit ও delivery plan

[পরবর্তী বাস্তবায়ন ও VLC তুলনা](PLAYER_IMPLEMENTATION_2026-12-28.md)

২৮ ডিসেম্বর ২০২৬ · commit `3961b1d` · Android, iPhone, macOS, Windows ও Linux

**সিদ্ধান্ত** — প্রথমে queue recovery, playback প্রমাণ ও সঠিক diagnostics। তারপর memory, frame delivery ও input latency। বর্তমান প্রমাণ দিয়ে পাঁচ platform-এ সমান মান বা প্রতিযোগীদের চেয়ে ভালো performance দাবি করা যাবে না। এই audit-এ app code বদলানো হয়নি।

প্রমাণের ধরন আলাদা রাখা হয়েছে। **পরীক্ষা** এই host-এ চালানো, **কোড** নির্দিষ্ট implementation দেখা, **আগের মাপ** repository-তে সংরক্ষিত ফল, **ঝুঁকি** বাস্তব device-এ পুনরুৎপাদন বাকি। P0 পরবর্তী public candidate-এর আগে, P1 পরবর্তী performance ও usability milestone, P2 যাচাইসাপেক্ষ উন্নতি।

## ১ · ব্যবহারকারীকে সরাসরি প্রভাবিত করে এমন সমস্যা

| অগ্রাধিকার | প্রমাণ ও প্রভাব | কাজ ও পাশের শর্ত |
|---|---|---|
| P0 · queue recovery | **পরীক্ষা + কোড** [Rust DB](../crates/vimivo-core/src/db.rs#L932) এবং [FFI](../crates/vimivo-ffi/src/lib.rs#L498) দুইটি পৃথক upsert চালায়। [iOS wrapper](../iosApp/iosApp/Storage/IOSDatabase.swift#L146) atomic দাবি করে। একই schema ও SQL-এ দ্বিতীয় write ব্যর্থ হলে নতুন C,D এবং পুরোনো index 1 পাওয়া গেছে। C-এর জায়গায় D resume হতে পারে। | এক transaction-এ দুই key লিখুন। পুরোনো database পড়া বজায় রাখুন। দ্বিতীয় write ব্যর্থ হলে reopen করে A,B/1, সফল হলে C,D/0 প্রত্যাশিত। empty, duplicate, shuffle ও out-of-range regression test দিন। |
| P0 · decoder তথ্য | **কোড** Android [Media3PlayerEngine.kt](../androidApp/src/main/kotlin/dev/vimivo/platform/android/playback/Media3PlayerEngine.kt) 261–287-এ hardware=true, dropped/total frames, drift এবং cache=0 স্থির। codec string decoder-এর পরিচয় দেয় না। UI-তে এ snapshot দেখানো হয় কিনা নিশ্চিত হয়নি। | প্রকৃত decoder name ও counters নিন। অনুপস্থিত মান unknown রাখুন। audio-only, software, hardware ও ইচ্ছাকৃত frame drop-এ test করুন। |
| P0 · video verification | **কোড** [Main.kt](../desktopApp/src/desktopMain/kotlin/dev/vimivo/desktop/Main.kt#L647) playing + position > 0-কে firstFrame বলে। অডিও clock এগোলেও পর্দা কালো থাকতে পারে। [মাপার script](../scripts/measure_desktop_resources.py#L32) শুরুতে marker দেখে, শেষ পর্যন্ত progress পরীক্ষা করে না। | audio start, first presented video frame ও time-to-interactive আলাদা রাখুন। black-screen fixture, pause, EOF ও stall হলে benchmark বাতিল করুন। প্রতিটি OS-এ packaged smoke চালান। |
| P1 · seek preview | **কোড + ঝুঁকি** [AdvancedVideoPlayer.kt](../androidApp/src/main/kotlin/dev/vimivo/platform/android/library/ui/AdvancedVideoPlayer.kt) 254–255, 300–302, 533-এ preview কেবল সময় দিয়ে চালিত। সময় 0 হলে আগের bitmap সরায় না। একই composition-এ file বদলালে পুরোনো preview থাকার সম্ভাবনা আছে। | URI + সময় দিয়ে request চিহ্নিত করুন, zero/cancel/file switch-এ clear করুন। A থেকে B-তে একই timestamp, একেবারে শুরুতে drag ও দ্রুত reverse করে দেখুন। |
| P1 · বড় network folder | **কোড** [AndroidNetworkSourceRepository.kt](../androidApp/src/main/kotlin/dev/vimivo/platform/android/network/AndroidNetworkSourceRepository.kt) 179–211 পুরো WebDAV response readBytes করে, তারপর entries ধরে sort করে। বড় listing-এ raw XML ও model একসঙ্গে থাকে। | streaming parse, bytes ও entry সীমা, cancel ও ছোট folder বাছার বার্তা দিন। অনুমোদিত local fixture-এ বড়/বিচ্ছিন্ন/ভাঙা response দিয়ে memory ও recovery পরীক্ষা করুন। |

### Queue ব্যর্থতার পুনরাবৃত্তি

SQLite in-memory autocommit mode-এ db.rs-এর settings table ও set_setting SQL ব্যবহার করা হয়েছে। প্রথমে queue_ids = A ও B newline দিয়ে যুক্ত, queue_index = 1। তারপর নিচের trigger বসিয়ে C ও D এবং index 0 একই ক্রমে লিখলে দ্বিতীয় statement abort হয়। এটি SQL স্তরের পরীক্ষা। ফোনে process kill করা হয়নি।

```sql
CREATE TRIGGER fail BEFORE INSERT ON settings
WHEN NEW.key='queue_index'
BEGIN SELECT RAISE(ABORT,'injected failure'); END;
```

## ২ · RAM, CPU, GPU ও battery

[আগের পরীক্ষার বিস্তারিত](FIVE_PLATFORM_PERFORMANCE.md) থেকে নিচের মাপ নেওয়া হয়েছে। এগুলো এই commit-এর নতুন baseline নয়। CPU-তে একটি core = 100%। RSS, Android PSS ও GPU allocation আলাদাভাবে মাপতে হবে।

| পুরোনো পরিস্থিতি | Vimivo | একই নথিতে VLC | কী বোঝা যায় |
|---|---|---|---|
| M4 macOS idle | 1.5% · 273 MiB | 0% · 129 MiB | first library load, JVM ও native footprint আলাদা করে দেখুন |
| M4 MP3 | 15.3% · 240 MiB | 3% · 97 MiB | ১০ সেকেন্ডের fixture দিয়ে ৬+১০ সেকেন্ডের মাপ নিলে EOF পড়তে পারে। পুনরায় পরীক্ষা জরুরি |
| M4 1080p H.264 | 38.6% · 325 MiB | 9.3% · 128 MiB | copy-back ও redraw আগে profile করুন |
| Android API 26 emulator 1080p | 62.6% · 129 MiB | 5.5% · 189 MiB | অন্য Vimivo run-এ 28.4%। debug, codec service ও emulator ভিন্নতার কারণে ফোনে এই অনুপাত প্রয়োগ করা যাবে না |

**Android** — [Media3PlayerEngine.kt](../androidApp/src/main/kotlin/dev/vimivo/platform/android/playback/Media3PlayerEngine.kt) 96–103, 398–408 ও [PlaybackViewModel.kt](../androidApp/src/main/kotlin/dev/vimivo/platform/android/playback/PlaybackViewModel.kt) 143–165 দুটো 250 ms update path আছে। paused অবস্থায় থামার ব্যবস্থা আছে। [NowPlayingScreen.kt](../androidApp/src/main/kotlin/dev/vimivo/platform/android/library/ui/NowPlayingScreen.kt) 141 এবং [AdvancedVideoPlayer.kt](../androidApp/src/main/kotlin/dev/vimivo/platform/android/library/ui/AdvancedVideoPlayer.kt) 226 পুরো state নেয়। একসঙ্গে কোনগুলো সক্রিয় তা trace করে timeline ও lyric index-এর subscriber ছোট করুন। lifecycle থামলে visual update বন্ধ রাখুন, background audio/service চালু রাখুন। Perfetto ও recomposition count দিয়ে আগে-পরে যাচাই করুন।

[AndroidThumbnailRepository.kt](../androidApp/src/main/kotlin/dev/vimivo/platform/android/library/AndroidThumbnailRepository.kt) 28–39, 120–148-এ 16 MiB cache আছে। API 26 ও scaled decode ব্যর্থ হলে পুরো frame নিয়ে পরে scale করে। 3840×2160×4 bytes হলে এক frame প্রায় 31.6 MiB, এটি সম্ভাব্য allocation। cache cap দিয়ে transient peak বাঁধা যায় না। একই URI ও second-এর কাজ একবার করুন, একসঙ্গে সীমিত decode, সর্বশেষ seek-কে অগ্রাধিকার ও memory pressure-এ eviction দিন। 4K scrub ১০০ বার করে native heap-ও মাপুন।

**iPhone** — MusicView.swift 320, HomeView.swift 250, VideoView.swift 741, PlaylistView.swift 222 ও AppRouter.swift 23–52 পুরো library নেয়। AVPlayerPlaybackEngine.swift 175–181, 589–598-এ next/previous-এর সঙ্গেও সব ID কপি ও save হয়। 480–522-এর main queue observer থেকে checkpoint synchronous DB call-এ পৌঁছায়। বড় library ও ধীর storage-এ hitch হওয়ার ঝুঁকি আছে। id lookup, paged query, index-only update ও serial background writer ব্যবহার করুন। track বদল, interruption ও termination-এ শেষ valid position হারানো যাবে না। [পুরোনো JDBC benchmark](LARGE_LIBRARY_BENCHMARKS.md)-এর ৫০ হাজারে 33 ms search SwiftUI render বা FFI খরচ মাপে না।

**macOS GPU** — [MpvPlayerEngine.kt](../desktopApp/src/desktopMain/kotlin/dev/vimivo/desktop/playback/MpvPlayerEngine.kt) 578–585-এ videotoolbox-copy বেছে নেওয়া হয়েছে। আগের পরীক্ষায় direct decode-এ CPU 41.5% থেকে 33.5%, RSS 334 থেকে 291 MiB হয়েছিল, snapshot ব্যর্থ হয়েছিল। সরাসরি default বদলালে regression হতে পারে। snapshot-এর সময় আলাদা frame conversion, filter ও HDR fallback যাচাই করে তবেই direct path দিন। Instruments দিয়ে texture upload, frame presentation, GPU busy time ও energy নিন। CPU দেখে GPU usage অনুমান করা হয়নি।

**Windows ও Linux** — একই Compose UI হলেও D3D11VA, VAAPI, software fallback ও compositor আলাদা। Windows-এ ETW/GPUView, Linux-এ perf ও সংশ্লিষ্ট GPU counter দিয়ে decode, copy, present আলাদা করুন। X11, Wayland/XWayland, integrated ও discrete GPU, monitor বদল, sleep/wake এবং HiDPI অন্তর্ভুক্ত করুন। Windows SMTC ও Linux MPRIS-এ headset play/pause, next এবং metadata যাচাই করুন।

## ৩ · UI, UX, animation ও আন্তর্জাতিক ব্যবহার

- **প্রথমে playback controls**। [সংরক্ষিত 760×560 screenshot](evidence/V1/player-ui/08-panel-narrow.png)-এ Sync panel প্রায় অর্ধেক ছবি ঢাকে। ছোট window-তে subtitle দেখেই delay মেলানো কঠিন হতে পারে। compact floating delay controls, reset, keyboard step এবং dismiss করে আগের focus ফেরানো পরীক্ষা করুন। এটি পুরোনো capture থেকে পর্যবেক্ষণ। বর্তমান build-এ সব theme-এর visual inspection হয়নি।
- **ভাষা**। Android [NowPlayingScreen.kt](../androidApp/src/main/kotlin/dev/vimivo/platform/android/library/ui/NowPlayingScreen.kt) 448–450, 530–548-এ lyrics, speed ও bookmark ইংরেজিতে লেখা। [PlayerWidgets.kt](../androidApp/src/main/kotlin/dev/vimivo/platform/android/library/ui/PlayerWidgets.kt) 211, 283-এ seekbar ও time toggle-এর accessible নামও ইংরেজিতে। desktop visualizer-এ একই সমস্যা। বাংলা resources থাকলেও ভাষা মিশতে পারে। English/Bangla-তে UI ও screen-reader text সম্পূর্ণ করুন। তারপর pseudo-localization, RTL, দীর্ঘ title, ২০০% text এবং mixed-script subtitle যাচাই করুন।
- **Visualizer**। [DesktopAudioVisualizer.kt](../desktopApp/src/desktopMain/kotlin/dev/vimivo/desktop/player/ui/DesktopAudioVisualizer.kt#L54)-এ spectrum ও waveform clock ও sine দিয়ে আঁকা হয়। আসল audio sample নেওয়া হয় না। দুটো 28 dp button-এ নির্বাচিত mode মূলত রং দিয়ে বোঝায়। আলংকারিক হলে নাম স্পষ্ট করুন, প্রকৃত বিশ্লেষণ চাইলে local PCM ব্যবহার করুন। selection semantics ও focus ring দিন। silence, pause, background ও minimized অবস্থায় redraw যাচাই করুন। প্রতি draw-তে brush/path allocation profile করে cache করুন।
- **Motion**। desktop visualizer pause ও reduced motion মানে, iOS VideoPlayerView.swift 100–101 ও 273-এও motion guard আছে। Android lyrics scroll-এ reduced-motion branch আছে। এগুলো রাখুন। seek, queue reorder, panel open/close, rotation ও fullscreen চলাকালে উল্টো input দিলে animation যেন শেষ input মেনে চলে। hidden controls focus পাবে না। screen reader সক্রিয় থাকলে auto-hide পরীক্ষা করুন।
- **আবিষ্কারযোগ্যতা**। swipe-only কাজের button বিকল্প, keyboard-only seek ও subtitle offset, প্রথমবার permission decline-এর পর file picker, missing media-তে relink/skip, network drop-এ resume/retry দিন অথবা বিদ্যমান পথ পরীক্ষা করুন। dark/light/AMOLED, উচ্চ contrast, এক হাতে portrait ও landscape-এ play, seek, audio track, subtitle এবং queue পুনরুদ্ধার পাঁচটি কাজ দিয়ে usability test নিন।

## ৪ · Feature ও platform যাচাই

[পুরোনো matrix](FEATURE_MATRIX.md)-এ iOS sleep timer ও gapless অনুপস্থিত দেখালেও বর্তমান [iOS engine](../iosApp/iosApp/Playback/AVPlayerPlaybackEngine.swift#L22)-এ SleepTimerModel ও AVQueuePlayer আছে। [VLC gap register](VLC_FEATURE_GAP.md)-এও পুরোনো বর্ণনার পাশে পরের পরিবর্তন রাখা। প্রতিটি feature-এর জন্য source, automated test, device/build, ফল, তারিখ ও fallback একসঙ্গে লিখুন। অযথা একই feature পুনরায় তৈরি এড়ান।

| ক্ষেত্র | পরবর্তী যাচাই ও fallback |
|---|---|
| Audio | আসল local PCM/FLAC দিয়ে gapless boundary রেকর্ড করুন। silence, duplicate বা কাটা sample মাপুন। EQ, ReplayGain, speed/pitch, channel mapping, A–B, lyrics sync, sleep timer, shuffle restore আলাদা test। unsupported effect হলে কারণ ও neutral playback রাখুন। |
| Video | H.264, HEVC 10-bit, AV1, HDR10/HLG, 24/30/60 fps, portrait, interlaced, VFR, corrupt ও multi-audio fixture। hardware ব্যর্থ হলে একবার software fallback, seek ও track সংরক্ষণ। unsupported HDR-তে SDR output পরীক্ষা করুন। |
| Subtitles | embedded/external SRT, VTT, ASS, বাংলা যুক্তাক্ষর, RTL, overlapping cue, offset, font scaling, safe area, PiP ও snapshot। styling সীমিত হলে plain text বিকল্প জানান। |
| Android | API 26 low-memory এবং আধুনিক physical phone, Media3 ও libmpv আলাদা। background, notification, Android Auto যেখানে সমর্থিত, wired/Bluetooth unplug, call, PiP, rotation, scoped permissions ও TalkBack। |
| iPhone | iOS 16 এবং সাম্প্রতিক physical iPhone-এ AVFoundation ও উপলব্ধ fallback, route change, lock screen, interruption, Files re-open, PiP, VoiceOver ও thermal throttling। |
| Desktop | বর্তমান Compose release-এ macOS arm64/Intel, Windows ও Linux প্রত্যেকটির install, open-with, shortcuts, fullscreen, native media keys, subtitle snapshot, crash recovery ও upgrade। native migration-এ একই suite এবং পুরোনো DB migration পাস হওয়া চাই। |
| Library ও privacy | 1k/10k/50k item-এ cold scan, incremental rescan, duplicate, removed drive, backup/restore, offline launch। user-authorized SMB/WebDAV/RTSP/HLS-এ timeout, cancel, reconnect। log ও exported diagnostics-এ token, URL credential ও ব্যক্তিগত file path বাদ দিন। কোনো telemetry দরকার নেই। |

## ৫ · বাস্তবায়নের ক্রম

সময়ের হিসাব আনুমানিক। একজন core/desktop, একজন mobile engineer এবং ভাগ করা QA ধরে milestone সাজানো হয়েছে। device ও CI পাওয়া সাপেক্ষে সময় বদলাবে।

| ধাপ | মালিক ও সময় | কাজ শেষ হওয়ার প্রমাণ |
|---|---|---|
| ১ | Core + QA · সপ্তাহ ১ | queue transaction ও fault test, Media3 unknown/counter, presented-frame probe, একই pinned libmpv দিয়ে clean build, smoke 9/9। |
| ২ | Mobile + desktop · সপ্তাহ ২ | একই fixture ও script-এ পাঁচ platform baseline। Android scrub, WebDAV limit, iOS paging ও queue writes। আগে-পরে trace এবং failure recovery। |
| ৩ | Playback + QA · সপ্তাহ ৩–৪ | audio redraw, decoder copy, lifecycle, hardware fallback ও A/V sync। direct decode কেবল snapshot, HDR, filters ও sleep/wake পাস করলে চালু। |
| ৪ | UI + accessibility · সপ্তাহ ৫–৬ | বাংলা/English, compact sync, keyboard ও screen reader, reduced motion, error recovery। পাঁচটি প্রধান কাজ ব্যবহারকারী সাহায্য ছাড়া শেষ করতে পারেন। |
| ৫ | QA + release · সপ্তাহ ৭–৮ | real-media soak, device matrix, migration, signed package ও installed smoke। unresolved সীমাবদ্ধতা ও platform fallback প্রকাশ করুন। এরপর ব্যবহারকারীর প্রয়োজন অনুযায়ী নতুন effects বা advanced library feature। |

### প্রস্তাবিত performance লক্ষ্য

এগুলো ভবিষ্যৎ engineering target। প্রথম নির্ভরযোগ্য baseline-এর পর device tier অনুযায়ী সমন্বয় করুন।

1. একই release build, screen scale, brightness, volume, codec, output route ও decoder দিয়ে অন্তত পাঁচটি paired run। প্রথম ৩০ সেকেন্ড warm-up, পরের ৫ মিনিট steady-state। idle, background audio, foreground audio, 1080p ও 4K আলাদা। CPU median/p95, RSS/PSS peak, native/GPU memory, presented/dropped frames, energy ও thermal state local CSV-তে রাখুন।
2. স্থানীয় 1080p reference clip-এ p95 first visible frame ≤ ১.৫ সেকেন্ড, seek থেকে দৃশ্যমান পরিবর্তন ≤ ২৫০ ms, steady drop < ০.১%, absolute A/V drift p95 ≤ ৫০ ms। অন্তত ৩০ startup ও ১০০ seek মাপুন। unsupported hardware আলাদা দেখান।
3. UI frame budget 60 Hz-এ 16.7 ms, 120 Hz-এ 8.3 ms। missed deadline < ১%। idle ও paused অবস্থায় visualizer redraw শূন্য। ৫০ হাজার item-এ search থেকে প্রথম ফল p95 ≤ ২০০ ms।
4. আগে সবচেয়ে ব্যয়বহুল path-এ CPU ২০% কমানোর লক্ষ্য নিন। একই test-এ energy, frame loss বা memory খারাপ হলে পরিবর্তন স্থগিত রাখুন। ১০০ বার open/close ও দুই ঘণ্টা playback শেষে একই idle state-এ ফিরিয়ে retained memory, file descriptor, decoder ও thread trend দেখুন। পাঁচটি sustained run-এ একটানা বৃদ্ধি হলে leak তদন্ত করুন। শুধু peak RSS দেখে leak বলবেন না।
5. Release-এর আগে প্রত্যেক OS-এ zero unresolved P0, queue recovery pass, packaged playback smoke, upgrade ও rollback evidence এবং পরিচিত সীমাবদ্ধতার তালিকা চাই। নতুন feature-এর আগে playback, resume, seek ও accessibility regression সামলান।

## ৬ · এই audit-এ চালানো পরীক্ষা

Host Apple M4, 16 GiB, Darwin arm64, Java 17। working tree-তে একমাত্র deliverable এই report।

| পরীক্ষা | ফল | সীমা |
|---|---|---|
| Rust vimivo-core | 72/72 pass | cargo test --locked --offline -j 2 -p vimivo-core, test debug symbols ও incremental বন্ধ। ডিস্কে 400 MiB-এর কম অবশিষ্ট থাকায় প্রথম unified run Rust workspace compile চলাকালে থামানো হয়েছে। পুরো workspace যাচাই অসম্পূর্ণ। |
| Gradle | module detekt, shared desktopTest, Android testDebugUnitTest ও desktop compile UP-TO-DATE | বিদ্যমান XML-এ shared 337 ও Android 63 green। নতুন করে এগুলো চালানো হয়নি। |
| Compose desktop | প্রথমে 440-এর 11 fail। pinned libmpv দিয়ে পুনরায় 440 pass, 0 skipped | Homebrew libmpv-এর libplacebo.360.dylib অনুপস্থিত। metadata ও long-session suite প্রথমে ব্যর্থ। [LongSessionStabilityTest](../desktopApp/src/desktopTest/kotlin/dev/vimivo/desktop/reliability/LongSessionStabilityTest.kt#L29)-এর একটি test 1 KiB কৃত্রিম MP3 ও 25 iteration ব্যবহার করে। বাস্তব দীর্ঘ playback আলাদা করে প্রয়োজন। |
| macOS window smoke | সংশোধিত অস্থায়ী launch-এ 9/9 pass | MP4, MKV, MP3, FLAC, fullscreen enter/exit, resize, subtitle snapshot, always-on-top। প্রথম দুই প্রচেষ্টায় Cocoa bridge Homebrew library-তে যুক্ত ছিল। অস্থায়ী bridge copy-কে একই local LGPL libmpv-তে পুনঃসংযোগ করে ad-hoc sign ও Gradle classpath থেকে চালানো হয়েছে। packaged app বা installer যাচাই হয়নি। |
| Docs | validator 111 relative link pass, পরিশিষ্ট যোগের আগে | চূড়ান্ত report-এর link আলাদাভাবে পরীক্ষা করা হয়েছে। |

পুনরায় desktop build-এর জন্য [Gradle configuration](../desktopApp/build.gradle.kts#L12) অনুযায়ী VIMIVO_MPV_PREFIX-এ pinned macOS package root এবং VIMIVO_TEST_MPV_DIR-এ তার lib directory দিন। runtime ও native bridge উভয়টিতে একই library নিশ্চিত করুন। local setup ব্যর্থ হওয়া দিয়ে distributed build ভাঙা প্রমাণিত হয় না।

**অসম্পূর্ণ যাচাই** — adb-তে device সংযুক্ত ছিল না। Android instrumentation ও assembleDebug, iOS simulator/Xcode, physical iPhone, Windows/Linux runtime, packaging, সরাসরি GPU counter, power draw, leak soak ও screen-reader walkthrough হয়নি। iOS-এর জন্য ios.yml এবং Windows/Linux-এর জন্য সংশ্লিষ্ট CI-তে build ও installed playback পরীক্ষা বাকি। এ audit-এ নতুন VLC benchmark চালানো হয়নি।

### macOS development process-এর প্রাথমিক মাপ

[Resource script](../scripts/measure_desktop_resources.py) অনুযায়ী নতুন isolated library ও muted playback। checked-in MP3-এর audio stream পুনরাবৃত্তি করে 40.09 সেকেন্ড এবং MP4 stream copy করে 35.14 সেকেন্ড H.264 1920×1080 30 fps + AAC। প্রথম fixed 12 s warm-up-এ video marker পাওয়া যায়নি। আলাদা installed app-ও 6 s-এ idle marker পায়নি। পুনরায় development JVM-এ script-এর অস্থায়ী কপি marker-এর জন্য সর্বোচ্চ 45 s অপেক্ষা করে, তারপর 3 s warm-up ও 10টি এক-সেকেন্ডের process sample নেয়। marker কেবল playback clock-এর প্রমাণ।

| অবস্থা | launch থেকে marker | CPU median / peak | RSS median / peak |
|---|---|---|---|
| Idle | window 5.495 s | 0.0% / 1.0% | 66 / 79 MiB |
| MP3 | playing 7.187 s | 14.8% / 33.6% | 142 / 222 MiB |
| H.264 1080p | playing 11.552 s | 56.1% / 96.5% | 211 / 255 MiB |

**ব্যাখ্যা** — ওই সময়ে host-এর swap ব্যবহার প্রায় 13 GiB এবং এক মিনিটের load average প্রায় 24 ছিল। এটি একটি চাপযুক্ত development run। RSS থেকে swapped-out memory বাদ যায়। idle 66 MiB দেখে memory কমেছে বলা যাবে না। আগের fixed run-এ MP3 median 20.5% ও 159 MiB ছিল। 1080p playback এবং startup আগে profile করুন। শান্ত host-এ release package দিয়ে একই কাজ পুনরায় মেপে তবেই regression বা উন্নতির সিদ্ধান্ত নিন।
