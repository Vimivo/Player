# Vimivo · Audit-এর পরের বাস্তবায়ন ও ফলাফল

[মূল audit](PLAYER_AUDIT_2026-12-28.md) commit `3961b1d`-এর অবস্থা বর্ণনা করে। এই নথি পরের working tree-র পরিবর্তন দেখায়।

[Native desktop preview, VLC comparison and soak evidence](NATIVE_PREVIEW.md)

**সর্বশেষ ফল** — [শেষ Mac package-এর 1080p তুলনা](#শেষ-mac-package-এর-1080p-তুলনা) ও [পরিবর্তনের পর যাচাই](#পরিবর্তনের-পর-যাচাই) নিচে আছে।

## স্থায়িত্ব ও পরিমাপ

- SQLite-এ queue ID ও index একই transaction-এ commit হয়। দ্বিতীয় write abort হলে আগের দুই মানই থাকে। একই মান হলে database update এড়ানো হয়। [SQLite transaction](https://www.sqlite.org/lang_transaction.html)।
- iOS পরীক্ষায় 40 ms থেকে 40,000 ms হয়ে যাওয়ার bug পাওয়া যায়। [Rust schema 8](DATABASE_ARCHITECTURE.md) নতুন timestamp-এর exact milliseconds রাখে। পুরোনো data অক্ষত থাকে। হারানো sub-second precision পুরোনো row থেকে উদ্ধার করা যায় না।
- Media3-এর [decoder events](https://developer.android.com/reference/androidx/media3/exoplayer/analytics/AnalyticsListener) ও [buffer counters](https://developer.android.com/reference/androidx/media3/exoplayer/DecoderCounters) থেকে snapshot তৈরি হয়। Total হিসেবে rendered + dropped buffer গণনা করা হয়েছে। Decoder reset হলে count-ও reset হতে পারে। API 26–28-এ নিশ্চিত hardware flag পাওয়া না গেলে unknown। অনুপস্থিত drift ও cache আর 0 ধরে দেখানো হয় না।
- Desktop startup-এ window, Compose frame callback, advancing audio clock ও video presentation আলাদা। Benchmark প্রথমে দৃশ্যমান pixel এবং যেখানে পাওয়া যায় renderer count দেখে। প্রতি sample-এ clock বা renderer থেমে থাকলে run বাতিল করে। এটি প্রথম audible sound বা পুরোপুরি interactive হওয়ার নির্ভুল external measurement নয়।

## ব্যবহারকারীর জন্য পরিবর্তন

- Android-এ একই ভিডিওর একই second-এর preview-এর জন্য বারবার retriever চালানো কমেছে। 80 ms debounce, একবারে একটি seek decode, media বদল/zero/cancel-এ clear ও UI লুকালে cache eviction আছে। API 26-এ full-resolution fallback-এর transient allocation রয়ে গেছে।
- WebDAV listing stream থেকে parse হয়। 8 MiB XML অথবা 10,000 entry অতিক্রম করলে ছোট folder বাছতে বলে। Cancellation parser-এ পরীক্ষা করা হয়। blocked network read-এর timeout প্রযোজ্য।
- Android player screen-এর timeline আলাদা করে state নেয়। background-এ Compose collection lifecycle অনুযায়ী থামে। Service-এর playback clock এবং ViewModel tick দুটোই রাখা হয়েছে। [Compose performance guidance](https://developer.android.com/develop/ui/compose/performance/bestpractices)।
- iPhone-এ deep link, ছোট playlist ও restored queue-এর জন্য indexed lookup আছে। Queue-র আগে থাকা অনুপস্থিত file বাদ গেলে index সংশোধন হয়। Periodic checkpoint serial writer-এ যায়। Library screens track ID বদল শুনছে, প্রতি position tick-এ তালিকা পুনরায় সাজানোর প্রয়োজন কমেছে। বড় library-র সম্পূর্ণ paging ও Instruments trace বাকি। [SwiftUI performance analysis](https://developer.apple.com/documentation/swiftui/performance-analysis)।
- Desktop-এ playback clock-এর জন্য window chrome ও বন্ধ library-র menu পুনর্গঠন কমানো হয়েছে। চলমান audio-তে transition থেকে দূরে poll 120 থেকে 200 ms। Seek-এর সময় 40 ms আছে। Visualizer-এর gradient ও path reuse হয়, focus না থাকলে animation থামে। বার ও তরঙ্গ আলংকারিক, PCM spectrum নয়। ছোট window-তে Sync panel 380 থেকে 268 dp। Android ও desktop-এর বাছাই করা player label বাংলা ও ইংরেজিতে দেওয়া হয়েছে।
- macOS-এ [mpv hardware decoder](https://mpv.io/manual/stable/#options-hwdec) direct VideoToolbox দিয়ে smoke 8/9। Subtitle snapshot ব্যর্থ হওয়ায় copy-back default রাখা হয়েছে। Direct path চালুর আগে snapshot-এর পাশাপাশি filter, HDR ও sleep/wake যাচাই প্রয়োজন।

## Android package

| Debug APK | MiB | যাচাই |
|---|---:|---|
| Universal | 144.69 | তিন ABI, APK v2 signature |
| arm64-v8a | 68.14 | এক ABI, APK v2 signature |

ARM64-এর DEX ও native library মিলিয়ে 56টি ZIP entry-র CRC দুই APK-তে সমান। 52.9% কম download সমর্থিত ARM64 sideload-এর জন্য। Release APK, Play delivery অথবা VLC-র সঙ্গে app size তুলনা হয়নি। [Build ও comparison চালানোর নিয়ম](DEVELOPMENT.md)।

## কোন architecture রাখছি এবং কেন

- Queue, settings ও migration Rust core-এ। Android-এ Media3, iPhone-এ AVFoundation, অসমর্থিত ফরম্যাটে উপলব্ধ libmpv। Hardware decoder, audio route, surface ও transport controls সংশ্লিষ্ট OS-এ থাকে। নতুন UI framework যোগ করার আগে একই clip চালিয়ে UI বন্ধ, controls দৃশ্যমান ও controls লুকানো অবস্থার profile তুলনা করতে হবে।
- Desktop-এ Compose সংস্করণ চালু রাখা হয়েছে। JVM heap কমিয়ে native decode buffer বা GPU texture কমেছে ধরে নেওয়া যাবে না। আগে একই clip-এ JVM heap, native allocation, renderer ও compositor-এর খরচ আলাদা করতে হবে। পরিকল্পিত SwiftUI macOS ও Rust Windows/Linux shell-এ একই queue, media fixture, installed smoke ও upgrade suite চালিয়ে তারপর পরিবর্তনের সিদ্ধান্ত।
- macOS-এ সক্রিয় video দৃশ্যমান থাকলে display idle sleep আটকানোর জন্য [ProcessInfo activity](https://developer.apple.com/documentation/foundation/processinfo/activityoptions) ব্যবহার করা হয়েছে। Minimize, pause বা window বন্ধ হলে assertion ছেড়ে দেওয়া হয়। আগে clock এগোলেও renderer 677 frame-এ থেমেছিল। সেই sample বাদ গেছে। ঘটনার কারণ হিসেবে sleep নিশ্চিত হয়নি।
- iOS framework-এ dead stripping-এর সময় FFmpeg-এর নিজস্ব avutil_license রাখা হয়েছে। প্রথমবার verifier দুই slice-এ লাইসেন্স তথ্য খুঁজে পায়নি। পুনরায় link করার পর device ও simulator উভয় slice-এ [media verifier](../scripts/build_media/verify.py) পাস করেছে। শুধু mpv API export করা হয়।

## স্থানীয় যাচাই

| পরীক্ষা | ফল |
|---|---|
| Rust core ও FFI | 75টি core test পাস। FFI compile হয়েছে, নিজস্ব unit test নেই |
| Android, shared ও Compose desktop | 65, 337 ও 441 test পাস। Gradle detekt, desktop compile ও Android assembleDebug সফল। Gradle কিছু আগের ফল পুনর্ব্যবহার করেছে |
| macOS development launch | 9/9 smoke পাস। MP4, MKV, MP3, FLAC, fullscreen enter/exit, resize, subtitle snapshot ও always-on-top |
| macOS packaged | createDistributable, codesign --verify --deep --strict এবং [9/9 smoke](evidence/2026-12-28/macos-smoke.txt) পাস। Local ad-hoc app। Signed release installer, notarization ও upgrade বাকি |
| iOS Simulator 26.5 | [93/93 পাস](evidence/2026-12-28/ios-tests.json)। প্রথমে optional framework অনুপস্থিত থাকায় Matroska বাদ গিয়েছিল। Framework বানিয়ে test target-এর SDK search path ঠিক করার পর testMatroskaAdvancesUsingMpv পাস। Swift 6 actor isolation সংক্রান্ত warning এখনও আছে |
| Benchmark checks | [তিনটি test](../scripts/test_measure_desktop_resources.py) পাস। paused, EOF, হারানো progress ও আটকে থাকা frame প্রত্যাখ্যান করে |

## VLC Media Player-এর সঙ্গে একই Mac-এ তুলনা

Apple M4, 16 GiB, VLC 3.0.24 GUI, windowed, volume 0। Repository-র audio ও video stream পুনরাবৃত্তি করে 40.09 s MP3 এবং 35.14 s 1080p30 H.264 + AAC তৈরি করা হয়েছে। প্রতিটি ক্ষেত্রে নতুন process, 6 s warm-up ও 10টি এক সেকেন্ডের sample। CPU-তে 100% একটি core। RSS resident memory। [Development CSV](evidence/2026-12-28/macos-development.csv) ও [iOS framework verification](evidence/2026-12-28/ios-media.json) সংরক্ষিত আছে।

| Development JVM বনাম VLC | Vimivo CPU median | VLC CPU median | Vimivo RSS median | VLC RSS median |
|---|---:|---:|---:|---:|
| Idle | 0.00% | 0.00% | 295.59 MiB | 150.16 MiB |
| MP3 | 10.88% | 3.95% | 330.76 MiB | 170.01 MiB |
| 1080p | 23.30% | 5.97% | 409.18 MiB | 128.69 MiB |

প্রতি ক্ষেত্রে একটি pair, Vimivo আগে। শুরুতে প্রায় 7.4 GiB swap ব্যবহৃত ছিল। দুই window-এর pixel area সমান করে নিয়ন্ত্রণ করা হয়নি। VLC-তে clock যাচাই হয়েছে, প্রতি frame উপস্থাপনের প্রমাণ নেই। Vimivo-তে বাড়তি frame probe চলে। 0.00% মানে sample-এ CPU সময়ের পার্থক্য ধরা পড়েনি। এই run থেকে দীর্ঘমেয়াদি performance, leak, GPU, energy বা উন্নতির শতকরা হার বলা যাবে না।

### Packaged app বনাম VLC

[Packaged CSV](evidence/2026-12-28/macos-packaged.csv) নেওয়ার সময় simulator বন্ধ ও Gradle build শেষ ছিল। Mac-এর swap প্রায় 10.2 GiB। মাপটি extended icon JAR ছোট করার আগে নেওয়া। একই সেটিংসে একটি pair চালানো হয়েছে।

| কাজ | Vimivo CPU median | VLC CPU median | Vimivo RSS median | VLC RSS median |
|---|---:|---:|---:|---:|
| Idle | 0.00% | 0.00% | 263.48 MiB | 30.40 MiB |
| MP3 | 9.82% | 4.43% | 160.74 MiB | 131.17 MiB |
| 1080p | 36.49% | 6.91% | 280.50 MiB | 103.84 MiB |

এই মাপে MP3-তে Vimivo-এর CPU প্রায় 2.2 গুণ ও video-তে প্রায় 5.3 গুণ। VLC-র idle RSS development pair-এর 150.16 MiB থেকে এই pair-এ 30.40 MiB। Memory pressure-এ resident set এতটা বদলানোয় clean host-এ পুনরায় মাপ জরুরি। VideoToolbox-এ copy-back, frame presentation ও UI redraw-এর পৃথক খরচ এখনও মাপা হয়নি।

### Desktop package ছোট করার ফল

`du -sk` দিয়ে একই Mac-এর local .app bundle মাপা হয়েছে। প্রথমে 277,068 KiB (270.57 MiB), পরে 240,252 KiB (234.62 MiB)। **13.3% কম**। একইভাবে installed VLC 150,676 KiB (147.14 MiB)। Download size ও runtime RAM আলাদা বিষয়।

[Icon packager](../desktopApp/scripts/trim_icons.py) extended Material JAR-এর 11,105টি class-এর মধ্যে referenced 75টি রেখেছে। JAR 37,946,773 থেকে 249,401 byte হয়েছে। [দুটি regression test](../desktopApp/scripts/test_trim_icons.py), চূড়ান্ত macOS signature verification ও 9/9 smoke পাস। প্রতিটি screen হাতে পরীক্ষা করা হয়নি। ভবিষ্যতে reflection দিয়ে icon খুঁজলে packager-ও পরিবর্তন করতে হবে। Linux ও Windows bundler-এ একই ধাপ আছে, সেসব platform-এ মাপ বাকি।

## কোন কাজ কোন প্রমাণে শেষ হবে

| ক্রম | দায়িত্ব | পরের পরিবর্তন ও সিদ্ধান্তের শর্ত |
|---|---|---|
| ১ | Desktop ও performance QA | macOS-এ একই window area, decoder, brightness ও output route-এ 5টি paired run। প্রতি run-এ 30 s warm-up, 300 s sample। Idle-এ CPU বাড়বে না। Audio ও video-তে CPU, RSS এবং peak memory দুই app-এর জন্য প্রকাশ করুন। Energy ও GPU counter আলাদা রাখুন। ফল অনিশ্চিত হলে আবার মাপুন। |
| ২ | Desktop playback | Instruments-এ decode, frame copy, texture upload ও presentation আলাদা করুন। Direct VideoToolbox-এ subtitle সহ ও ছাড়া snapshot ঠিক করুন। HDR, filter ও sleep/wake পাস করার পর একই দৃশ্য আবার মাপুন। Audio-তে render বন্ধ থাকা ও controller polling আলাদা করে profile করুন। |
| ৩ | Android ও iOS | Media3 hardware ও software decoder, libmpv fallback, 4K scrub, interruption ও background playback বাস্তব ফোনে চালান। iOS বড় catalog paging ও queue index-only persistence, Android API 26 fallback memory এবং WebDAV cancel যাচাই করুন। 100 বার open/close ও দুই ঘণ্টা soak-এর পর retained memory, thread ও descriptor trend রাখুন। |
| ৪ | UI ও QA | TalkBack, VoiceOver, keyboard, 200% text, RTL, বাংলা subtitle, তিন theme, reduced motion ও rapid input। Permission denial, missing file ও network recovery-সহ [মূল audit-এর feature matrix](PLAYER_AUDIT_2026-12-28.md) প্রতি OS-এ নথিভুক্ত করুন। |
| ৫ | Release | Windows, Linux ও Intel Mac-এ packaged test, Android instrumentation, বাস্তব iPhone, upgrade ও rollback। 30টি cold start-এ local 1080p first visible p95 ≤ 1.5 s, 100টি seek-এ p95 ≤ 250 ms, drop < 0.1%, A/V drift p95 ≤ 50 ms ও UI missed frame < 1% লক্ষ্য। এগুলো প্রস্তাবিত সীমা। |

VLC-কে ছাড়ানোর দাবি করার আগে প্রতিটি supported device tier-এ একই কাজ, একই মানের ছবি ও শব্দ, সমান feature coverage এবং পুনরাবৃত্ত ফল চাই। কোনো একটি platform-এ জয় থেকে অন্যটির ফল ধরে নেওয়া যাবে না।

## পরবর্তী কাজ ও পুনঃপরীক্ষা

উপরের মাপ ও test count প্রথম ধাপের। পরের পরিবর্তন ও ফল এখানে আলাদা দেওয়া হয়েছে।

### iPhone ও Rust

- বড় queue-তে Next, Previous, jump ও gapless transition-এর সময় order অপরিবর্তিত থাকে। সফল save-এর পরে Swift আর সব ID বা MediaItem কপি করে না। Rust-এর [revision ও bounds check](DATABASE_ARCHITECTURE.md) পাস করলে শুধু index বদলায়। পুরোনো queue পড়তে আলাদা migration লাগে না। Missing media বাদ দিয়ে restore-এর পর প্রথম navigation-এ পুরো order একবার সংরক্ষিত হয়।
- আগের দুটি পৃথক SELECT-এর মাঝখানে অন্য connection queue বদলাতে পারত। এখন একই SQL statement দিয়ে ID ও index পড়া হয়। সমান দৈর্ঘ্যের ভিন্ন order, stale index, খালি queue, failed write ও duplicate নিয়ে test আছে।
- [AudioEffects.swift](../iosApp/iosApp/Playback/AudioEffects.swift)-এ tap তৈরির সময় controller-এর অতিরিক্ত retain-এর release ছিল না। এখন creation-এর সময় controller জীবিত থাকে, তারপর TapState reference রাখে এবং finalize-এ state release হয়। Non-interleaved audio processing-এর temporary array প্রতি buffer-এ তৈরির বদলে prepare-এ একবার বরাদ্দ হয়। Effect চালু থাকলে lock ও configuration change-এর খরচ এখনও profile করতে হবে।
- প্রথম 94-test simulator run-এ নতুন queue test পাস হলেও audio boost-এর একটি render নীরব এবং track switch-এর tone ভুল ছিল। ওই দুই test-এ মোট চারটি assertion ব্যর্থ। Test threshold শিথিল করা হয়নি। পরের একটি launch-এ XCTest শুরু হয়নি এবং সেটি থামানো হয়েছে। ওই ব্যর্থতার সঙ্গে retain সমস্যার causal সম্পর্ক প্রমাণিত হয়নি।

### macOS snapshot ও CPU

- Direct VideoToolbox smoke-এর libmpv log-এ swscale hardware pixel format নিতে পারেনি। Snapshot-এর সময় শুধু বর্তমান file-এ videotoolbox-copy চালু করে readable frame ও seek completion-এর অপেক্ষা করা হয়। Timeout 3 s। অন্য file শুরু হলে stale request প্রত্যাখ্যান করা হয়। File শেষ হলে mpv আগের mode ফেরায়। Disk write ও conversion IO dispatcher-এ চলে। Hardware preferred-এ Mac renderer থাকলে direct path পাওয়া যায়। Automatic-এ আগের copy-back আছে।
- [JVM C1 পরীক্ষা](evidence/2026-12-28/macos-c1.csv) icon কমানোর পরের package-এ JAVA_TOOL_OPTIONS=-XX:TieredStopAtLevel=1 দিয়ে এক pair। MP3 CPU 5.95% বনাম VLC 2.97%, video 28.71% বনাম 6.92%। RSS যথাক্রমে 292.62 বনাম 180.09 MiB এবং 369.07 বনাম 184.88 MiB। একই সময়ে default JVM-এর paired control ছিল না। C1 default করা হয়নি। এই মাপ পরের snapshot ও queue পরিবর্তনের আগের।

### পরিবর্তনের পর যাচাই

| পরীক্ষা | ফল |
|---|---|
| Rust | Core 76 pass, FFI compile, Kotlin ও Swift bindings এবং Apple XCFramework পুনর্নির্মাণ |
| Gradle | Detekt, desktop compile ও Android debug assembly সফল। Desktop 443, Android 65 ও shared 337 pass, skipped 0। Cache-এ থাকা task-এর ফল অন্তর্ভুক্ত |
| iPhone simulator | [95/95 pass](evidence/2026-12-28/ios-followup.json)। Audio boost, tone switch, tap controller release, stale queue index ও Matroska পাস। আগের intermittent failure আলাদা করে নজরে রাখতে হবে |
| macOS arm64 | Local ad-hoc package 234.63 MiB। Signature verification, [Automatic 9/9](evidence/2026-12-28/macos-auto-smoke.txt), [direct VideoToolbox 9/9](evidence/2026-12-28/macos-direct-smoke.txt)। Direct mode-এ snapshot-এর আগে file-local decoder switch log-এ নিশ্চিত |
| Real media lifecycle | [100টি open/play/close](evidence/2026-12-28/macos-lifecycle.csv)। প্রতি দশম close-এ JVM threads 14, file descriptors 133। নতুন context-এ MP3 ও MP4 পালাক্রমে চালিয়ে clock progress নিশ্চিত করা হয়েছে। [পুনরায় চালানোর নিয়ম](DEVELOPMENT.md)। এটি headless পরীক্ষা। Native heap, GPU surface ও দুই ঘণ্টা playback-এর leak এখনও যাচাই বাকি |
| Android package | Universal 144.73 MiB ও ARM64 68.14 MiB। APK v2 signature পাস। ARM64 library ও DEX-এর 56টি entry দুই build-এ CRC মিলেছে। কোনো Android device সংযুক্ত ছিল না |

### শেষ Mac package-এর 1080p তুলনা

একই 35.14 s clip, প্রতিটি mode-এ একটি pair। 6 s warm-up-এর পর 10টি এক সেকেন্ডের sample। Test শুরুতে swap 6.64 GiB ছিল। প্রতিটি pair-এ Vimivo প্রথমে চলেছে। আগের মতো window area সম্পূর্ণ নিয়ন্ত্রিত ছিল না। CPU একটি core-এর শতাংশ এবং RAM process RSS। ফল দুই ক্ষেত্রেই median।

| Mode | Vimivo CPU | VLC CPU | Vimivo RSS | VLC RSS |
|---|---:|---:|---:|---:|
| [Automatic](evidence/2026-12-28/macos-auto-video.csv) | 32.61% | 6.92% | 340.46 MiB | 111.57 MiB |
| [Direct VideoToolbox](evidence/2026-12-28/macos-direct-video.csv) | 30.59% | 6.92% | 222.22 MiB | 115.45 MiB |

Direct mode-এ CPU median কিছুটা কমলেও peak 38.55% থেকে 42.53% হয়েছে। VLC-র তুলনায় direct mode-এও CPU প্রায় 4.4 গুণ এবং RSS প্রায় 1.9 গুণ। এক pair থেকে স্থায়ী উন্নতি বা regression নিশ্চিত করা যায় না। এখন সবচেয়ে গুরুত্বপূর্ণ কাজ decoder, native render ও Compose redraw-র খরচ আলাদা করে মাপা। সত্যিকারের GPU counter, energy, 2 h soak, HDR ও filter সহ direct playback, physical Android/iPhone, screen reader এবং Windows/Linux runtime যাচাই বাকি। VLC-কে ছাড়ানোর release লক্ষ্য এখনও পূরণ হয়নি।
