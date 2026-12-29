@file:Suppress("LongParameterList") // Composables take their state, callbacks and styling explicitly.

package dev.vimivo.desktop.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import dev.vimivo.playback.QueueRepeatMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vimivo.desktop.DesktopBookmarksPanel
import dev.vimivo.desktop.playback.DesktopPlayerCommandExecutor
import dev.vimivo.desktop.playback.MpvPlayerEngine
import dev.vimivo.desktop.playback.MpvSubtitleFiles
import dev.vimivo.desktop.player.PlayerIntent
import dev.vimivo.desktop.player.PlayerPanel
import dev.vimivo.desktop.player.PlayerState
import dev.vimivo.playback.ABRepeatRange
import dev.vimivo.playback.EqualizerPreset
import dev.vimivo.playback.PlaybackControlPolicy
import dev.vimivo.playback.PlaybackSpeeds
import dev.vimivo.playback.PlaybackState
import dev.vimivo.playback.SubtitleStyle
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The player's settings panel (spec §2.4): 380 dp, full height beside the video, tabs as a segmented control,
 * content scrolling inside the panel. Every engine call goes through [DesktopPlayerCommandExecutor.perform], so a
 * failure shows on the HUD and playback continues.
 */
@Suppress("CyclomaticComplexMethod")
@Composable
internal fun PlayerSidePanel(
    state: PlayerState,
    panel: PlayerPanel,
    engine: MpvPlayerEngine,
    commands: DesktopPlayerCommandExecutor,
    onIntent: (PlayerIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val windowWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val compact = panel == PlayerPanel.SYNC && windowWidth < 900.dp
    Column(
        modifier
            .width(if (compact) 268.dp else PANEL_WIDTH)
            .fillMaxHeight()
            .background(PlayerPalette.panelGlass)
            .border(1.dp, PlayerPalette.glassBorder)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (panel == PlayerPanel.PLAYLIST) {
            // Dedicated "Up Next" Queue Drawer (IINA / Infuse / VLC 4 international standard — no settings tab clutter!)
            Row(
                Modifier.fillMaxWidth().padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.QueueMusic, null, tint = PlayerPalette.trackPlayed, modifier = Modifier.size(18.dp))
                Text(
                    "Up Next",
                    color = Color.White,
                    style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (state.queue.items.isNotEmpty()) {
                    Text(
                        "${state.queue.currentIndex + 1} / ${state.queue.items.size}",
                        color = PlayerPalette.contentMuted,
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    )
                }
                Spacer(Modifier.weight(1f))
                PlayerIconButton(Icons.Outlined.Close, "Close Up Next") { onIntent(PlayerIntent.ShowPanel(null)) }
            }
            androidx.compose.material3.HorizontalDivider(color = PlayerPalette.glassBorder)
            Spacer(Modifier.height(8.dp))
        } else {
            // International Icon + Full-Word Inspector Rail (Video · Audio · Subtitles · Sync · Bookmarks)
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    INSPECTOR_TABS.forEach { (tab, icon, label) ->
                        val active = panel == tab
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clickable { onIntent(PlayerIntent.ShowPanel(tab)) }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                icon,
                                contentDescription = label,
                                tint = if (active) PlayerPalette.trackPlayed else PlayerPalette.contentMuted,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                label,
                                color = if (active) Color.White else PlayerPalette.contentMuted,
                                fontSize = 10.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Box(
                                Modifier
                                    .width(20.dp)
                                    .height(2.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(if (active) PlayerPalette.trackPlayed else Color.Transparent),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(4.dp))
                PlayerIconButton(Icons.Outlined.Close, "Close inspector") { onIntent(PlayerIntent.ShowPanel(null)) }
            }
            androidx.compose.material3.HorizontalDivider(color = PlayerPalette.glassBorder)
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
            val playback = state.playback
            when (panel) {
                PlayerPanel.PLAYLIST -> PlaylistTab(state, commands, onIntent)
                PlayerPanel.VIDEO -> VideoTab(playback, state.snapshot, engine, commands) {
                    onIntent(PlayerIntent.SetSnapshotOptions(it))
                }
                PlayerPanel.AUDIO -> AudioTab(playback, engine, commands)
                PlayerPanel.SUBTITLES -> SubtitlesTab(playback, engine, commands)
                PlayerPanel.SYNC -> SyncTab(playback, engine, commands)
                PlayerPanel.BOOKMARKS -> {
                    Spacer(Modifier.height(12.dp))
                    DesktopBookmarksPanel(
                        media = playback.media,
                        positionMillis = playback.positionMillis,
                        bookmarks = state.bookmarks,
                        onAdd = { _, _, label -> onIntent(PlayerIntent.AddBookmark(label)) },
                        onSeek = { onIntent(PlayerIntent.Seek(it)) },
                        onRename = { id, label -> onIntent(PlayerIntent.RenameBookmark(id, label)) },
                        onDelete = { onIntent(PlayerIntent.DeleteBookmark(it)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistTab(
    state: PlayerState,
    commands: dev.vimivo.desktop.playback.DesktopPlayerCommandExecutor,
    onIntent: (PlayerIntent) -> Unit,
) {
    val queue = state.queue
    val items = queue.items
    val currentIndex = queue.currentIndex
    Row(
        Modifier.fillMaxWidth().padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerIconButton(
            Icons.Outlined.Shuffle,
            if (queue.shuffleEnabled) "Shuffle: On" else "Shuffle: Off",
            selected = queue.shuffleEnabled,
        ) { commands.execute(dev.vimivo.desktop.playback.DesktopPlayerCommand.TOGGLE_SHUFFLE) }
        val repeatIcon = if (queue.repeatMode == QueueRepeatMode.ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat
        val repeatLabel = when (queue.repeatMode) {
            QueueRepeatMode.OFF -> "Repeat: Off"
            QueueRepeatMode.ALL -> "Repeat: All"
            QueueRepeatMode.ONE -> "Repeat: One"
        }
        PlayerIconButton(
            repeatIcon,
            repeatLabel,
            selected = queue.repeatMode != QueueRepeatMode.OFF,
        ) { commands.execute(dev.vimivo.desktop.playback.DesktopPlayerCommand.CYCLE_REPEAT) }
        Spacer(Modifier.weight(1f))
        PanelButton("Open Library") { onIntent(PlayerIntent.ShowLibrary) }
    }
    if (items.isEmpty()) {
        PanelText("No items in queue. Open media or drop files onto the player.", color = PlayerPalette.contentMuted)
        return
    }
    val mediaList = remember(items) { items.map { it.media } }
    mediaList.forEachIndexed { index, media ->
        PlaylistQueueRow(
            index = index,
            media = media,
            isCurrent = index == currentIndex,
            onClick = { onIntent(PlayerIntent.PlayFrom(mediaList, index)) },
        )
    }
}

@Composable
private fun PlaylistQueueRow(
    index: Int,
    media: dev.vimivo.core.model.MediaItem,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isCurrent) Color(0x2855CEFF) else Color.Transparent)
            .border(
                width = if (isCurrent) 1.dp else 0.dp,
                color = if (isCurrent) Color(0x6655CEFF) else Color.Transparent,
                shape = RoundedCornerShape(8.dp),
            )
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isCurrent) {
            Icon(Icons.Outlined.PlayArrow, null, tint = PlayerPalette.trackPlayed, modifier = Modifier.size(16.dp))
        } else {
            Text(
                "${index + 1}",
                color = PlayerPalette.contentMuted,
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                modifier = Modifier.width(18.dp),
                textAlign = TextAlign.Center,
            )
        }
        dev.vimivo.desktop.DesktopArtwork(media.artworkUri, media.title, 36.dp, cornerRadius = 7.dp)
        Column(Modifier.weight(1f)) {
            Text(
                media.title,
                color = if (isCurrent) Color.White else PlayerPalette.content,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = media.artist?.takeIf(String::isNotBlank) ?: media.fileName
            if (!subtitle.isNullOrBlank() && subtitle != media.title) {
                Text(
                    subtitle,
                    color = PlayerPalette.contentMuted,
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        media.durationMillis?.takeIf { it > 0 }?.let { duration ->
            Text(
                playerClock(duration),
                color = PlayerPalette.contentMuted,
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun AudioTab(playback: PlaybackState, engine: MpvPlayerEngine, commands: DesktopPlayerCommandExecutor) {
    PanelSection("Track")
    PanelRow("Audio track") {
        TrackDropdown(playback.audioTracks, "Default") { track ->
            commands.perform("Audio track") { engine.selectAudioTrack(track?.id) }
        }
    }
    PanelSection("Speed")
    PanelRow("Playback speed") {
        PanelDropdown(
            options = PlaybackSpeeds.PRESETS,
            selected = PlaybackSpeeds.PRESETS.minByOrNull { abs(it - playback.speed) },
            label = { "$it×" },
            placeholder = "1.0×",
            onSelect = { speed -> commands.perform("Speed") { engine.setPlaybackSpeed(speed) } },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    PanelRow("Fine") {
        SpeedStepper(playback.speed) { speed -> commands.perform("Speed") { engine.setPlaybackSpeed(speed) } }
    }

    val audioState by engine.audioEnhancementState.collectAsState()
    val audioSettings = audioState.settings

    PanelSection("Equalizer & Presets")
    PanelRow("Preset") {
        PanelDropdown(
            options = EqualizerPreset.entries,
            selected = audioSettings.preset,
            label = { it.name.lowercase().replaceFirstChar(Char::uppercase) },
            placeholder = "Flat",
            onSelect = { preset ->
                val next = audioSettings.copy(enabled = true, preset = preset)
                engine.applyAudioEnhancements(next)
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    PanelSection("DSP Enhancements")
    SliderRow(
        "Bass Boost",
        audioSettings.bassStrength,
        0f..1f,
        "${(audioSettings.bassStrength * 100).roundToInt()}%",
        reset = 0f,
    ) { strength ->
        engine.applyAudioEnhancements(audioSettings.copy(enabled = true, bassStrength = strength))
    }

    SliderRow(
        "Stereo Widener",
        audioSettings.stereoWidenerStrength,
        0f..1f,
        "${(audioSettings.stereoWidenerStrength * 100).roundToInt()}%",
        reset = 0f,
    ) { strength ->
        engine.applyAudioEnhancements(audioSettings.copy(enabled = true, stereoWidenerStrength = strength))
    }

    PanelRow("Spatial") {
        PanelButton(
            if (audioSettings.spatializerEnabled) "Spatializer (On)" else "Spatializer (Off)",
            modifier = Modifier.fillMaxWidth(),
        ) {
            engine.applyAudioEnhancements(audioSettings.copy(enabled = true, spatializerEnabled = !audioSettings.spatializerEnabled))
        }
    }

    PanelRow("Clarity") {
        PanelButton(
            if (audioSettings.dialogueClarityEnabled) "Dialogue Clarity (On)" else "Dialogue Clarity (Off)",
            modifier = Modifier.fillMaxWidth(),
        ) {
            val next = !audioSettings.dialogueClarityEnabled
            engine.applyAudioEnhancements(audioSettings.copy(dialogueClarityEnabled = next))
        }
    }

    PanelRow("Norm.") {
        PanelButton(
            if (audioSettings.volumeNormalization) "Volume Normalization (On)" else "Volume Normalization (Off)",
            modifier = Modifier.fillMaxWidth(),
        ) {
            val next = !audioSettings.volumeNormalization
            engine.applyAudioEnhancements(audioSettings.copy(volumeNormalization = next))
        }
    }
}

/** Speed in ±0.05× steps (spec #4). */
@Composable
private fun RowScope.SpeedStepper(speed: Float, onSpeed: (Float) -> Unit) {
    fun next(delta: Float) =
        ((speed + delta) * SPEED_PRECISION).roundToInt().div(SPEED_PRECISION).coerceIn(PlaybackSpeeds.RANGE)
    PlayerIconButton(Icons.Outlined.Remove, "Slower 0.05×") { onSpeed(next(-SPEED_STEP)) }
    PanelText("%.2f×".format(speed), modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
    PlayerIconButton(Icons.Outlined.Add, "Faster 0.05×") { onSpeed(next(SPEED_STEP)) }
    if (abs(speed - 1f) > SPEED_EPSILON) PlayerIconButton(Icons.Outlined.RestartAlt, "Normal speed") { onSpeed(1f) }
}

@Composable
private fun SubtitlesTab(playback: PlaybackState, engine: MpvPlayerEngine, commands: DesktopPlayerCommandExecutor) {
    var style by remember { mutableStateOf(SubtitleStyle()) }
    fun restyle(next: SubtitleStyle) {
        if (commands.perform("Subtitle style") { engine.applySubtitleStyle(next) }) style = next
    }
    PanelSection("Track")
    PanelRow("Subtitles") {
        TrackDropdown(playback.subtitleTracks, "Off", allowOff = true) { track ->
            commands.perform("Subtitle track") { engine.selectSubtitleTrack(track?.id) }
        }
    }
    PanelRow("Secondary") {
        TrackDropdown(playback.subtitleTracks, "Off", allowOff = true) { track ->
            restyle(style.copy(secondaryTrackId = track?.id))
        }
    }
    PanelRow("File") {
        PanelButton("Load subtitle file…", Modifier.fillMaxWidth()) {
            chooseSubtitleFile()?.let(MpvSubtitleFiles::forFile)?.let { subtitle ->
                commands.perform("Load subtitle") { engine.addExternalSubtitle(subtitle) }
            }
        }
    }
    PanelRow("Encoding") {
        PanelDropdown(
            options = listOf("auto", "utf-8", "windows-1252", "iso-8859-1", "gbk", "big5", "shift_jis", "euc-kr"),
            selected = style.encoding,
            label = { it.uppercase() },
            placeholder = "AUTO",
            onSelect = { restyle(style.copy(encoding = it)) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    PanelSection("Appearance")
    PanelRow("Font") {
        PanelDropdown(
            options = listOf("sans-serif", "serif", "monospace", "Arial", "Trebuchet MS", "Helvetica"),
            selected = style.fontName ?: "sans-serif",
            label = { it },
            placeholder = "sans-serif",
            onSelect = { restyle(style.copy(fontName = it)) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    SliderRow(
        "Size",
        style.fontSizeSp.toFloat(),
        SUBTITLE_SIZE_RANGE,
        "${style.fontSizeSp} pt",
        reset = DEFAULT_SUBTITLE_SIZE
    ) {
        restyle(style.copy(fontSizeSp = it.roundToInt()))
    }
    PanelRow("Colour") {
        SegmentedChoice(
            options = SUBTITLE_COLOURS.keys.toList(),
            selected = style.textColorHex,
            label = { SUBTITLE_COLOURS.getValue(it) },
            onSelect = { restyle(style.copy(textColorHex = it)) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    SliderRow(
        "Outline",
        style.outlineSize,
        0f..6f,
        "%.1f pt".format(style.outlineSize),
        reset = 2f,
    ) {
        restyle(style.copy(outlineSize = it))
    }
    SliderRow(
        "Shadow",
        style.shadowOffset,
        0f..6f,
        "%.1f pt".format(style.shadowOffset),
        reset = 1f,
    ) {
        restyle(style.copy(shadowOffset = it))
    }
    PanelRow("Background") {
        SegmentedChoice(
            options = listOf(null, "#80000000", "#FF000000"),
            selected = style.backgroundColorHex,
            label = { when (it) { null -> "None"; "#80000000" -> "Glass"; else -> "Solid" } },
            onSelect = { restyle(style.copy(backgroundColorHex = it)) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    PanelRow("ASS override") {
        SegmentedChoice(
            options = listOf("no", "yes", "force", "strip"),
            selected = style.assOverride,
            label = { it.replaceFirstChar(Char::titlecase) },
            onSelect = { restyle(style.copy(assOverride = it)) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    SliderRow(
        "Position",
        style.bottomMarginPercent.toFloat(),
        SUBTITLE_MARGIN_RANGE,
        "${style.bottomMarginPercent} %",
        reset = DEFAULT_SUBTITLE_MARGIN
    ) {
        restyle(style.copy(bottomMarginPercent = it.roundToInt()))
    }
}

@Composable
private fun SyncTab(playback: PlaybackState, engine: MpvPlayerEngine, commands: DesktopPlayerCommandExecutor) {
    PanelSection("Delays")
    val audioStep = PlaybackControlPolicy.AUDIO_DELAY_STEP_MILLIS
    val subtitleStep = PlaybackControlPolicy.SUBTITLE_DELAY_STEP_MILLIS
    PanelRow("Audio delay") {
        DelayStepper(
            "Audio delay",
            playback.audioDelayMillis,
            audioStep,
            onStep = { delta ->
                val next = PlaybackControlPolicy.stepDelay(playback.audioDelayMillis, delta)
                commands.perform("Audio delay") { engine.setAudioDelay(next) }
            },
            onReset = { commands.perform("Reset audio delay") { engine.setAudioDelay(0) } },
        )
    }
    PanelRow("Subtitle delay") {
        DelayStepper(
            "Subtitle delay",
            playback.subtitleDelayMillis,
            subtitleStep,
            onStep = { delta ->
                val next = PlaybackControlPolicy.stepDelay(playback.subtitleDelayMillis, delta)
                commands.perform("Subtitle delay") { engine.setSubtitleDelay(next) }
            },
            onReset = { commands.perform("Reset subtitle delay") { engine.setSubtitleDelay(0) } },
        )
    }
    var secondaryDelay by remember { mutableStateOf(0L) }
    PanelRow("Secondary delay") {
        DelayStepper(
            "Secondary delay",
            secondaryDelay,
            subtitleStep,
            onStep = { delta ->
                val next = PlaybackControlPolicy.stepDelay(secondaryDelay, delta)
                if (commands.perform("Secondary sub delay") { engine.setSecondarySubtitleDelay(next) }) {
                    secondaryDelay = next
                }
            },
            onReset = {
                if (commands.perform("Reset secondary delay") { engine.setSecondarySubtitleDelay(0) }) {
                    secondaryDelay = 0L
                }
            },
        )
    }
    PanelSection("Timing factor")
    var subSpeed by remember { mutableStateOf(1.0f) }
    SliderRow(
        "Sub speed",
        subSpeed,
        0.5f..2.0f,
        "%.2f×".format(subSpeed),
        reset = 1.0f,
    ) {
        val s = ((it * 100f).roundToInt() / 100f).coerceIn(0.5f, 2.0f)
        if (commands.perform("Subtitle speed") { engine.setSubtitleSpeed(s) }) {
            subSpeed = s
        }
    }
    var subFps by remember { mutableStateOf(0f) }
    PanelRow("Sub FPS") {
        PanelDropdown(
            options = listOf(0f, 23.976f, 24f, 25f, 29.97f, 30f),
            selected = subFps,
            label = { if (it == 0f) "Original" else "%.3f fps".format(it) },
            placeholder = "Original",
            onSelect = { fps ->
                if (commands.perform("Subtitle FPS") { engine.setSubtitleFps(fps) }) {
                    subFps = fps
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    PanelRow("Sync") {
        PanelButton("Sync to now", Modifier.fillMaxWidth()) {
            commands.perform("Sync to now") { engine.syncSubtitleToNow() }
        }
    }
    PanelSection("A–B repeat")
    val ab = playback.abRepeat
    PanelRow("Loop") {
        PanelButton(ab.pointA?.let { "A ${playerClock(it)}" } ?: "Set A", Modifier.weight(1f)) {
            commands.perform("Set point A") { engine.setABRepeat(ABRepeatRange(pointA = playback.positionMillis)) }
        }
        Spacer(Modifier.width(6.dp))
        PanelButton(
            ab.pointB?.let { "B ${playerClock(it)}" } ?: "Set B",
            Modifier.weight(1f),
            enabled = ab.pointA != null
        ) {
            val start = ab.pointA ?: return@PanelButton
            if (playback.positionMillis > start) {
                commands.perform(
                    "Set point B"
                ) { engine.setABRepeat(ABRepeatRange(start, playback.positionMillis, enabled = true)) }
            }
        }
        if (ab.pointA != null) {
            Spacer(Modifier.width(6.dp))
            PanelButton("Clear") { commands.perform("Clear loop") { engine.setABRepeat(ABRepeatRange()) } }
        }
    }
    PanelSection("Chapters")
    PanelRow("Chapter") {
        PanelButton("◀ Previous", Modifier.weight(1f), enabled = playback.chapters.isNotEmpty()) {
            commands.perform("Previous chapter") { engine.previousChapter() }
        }
        Spacer(Modifier.width(6.dp))
        PanelButton("Next ▶", Modifier.weight(1f), enabled = playback.chapters.isNotEmpty()) {
            commands.perform("Next chapter") { engine.nextChapter() }
        }
    }
}

@Composable
internal fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    reset: Float,
    onChange: (Float) -> Unit,
) {
    PanelRow(label) {
        VimivoSlider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            label = label,
            valueText = valueText,
            resetValue = reset,
            modifier = Modifier.weight(1f),
        )
        PanelText(
            valueText,
            modifier = Modifier.width(VALUE_WIDTH).padding(start = 8.dp),
            color = PlayerPalette.contentMuted,
            style = PANEL_TEXT.copy(fontFeatureSettings = "tnum"),
            textAlign = TextAlign.End,
        )
    }
}

@Composable
internal fun ColourSlider(label: String, value: Int, onChange: (Int) -> Unit) {
    SliderRow(label, value.toFloat(), COLOUR_RANGE, "%+d".format(value), reset = 0f) { onChange(it.roundToInt()) }
}

private fun chooseSubtitleFile(): File? {
    val dialog = FileDialog(null as Frame?, "Open Subtitle File", FileDialog.LOAD)
    dialog.setFilenameFilter { _, name -> File(name).extension.lowercase() in MpvSubtitleFiles.EXTENSIONS }
    dialog.isVisible = true
    return dialog.files?.firstOrNull() ?: dialog.file?.let { File(dialog.directory, it) }
}

private val INSPECTOR_TABS = listOf(
    Triple(PlayerPanel.VIDEO, Icons.Outlined.Tune, "Video"),
    Triple(PlayerPanel.AUDIO, Icons.Outlined.Audiotrack, "Audio"),
    Triple(PlayerPanel.SUBTITLES, Icons.Outlined.ClosedCaption, "Subtitles"),
    Triple(PlayerPanel.SYNC, Icons.Outlined.Sync, "Sync"),
    Triple(PlayerPanel.BOOKMARKS, Icons.Outlined.BookmarkBorder, "Bookmarks"),
)

private val PANEL_WIDTH = 388.dp
private val VALUE_WIDTH = 64.dp
private val COLOUR_RANGE = -50f..50f
private val SUBTITLE_SIZE_RANGE = 12f..64f
private val SUBTITLE_MARGIN_RANGE = 0f..30f
private const val DEFAULT_SUBTITLE_SIZE = 24f
private const val DEFAULT_SUBTITLE_MARGIN = 5f
private const val SPEED_STEP = 0.05f
private const val SPEED_PRECISION = 100f
private const val SPEED_EPSILON = 0.001f
private val SUBTITLE_COLOURS = linkedMapOf("#FFFFFF" to "White", "#FFFF00" to "Yellow", "#00FFFF" to "Cyan")
