# Vimivo · Playback control audit · ২৯ ডিসেম্বর ২০২৬

পরিসর ছিল Mac M4-এ বর্তমান working tree, Android ও shared JVM, Apple player এবং Rust desktop preview। Production code বদলানো হয়নি। UI থেকে শব্দ শোনা পর্যন্ত সময় বা GPU load এই audit-এ মাপা হয়নি।

## মাপা ফল

- [libmpv seek samples](evidence/controls-2026-12-29/seek.csv) — স্থানীয় MP3 ও MP4-কে pause করে প্রতিটিতে ২২, ৪, ২৭, ৮, ২৫, ৩, ১৮, ২, ২৯, ৯ সেকেন্ডে absolute+exact seek করেছি। সফটওয়্যার decode, null audio/video output, ২ ms polling। seeking শেষ এবং reported position লক্ষ্যের ১৫০ ms-এর মধ্যে হলে সময় নিয়েছি। ২০/২০ সফল। MP3-তে সর্বোচ্চ ৯.২০ ms, MP4-তে ৩৭.৭২ ms লেগেছে। সর্বোচ্চ অবস্থান ত্রুটি ২৬.৩০২ ms। একটির ফল আসার পর পরেরটি পাঠানো হয়েছে। বাস্তব display latency ও দ্রুত overlapping input আলাদা করে পরীক্ষা দরকার।
- [JVM probe](evidence/controls-2026-12-29/ControlProbe.java) ও [ফল](evidence/controls-2026-12-29/control-result) — desktop runtime classpath-এ Java 17 দিয়ে চালানো। কৃত্রিম engine report এবং filter callback ব্যবহার করা হয়েছে। আসল ডিভাইসে একই ঘটনা কতবার ঘটে তা এই পরীক্ষা জানায় না।
- Android ৬৫ unit test, shared seek ও clock ১৮ এবং desktop timeline ও audio ১৭ পাস। AndroidPlayerGesturesTest-এর কয়েকটি পরীক্ষা স্থানীয় helper দিয়ে gesture অনুকরণ করে। PlaybackTimelineTest ফোনে চলেনি।

## অগ্রাধিকার ও পুনরুৎপাদন

