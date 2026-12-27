@file:Suppress(
    "ArgumentListWrapping", "CyclomaticComplexMethod", "FunctionNaming", "LongMethod",
    "LongParameterList", "MaximumLineLength", "MaxLineLength", "Wrapping",
)

package dev.vimivo.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vimivo.core.model.LibrarySort
import dev.vimivo.desktop.library.DesktopLibraryUiState
import dev.vimivo.desktop.player.ui.playerClock
import dev.vimivo.playback.EqualizerPreset
import dev.vimivo.playback.PlaybackProfile
import dev.vimivo.playback.PlaybackSleepTimer
import dev.vimivo.playback.ReplayGainMode
import dev.vimivo.desktop.playback.HotkeyPreset
import dev.vimivo.playback.ToneMapping
import dev.vimivo.playback.UpscaleQuality
import dev.vimivo.playback.VideoQualitySettings
import dev.vimivo.playback.SleepTimerOptions
import dev.vimivo.settings.LibraryViewMode
import dev.vimivo.settings.RepeatBehavior
import dev.vimivo.settings.ShuffleBehavior
import dev.vimivo.settings.ThemeMode
import dev.vimivo.ui.components.VimivoConfirmationDialog
import dev.vimivo.ui.components.VimivoSettingsRow
import dev.vimivo.ui.components.VimivoSettingsSectionHeader

