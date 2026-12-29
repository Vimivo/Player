@file:Suppress("LongParameterList", "CyclomaticComplexMethod", "ComplexCondition") // Composables take their state, callbacks and styling explicitly.

package dev.vimivo.desktop.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.HorizontalDivider
import dev.vimivo.desktop.playback.MpvSubtitleFiles
import dev.vimivo.desktop.player.ui.chooseExternalSubtitleFile
import dev.vimivo.playback.QueueRepeatMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FastForward
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import dev.vimivo.desktop.player.ui.DesktopAudioVisualizer
import dev.vimivo.desktop.player.ui.DesktopToolbarConfig
import dev.vimivo.desktop.player.ui.DesktopMiniPlayerView
import dev.vimivo.desktop.player.ui.DesktopPipOverlay
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vimivo.core.model.MediaItem
import dev.vimivo.desktop.ArtworkPlaceholderColors
import dev.vimivo.desktop.DesktopArtwork
import dev.vimivo.desktop.platform.DesktopPlatform
import dev.vimivo.desktop.playback.DesktopPlayerCommand
import dev.vimivo.desktop.playback.DesktopPlayerCommandExecutor
import dev.vimivo.desktop.playback.MpvPlayerEngine
import dev.vimivo.desktop.player.ui.PlayerAppearance
import dev.vimivo.desktop.player.ui.PlayerIconButton
import dev.vimivo.desktop.player.ui.PlayerPalette
import dev.vimivo.desktop.player.ui.PlayerSidePanel
import dev.vimivo.desktop.player.ui.PlayerVolumeControl
import dev.vimivo.desktop.player.ui.VimivoTimeline
import dev.vimivo.desktop.player.ui.playerClock
import dev.vimivo.desktop.player.ui.playerDockedControlSurface
import dev.vimivo.desktop.player.ui.verticalWheelRotation
import dev.vimivo.desktop.player.ui.wheelAdjustment
import dev.vimivo.desktop.player.ui.LocalSeekController
import dev.vimivo.desktop.player.ui.rememberPointerAwake
import dev.vimivo.desktop.resources.Res
import dev.vimivo.desktop.resources.player_controls
import dev.vimivo.desktop.resources.player_exit_fullscreen
import dev.vimivo.desktop.resources.player_fullscreen
import dev.vimivo.desktop.resources.player_next
import dev.vimivo.desktop.resources.player_panel
import dev.vimivo.desktop.resources.player_pause
import dev.vimivo.desktop.resources.player_play
import dev.vimivo.desktop.resources.player_playlist
import dev.vimivo.desktop.resources.player_previous
import dev.vimivo.desktop.resources.player_seek
import dev.vimivo.desktop.resources.player_stop
import dev.vimivo.desktop.resources.player_time_toggle
import dev.vimivo.desktop.resources.player_unknown_time
import dev.vimivo.desktop.resources.player_volume
import dev.vimivo.playback.PlaybackStatus
import dev.vimivo.playback.PlaybackControlPolicy
import androidx.compose.runtime.collectAsState
import org.jetbrains.compose.resources.stringResource
import java.awt.Component

/**
 * The player window: only the player, never the library. Video fills the stage on black; audio shows its own
 * layout. The video surface is always composed (collapsed to 1 dp when hidden) because libmpv renders into it.
 * In fullscreen the controls move to the floating controller ([FullscreenController]); nothing can draw over the
 * native video in this window.
 */
