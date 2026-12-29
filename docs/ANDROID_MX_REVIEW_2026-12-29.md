# Vimivo Android UI পরীক্ষা ও MX Player তুলনা

২৯ ডিসেম্বর ২০২৬ • Android API 37 • VimivoDemo

## পরিধি

ব্যবহারকারীর দেওয়া Vimivo ও MX Player-এর ছবি, Vimivo-র Kotlin/Compose কোড এবং MX-এর প্রকাশিত তথ্য মিলিয়ে দেখা হয়েছে। Emulator-এ MX ইনস্টল পাওয়া যায়নি। তাই MX-এর সব সংস্করণ বা প্রতিটি settings screen সরাসরি যাচাইয়ের দাবি করা হচ্ছে না। MX-এর প্রচারে থাকা 4K/8K লেবেল Vimivo-র hardware decoding বা performance-এর প্রমাণ নয়।

## সমস্যা ও পরিবর্তন

| কাজ | পর্যবেক্ষণ | Vimivo-তে পরিবর্তন |
|---|---|---|
| Music ও Videos থেকে ফাইল নেওয়া | শেষ বোতামটি এক অক্ষর চওড়া হয়ে যাচ্ছিল | জায়গা না হলে পুরো বোতাম পরের সারিতে যায়। Allow access থেকে ব্যাখ্যা দেখে অনুমতি দেওয়া যায়। Open files ও Add folder আলাদা রাখা হয়েছে। |
| Home, Settings, library | চলমান গানের বার ও ট্যাবের নিচে switch, slider ও তালিকা ঢাকা পড়ছিল | সব মাপে নিচের দুই বারের মোট উচ্চতা বাদ দিয়ে কনটেন্টের জায়গা নির্ধারণ করা হয়। |
| Search | ফাঁকা query-তে Settings বা Home থেকে যেত। ফলাফলের উচ্চতা ও সংখ্যা নির্দিষ্ট ছিল। | আলাদা ফলাফল, ফিল্টার বদল, keyboard-এর জায়গা ও Show more। নতুন Search-এ আগের folder বা media type চলে আসে না। |
| Settings | দীর্ঘ তালিকার মধ্যে বিভাগ খুঁজতে হতো | All ও দশটি বিভাগ। Appearance, Music playback, Video playback, Audio, Subtitles, Media library, Network, Privacy, Backup & restore, About। |
| Network | ছোট জায়গায় শিরোনাম ও NAS বোতাম পাশাপাশি ছিল | আলাদা সারি, ছোট URL hint, প্রয়োজনমতো নিচে নামে Play ও Paste। Notification settings আলাদাভাবে Privacy-তে। |
| Video controls | দীর্ঘ মেনু ও অর্ধেক খোলা speed sheet | স্ক্রিন ও ফন্ট অনুযায়ী এক থেকে চার কলামের action grid। Speed presets একাধিক সারিতে বসে। শিট পুরো খুলে প্রয়োজন হলে স্ক্রল হয়। |
| Gesture | মাঝখানে vertical swipe করলে brightness বা volume বদলাত | বামে আলো, মাঝখানে গতি, ডানে শব্দ। মাঝের swipe-এ গতি দেখা যায় এবং ছাড়লে একবার প্রয়োগ হয়। সীমা 0.25×–4×। |
| Music | অডিওতে A–B control পাওয়া যেত না | Options-এ একই সেট A, সেট B ও clear control। Queue, lyrics, EQ, cast, sleep ও speed আগেই ছিল। |

## রেফারেন্স ও সীমা