@Composable
internal fun DesktopSettingsPanel(
    state: DesktopLibraryUiState,
    onThemeSelected: (ThemeMode) -> Unit,
    onAddFolder: () -> Unit,
    onRefreshAvailability: () -> Unit,
    onPlaybackProfileSelected: ((PlaybackProfile) -> Unit)? = null,
    onEqualizerPresetSelected: ((EqualizerPreset) -> Unit)? = null,
    onReplayGainModeSelected: ((ReplayGainMode) -> Unit)? = null,
    sleepTimer: PlaybackSleepTimer? = null,
    onExportDiagnostics: (() -> Unit)? = null,
    onCheckForUpdates: (() -> Unit)? = null,
    onOpenFeedback: (() -> Unit)? = null,
    onLibraryViewModeSelected: ((LibraryViewMode) -> Unit)? = null,
    onDefaultSortSelected: ((LibrarySort) -> Unit)? = null,
    onReduceAnimationsToggled: ((Boolean) -> Unit)? = null,
    onHighContrastToggled: ((Boolean) -> Unit)? = null,
    onReduceTransparencyToggled: ((Boolean) -> Unit)? = null,
    onResumePlaybackToggled: ((Boolean) -> Unit)? = null,
    onDefaultSpeedSelected: ((Float) -> Unit)? = null,
    onRepeatBehaviorSelected: ((RepeatBehavior) -> Unit)? = null,
    onShuffleBehaviorSelected: ((ShuffleBehavior) -> Unit)? = null,
    onResetSettings: (() -> Unit)? = null,
    activeProfile: PlaybackProfile = PlaybackProfile.DEFAULT,
    activePreset: EqualizerPreset = EqualizerPreset.FLAT,
    activeReplayGain: ReplayGainMode = ReplayGainMode.OFF,
    diagnosticsStatus: String? = null,
    updateStatus: String? = null,
    videoQuality: VideoQualitySettings? = null,
    onVideoQualityChanged: ((VideoQualitySettings) -> Unit)? = null,
    hotkeyPreset: HotkeyPreset? = null,
    onHotkeyPresetSelected: ((HotkeyPreset) -> Unit)? = null,
    language: String? = null,
    onLanguageSelected: ((String) -> Unit)? = null,
) {
    var showResetDialog by remember { mutableStateOf(false) }

    if (showResetDialog) {
        VimivoConfirmationDialog(
            title = "Reset Application Preferences?",
            message = "This will restore your theme, layout, accessibility, and playback defaults. Your media files, playlists, favorites, and history will remain completely untouched.",
            confirmLabel = "Reset Preferences",
            cancelLabel = "Cancel",
            onConfirm = {
                showResetDialog = false
                onResetSettings?.invoke()
            },
            onDismiss = { showResetDialog = false },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp).padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Category 1: Appearance & Theme
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                    contentDescription = "Appearance and theme settings"
                },
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VimivoSettingsSectionHeader(
                        title = "Appearance & Theme",
                        subtitle = "Select an interface theme matching your display. AMOLED provides pure black background.",
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val isSelected = state.themeMode == mode
                            val label = mode.name.lowercase().replaceFirstChar { it.uppercase() }
                            if (isSelected) {
                                Button(
                                    onClick = { onThemeSelected(mode) },
                                    modifier = Modifier.semantics {
                                        contentDescription = "$label theme, currently active"
                                    },
                                ) {
                                    Text(label)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onThemeSelected(mode) },
                                    modifier = Modifier.semantics {
                                        contentDescription = "Switch to $label theme"
                                    },
                                ) {
                                    Text(label)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (language != null && onLanguageSelected != null) item { LanguageCard(language, onLanguageSelected) }

        // Picture quality and keyboard: these used to live only in the menu bar, where few people look.
        if (videoQuality != null && onVideoQualityChanged != null) item {
            VideoAndKeyboardCard(videoQuality, onVideoQualityChanged, hotkeyPreset, onHotkeyPresetSelected)
        }

        // Category 2: Library & Presentation
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                    contentDescription = "Library presentation preferences"
                },
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VimivoSettingsSectionHeader(
                        title = "Library & Layout",
                        subtitle = "Customize the default presentation mode and sorting for local media browsing.",
                    )
                    VimivoSettingsRow(
                        title = "Default View Mode",
                        subtitle = "Choose between standard compact list rows or rich artwork grid cards.",
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LibraryViewMode.entries.forEach { mode ->
                                val isSelected = state.libraryViewMode == mode
                                val label = mode.name.lowercase().replaceFirstChar { it.uppercase() }
                                if (isSelected) {
                                    Button(onClick = { onLibraryViewModeSelected?.invoke(mode) }) { Text(label) }
                                } else {
                                    OutlinedButton(onClick = { onLibraryViewModeSelected?.invoke(mode) }) { Text(label) }
                                }
                            }
                        }
                    }
                    VimivoSettingsRow(
                        title = "Default Library Sort",
                        subtitle = "Preferred order when navigating audio and video collections.",
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(LibrarySort.TITLE, LibrarySort.ARTIST, LibrarySort.ALBUM, LibrarySort.DURATION).forEach { sort ->
                                val isSelected = state.defaultSort == sort
                                val label = sort.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
                                if (isSelected) {
                                    Button(onClick = { onDefaultSortSelected?.invoke(sort) }) { Text(label) }
                                } else {
                                    OutlinedButton(onClick = { onDefaultSortSelected?.invoke(sort) }) { Text(label) }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Category 3: Playback Profiles & Audio DSP
        if (onPlaybackProfileSelected != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                        contentDescription = "Playback profiles"
                    },
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        VimivoSettingsSectionHeader(
                            title = "Playback Profiles",
                            subtitle = "Instant configuration presets optimizing speed, equalizer curves, ReplayGain, and aspect ratios.",
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PlaybackProfile.BUILTIN_PROFILES.forEach { profile ->
                                val isSelected = activeProfile == profile
                                if (isSelected) {
                                    Button(onClick = { onPlaybackProfileSelected(profile) }) {
                                        Text(profile.name)
                                    }
                                } else {
                                    OutlinedButton(onClick = { onPlaybackProfileSelected(profile) }) {
                                        Text(profile.name)
                                    }
                                }
                            }
                        }
                        Text(activeProfile.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        if (onEqualizerPresetSelected != null || onReplayGainModeSelected != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                        contentDescription = "Audio Equalizer and ReplayGain settings"
                    },
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        VimivoSettingsSectionHeader(
                            title = "Audio DSP: Equalizer & ReplayGain",
                            subtitle = "10-band graphic equalizer with auto-attenuating preamp safety headroom (0 to -12 dB) preventing digital clipping.",
                        )
                        if (onEqualizerPresetSelected != null) {
                            Text("Equalizer Preset:", style = MaterialTheme.typography.labelMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                EqualizerPreset.entries.take(6).forEach { preset ->
                                    val isSelected = activePreset == preset
                                    val label = preset.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
                                    if (isSelected) {
                                        Button(onClick = { onEqualizerPresetSelected(preset) }) { Text(label) }
                                    } else {
                                        OutlinedButton(onClick = { onEqualizerPresetSelected(preset) }) { Text(label) }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                EqualizerPreset.entries.drop(6).forEach { preset ->
                                    val isSelected = activePreset == preset
                                    val label = preset.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
                                    if (isSelected) {
                                        Button(onClick = { onEqualizerPresetSelected(preset) }) { Text(label) }
                                    } else {
                                        OutlinedButton(onClick = { onEqualizerPresetSelected(preset) }) { Text(label) }
                                    }
                                }
                            }
                        }

                        if (onReplayGainModeSelected != null) {
                            Text("ReplayGain Loudness Normalization:", style = MaterialTheme.typography.labelMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ReplayGainMode.entries.forEach { mode ->
                                    val isSelected = activeReplayGain == mode
                                    val label = mode.name.lowercase().replaceFirstChar { it.uppercase() }
                                    if (isSelected) {
                                        Button(onClick = { onReplayGainModeSelected(mode) }) { Text(label) }
                                    } else {
                                        OutlinedButton(onClick = { onReplayGainModeSelected(mode) }) { Text(label) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (sleepTimer != null) {
            item { SleepTimerCard(sleepTimer) }
        }

        // Category 4: Playback Defaults
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                    contentDescription = "Playback behavior defaults"
                },
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VimivoSettingsSectionHeader(
                        title = "Playback & Video Defaults",
                        subtitle = "Configure speed, resumption, and default queue loop modes.",
                    )
                    VimivoSettingsRow(
                        title = "Resume Playback on Launch",
                        subtitle = "Restore last active track and playback position on application restart.",
                    ) {
                        Switch(
                            checked = state.resumePlayback,
                            onCheckedChange = { onResumePlaybackToggled?.invoke(it) },
                            modifier = Modifier.semantics {
                                contentDescription = "Toggle resume playback on launch"
                            },
                        )
                    }
                    VimivoSettingsRow(
                        title = "Default Playback Speed",
                        subtitle = "Base speed applied to new media sessions.",
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                                val isSelected = kotlin.math.abs(state.defaultSpeed - speed) < 0.05f
                                if (isSelected) {
                                    Button(onClick = { onDefaultSpeedSelected?.invoke(speed) }) { Text("${speed}x") }
                                } else {
                                    OutlinedButton(onClick = { onDefaultSpeedSelected?.invoke(speed) }) { Text("${speed}x") }
                                }
                            }
                        }
                    }
                    VimivoSettingsRow(
                        title = "Default Repeat Behavior",
                        subtitle = "Queue loop policy on startup.",
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            RepeatBehavior.entries.forEach { behavior ->
                                val isSelected = state.repeatBehavior == behavior
                                val label = behavior.name.lowercase().replaceFirstChar { it.uppercase() }
                                if (isSelected) {
                                    Button(onClick = { onRepeatBehaviorSelected?.invoke(behavior) }) { Text(label) }
                                } else {
                                    OutlinedButton(onClick = { onRepeatBehaviorSelected?.invoke(behavior) }) { Text(label) }
                                }
                            }
                        }
                    }
                    VimivoSettingsRow(
                        title = "Default Shuffle Behavior",
                        subtitle = "Queue randomization policy on startup.",
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ShuffleBehavior.entries.forEach { behavior ->
                                val isSelected = state.shuffleBehavior == behavior
                                val label = behavior.name.lowercase().replaceFirstChar { it.uppercase() }
                                if (isSelected) {
                                    Button(onClick = { onShuffleBehaviorSelected?.invoke(behavior) }) { Text(label) }
                                } else {
                                    OutlinedButton(onClick = { onShuffleBehaviorSelected?.invoke(behavior) }) { Text(label) }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Category 5: Accessibility & Motion
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                    contentDescription = "Accessibility and visual comfort settings"
                },
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VimivoSettingsSectionHeader(
                        title = "Accessibility & Motion",
                        subtitle = "Adjust animation speeds, transparency, and high contrast for optimal visual comfort.",
                    )
                    VimivoSettingsRow(
                        title = "Reduce Animations",
                        subtitle = "Disables fluid slide transitions and animation timers to prevent vestibular motion sickness.",
                    ) {
                        Switch(
                            checked = state.reduceAnimations,
                            onCheckedChange = { onReduceAnimationsToggled?.invoke(it) },
                            modifier = Modifier.semantics {
                                contentDescription = "Toggle reduce animations"
                            },
                        )
                    }
                    VimivoSettingsRow(
                        title = "High Contrast Mode",
                        subtitle = "Increases border brightness and text contrast across all surfaces and controls.",
                    ) {
                        Switch(
                            checked = state.highContrast,
                            onCheckedChange = { onHighContrastToggled?.invoke(it) },
                            modifier = Modifier.semantics {
                                contentDescription = "Toggle high contrast mode"
                            },
                        )
                    }
                    VimivoSettingsRow(
                        title = "Reduce Transparency",
                        subtitle = "Replaces translucent glass surfaces with solid opaque backgrounds.",
                    ) {
                        Switch(
                            checked = state.reduceTransparency,
                            onCheckedChange = { onReduceTransparencyToggled?.invoke(it) },
                            modifier = Modifier.semantics {
                                contentDescription = "Toggle reduce transparency"
                            },
                        )
                    }
                }
            }
        }

        // Category 6: Library & Local Storage
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                    contentDescription = "Library overview and storage management"
                },
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VimivoSettingsSectionHeader(
                        title = "Library & Local Storage",
                        subtitle = "Locally indexed multimedia files and active personal collections.",
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        StatCard("Music Tracks", state.audio.size.toString(), Modifier.weight(1f))
                        StatCard("Videos", state.video.size.toString(), Modifier.weight(1f))
                        StatCard("Playlists", state.playlists.size.toString(), Modifier.weight(1f))
                        StatCard("Favorites", state.favorites.size.toString(), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onAddFolder,
                            modifier = Modifier.semantics { contentDescription = "Add a new media folder to library" },
                        ) {
                            Text("Add Media Folder")
                        }
                        OutlinedButton(
                            onClick = onRefreshAvailability,
                            modifier = Modifier.semantics { contentDescription = "Refresh library availability" },
                        ) {
                            Text("Refresh Availability")
                        }
                    }
                }
            }
        }

        // Category 7: Diagnostics & Software Updates
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                    contentDescription = "Diagnostics and software updates"
                },
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VimivoSettingsSectionHeader(
                        title = "Diagnostics & Updates",
                        subtitle = "Export privacy-safe diagnostics or check for cryptographically verified updates.",
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (onExportDiagnostics != null) {
                            OutlinedButton(onClick = onExportDiagnostics) {
                                Text("Export Diagnostics")
                            }
                        }
                        if (onCheckForUpdates != null) {
                            OutlinedButton(onClick = onCheckForUpdates) {
                                Text("Check for Updates")
                            }
                        }
                        if (onOpenFeedback != null) {
                            Button(onClick = onOpenFeedback) {
                                Text("Help & Feedback")
                            }
                        }
                    }
                    diagnosticsStatus?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    updateStatus?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }

        // Category 8: Architecture & Design Principles
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                    contentDescription = "Architecture and design principles"
                },
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Design Principles", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Every Sound. Every Frame.",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                    )
                    Text(
                        "Engineered for speed, clarity, and uncompromised audio-video playback fidelity. Media processing runs locally, and network connections are initiated only when you explicitly open remote streams.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Category 9: About Vimivo & Safe Preference Reset
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                    contentDescription = "Application version information and settings reset"
                },
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("About Vimivo", style = MaterialTheme.typography.titleMedium)
                    Text("Version 1.0.0-rc.1 (Release Candidate 1)", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Tagline: Every Sound. Every Frame.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Built with Kotlin Multiplatform, Compose, and native multimedia engines.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    AboutLicensesSection()
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showResetDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.semantics {
                            contentDescription = "Reset application settings to defaults"
                        },
                    ) {
                        Text("Reset Preferences to Default")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        modifier = modifier,
    ) {
        Column(
            Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.headlineMedium)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Start, change or cancel the sleep timer: the same choices, fade and "after this track" as on the phones. */
@Composable
private fun SleepTimerCard(sleepTimer: PlaybackSleepTimer) {
    val state by sleepTimer.state.collectAsState()
    val remaining = state.remainingMillis
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "Sleep timer settings"
        },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            VimivoSettingsSectionHeader(
                title = "Sleep Timer",
                subtitle = when {
                    remaining != null -> "Active: the sound fades out and playback pauses in ${playerClock(remaining)}."
                    state.stopAfterCurrent -> "Active: playback stops when the current track ends."
                    else -> "Fade out and pause after a while, or when the current track ends."
                },
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SleepTimerOptions.MINUTES.forEach { minutes ->
                    OutlinedButton(onClick = { sleepTimer.start(minutes) }) { Text("${minutes}m") }
                }
                OutlinedButton(onClick = sleepTimer::afterCurrent) { Text("After this track") }
                if (remaining != null || state.stopAfterCurrent) {
                    Button(onClick = sleepTimer::cancel) { Text("Cancel") }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun VideoAndKeyboardCard(
    quality: VideoQualitySettings,
    onChange: (VideoQualitySettings) -> Unit,
    hotkeyPreset: HotkeyPreset?,
    onHotkeyPreset: ((HotkeyPreset) -> Unit)?,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = false) { contentDescription = "Video quality and keyboard settings" },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            VimivoSettingsSectionHeader(
                title = "Video quality",
                subtitle = "Higher scaling looks sharper but uses more of the graphics card. Changes apply right away and are remembered.",
            )
            ChoiceRow("Scaling", UpscaleQuality.entries, quality.upscale, { it.label }) { onChange(quality.copy(upscale = it)) }
            ChoiceRow("HDR tone mapping", ToneMapping.entries, quality.toneMapping, { it.label }) { onChange(quality.copy(toneMapping = it)) }
            VimivoSettingsRow(
                title = "Remove colour banding",
                subtitle = "Smooths visible steps in dark gradients.",
            ) {
                Switch(checked = quality.deband, onCheckedChange = { onChange(quality.copy(deband = it)) })
            }
            VimivoSettingsRow(
                title = "Smooth motion",
                subtitle = "Matches video frames to your screen's refresh rate for steadier panning.",
            ) {
                Switch(checked = quality.smoothMotion, onCheckedChange = { onChange(quality.copy(smoothMotion = it)) })
            }
            VimivoSettingsRow(
                title = "Exclusive audio output",
                subtitle = "Takes the sound device for bit-exact playback; other apps are silent while Vimivo plays.",
            ) {
                Switch(checked = quality.exclusiveAudio, onCheckedChange = { onChange(quality.copy(exclusiveAudio = it)) })
            }
            if (hotkeyPreset != null && onHotkeyPreset != null) {
                VimivoSettingsSectionHeader(title = "Keyboard shortcuts", subtitle = "Pick the key layout you already know or override individual keys.")
                ChoiceRow("Layout", HotkeyPreset.entries, hotkeyPreset, { it.displayName }, onHotkeyPreset)
                CustomHotkeyEditorSection()
            }
        }
    }
}

