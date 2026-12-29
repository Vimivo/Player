# Timeline পুনঃপরীক্ষা · ২৯ ডিসেম্বর ২০২৬

**সর্বশেষ ফল** — Android ও Compose Desktop-এ timeline টানলে শুধু সময় ও সূচক বদলায়। ছেড়ে দিলে শেষ অবস্থানে একবার seek হয়। Android, Compose Desktop ও iOS video player থেকে thumbnail preview বাদ দেওয়া হয়েছে। নিচে আগের মাপগুলো তুলনার জন্য রাখা হয়েছে। সর্বশেষ পরীক্ষা নথির শেষে।

## প্রথম পরীক্ষার ফল (পরবর্তী পরিবর্তনের আগে)

**সিদ্ধান্ত** — Android emulator-এ pause রেখে স্থানীয় MP3 ও MP4-তে সামনে-পেছনে নিয়ন্ত্রণ কাজ করেছে। Smoothness ও কাছাকাছি পরপর seek-এর সঠিকতা এখনও নিশ্চিত হয়নি। এই audit-এ দুটি Android instrumentation test যোগ হয়েছে। Production code অপরিবর্তিত।

## Android

Android API 37, ARM64, 720×1440, 300 dpi, ২ core, ২ GiB, debug APK। NowPlayingScreen ও AdvancedVideoPlayer একই PlayerWidgets.VimivoTimeline ব্যবহার করে। [চারটি Compose test](evidence/timeline-2026-12-29/android-instrumentation.txt) পাস। আগের tap ও drag-এর সঙ্গে শেষ→শুরু→মাঝখানে tap এবং disabled অবস্থায় input উপেক্ষা যোগ হয়েছে। এগুলো নিয়ন্ত্রিত engine report দিয়ে চলে। Debug APK, test APK ও Detekt সফল।

আলাদাভাবে read grant-সহ MediaStore URI দিয়ে playback চালিয়ে ADB input পাঠিয়েছি। [MediaSession থেকে নোট করা মান](evidence/timeline-2026-12-29/android-media.csv) সেকেন্ডে দেওয়া হলো।

| মিডিয়া | ডানে tap | বামে tap | মাঝখানে | Drag শেষে |
|---|---:|---:|---:|---:|
| MP3 · ৪০.০৯৩ s | ৩২.১৭৪ | ৩.৯১৮ | ২০.০৪৬ | ৩২.৩০৩ |
| MP4 · ৩৫.১৩৯ s | ৩০.৫৬৯ | ৩.৪২২ | ১৭.৫৬৯ | ৬.৪৮১ |

Pause বজায় ছিল। MP4-তে +১০ ও −১০ বোতামে ৬.৪৮১ → ১৬.৪৮১ → ৬.৪৮১। UI hierarchy-তে MP3-এর ৩.৯১৮-এ 0:03 এবং MP4-এর ৬.৪৮১-এ 0:06 ছিল। নমুনা দুটি পূর্ণ সেকেন্ডে নামিয়ে দেখানোর সঙ্গে মেলে। MediaSession-এর অবস্থান থেকে সঠিক video frame বা speaker output প্রমাণ হয় না। অডিও আউটপুট বন্ধ ছিল।

**উচ্চ অগ্রাধিকার**

1. Emulator-এর প্রথম gfxinfo-তে ৪৮৫টির মধ্যে ৪৮২টি janky frame, median ২৫০ ms। এই মাপ পুরো app session-এর। সফটওয়্যার renderer lavapipe/swangle ও ব্যস্ত Mac-এ load average ৪২ ছাড়িয়েছে। আলাদা drag-এর পরে মাত্র দুটি frame sample পাওয়া গেছে। কোন অংশ lag তৈরি করেছে এই নমুনায় বলা যায় না। Physical Android release build-এ Perfetto দিয়ে gesture, UI thread, decoder ও প্রথম প্রদর্শিত frame আলাদা মাপতে হবে।
2. Android PlaybackViewModel-এ position tick ২৫০ ms। PlayerWidgets-এ thumb সরাসরি reported position থেকে আঁকা হয়। Tick ছাড়া অন্য report না এলে ছোট clip-এ চলার সময় thumb ধাপে ধাপে এগোতে পারে। Desktop-এ PlaybackClock দিয়ে মাঝের অবস্থান হিসাব হয়। Android-এ একই ধরনের draw-only হিসাবের আগে ও পরে frame time মাপা দরকার।
3. অনুমতি না দেওয়া সরাসরি file URI-তে MP3 খুললে শুধু Source error দেখিয়েছে। Read grant-সহ একই মিডিয়া চলেছে। কারণ নিশ্চিত করতে আলাদা denied-access test প্রয়োজন। ব্যবহারকারীকে system picker দিয়ে পুনরায় ফাইল বাছার উপায় দেখানো উচিত।
4. Android-এ media বদলালে controller reset হয়, কিন্তু pointerInput কেবল controller দিয়ে keyed। আঙুল ধরে থাকা অবস্থায় track বদলে release করলে নতুন ফাইলে seek যাওয়ার ঝুঁকি আছে। এটি code review-এর পর্যবেক্ষণ। Track switch চলাকালীন বাস্তব gesture test বাকি।

