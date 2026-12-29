@file:Suppress("LongParameterList") // Composables take their state, callbacks and styling explicitly.

package dev.vimivo.desktop.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.CloseFullscreen
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vimivo.desktop.playback.DesktopPlayerCommand
import dev.vimivo.desktop.player.ui.LocalSeekController
import dev.vimivo.desktop.player.ui.OverlayWindow
import dev.vimivo.desktop.player.ui.PlayerAppearance
import dev.vimivo.desktop.player.ui.PlayerIconButton
import dev.vimivo.desktop.player.ui.PlayerIconFace
import dev.vimivo.desktop.player.ui.PlayerPalette
import dev.vimivo.desktop.player.ui.PlayerVolumeControl
import dev.vimivo.desktop.player.ui.VimivoTimeline
import dev.vimivo.desktop.player.ui.playerClock
import dev.vimivo.desktop.player.ui.playerControlSurface
import dev.vimivo.desktop.player.ui.rememberPointerAwake
import dev.vimivo.desktop.player.ui.rememberWindowBounds
import dev.vimivo.desktop.resources.Res
import dev.vimivo.desktop.resources.player_back_10
import dev.vimivo.desktop.resources.player_exit_fullscreen
import dev.vimivo.desktop.resources.player_forward_10
import dev.vimivo.desktop.resources.player_next
import dev.vimivo.desktop.resources.player_panel
import dev.vimivo.desktop.resources.player_pause
import dev.vimivo.desktop.resources.player_play
import dev.vimivo.desktop.resources.player_previous
import dev.vimivo.desktop.resources.player_seek
import dev.vimivo.desktop.resources.player_unknown_time
import dev.vimivo.desktop.resources.player_volume
import dev.vimivo.playback.PlaybackStatus
import dev.vimivo.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import java.awt.Component
import java.awt.Cursor
import java.awt.Point
import java.awt.Toolkit
import java.awt.Window
import java.awt.image.BufferedImage

/**
 * The fullscreen floating controller (spec §2.2), in its own transparent window owned by the player window: nothing
 * can be drawn over the native video inside the player window, and an owned window stays in the player's fullscreen
 * space on macOS. It never takes keyboard focus, so shortcuts keep working.
 *
 * It hides (with the cursor) after [IDLE_MILLIS] without mouse movement over the video; it stays while hovered or
 * paused. Dragging its background moves it; the position is remembered ([PlayerIntent.MoveController]).
 */
@Composable
internal fun FullscreenController(
    state: PlayerState,
    appearance: PlayerAppearance,
    owner: Window,
    videoSurface: Component,
    onIntent: (PlayerIntent) -> Unit,
    adjustVolume: (Float) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val paused = state.playback.status != PlaybackStatus.Playing
    val seekState by LocalSeekController.current.state.collectAsState()
    val awake = rememberPointerAwake(
        videoSurface, hold = hovered || paused || seekState.scrubMillis != null, idleMillis = IDLE_MILLIS,
    )
    DisposableEffect(videoSurface) { onDispose { videoSurface.cursor = Cursor.getDefaultCursor() } }
    LaunchedEffect(awake) { videoSurface.cursor = if (awake) Cursor.getDefaultCursor() else BLANK_CURSOR }
    val fade = if (LocalReducedMotion.current) snap<Float>() else tween(FADE_MILLIS)
    val alpha by animateFloatAsState(if (awake) 1f else 0f, fade, label = "controller fade")

    val ownerBounds by rememberWindowBounds(owner)
    val width = CONTROLLER_WIDTH.value.coerceAtMost(ownerBounds.width / 2f).coerceAtLeast(MIN_WIDTH.value).dp
    // Follows the pointer while dragging; saved once when the drag ends.
    var liveOffset by remember(state.controllerOffset) { mutableStateOf(state.controllerOffset) }
    OverlayWindow(
        owner = owner,
        position = DpOffset(
            (ownerBounds.x + (ownerBounds.width - width.value) / 2 - SHADOW.value + liveOffset.x).dp,
            (ownerBounds.y + ownerBounds.height - CONTROLLER_HEIGHT.value - BOTTOM_MARGIN.value - SHADOW.value).dp +
                liveOffset.y.dp,
        ),
        size = DpSize(width + SHADOW * 2, CONTROLLER_HEIGHT + SHADOW * 2),
        title = "Vimivo controls",
        visible = alpha > 0f,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(SHADOW)
                .alpha(alpha)
                .shadow(16.dp, PlayerPalette.controlShape)
                .playerControlSurface(appearance)
                .hoverable(interaction)
        ) {
            val dragHeader = Modifier.pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { onIntent(PlayerIntent.MoveController(liveOffset)) },
                ) { change, amount ->
                    change.consume()
                    liveOffset = ControllerOffset(liveOffset.x + amount.x.toInt(), liveOffset.y + amount.y.toInt())
                }
            }
            FullscreenControllerContent(state, onIntent, adjustVolume, dragHeader)
        }
    }
}