@Composable
internal fun PlayerWindowContent(
    state: PlayerState,
    appearance: PlayerAppearance,
    /** Hosts the native video surface; always composed, collapsed to 1 dp when no video shows. */
    videoSurface: @Composable (Modifier) -> Unit,
    engine: MpvPlayerEngine,
    commands: DesktopPlayerCommandExecutor,
    onIntent: (PlayerIntent) -> Unit,
    /** The native video component: mouse movement over it brings auto-hidden controls back. */
    videoComponent: Component? = null,
    sleepRemainingLabel: String? = null,
    adjustVolume: (Float) -> Unit,
) {
    if (state.miniPlayer) {
        Box(Modifier.fillMaxSize()) {
            // Keep the native video canvas attached so leaving Mini Player never detaches libmpv's renderer.
            videoSurface(Modifier.size(1.dp).align(Alignment.TopStart))
            DesktopMiniPlayerView(state, onIntent)
        }
        return
    }

    if (state.pipMode) {
        Column(Modifier.fillMaxSize().background(Color.Black)) {
            videoSurface(Modifier.fillMaxWidth().weight(1f))
            DesktopPipOverlay(state, onIntent)
        }
        return
    }

    val media = state.playback.media
    val showsAudio = (state.presentation == PlayerPresentation.AUDIO || state.audioOnlyMode) && media != null
    val showsVideo = state.presentation == PlayerPresentation.VIDEO && state.loadingTitle == null && !state.audioOnlyMode
    val barInteraction = remember { MutableInteractionSource() }
    val barHovered by barInteraction.collectIsHoveredAsState()
    val paused = state.playback.status != PlaybackStatus.Playing
    val seekState by LocalSeekController.current.state.collectAsState()
    // Optional (View ▸ Auto-hide Controls, off by default): windowed video hides the bar while the pointer rests.
    val controlsAwake = videoComponent?.takeIf { state.autoHidesControls(showsVideo) }
        ?.let { rememberPointerAwake(it, hold = barHovered || paused || seekState.scrubMillis != null) } ?: true
    val panel = state.panel?.takeUnless { state.fullscreen }
    // Black stage with light content: text never falls back to the default dark content colour.
    Surface(Modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
        val backdrop = if (showsAudio && !appearance.amoled) {
            Modifier.background(PlayerPalette.audioStage)
        } else {
            Modifier
        }
        Column(Modifier.fillMaxSize().then(backdrop)) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    when {
                        state.loadingTitle != null -> PlayerLoadingCard(state.loadingTitle, Modifier.fillMaxSize())
                        (state.presentation == PlayerPresentation.AUDIO || state.audioOnlyMode) && media != null -> {
                            AudioStage(
                                media = media,
                                queue = state.queue,
                                isPlaying = !paused,
                                highContrast = appearance.highContrast,
                                lyrics = state.lyrics,
                                positionMillis = state.playback.positionMillis,
                                onSeek = { pos -> onIntent(PlayerIntent.Seek(pos)) },
                                onPlayQueueIndex = { idx ->
                                    val items = state.queue.items.map { it.media }
                                    if (idx in items.indices) onIntent(PlayerIntent.PlayFrom(items, idx))
                                },
                                adjustVolume = adjustVolume,
                            )
                        }
                    }
                    videoSurface(
                        if (showsVideo) Modifier.fillMaxSize() else Modifier.size(1.dp).align(Alignment.TopStart),
                    )
                }
                if (panel != null) PlayerSidePanel(state, panel, engine, commands, onIntent)
                if (state.statsHudVisible && panel == null) {
                    dev.vimivo.desktop.player.ui.DesktopStatsOverlay(
                        engine = engine,
                        onDismiss = { onIntent(PlayerIntent.ToggleStatsHud) },
                    )
                }
            }
            var introDismissed by remember(media?.uri) { mutableStateOf(false) }
            if (showsVideo && !state.fullscreen && controlsAwake && !paused &&
                state.playback.positionMillis in 1_000L..120_000L && !introDismissed
            ) {
                Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = {
                        introDismissed = true
                        onIntent(PlayerIntent.SkipIntro)
                    }) {
                        Icon(Icons.Outlined.FastForward, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Skip intro")
                    }
                    IconButton(onClick = { introDismissed = true }) {
                        Icon(Icons.Outlined.Close, "Dismiss skip intro")
                    }
                }
            }
            PlayerMessages(state, onIntent)
            if (state.showsControlBar() && controlsAwake) {
                PlayerControlBar(
                    state = state,
                    appearance = appearance,
                    engine = engine,
                    commands = commands,
                    onIntent = onIntent,
                    adjustVolume = adjustVolume,
                    sleepRemainingLabel = sleepRemainingLabel,
                    modifier = Modifier.hoverable(barInteraction),
                )
            }
        }
    }
}