## Android ও Compose Desktop

[Java probe](evidence/timeline-2026-12-29/TimelineAudit.java) desktop runtime classpath-এ চালানো হয়েছে। প্রথম seek ২০ সেকেন্ডের কিছুটা সামনে, পরেরটি ঠিক ২০ সেকেন্ডে। [ফলাফল](evidence/timeline-2026-12-29/tolerance.csv) অনুযায়ী ৫০০ বা ৭৫০ ms দূরের পুরোনো report ৫০ ms পরেই pending target clear করেছে। ৭৫১–১৫০০ ms দূরে seeking true→false হলে ৩৫০ ms পর clear হয়েছে। ১৫০১ ও ৫০০০ ms দূরের report-এ target বহাল ছিল। প্রথমে clear হলে পরের false মানটি আর pending target না থাকার ফল।

এই tolerance বৈধ keyframe offset-ও সামলায়। শুধু tolerance কমালে স্বাভাবিক seek-এ দেরি হতে পারে। যেখানে সম্ভব request ও completion একই session এবং sequence-এর কি না পরীক্ষা করা দরকার। এটি controller-এ পুনরুৎপাদিত ঝুঁকি। বাস্তব ডিভাইসে কতবার thumb পিছিয়ে যায় তা অজানা।

## অন্য প্ল্যাটফর্ম

- Compose Desktop-এর audio, video, mini ও fullscreen একই VimivoTimeline ব্যবহার করে। Input session অনুযায়ী reset হয়। PlayerViewModel-এ engine report পেলেই confirmation timeout পরীক্ষা হয়। Paused অবস্থায় আর report না এলে তিন সেকেন্ড পরও pending থাকতে পারে। এই run-এ desktop mouse automation হয়নি।
- Windows/Linux Rust preview-তে slider ২২০ ms স্থির থাকলে release-এর আগেই seek হয়। Accessibility action-এর fallback ও pointer drag আলাদা করে পরীক্ষা দরকার। Windows/Linux GUI এই run-এ চালানো হয়নি।
- iPhone-এ WaveformSeekBar audio ও video-র জন্য drag শেষে commit করে। AVPlayer path generation দিয়ে পুরোনো completion বাদ দেয়। Physical iPhone-এ interruption, RTL ও VoiceOver পরীক্ষা বাকি।
- macOS SwiftUI preview AVPlayerView-এর নিজস্ব transport ব্যবহার করে। Compose-এর probe তার ফল নয়। আগের desktop smoke, iOS ও Rust পরীক্ষার পরিসর [control audit](CONTROL_AUDIT_2026-12-29.md)-এ আছে।

অস্থায়ী emulator বন্ধ করে তার AVD মুছে দেওয়া হয়েছে। ব্যবহারকারীর বিদ্যমান AVD ব্যবহার করা হয়নি।

## ২৯ ডিসেম্বর · সংশোধনের পরের ফল

উপরের audit-এর পরে production code বদলেছে। Android-এ audio ও video thumb এখন PlaybackClock থেকে draw হয়। Playback চললে প্রতি ৩৪–২৫০ ms-এ প্রয়োজনমতো draw হয়। সর্বশেষ অবস্থান থেকে সর্বোচ্চ ৫০০ ms অনুমান করে। Pause, seek hold ও background-এ এই কাজ বন্ধ হয়। নতুন engine polling যোগ হয়নি। Video screen-এ প্রতি drag sample-এর বদলে scrubbing শুরু ও শেষ পর্যবেক্ষণ করা হয়। সময়ের label পূর্ণ সেকেন্ড বদলালে আপডেট হয়। Android-এর unreadable file URI-তে Files picker খোলা emulator-এ দেখা গেছে।