@Composable
internal fun FullscreenControllerContent(
    state: PlayerState,
    onIntent: (PlayerIntent) -> Unit,
    adjustVolume: (Float) -> Unit,
    dragHeader: Modifier = Modifier,
) {
    val playback = state.playback
    val playing = playback.status == PlaybackStatus.Playing
    val duration = playback.durationMillis?.takeIf { it > 0 }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        val seekState by LocalSeekController.current.state.collectAsState()
        Row(dragHeader.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(playerClock(seekState.overrideMillis ?: playback.positionMillis), color = PlayerPalette.content, style = SMALL_TEXT, maxLines = 1)
            Text(
                playback.media?.fileName ?: playback.media?.title.orEmpty(),
                color = PlayerPalette.content,
                style = SMALL_TEXT,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            )
            Text(
                duration?.let(::playerClock) ?: stringResource(Res.string.player_unknown_time),
                color = PlayerPalette.content,
                style = SMALL_TEXT,
                maxLines = 1
            )
        }
        VimivoTimeline(
            playback = playback,
            label = stringResource(Res.string.player_seek),
            bookmarks = state.bookmarks,
            onAbChange = { onIntent(PlayerIntent.SetAbRepeat(it)) },
            alwaysShowThumb = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.fillMaxWidth()) {
            Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
                PlayerVolumeControl(
                    volume = playback.volume,
                    maxVolume = state.maxVolume,
                    muteIcon = Icons.AutoMirrored.Outlined.VolumeOff,
                    volumeIcon = Icons.AutoMirrored.Outlined.VolumeUp,
                    label = stringResource(Res.string.player_volume),
                    onVolume = { onIntent(PlayerIntent.SetVolume(it)) },
                    onToggleMute = { onIntent(PlayerIntent.Command(DesktopPlayerCommand.TOGGLE_MUTE)) },
                    onRelativeVolume = adjustVolume,
                    sliderWidth = 72.dp,
                )
            }
            Row(
                Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PlayerIconButton(
                    Icons.Outlined.Shuffle,
                    if (state.queue.shuffleEnabled) "Shuffle: On (S)" else "Shuffle: Off (S)",
                    selected = state.queue.shuffleEnabled,
                    size = 30.dp,
                    iconSize = 16.dp,
                ) { onIntent(PlayerIntent.Command(DesktopPlayerCommand.TOGGLE_SHUFFLE)) }
                PlayerIconButton(
                    Icons.Outlined.SkipPrevious,
                    stringResource(Res.string.player_previous)
                ) { onIntent(PlayerIntent.Previous) }
                ScanButton(
                    Icons.Outlined.FastRewind,
                    stringResource(Res.string.player_back_10),
                    forward = false,
                    onIntent = onIntent
                )
                PlayerIconButton(
                    if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    stringResource(if (playing) Res.string.player_pause else Res.string.player_play),
                    size = 44.dp,
                    iconSize = 26.dp,
                    emphasized = true,
                ) { onIntent(PlayerIntent.TogglePlayback) }
                ScanButton(
                    Icons.Outlined.FastForward,
                    stringResource(Res.string.player_forward_10),
                    forward = true,
                    onIntent = onIntent
                )
                PlayerIconButton(
                    Icons.Outlined.SkipNext,
                    stringResource(Res.string.player_next)
                ) { onIntent(PlayerIntent.Next) }
                val repeatIcon = if (state.queue.repeatMode == dev.vimivo.playback.QueueRepeatMode.ONE) {
                    Icons.Outlined.RepeatOne
                } else {
                    Icons.Outlined.Repeat
                }
                PlayerIconButton(
                    repeatIcon,
                    "Cycle repeat (R)",
                    selected = state.queue.repeatMode != dev.vimivo.playback.QueueRepeatMode.OFF,
                    size = 30.dp,
                    iconSize = 16.dp,
                ) { onIntent(PlayerIntent.Command(DesktopPlayerCommand.CYCLE_REPEAT)) }
            }
            Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                PlayerIconButton(
                    Icons.Outlined.Subtitles,
                    "Subtitles",
                    selected = state.panel == PlayerPanel.SUBTITLES,
                ) {
                    onIntent(PlayerIntent.ShowPanel(if (state.panel == PlayerPanel.SUBTITLES) null else PlayerPanel.SUBTITLES))
                }
                PlayerIconButton(
                    Icons.Outlined.Audiotrack,
                    "Audio & Speed",
                    selected = state.panel == PlayerPanel.AUDIO,
                ) {
                    onIntent(PlayerIntent.ShowPanel(if (state.panel == PlayerPanel.AUDIO) null else PlayerPanel.AUDIO))
                }
                PlayerIconButton(
                    Icons.AutoMirrored.Outlined.QueueMusic,
                    "Playlist / Up Next",
                    selected = state.panel == PlayerPanel.PLAYLIST,
                ) {
                    onIntent(PlayerIntent.ShowPanel(if (state.panel == PlayerPanel.PLAYLIST) null else PlayerPanel.PLAYLIST))
                }
                PlayerIconButton(
                    Icons.Outlined.Settings,
                    stringResource(Res.string.player_panel),
                    selected = state.panel == PlayerPanel.VIDEO,
                ) {
                    onIntent(PlayerIntent.ShowPanel(if (state.panel == null) PlayerPanel.VIDEO else null))
                }
                PlayerIconButton(Icons.Outlined.CloseFullscreen, stringResource(Res.string.player_exit_fullscreen)) {
                    onIntent(PlayerIntent.SetFullscreen(false))
                }
            }
        }
    }
}