| গুরুত্ব | জায়গা | পর্যবেক্ষণ | গ্রহণযোগ্য ফল |
|---|---|---|---|
| P0 | Mac Compose | [আগের soak](NATIVE_PREVIEW.md) চলাকালে libmpv SIGBUS ও আলাদা direct run-এ স্থির frame counter। Window ঢেকে ছিল কি না রেকর্ড হয়নি। | Visible window, decoder ও frame timestamp রেকর্ড করে দুই ঘণ্টা। Crash, foreground stall বা অনিয়ন্ত্রিত memory বৃদ্ধি হলে release বন্ধ। |
| P1 | Android ও Compose Desktop | SeekController.kt ৯০–১০৪। ৫০s-এর পরে ৫s চেয়ে seeking true ও ৫০০ ms পরে ৫০s false পাঠালে ৫s target clear হয়। isSeeking true থাকলে timeout-এর আগেই return করে। ১০s পরও thumb আটকে থাকার অবস্থা তৈরি হয়েছে। | নতুন target-কে পুরোনো completion clear করবে না। দীর্ঘ seek-এ bounded recovery ও ব্যর্থতার feedback। কাছাকাছি keyframe-এ বৈধ landing বজায় রাখতে হবে। |
| P1 | Desktop brightness | VideoPanel.kt ৪২ থেকে DesktopPlayerCommands.perform সরাসরি MpvPlayerEngine.kt ৪১৫–৪৪৯ চালায়। একবারে ১২টি property write, ১০টি filter remove ও সক্রিয় filter পুনরায় add। nativeLock-এ synchronous call হয়। Lag-এর ঝুঁকি, সময় মাপা হয়নি। | শুধু বদলানো property লিখতে হবে। শেষ slider value রাখতে হবে। Brightness বদলে অন্য filter rebuild শূন্য। |
| P1 | Desktop volume | MpvAudioChain.kt ১৫–২৮। ০–১০০% এ ১০১টি callback, filter string একটিই। Boost সীমা পার করার সময় gain ও limiter বদলায়। | অপরিবর্তিত filter বাদ দেওয়া। নতুন engine-এ settings পুনরায় পাঠানো। ৯৯→১০১→৯৯% ও mute/unmute-এ captured output-এ click পরীক্ষা। |
| P1 | Android timeline | PlayerWidgets.kt ১৭৩–১৯০। finger up-এ drag শুরু হতে পারে। throttle window পার হলে একই release-এ preview ও exact request দুটো যায়। Probe-এ ৩s-এর জন্য দুটোই এসেছে। | Release-এ একটি exact seek। Cancel, pinch ও track switch-এ পুরোনো target পাঠানো যাবে না। |
| P1 | iPhone | VideoPlayerGestures.swift ১৭৯–১৮৭। ended, cancelled, failed একই branch-এ seek করে। | কেবল ended-এ commit। System interruption বা pinch-এ preview clear। |
| P2 | Android sound ও আলো | AdvancedVideoPlayer.kt ৪৯২–৫৬১। touch চলাকালে system volume read, একই boost আবার পাঠানো ও বারবার window brightness set। | পরিবর্তিত step-এ write, শতাংশ স্পষ্ট করা, fixed volume ও permission denial-এ সঠিক feedback। |
| P2 | iPhone sound ও আলো | VideoPlayerGestures.swift ২০৪–২১৭ ও ২৪৫। system slider না মিললেও HUD লক্ষ্য দেখায়। VideoPlayerModel.swift ৪০৯ ও ৬০৭-এ brightness save ও restore আছে। | Actual volume অনুযায়ী HUD। Bluetooth, interruption, background ও exit-এ যাচাই। |
| P2 | Windows/Linux Rust preview | playback.rs ১৬১–২১১। Pause-এ active false থাকায় seek-এর পর position update বাদ যায়। main.rs-এ ২২০ ms থামলে release-এর আগেই seek যায়। Volume event প্রতি worker command। | Pause রেখেই position নিশ্চিত করা, rapid drag ও track switch test। Preview-তে Compose-এর brightness panel নেই। |
| P2 | macOS SwiftUI preview | Player.swift-এ AVPlayerView-এর নিজস্ব transport। Compose-এর picture controls সমতুল্যভাবে নেই। | AVKit scrub ও voice controls আলাদাভাবে যাচাই। আপাতত picture adjustment-এর জন্য Compose panel। |

## পরবর্তী পরীক্ষা

প্রথমে seek confirmation ও cancel-এর regression, এরপর volume ও brightness-এর native call কমিয়ে profiling। প্রতিটি প্ল্যাটফর্মে ১০%, ৯০%, ২০% স্থানে দ্রুত click, paused seek, drag-out, শেষ সেকেন্ড, track switch, mute, headphone ও speaker route, বাম ও ডান swipe পরীক্ষা করতে হবে। Click থেকে দৃশ্যমান frame, audio resume ও thumb acknowledgement আলাদা করে মাপতে হবে। একই screen size, codec ও hardware-এ VLC তুলনা করতে হবে।

Physical Android সংযুক্ত ছিল না। iPhone offline ছিল। Windows ও Linux-এ এই audit-এ GUI চালানো হয়নি। কোনো speaker pop, সার্বিক hang বা VLC-এর চেয়ে ভালো ফল নিশ্চিত করা হয়নি।

## iOS simulator এবং Mac

প্রথম simulator run-এ XCTest শুরু না হওয়ায় সেটি বন্ধ করেছি। Default simulator signing দিয়ে দ্বিতীয় run-এ VideoToolsTests, PictureCompositionTests ও GaplessPlaybackTests মিলে ২৪/২৪ পাস। xcresult-এ কোনো test skipped নেই। মোট ১২৪টি test পাস। এ থেকে physical gesture বা speaker output নিশ্চিত করা যায় না।