- [MX Player-এর Play Store বিবরণ](https://play.google.com/store/apps/details?id=com.mxtech.videoplayer.ad) এবং সরবরাহ করা ছবিতে folder browsing, playback shortcuts, popup, zoom, pan, music ও subtitle gesture দেখা যায়। Vimivo-তে folder filter, list/grid, poster wall, history, private vault UI, PiP এবং floating player-এর কোড আছে। Vault-এর নিরাপত্তা বা প্রতিটি ফোনে popup-এর কার্যকারিতা এই UI পরীক্ষা থেকে নিশ্চিত করা যায় না।
- [MX double tap settings](https://support.mxplayer.in/support/solutions/articles/43000608910-double-tap-gesture-is-not-working-) অনুযায়ী play/pause ও seek আলাদাভাবে চালু করা যায়। Vimivo-তে মাঝখানে double tap play/pause, পাশে seek, সময়ের interval ও sensitivity আছে। Settings → Video playback → Video gestures থেকে দুটি আলাদাভাবে বন্ধ করা যায়। একই প্যানেলে মাঝখানে সোয়াইপ করে গতি, ধরে রেখে ২×, অনুভূমিক seek, আলো, শব্দ, zoom ও আলো-শব্দের পাশ বদলানোর সুইচ আছে। দ্রুত একাধিক পরিবর্তন করলে প্রতিবার DataStore-এর সর্বশেষ মান থেকে সেটিংস আপডেট হয়।
- [MX decoder নির্দেশিকা](https://support.mxplayer.in/support/solutions/articles/43000608821-what-are-the-differences-between-hw-and-hw-) ও [network playback](https://support.mxplayer.in/support/solutions/folders/43000574903) দেখে তুলনা করা হয়েছে। Vimivo-র Media3 ও libmpv decoder-এ একই নামের mode থাকলেও প্রকৃত codec ও hardware সমর্থন ডিভাইসভেদে বদলায়। NAS login, cast receiver ও network throughput এই পরীক্ষার বাইরে।
- [MX subtitles](https://support.mxplayer.in/support/solutions/folders/43000574904) ও Vimivo-র [আগের পরীক্ষা](MOBILE_PLAYER_UX_2026-12-29.md) অনুযায়ী Media3-তে লাইন বদলাতে নির্বাচিত বাহ্যিক SRT/WebVTT লাগে। libmpv-তে নির্বাচিত subtitle-এর আগের বা পরের লাইনে যেতে [sub-seek](https://mpv.io/manual/stable/#command-interface-sub-seek) ব্যবহার করা হচ্ছে। Embedded track-এ ইতিমধ্যে পড়া বা কাছে লোড থাকা লাইনের বাইরে যাওয়া নিশ্চিত নয়। MKV-তে পজ করে দুই দিকে যাওয়া পরীক্ষা হয়েছে। ASS/SSA, physical multi-touch এবং TalkBack আলাদাভাবে যাচাই বাকি। Android-এর এই layout পরিবর্তন iPhone-এ প্রযোজ্য হয়নি।

## Emulator-এ যা দেখা গেছে

- [Music](evidence/android-ui-2026-12-29/music.png) এবং [Settings](evidence/android-ui-2026-12-29/settings.png) পেজে মিনি প্লেয়ারসহ কনটেন্টের সীমানা দেখা হয়েছে। Settings থেকে [Search](evidence/android-ui-2026-12-29/search.png) খুললে শুধু সার্চের ফল এসেছে। [Network](evidence/android-ui-2026-12-29/network.png) পেজে URL ও NAS আলাদা সারিতে ছিল।
- [Video options](evidence/android-ui-2026-12-29/menu.png) দুই কলামে এসেছে। মাঝখানে ওপরের দিকে সোয়াইপে [১.৫×](evidence/android-ui-2026-12-29/speed.png) ও উল্টো সোয়াইপে [১×](evidence/android-ui-2026-12-29/wide.png) হয়েছে। [Landscape speed panel](evidence/android-ui-2026-12-29/widespeed.png) খুলে ০.২৫× থেকে ৪× পর্যন্ত preset দেখা গেছে।
- এই ছবিগুলো Videos-এর শেষ toolbar পরিবর্তনের আগে নেওয়া। ওই পরিবর্তনে ভাসমান Resume বোতাম filter-এর পাশে গেছে। Multi-select চলাকালে তালিকার বাইরে নিজস্ব জায়গায় action bar বসে এবং সরু পর্দায় বোতামগুলো পাশে স্ক্রল করা যায়।
- LibraryActionsTest-এ ৩২০dp ও ১৩০% ফন্টে তিনটি action-এর মাপ এবং callback পরীক্ষা করা হয়েছে। লাইভ ডিভাইসের অনুমতি পরিবর্তন করা হয়নি। এই পরীক্ষা Android-এর permission dialog অনুমোদন বা প্রত্যাখ্যান করে না।
- [Videos-এর শেষ build](evidence/android-ui-2026-12-29/videos.png) খুলেই All videos-এর পাশে Resume দেখা গেছে। [একটি ভিডিও ধরে নির্বাচন](evidence/android-ui-2026-12-29/select.png) করলে action bar মিনি প্লেয়ারের ওপরে থাকে। ফাইল মুছে বা বদলে দেখা হয়নি।
- চূড়ান্ত debug APK VimivoDemo (emulator-5554)-তে ইনস্টল হয়েছে। Android JVM ৭৪/৭৪, shared desktopTest ৩৪২/৩৪২ এবং detekt পাস করেছে। একই APK-তে পুনরায় চালালে LibraryActionsTest ১/১, PlaybackTimelineTest ৬/৬ এবং libmpv embedded subtitle ১/১ পাস করেছে। UI মাপ ও আচরণের এই পরীক্ষাগুলো CPU, GPU, 4K/8K বা দীর্ঘমেয়াদি স্থিতিশীলতার benchmark নয়।

- [Video gestures](evidence/android-ui-2026-12-29/gestures.png) প্যানেলে পাশের double-tap বন্ধ করলে interval লুকিয়েছে। আবার চালু করলে ১০ সেকেন্ড ফিরে এসেছে। প্যানেলে সুইচের সারি পুরোটা স্পর্শযোগ্য এবং accessibility API-তে চালু বা বন্ধের অবস্থা পাঠায়।

## চালুর সময় ও স্থিতিশীলতা

প্রথম সম্মিলিত instrumentation run-এ Android প্রক্রিয়া চালু করার সময় ANR রিপোর্ট করে। রানটি বন্ধ করা হয়। এরপর সাধারণভাবে চালালে am start অপেক্ষার সময়সীমা পেরোয়। ActivityTaskManager প্রথম স্ক্রিন দেখাতে ৩৫.৩৮২ সেকেন্ড রেকর্ড করেছে। ওই সময়ে emulator-এর অন্যান্য কমান্ডও ধীর ছিল। Mac-এর মোট swap ব্যবহার প্রায় ১৫ GB ছিল। এটি Vimivo-র একক মেমোরি ব্যবহার নয়। মূল কারণ নির্ধারিত হয়নি।

একই APK পুনরায় ইনস্টল না করে আটটি টেস্ট পাস করার পর প্রথম cold start ৪.০৫৯ সেকেন্ড। পরের তিনবার am start -S -W অনুযায়ী সময় ১.৭৬৫, ১.৯৫৩ ও ৪.৪০৫ সেকেন্ড। চারবারেই অ্যাপ খুলেছে। প্রথম ANR সমাধান হয়েছে বলে ধরে নেওয়া যাবে না। পরবর্তী যাচাইয়ে আলাদা ডিভাইসে release build-এর startup trace, ANR stack এবং একই মিডিয়া দিয়ে VLC ও Vimivo-র CPU, PSS, frame drop ও battery খরচ তুলনা করতে হবে।

## iPhone simulator

প্রথম xcodebuild test চলাকালে ডিভাইসের চাপ কমাতে রান বন্ধ করা হয়েছিল। পরে ParityPhone-এ test-without-building দিয়ে ৯৫টি টেস্ট পাস করেছে। নতুন Android gesture প্যানেল iOS-এ যোগ করা হয়নি। এই পরীক্ষা বিদ্যমান iOS আচরণ যাচাই করে।

## অডিও ও স্টোর যাচাইয়ের পরবর্তী ফল

**রিলিজের সিদ্ধান্ত আপাতত স্থগিত।** নতুন ফল আগের ৭৪ ও ৮ টেস্টের সংখ্যাকে প্রতিস্থাপন করে। এগুলো যোগ করা যাবে না। শেষ debug build-এ ৭৬টি JVM ও ১৯টি emulator test পাস করেছে। detekt, assembleDebug, assembleDebugAndroidTest ও git diff --check পাস করেছে। VimivoDemo-তে শেষবার ঠান্ডা অবস্থায় খুলতে ৩.৩৮৭ সেকেন্ড লেগেছে। আগে একই সেশনে instrumentation প্রক্রিয়া ANR-এর পর বন্ধ হয়েছে, সাধারণভাবে খুলতে ৩৮ সেকেন্ডেও কমান্ড শেষ হয়নি এবং পর্দায় সাড়া না দেওয়ার বার্তা দেখা গেছে। তাই পরের সফল ফল দিয়ে আগের সমস্যা বাতিল করা যাচ্ছে না।

| ক্ষেত্র | ফল ও সীমা |
|---|---|
| Music | [কভার ও লেভেল](store/play/01-music.png), শিরোনাম, শিল্পী এবং টাইমলাইনে ট্যাপ যাচাই হয়েছে। বাইরে থেকে MediaStore URI খুললেও Afterglow ও Vimivo Studio দেখা গেছে। সব file provider মেটাডেটা দেয় না। |
| Visualizer | Media3-তে PCM থেকে সাম্প্রতিক peak-এর গ্রাফ। মাইক্রোফোন লাগে না। libmpv পথে গ্রাফ নেই। Windows-এ বর্তমান গ্রাফ সময়নির্ভর অ্যানিমেশন। |
| [ভিডিও](store/play/02-video.png) | চলমান ভিডিও, দুইটি অডিও ট্র্যাক, ভিডিও ট্র্যাক বদল, libmpv, embedded subtitle ও টাইমলাইন পরীক্ষা হয়েছে। [গতি](store/play/04-speed.png) ও [জেসচার](store/play/03-gestures.png) ছবিতে দেখা যাবে। |
| শুধু অডিও | Media3-তে ভিডিও বন্ধ করেও অডিও ট্র্যাক নির্বাচিত থাকে এবং ভিডিও ফেরানো যায়। |
| M4A | বাংলা নামসহ একই ক্লিপ দুবার সেভ করে পৃথক ফাইল, AAC ডেটা, সময় ও দৈর্ঘ্য পরীক্ষা হয়েছে। প্রথম প্যাকেটের ঋণাত্মক সময় মূল ফাইলেও ছিল। টেস্টে দ্বিতীয় প্যাকেটের অগ্রগতিও দেখা হয়েছে। অ্যাপের ব্যক্তিগত ফোল্ডারে সেভ হয়। সব codec থেকে রূপান্তর বা পূর্ণ library import চক্র পরীক্ষা হয়নি। |
| রিলিজ প্যাকেজ | Debug APK-তে zipalign এবং arm64 ও x86_64-এর ৫৮টি native library-র LOAD alignment অন্তত ১৬ KB। Release AAB, signing ও বাস্তব ১৬ KB ডিভাইস আলাদা যাচাই দাবি করে। |

[স্টোর প্রস্তুতি ও ফাইল](store/README.md) দেখুন। চারটি ১০৮০×১৯২০ Play গ্রাফিকে ৭২০×১৪৪০ এমুলেটর ক্যাপচার ব্যবহার হয়েছে। লেআউট, মাপ ও ইংরেজি-বাংলা বর্ণনার দৈর্ঘ্য যাচাই হয়েছে। মূল অ্যাপের ছবিতে ইংরেজি UI আছে। স্টোরের পূর্ণ যাচাই আসল Windows স্ক্রিনশট না পাওয়া পর্যন্ত আটকে থাকবে। Windows capture script এই Mac-এ পরীক্ষা করা যায়নি। কোনো স্টোরে জমা দেওয়া হয়নি।