@Suppress("LongMethod")
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AudioStage(
    media: MediaItem,
    queue: dev.vimivo.playback.PlaybackQueueState,
    isPlaying: Boolean,
    highContrast: Boolean,
    lyrics: dev.vimivo.core.lyrics.LyricsDocument?,
    positionMillis: Long,
    onSeek: (Long) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    adjustVolume: (Float) -> Unit,
) {
    // 0 = Up Next Queue (default on wide studio view), 1 = Visualizer, 2 = Lyrics
    var mode by remember { mutableStateOf(0) }
    val activeLyricIndex = remember(lyrics, positionMillis) {
        lyrics?.findActiveLineIndex(positionMillis) ?: -1
    }
    val qualityBadge = remember(media.uri, media.bitrate) {
        val ext = media.uri.substringAfterLast('.', "").substringBefore('?').uppercase()
        val kbps = media.bitrate?.takeIf { it > 0 }?.div(1000)
        val lossless = ext in setOf("FLAC", "ALAC", "WAV", "AIFF", "DSF")
        listOfNotNull(
            ext.takeIf { it.length in 2..5 },
            kbps?.let { "$it kbps" },
            if (lossless) "Lossless" else null,
        ).joinToString(" · ")
    }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(
                androidx.compose.ui.graphics.Brush.radialGradient(
                    colors = listOf(Color(0x3338BDF8), Color(0x140E223A), Color.Transparent),
                    radius = 900f,
                ),
            )
            .onPointerEvent(PointerEventType.Scroll) { event ->
                val change = event.changes.firstOrNull() ?: return@onPointerEvent
                val delta = wheelAdjustment(event.verticalWheelRotation(), PlaybackControlPolicy.DEFAULT_VOLUME_STEP)
                if (delta != 0f && !change.isConsumed) {
                    adjustVolume(delta)
                    change.consume()
                }
            }
            .padding(horizontal = 36.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        val wideStage = maxWidth >= 740.dp
        val artworkSize = if (wideStage) {
            minOf(maxHeight - 160.dp, 260.dp).coerceIn(160.dp, 260.dp)
        } else {
            minOf(maxWidth - 48.dp, maxHeight - 170.dp).coerceIn(120.dp, 220.dp)
        }
        val modeTabs = listOf(0 to "Up Next", 1 to "Visualizer", 2 to "Lyrics")

        @Composable
        fun ModePillBar() {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0x660D1524),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            ) {
                Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    modeTabs.forEach { (idx, label) ->
                        val active = mode == idx
                        Surface(
                            onClick = { mode = idx },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) Color(0x3838BDF8) else Color.Transparent,
                            border = if (active) androidx.compose.foundation.BorderStroke(1.dp, Color(0x8855CEFF)) else null,
                        ) {
                            Text(
                                label,
                                color = if (active) Color(0xFF9BE7FF) else PlayerPalette.contentMuted,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        @Composable
        fun StudioSidePanel(panelModifier: Modifier) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0x730E1626),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.04f)),
                    ),
                ),
                modifier = panelModifier,
            ) {
                when (mode) {
                    1 -> Column(
                        Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        DesktopAudioVisualizer(
                            isPlaying = isPlaying,
                            modifier = Modifier.fillMaxWidth().height(180.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (isPlaying) "Live Studio Spectrum" else "Paused",
                            color = PlayerPalette.contentMuted,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    2 -> {
                        if (lyrics == null || lyrics.lines.isEmpty()) {
                            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("No local lyrics found", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Place a matching .lrc file beside the audio track for synced lyrics.",
                                        color = PlayerPalette.contentMuted,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        } else {
                            val listState = androidx.compose.foundation.lazy.rememberLazyListState()
                            LaunchedEffect(activeLyricIndex) {
                                if (activeLyricIndex >= 0) {
                                    listState.animateScrollToItem((activeLyricIndex - 1).coerceAtLeast(0))
                                }
                            }
                            androidx.compose.foundation.lazy.LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize().padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(lyrics.lines.size) { index ->
                                    val line = lyrics.lines[index]
                                    val active = index == activeLyricIndex
                                    Text(
                                        text = line.text.ifBlank { "♪" },
                                        color = if (active) Color.White else PlayerPalette.contentMuted,
                                        style = if (active) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.clickable(enabled = line.timeMillis != null) {
                                            line.timeMillis?.let(onSeek)
                                        },
                                    )
                                }
                            }
                        }
                    }
                    else -> Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Up Next", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${queue.items.size} ${if (queue.items.size == 1) "track" else "tracks"}",
                                color = PlayerPalette.contentMuted,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        androidx.compose.foundation.lazy.LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(queue.items.size) { index ->
                                val item = queue.items[index].media
                                val isCurrent = index == queue.currentIndex
                                Surface(
                                    onClick = { onPlayQueueIndex(index) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isCurrent) Color(0x2B38BDF8) else Color.Transparent,
                                    border = if (isCurrent) androidx.compose.foundation.BorderStroke(1.dp, Color(0x5555CEFF)) else null,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        DesktopArtwork(item.artworkUri, item.title, 38.dp, cornerRadius = 8.dp)
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                item.title,
                                                color = if (isCurrent) Color.White else PlayerPalette.content,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val meta = listOfNotNull(item.artist, item.album).filter(String::isNotBlank).joinToString(" · ")
                                            if (meta.isNotEmpty()) {
                                                Text(
                                                    meta,
                                                    color = PlayerPalette.contentMuted,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        item.durationMillis?.takeIf { it > 0 }?.let { dur ->
                                            Text(
                                                playerClock(dur),
                                                color = if (isCurrent) Color(0xFF9BE7FF) else PlayerPalette.contentMuted,
                                                style = TextStyle(fontSize = 11.sp, fontFeatureSettings = "tnum"),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (wideStage) {
            // Apple Music / Tidal Studio Split Layout
            Row(
                modifier = Modifier.fillMaxSize().widthIn(max = 1020.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(36.dp),
            ) {
                Column(
                    modifier = Modifier.weight(0.46f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        shadowElevation = 24.dp,
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        color = Color.Transparent,
                    ) {
                        DesktopArtwork(
                            uri = media.artworkUri,
                            title = media.title,
                            size = artworkSize,
                            cornerRadius = 20.dp,
                            placeholder = ArtworkPlaceholderColors(
                                background = PlayerPalette.artworkPlaceholder,
                                foreground = if (highContrast) Color.White else PlayerPalette.artworkLetter,
                            ),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        media.title,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = remember(media.artist, media.album) {
                        listOfNotNull(media.artist, media.album).filter(String::isNotBlank).joinToString(" · ")
                    }
                    if (subtitle.isNotEmpty()) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (highContrast) Color.White else PlayerPalette.contentMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (qualityBadge.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0x2638BDF8),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x5555CEFF)),
                        ) {
                            Text(
                                qualityBadge,
                                color = Color(0xFF9BE7FF),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    ModePillBar()
                }
                StudioSidePanel(
                    panelModifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight()
                        .padding(vertical = 12.dp),
                )
            }
        } else {
            // Compact Centered Studio Layout
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (mode == 1) {
                    DesktopAudioVisualizer(isPlaying = isPlaying, modifier = Modifier.fillMaxWidth().height(artworkSize))
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 20.dp,
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        color = Color.Transparent,
                    ) {
                        DesktopArtwork(
                            uri = media.artworkUri,
                            title = media.title,
                            size = artworkSize,
                            cornerRadius = 18.dp,
                            placeholder = ArtworkPlaceholderColors(
                                background = PlayerPalette.artworkPlaceholder,
                                foreground = if (highContrast) Color.White else PlayerPalette.artworkLetter,
                            ),
                        )
                    }
                }
                Text(
                    media.title,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = remember(media.artist, media.album) {
                    listOfNotNull(media.artist, media.album).filter(String::isNotBlank).joinToString(" · ")
                }
                if (subtitle.isNotEmpty()) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = PlayerPalette.contentMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (qualityBadge.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0x2638BDF8),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x5555CEFF)),
                    ) {
                        Text(qualityBadge, color = Color(0xFF9BE7FF), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
                ModePillBar()
            }
        }
    }
}

/** Resume prompt and HUD feedback; laid out above the controls because nothing can draw over native video. */
@Composable
private fun PlayerMessages(state: PlayerState, onIntent: (PlayerIntent) -> Unit) {
    val prompt = state.resumePrompt
    val hud = state.hud
    if (prompt == null && hud == null) return
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.Center) {
        if (prompt != null) {
            ResumeToast(
                prompt = prompt,
                onStartOver = { onIntent(PlayerIntent.StartOver) },
                onDismiss = { onIntent(PlayerIntent.DismissResume) },
            )
        } else if (hud != null) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Text(hud.text(), modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }
    }
}

@Composable
private fun PlayerControlBar(
    state: PlayerState,
    appearance: PlayerAppearance,
    engine: MpvPlayerEngine,
    commands: DesktopPlayerCommandExecutor,
    onIntent: (PlayerIntent) -> Unit,
    adjustVolume: (Float) -> Unit,
    sleepRemainingLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val playback = state.playback
    val controlsLabel = stringResource(Res.string.player_controls)
    Column(
        modifier.fillMaxWidth()
            .playerDockedControlSurface(appearance)
            .semantics { contentDescription = controlsLabel },
    ) {
        androidx.compose.material3.HorizontalDivider(
            thickness = 1.dp,
            color = if (appearance.highContrast) Color(0xFFE2E8F0) else Color.White.copy(alpha = 0.12f),
        )
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            VimivoTimeline(
                playback = playback,
                label = stringResource(Res.string.player_seek),
                bookmarks = state.bookmarks,
                onAbChange = { onIntent(PlayerIntent.SetAbRepeat(it)) },
                modifier = Modifier.weight(1f),
            )
            TimeReadout(state, onIntent)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compactBar = maxWidth < 780.dp
            val tightBar = maxWidth < 620.dp
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    PlayerVolumeControl(
                        volume = playback.volume,
                        maxVolume = state.maxVolume,
                        muteIcon = Icons.AutoMirrored.Outlined.VolumeOff,
                        volumeIcon = Icons.AutoMirrored.Outlined.VolumeUp,
                        label = stringResource(Res.string.player_volume),
                        onVolume = { onIntent(PlayerIntent.SetVolume(it)) },
                        onToggleMute = { onIntent(PlayerIntent.Command(DesktopPlayerCommand.TOGGLE_MUTE)) },
                        onRelativeVolume = adjustVolume,
                        sliderWidth = if (tightBar) 48.dp else if (compactBar) 62.dp else 80.dp,
                    )
                    if (!tightBar) {
                        Spacer(Modifier.width(8.dp))
                        QuickSpeedPill(playback.speed, onSetSpeed = { onIntent(PlayerIntent.SetSpeed(it)) })
                    }
                    if (sleepRemainingLabel != null && !tightBar) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0x3D55CEFF),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x8855CEFF)),
                            modifier = Modifier
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clickable { onIntent(PlayerIntent.ToggleSleepTimer) },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Outlined.Bedtime, "Sleep timer", tint = Color(0xFF9BE7FF), modifier = Modifier.size(13.dp))
                                Text(
                                    sleepRemainingLabel,
                                    color = Color(0xFF9BE7FF),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                            }
                        }
                    }
                    if (!compactBar) {
                        Spacer(Modifier.width(6.dp))
                        PlayerIconButton(Icons.Outlined.Stop, stringResource(Res.string.player_stop)) { onIntent(PlayerIntent.Stop) }
                    }
                }
                PlayerTransport(
                    playing = playback.status == PlaybackStatus.Playing,
                    shuffle = state.queue.shuffleEnabled,
                    repeatMode = state.queue.repeatMode,
                    compact = compactBar,
                    onIntent = onIntent,
                )
                Row(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(if (compactBar) 2.dp else 4.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerTools(
                        state = state,
                        engine = engine,
                        commands = commands,
                        compact = compactBar,
                        onIntent = onIntent,
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun PlayerTransport(
    playing: Boolean,
    shuffle: Boolean,
    repeatMode: QueueRepeatMode,
    compact: Boolean = false,
    onIntent: (PlayerIntent) -> Unit,
) {
    val repeatIcon = if (repeatMode == QueueRepeatMode.ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat
    val repeatLabel = when (repeatMode) {
        QueueRepeatMode.OFF -> "Repeat: Off (R)"
        QueueRepeatMode.ALL -> "Repeat: All (R)"
        QueueRepeatMode.ONE -> "Repeat: One (R)"
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!compact) {
            PlayerIconButton(
                Icons.Outlined.Shuffle,
                if (shuffle) "Shuffle: On (S)" else "Shuffle: Off (S)",
                selected = shuffle,
                size = 30.dp,
                iconSize = 16.dp,
            ) { onIntent(PlayerIntent.Command(DesktopPlayerCommand.TOGGLE_SHUFFLE)) }
        }
        PlayerIconButton(Icons.Outlined.SkipPrevious, stringResource(Res.string.player_previous)) {
            onIntent(PlayerIntent.Previous)
        }
        PlayerIconButton(
            if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
            stringResource(if (playing) Res.string.player_pause else Res.string.player_play),
            size = 40.dp,
            iconSize = 23.dp,
            emphasized = true,
        ) { onIntent(PlayerIntent.TogglePlayback) }
        PlayerIconButton(Icons.Outlined.SkipNext, stringResource(Res.string.player_next)) {
            onIntent(PlayerIntent.Next)
        }
        if (!compact) {
            PlayerIconButton(
                repeatIcon,
                repeatLabel,
                selected = repeatMode != QueueRepeatMode.OFF,
                size = 30.dp,
                iconSize = 16.dp,
            ) { onIntent(PlayerIntent.Command(DesktopPlayerCommand.CYCLE_REPEAT)) }
        }
    }
}

@Composable
private fun PlayerTools(
    state: PlayerState,
    engine: MpvPlayerEngine,
    commands: DesktopPlayerCommandExecutor,
    compact: Boolean = false,
    onIntent: (PlayerIntent) -> Unit,
) {
    val config = state.toolbarConfig
    val video = state.presentation == PlayerPresentation.VIDEO
    val audioOnly = state.audioOnlyMode
    val recording = state.isRecording
    val panelOpen = state.panel != null
    val fullscreen = state.fullscreen

    if (video) {
        QuickSubtitleMenuButton(state, engine, commands, onIntent)
        if (!compact) QuickAudioTrackMenuButton(state, engine, commands, onIntent)
    }
    PlayerIconButton(
        Icons.AutoMirrored.Outlined.QueueMusic,
        if (state.panel == PlayerPanel.PLAYLIST) "Hide Playlist" else "Playlist / Up Next",
        selected = state.panel == PlayerPanel.PLAYLIST,
    ) {
        onIntent(PlayerIntent.ShowPanel(if (state.panel == PlayerPanel.PLAYLIST) null else PlayerPanel.PLAYLIST))
    }
    val paletteShortcut = remember { if (DesktopPlatform.detect() == DesktopPlatform.MACOS) "⌘K" else "Ctrl+K" }
    if (!compact) {
        PlayerIconButton(Icons.Outlined.Search, "Command Palette ($paletteShortcut)") {
            onIntent(PlayerIntent.ToggleCommandPalette)
        }
    }
    if (config.showAudioOnly && video) {
        PlayerIconButton(
            Icons.Outlined.Audiotrack,
            if (audioOnly) "Disable Audio-only Mode" else "Audio-only Mode",
            selected = audioOnly,
        ) {
            onIntent(PlayerIntent.ToggleAudioOnlyMode)
        }
    }
    if (config.showPip) {
        PlayerIconButton(
            Icons.Outlined.PictureInPicture,
            "Picture-in-Picture",
        ) {
            onIntent(PlayerIntent.TogglePipMode)
        }
    }
    if (config.showMiniPlayer) {
        PlayerIconButton(
            Icons.Outlined.Headphones,
            "Mini Player (M)",
        ) {
            onIntent(PlayerIntent.ToggleMiniPlayer)
        }
    }
    if (config.showRecord) {
        PlayerIconButton(
            Icons.Outlined.FiberManualRecord,
            if (recording) "Recording Stream… (Click to Stop)" else "Record Stream to File",
            selected = recording,
        ) {
            onIntent(PlayerIntent.ToggleRecording)
        }
    }
    if (config.showSettings) {
        PlayerIconButton(
            Icons.Outlined.Settings,
            stringResource(Res.string.player_panel),
            selected = panelOpen && state.panel != PlayerPanel.PLAYLIST,
        ) {
            onIntent(PlayerIntent.ShowPanel(if (panelOpen && state.panel != PlayerPanel.PLAYLIST) null else PlayerPanel.VIDEO))
        }
    }
    if (config.showFullscreen) {
        PlayerIconButton(
            if (fullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
            stringResource(if (fullscreen) Res.string.player_exit_fullscreen else Res.string.player_fullscreen),
        ) { onIntent(PlayerIntent.SetFullscreen(!fullscreen)) }
    }
}

@Composable
private fun QuickSubtitleMenuButton(
    state: PlayerState,
    engine: MpvPlayerEngine,
    commands: DesktopPlayerCommandExecutor,
    onIntent: (PlayerIntent) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val tracks = state.playback.subtitleTracks
    val active = tracks.any { it.isSelected }
    Box {
        PlayerIconButton(
            Icons.Outlined.ClosedCaption,
            "Subtitles (V)",
            selected = active,
        ) { expanded = true }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Off", fontWeight = if (!active) FontWeight.Bold else FontWeight.Normal) },
                onClick = {
                    commands.perform("Subtitles off") { engine.selectSubtitleTrack(null) }
                    expanded = false
                },
            )
            tracks.forEach { track ->
                DropdownMenuItem(
                    text = {
                        Text(
                            track.label,
                            fontWeight = if (track.isSelected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    onClick = {
                        commands.perform("Subtitle track") { engine.selectSubtitleTrack(track.id) }
                        expanded = false
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Load Subtitle File…") },
                onClick = {
                    expanded = false
                    chooseExternalSubtitleFile()?.let(MpvSubtitleFiles::forFile)?.let { subtitle ->
                        commands.perform("Load subtitle") { engine.addExternalSubtitle(subtitle) }
                    }
                },
            )
            DropdownMenuItem(
                text = { Text("Subtitle Settings…") },
                onClick = {
                    expanded = false
                    onIntent(PlayerIntent.ShowPanel(PlayerPanel.SUBTITLES))
                },
            )
        }
    }
}

@Composable
private fun QuickAudioTrackMenuButton(
    state: PlayerState,
    engine: MpvPlayerEngine,
    commands: DesktopPlayerCommandExecutor,
    onIntent: (PlayerIntent) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val tracks = state.playback.audioTracks
    Box {
        PlayerIconButton(
            Icons.Outlined.Audiotrack,
            "Audio Track (B)",
            selected = expanded,
        ) { expanded = true }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (tracks.isEmpty()) {
                DropdownMenuItem(text = { Text("Default Audio Track") }, enabled = false, onClick = {})
            } else {
                tracks.forEach { track ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                track.label,
                                fontWeight = if (track.isSelected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        onClick = {
                            commands.perform("Audio track") { engine.selectAudioTrack(track.id) }
                            expanded = false
                        },
                    )
                }
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = {
                    Text(if (state.dialogueClarity) "Dialogue Clarity (On)" else "Dialogue Clarity (Off)")
                },
                onClick = {
                    expanded = false
                    onIntent(PlayerIntent.ToggleDialogueClarity)
                },
            )
            DropdownMenuItem(
                text = { Text("Audio & Equalizer…") },
                onClick = {
                    expanded = false
                    onIntent(PlayerIntent.ShowPanel(PlayerPanel.AUDIO))
                },
            )
        }
    }
}

/** "00:24 / 05:12" in tabular figures; a click switches to "-04:48 / 05:12" (remembered). */
@Composable
internal fun TimeReadout(state: PlayerState, onIntent: (PlayerIntent) -> Unit, modifier: Modifier = Modifier) {
    val playback = state.playback
    val duration = playback.durationMillis?.takeIf { it > 0 }
    val unknown = stringResource(Res.string.player_unknown_time)
    val seekState by LocalSeekController.current.state.collectAsState()
    val shownPosition = seekState.overrideMillis ?: playback.positionMillis
    val shown = if (state.showRemainingTime && duration != null) {
        "-" + dev.vimivo.playback.TimelineGeometry.clockLabel(duration - shownPosition, duration)
    } else {
        dev.vimivo.playback.TimelineGeometry.clockLabel(shownPosition, duration ?: 0L)
    }
    val label = stringResource(Res.string.player_time_toggle)
    Text(
        "$shown / ${duration?.let(::playerClock) ?: unknown}",
        color = PlayerPalette.content,
        style = TIME_TEXT,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable { onIntent(PlayerIntent.ToggleRemainingTime) }
            .semantics { contentDescription = label }
            .padding(horizontal = 4.dp, vertical = 6.dp),
    )
}

private val TIME_TEXT = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum")

@Composable
private fun QuickSpeedPill(speed: Float, onSetSpeed: (Float) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f)

    Box {
        val isCustomSpeed = kotlin.math.abs(speed - 1.0f) > 0.01f
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isCustomSpeed) Color(0x3D55CEFF) else Color.White.copy(alpha = 0.11f),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                if (isCustomSpeed) Color(0x8855CEFF) else Color.White.copy(alpha = 0.18f),
            ),
            modifier = Modifier
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable { expanded = true }
                .padding(horizontal = 2.dp),
        ) {
            Text(
                "${(speed * 100).roundToInt() / 100f}×",
                color = if (isCustomSpeed) Color(0xFF9BE7FF) else Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            speeds.forEach { s ->
                DropdownMenuItem(
                    text = {
                        Text(
                            "${s}×",
                            fontWeight = if (kotlin.math.abs(speed - s) < 0.01f) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    onClick = {
                        onSetSpeed(s)
                        expanded = false
                    },
                )
            }
        }
    }
}