Mac-এ এক worker দিয়ে ধাপে ধাপে build চালানো হয়েছে। পরীক্ষার শেষ পর্যায়ে অস্থায়ী Linux build cache ও তৈরি করা দীর্ঘ video copy সরানোর পর ফাঁকা disk প্রায় ১২ GiB। System-wide memory free তখন ৪৩%। এগুলো এক মুহূর্তের host পরিমাপ। Player-এর peak memory বা hang না হওয়ার নিশ্চয়তা দেয় না।

## সংশোধনের পর যাচাই

উপরের audit ছিল পরিবর্তনের আগের অবস্থা। এরপর Android ও Compose Desktop-এর shared seek controller-এ পুরোনো দূরবর্তী রিপোর্ট দিয়ে আগেভাগে seek নিশ্চিত হওয়া ঠেকানো হয়েছে। তিন সেকেন্ড পর engine report এলে আটকে থাকা seeking flag সত্ত্বেও thumb মুক্ত হয়। এটি decoder recovery নয়। কাছাকাছি keyframe-এর জন্য ১.৫ সেকেন্ড পর্যন্ত offset রাখা হয়েছে। [আগের probe আবার চালানোর ফল](evidence/controls-2026-12-29/post-fix-probe.txt) দেখায় পুরোনো ৫০s report আর ৫s target-কে নিশ্চিত করে না। ০–১০০% volume-এ একই audio filter পুনরায় লেখার সংখ্যা ১০১ থেকে ০ হয়েছে। Probe-এর Android release লাইনটি পুরোনো call sequence সরাসরি চালায়। এটি পরিবর্তিত Android UI-এর পরীক্ষা নয়।

Android timeline release-এ preview বাদ দিয়ে exact seek পাঠানো হয়। Volume step ও boost অপরিবর্তিত থাকলে পুনরায় সেট করা হয় না। Fixed volume ও permission denial-এর পর ডিভাইসের মান পড়া হয়। একই শতাংশের brightness write বাদ যায়। iOS-এ বাতিল pan seek পাঠায় না। System slider না পাওয়া গেলে physical button ব্যবহারের বার্তা আসে। Desktop-এ শুধু brightness বদলালে অন্য property ও filter লেখা হয় না।

- Shared ৩৩৯, Android JVM ৬৫, Compose Desktop ৪৪৫ এবং iOS simulator ৯৫ পাস। Android debug build ও Detekt সফল। প্রথম iOS launch-এ XCTest আটকে যাওয়ার পর simulator boot করে একই build-এ test-without-building সফল।
- প্রথম desktop run-এ gapless negative control timeout করে। প্রথম track seekable এবং position এগিয়েছে নিশ্চিত হওয়ার পরে test seek করে। ৩০ সেকেন্ডের timeout অপরিবর্তিত। শেষ full suite ও [৯টি smoke check](evidence/controls-2026-12-29/post-fix-smoke.txt) পাস। এই পরিবর্তন একাই intermittent playback failure দূর হওয়ার প্রমাণ নয়।
- [Rust worker-এর দুটি পরীক্ষা](evidence/controls-2026-12-29/post-fix-worker.txt) macOS-এ স্থানীয় MP3 এবং null audio দিয়ে আলাদাভাবে পাস। Paused seek-এর পর pause রেখেই নতুন অবস্থান পাওয়া গেছে। Windows ও Linux GUI পুনরায় যাচাই বাকি।
- পুরোনো build cache ও এই audit-এর আলাদা Linux VM সরানো হয়েছে। বিদ্যমান desktop packages rebuild করা হয়নি। আগের দুই ঘণ্টার ব্যর্থ run-এর পরে নতুন foreground soak, GPU profiling, physical device ও speaker click যাচাই বাকি। VLC-এর তুলনায় নতুন performance দাবি করা হয়নি।
