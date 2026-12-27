package dev.vimivo.platform.android.playback

import uniffi.vimivo_ffi.playbackSpeedPresets

internal object RustPlaybackSpeeds {
    val presets: List<Float> by lazy { playbackSpeedPresets() }
}
