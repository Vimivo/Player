package dev.vimivo.audio

import dev.vimivo.playback.AudioEnhancementSettings
import dev.vimivo.playback.AudioRouteType
import dev.vimivo.playback.EqualizerBand
import dev.vimivo.playback.EqualizerPreset
import dev.vimivo.playback.ReplayGainMode

/**
 * Saved audio DSP profile bound to a specific output device or route (e.g. Bluetooth earbuds,
 * studio wired headphones, USB DAC, or built-in speakers).
 */
data class DeviceAudioProfile(
    val deviceKey: String,
    val displayName: String,
    val settings: AudioEnhancementSettings,
)

/**
 * Portable, immutable store for per-output-device EQ & audio profiles.
 *
 * Keys are normalized (`route:BLUETOOTH`, `device:AirPods Pro`, etc.) so both Android route changes
 * and Desktop libmpv audio device switches automatically remember and restore the user's tuning.
 */
data class DeviceAudioProfileCatalog(
    val autoSwitchEnabled: Boolean = true,
    val profiles: Map<String, DeviceAudioProfile> = emptyMap(),
) {
    fun remember(
        deviceKey: String,
        displayName: String,
        settings: AudioEnhancementSettings,
    ): DeviceAudioProfileCatalog {
        val key = normalizeKey(deviceKey)
        if (key.isEmpty()) return this
        val cleanName = displayName.trim().ifEmpty { key }
        return copy(
            profiles = profiles + (key to DeviceAudioProfile(key, cleanName, settings)),
        )
    }

    fun resolve(deviceKey: String): DeviceAudioProfile? {
        if (!autoSwitchEnabled) return null
        val key = normalizeKey(deviceKey)
        return profiles[key]
    }

    fun remove(deviceKey: String): DeviceAudioProfileCatalog {
        val key = normalizeKey(deviceKey)
        return copy(profiles = profiles - key)
    }

    companion object {
        fun routeKey(route: AudioRouteType): String = "route:${route.name.lowercase()}"

        fun routeDisplayName(route: AudioRouteType): String = when (route) {
            AudioRouteType.SPEAKER -> "Built-in Speaker"
            AudioRouteType.WIRED_HEADSET -> "Wired Headphones"
            AudioRouteType.BLUETOOTH -> "Bluetooth Audio"
            AudioRouteType.USB -> "USB Audio"
            AudioRouteType.HDMI -> "HDMI / External Display"
            AudioRouteType.UNKNOWN -> "Default Output"
        }

        fun deviceKey(rawId: String): String {
            val normalized = normalizeKey(rawId)
            return if (normalized.isEmpty()) "device:auto" else "device:$normalized"
        }

        fun normalizeKey(raw: String): String =
            raw.trim().lowercase().replace('\n', ' ').replace('|', '_')

        /** Compact line-based serialization so Android DataStore & Desktop Preferences need no JSON library. */
        fun encode(catalog: DeviceAudioProfileCatalog): String = buildString {
            append("v1|auto=").append(catalog.autoSwitchEnabled).append('\n')
            catalog.profiles.values.sortedBy { it.deviceKey }.forEach { profile ->
                val s = profile.settings
                val bands = s.bands.joinToString(",") { "${it.centerFrequencyHz}:${it.gainDb}" }
                append(escape(profile.deviceKey)).append('|')
                append(escape(profile.displayName)).append('|')
                append(s.enabled).append('|')
                append(s.preset.name).append('|')
                append(bands).append('|')
                append(s.preampDb).append('|')
                append(s.bassStrength).append('|')
                append(s.trebleGainDb).append('|')
                append(s.replayGainMode.name).append('|')
                append(s.monoDownmix).append('|')
                append(s.volumeNormalization).append('\n')
            }
        }

        @Suppress("MagicNumber", "CyclomaticComplexMethod")
        fun decode(raw: String?): DeviceAudioProfileCatalog {
            if (raw.isNullOrBlank()) return DeviceAudioProfileCatalog()
            val lines = raw.lineSequence().filter { it.isNotBlank() }.toList()
            if (lines.isEmpty()) return DeviceAudioProfileCatalog()
            var autoSwitch = true
            val map = linkedMapOf<String, DeviceAudioProfile>()
            lines.forEach { line ->
                if (line.startsWith("v1|auto=")) {
                    autoSwitch = line.substringAfter("auto=").toBooleanStrictOrNull() ?: true
                    return@forEach
                }
                val parts = line.split('|')
                if (parts.size < 11) return@forEach
                val key = unescape(parts[0])
                val name = unescape(parts[1])
                if (key.isBlank()) return@forEach
                val enabled = parts[2].toBooleanStrictOrNull() ?: false
                val preset = runCatching { EqualizerPreset.valueOf(parts[3]) }.getOrDefault(EqualizerPreset.FLAT)
                val bands = parts[4].split(',').mapNotNull { entry ->
                    val pair = entry.split(':')
                    if (pair.size != 2) return@mapNotNull null
                    val hz = pair[0].toIntOrNull() ?: return@mapNotNull null
                    val db = pair[1].toFloatOrNull() ?: return@mapNotNull null
                    EqualizerBand(hz, db)
                }
                val preamp = parts[5].toFloatOrNull() ?: 0f
                val bass = parts[6].toFloatOrNull() ?: 0f
                val treble = parts[7].toFloatOrNull() ?: 0f
                val replayGain = runCatching { ReplayGainMode.valueOf(parts[8]) }.getOrDefault(ReplayGainMode.OFF)
                val mono = parts[9].toBooleanStrictOrNull() ?: false
                val normalize = parts[10].toBooleanStrictOrNull() ?: false
                map[key] = DeviceAudioProfile(
                    deviceKey = key,
                    displayName = name.ifBlank { key },
                    settings = AudioEnhancementSettings(
                        enabled = enabled,
                        preset = preset,
                        bands = bands,
                        preampDb = preamp,
                        bassStrength = bass,
                        trebleGainDb = treble,
                        replayGainMode = replayGain,
                        monoDownmix = mono,
                        volumeNormalization = normalize,
                    ),
                )
            }
            return DeviceAudioProfileCatalog(autoSwitchEnabled = autoSwitch, profiles = map)
        }

        private fun escape(value: String): String =
            value.replace("%", "%25").replace("|", "%7C").replace("\n", "%0A")

        private fun unescape(value: String): String =
            value.replace("%0A", "\n").replace("%7C", "|").replace("%25", "%")
    }
}