/** The settings panel in fullscreen: its own owned window along the right edge (it cannot share the video window). */
@Composable
internal fun FullscreenPanelWindow(
    state: PlayerState,
    panel: PlayerPanel,
    owner: Window,
    engine: dev.vimivo.desktop.playback.MpvPlayerEngine,
    commands: dev.vimivo.desktop.playback.DesktopPlayerCommandExecutor,
    onIntent: (PlayerIntent) -> Unit,
) {
    val bounds by rememberWindowBounds(owner)
    OverlayWindow(
        owner = owner,
        position = DpOffset(
            (bounds.x + bounds.width - PANEL_WIDTH.value - PANEL_MARGIN.value).dp,
            (bounds.y + PANEL_MARGIN.value).dp,
        ),
        size = DpSize(PANEL_WIDTH, (bounds.height - PANEL_MARGIN.value * 2).dp),
        title = "Vimivo settings",
        focusable = true,
        onCloseRequest = { onIntent(PlayerIntent.ShowPanel(null)) },
    ) {
        dev.vimivo.desktop.player.ui.PlayerSidePanel(
            state,
            panel,
            engine,
            commands,
            onIntent,
            Modifier.clip(RoundedCornerShape(12.dp))
        )
    }
}

/** ⏪ / ⏩: a click jumps 10 s; holding scans in 5 s keyframe steps until release. */
@Composable
private fun ScanButton(icon: ImageVector, label: String, forward: Boolean, onIntent: (PlayerIntent) -> Unit) {
    val scope = rememberCoroutineScope()
    val step = if (forward) DesktopPlayerCommand.SEEK_FORWARD_SHORT else DesktopPlayerCommand.SEEK_BACK_SHORT
    val jump = if (forward) DesktopPlayerCommand.SEEK_FORWARD_MEDIUM else DesktopPlayerCommand.SEEK_BACK_MEDIUM
    PlayerIconFace(
        icon,
        label,
        Modifier.pointerInput(forward) {
            awaitEachGesture {
                awaitFirstDown()
                var scanned = false
                val scan = scope.launch {
                    delay(HOLD_MILLIS)
                    while (true) {
                        scanned = true
                        onIntent(PlayerIntent.Command(step))
                        delay(SCAN_INTERVAL_MILLIS)
                    }
                }
                try {
                    val released = waitForUpOrCancellation()
                    if (released != null && !scanned) onIntent(PlayerIntent.Command(jump))
                } finally {
                    scan.cancel()
                }
            }
        },
    )
}

private val BLANK_CURSOR: Cursor = Toolkit.getDefaultToolkit().createCustomCursor(
    BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB),
    Point(0, 0),
    "vimivo-hidden",
)
private val SMALL_TEXT = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum")
private val CONTROLLER_WIDTH = 720.dp
private val MIN_WIDTH = 480.dp
private val CONTROLLER_HEIGHT = 112.dp
private val BOTTOM_MARGIN = 24.dp
private val SHADOW: Dp = 16.dp
private val PANEL_WIDTH = 380.dp
private val PANEL_MARGIN = 24.dp
private const val IDLE_MILLIS = 2_000L
private const val FADE_MILLIS = 180
private const val HOLD_MILLIS = 350L
private const val SCAN_INTERVAL_MILLIS = 150L