@Composable
private fun CustomHotkeyEditorSection() {
    val prefs = remember {
        dev.vimivo.desktop.platform.DesktopPreferences(
            dev.vimivo.desktop.platform.DesktopDirectories.resolve().data.resolve("preferences.properties").toFile(),
        )
    }
    var expanded by remember { mutableStateOf(false) }
    var overrides by remember { mutableStateOf(prefs.loadCustomHotkeys()) }
    var conflicts by remember { mutableStateOf<List<String>>(emptyList()) }
    val editableCommands = remember {
        listOf(
            dev.vimivo.desktop.playback.DesktopPlayerCommand.TOGGLE_PLAYBACK,
            dev.vimivo.desktop.playback.DesktopPlayerCommand.SEEK_BACK_SHORT,
            dev.vimivo.desktop.playback.DesktopPlayerCommand.SEEK_FORWARD_SHORT,
            dev.vimivo.desktop.playback.DesktopPlayerCommand.TOGGLE_MUTE,
            dev.vimivo.desktop.playback.DesktopPlayerCommand.TOGGLE_FULLSCREEN,
            dev.vimivo.desktop.playback.DesktopPlayerCommand.SNAPSHOT,
            dev.vimivo.desktop.playback.DesktopPlayerCommand.AB_LOOP,
            dev.vimivo.desktop.playback.DesktopPlayerCommand.CYCLE_AUDIO_TRACK,
            dev.vimivo.desktop.playback.DesktopPlayerCommand.CYCLE_SUBTITLE_TRACK,
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) "Hide custom keybindings" else "Customize keybindings (${overrides.size})")
        }
        if (overrides.isNotEmpty()) {
            androidx.compose.material3.TextButton(
                onClick = {
                    overrides = emptyMap()
                    conflicts = emptyList()
                    prefs.saveCustomHotkeys(emptyMap())
                    dev.vimivo.desktop.playback.DesktopPlayerShortcuts.setCustomOverrides(emptyMap())
                },
            ) { Text("Reset custom") }
        }
    }
    if (expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Type a single key (e.g. Space, F, M, Shift+S) to override the preset. Leave blank to inherit the preset.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            editableCommands.forEach { cmd ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(cmd.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    androidx.compose.material3.OutlinedTextField(
                        value = overrides[cmd.name].orEmpty(),
                        onValueChange = { input ->
                            val next = overrides.toMutableMap().apply {
                                if (input.isBlank()) remove(cmd.name) else put(cmd.name, input.trim())
                            }
                            overrides = next
                            val parsedMap = linkedMapOf<Pair<androidx.compose.ui.input.key.Key, Boolean>, dev.vimivo.desktop.playback.DesktopPlayerCommand>()
                            val localConflicts = mutableListOf<String>()
                            next.forEach { (name, spec) ->
                                val c = dev.vimivo.desktop.playback.DesktopPlayerCommand.entries.firstOrNull { it.name == name } ?: return@forEach
                                val km = dev.vimivo.desktop.playback.DesktopPlayerShortcuts.parseKeySpec(spec) ?: return@forEach
                                if (parsedMap.containsKey(km) && parsedMap[km] != c) {
                                    localConflicts += "Conflict: $spec assigned to both ${parsedMap[km]!!.label} and ${c.label}"
                                } else {
                                    parsedMap[km] = c
                                }
                            }
                            conflicts = localConflicts + dev.vimivo.desktop.playback.DesktopPlayerShortcuts.detectConflicts(parsedMap)
                            if (conflicts.isEmpty()) {
                                prefs.saveCustomHotkeys(next)
                                dev.vimivo.desktop.playback.DesktopPlayerShortcuts.setCustomOverrides(next)
                            }
                        },
                        placeholder = { Text("Default") },
                        singleLine = true,
                        modifier = Modifier.width(140.dp),
                    )
                }
            }
            conflicts.forEach { warning ->
                Text(warning, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceRow(label: String, options: List<T>, selected: T, name: (T) -> String, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            options.forEach { option ->
                androidx.compose.material3.FilterChip(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    label = { Text(name(option)) },
                )
            }
        }
    }
}

@Composable
private fun LanguageCard(selected: String, onSelect: (String) -> Unit) {
    var changed by remember { mutableStateOf(false) }
    val strings = dev.vimivo.desktop.ui.desktopStrings()
    val choices = listOf("system" to "Same as computer", "en" to "English", "bn" to "বাংলা")
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Language settings" },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            VimivoSettingsSectionHeader(
                title = "Language / ভাষা",
                subtitle = strings.languageSubtitle,
            )
            ChoiceRow("Language", choices, choices.first { it.first == selected }, { it.second }) {
                changed = it.first != selected
                onSelect(it.first)
            }
            if (changed) Text("Restart Vimivo to use the new language.", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        }
    }
}
