# JNI entry points of Vimivo's libmpv bridge (src/main/cpp/vimivo_mpv_jni.c) are bound by class and method name.
-keep class dev.vimivo.platform.android.playback.LibmpvNative { native <methods>; }

# JNA's dispatcher and the generated FFI interface are looked up by name at runtime.
-keep class com.sun.jna.* { *; }
-keep,includedescriptorclasses interface uniffi.vimivo_ffi.UniffiLib { *; }
-keep class uniffi.vimivo_ffi.** extends com.sun.jna.Structure { public *; }
-keep interface uniffi.vimivo_ffi.** extends com.sun.jna.Callback { *; }
-dontwarn java.awt.**

# Optional desktop/Java-only dependencies transitively included by SMB / audio tagging libraries
-dontwarn javax.el.**
-dontwarn org.ietf.jgss.**