- [পাঁচটি Android UI test](evidence/timeline-2026-12-29/after-android-tests.txt) পাস। Track বদলে pointer ছাড়লে নতুন item-এ seek যায়নি। [সাতটি পুরোনো report](evidence/timeline-2026-12-29/after-tolerance.csv) পরীক্ষাতেই ২০ সেকেন্ডের সর্বশেষ target বজায় ছিল। এটি অবিলম্বে আগের pending target-এর দূরত্ব তুলনা করে। সব engine callback-এর request ID পাওয়া যায় না।
- Android JVM ৬৫, shared ৩৪১, Compose desktop ৪৪৫, iOS simulator ৯৫ এবং [desktop smoke ৯টি](evidence/timeline-2026-12-29/after-desktop-smoke.txt) শেষ run-এ পাস। Android APK ও Detekt পাস। আগের desktop run-এ gapless negative control timeout হয়েছিল। iOS-এর প্রথম XCTest launch আটকে যাওয়ায় একই build আবার চালানো হয়েছে।
- Desktop-এ paused engine চুপ থাকলেও নির্দিষ্ট pending request-এর তিন সেকেন্ডের timeout আছে। Session পাল্টালে পুরোনো queued command বাদ যায়। iPhone-এ media identity বদলালে পুরোনো scrub বাতিল হয়। Rust preview-তে ২২০ ms timer সরানো হয়েছে। Pointer বা key release-এ commit হয়। Accessibility actions সরাসরি commit করে। macOS ARM64, Windows x64 GNU ও Linux x64 musl target-এ cargo check পাস। Windows/Linux GUI বা installer চালানো হয়নি।

[শেষ Android 37 debug run](evidence/timeline-2026-12-29/after-android-media.txt) host graphics-এ তিনটি tap ও একটি drag-এর সময় নেওয়া। MP3-তে MediaSession playing ছিল, MP4-তে paused। MP3-তে ৯০/২২৮ এবং MP4-তে ৩২/৮৯টি frame দেরি করেছে। দুই ক্ষেত্রেই median ৩২ ms। এগুলো UI frame timing, decoded video drops নয়। আগের software rendering-এর সঙ্গে তুলনা চলে না। Real device release trace, speaker sync, দীর্ঘ playback ও Windows/Linux interaction এখনও যাচাই বাকি। অস্থায়ী AVD ও cross-build cache সরানো হয়েছে।

## Preview সরানোর পরের পরীক্ষা

ক্লিক, ট্যাপ ও drag-এর ক্ষেত্রে আঙুল বা মাউস যেখানে ছাড়া হয় সেই অবস্থান ব্যবহার করা হয়। Gesture বাতিল হলে seek হয় না। Android ও Compose Desktop-এ সময়ের অঙ্ক বাড়লে timeline-এর দৈর্ঘ্য বদলে যাওয়ার সমস্যাও ঠিক করা হয়েছে। Desktop-এ আলাদা thumbnail decoder এবং তার অপ্রয়োজনীয় পরীক্ষা সরানো হয়েছে।

Android API 37 emulator-এ [ছয়টি UI পরীক্ষা](evidence/timeline-2026-12-29/no-preview-tests.txt) পাস করেছে। স্থানীয় ফাইলে pause রেখে MediaSession থেকে সেকেন্ডে মাপা অবস্থান নিচে দেওয়া হলো।

| ফাইল | ট্যাপের পর | ডানে টেনে ধরে | বাঁয়ে ফিরিয়ে ধরে | ছাড়ার পর |
|---|---:|---:|---:|---:|
| [MP3](evidence/timeline-2026-12-29/no-preview-audio.txt) | 20.046 | 20.046 | 20.046 | 8.434 |
| [MP4](evidence/timeline-2026-12-29/no-preview-video.txt) | 17.569 | 17.569 | 17.569 | 3.804 |

দুটিতেই pause বজায় ছিল। এই মাপ থেকে চলন্ত ভিডিওর frame latency বা বাস্তব ফোনে শব্দের মান জানা যায় না। Shared 342, desktop 441 এবং Android JVM 65 পরীক্ষা পাস করেছে। Desktop smoke test-এ সরাসরি মাউসের click ও drag পরীক্ষা হয়নি।

iPhone simulator-এ ৯৫টি পরীক্ষা পাস করেছে। macOS Apple M4-এ নতুন প্যাকেজের codesign যাচাই এবং [৯টি smoke test](evidence/timeline-2026-12-29/no-preview-mac.txt) পাস করেছে। বাস্তব ফোন, Windows ও Linux-এ এই পরিবর্তনের সরাসরি পরীক্ষা বাকি।
