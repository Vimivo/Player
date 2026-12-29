@file:Suppress(
    "ArgumentListWrapping",
    "CyclomaticComplexMethod",
    "ImportOrdering",
    "Indentation",
    "LongMethod",
    "LongParameterList",
    "MagicNumber",
    "MaximumLineLength",
    "MaxLineLength",
    "MultiLineIfElse",
    "NoUnusedImports",
    "ParameterListWrapping",
    "TooManyFunctions",
    "Wrapping",
)

package dev.vimivo.platform.android.library.ui

import dev.vimivo.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.collectAsState
import dev.vimivo.playback.SeekController
import dev.vimivo.playback.PlaybackClock
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import kotlin.math.abs

/** Formats a position as m:ss or h:mm:ss. */
internal fun formatClock(millis: Long): String {
    val total = (millis.coerceAtLeast(0) / 1_000).toInt()
    val hours = total / 3_600
    val minutes = total % 3_600 / 60
    val seconds = total % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}

private val TIMELINE_HIT_HEIGHT = 48.dp
private val TIMELINE_THUMB_RADIUS = 6.dp

/**
 * Clean thin continuous seek bar (spec §3.1) for both audio and video: 3dp track growing to 5dp on drag,
 * played = white/accent, buffered = white 35%, remaining = white 18%, round thumb, chapter ticks.
 * Coordinates input and snap-back prevention through [SeekController].
 */
@Composable
internal fun VimivoTimeline(
    positionMillis: Long,
    durationMillis: Long,
    bufferedPositionMillis: Long = 0L,
    mediaId: String? = null,
    playing: Boolean = false,
    speed: Float = 1f,
    chapters: List<dev.vimivo.playback.ChapterInfo> = emptyList(),
    seekController: SeekController,
    modifier: Modifier = Modifier,
    alwaysShowThumb: Boolean = false,
    playedColor: Color = MaterialTheme.colorScheme.primary,
    hitHeight: androidx.compose.ui.unit.Dp = TIMELINE_HIT_HEIGHT,
) {
    val duration = durationMillis.takeIf { it > 0 }
    val seekState by seekController.state.collectAsState()
    val isScrubbing = seekState.scrubMillis != null
    val isHolding = seekState.overrideMillis != null
    val displayedMillis = seekState.overrideMillis ?: positionMillis

    val trackHeight by androidx.compose.animation.core.animateDpAsState(
        if (isScrubbing) 5.dp else 3.dp,
        androidx.compose.animation.core.spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMedium),
    )

    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val density = androidx.compose.ui.platform.LocalDensity.current
    val thumbRadiusPx = with(density) { TIMELINE_THUMB_RADIUS.toPx() }
    val dragThresholdPx = with(density) { 4.dp.toPx() }
    var widthPx by remember { mutableFloatStateOf(1f) }
    val trackWidthPx = (widthPx - 2 * thumbRadiusPx).coerceAtLeast(1f)
    val seekLabel = stringResource(R.string.playback_ui_seek)
    val elapsedText = remember(displayedMillis / 1_000) { formatClock(displayedMillis) }
    val durationText = remember(durationMillis) { formatClock(durationMillis) }
    val timeLabel = stringResource(R.string.playback_ui_of, elapsedText, durationText)
    val clock = remember(mediaId, isHolding) { PlaybackClock() }
    var reportNanos by remember(clock) { mutableLongStateOf(0L) }
    var frameNanos by remember(clock) { mutableLongStateOf(0L) }
    val active = playing && !isHolding && duration != null && speed > 0f
    LaunchedEffect(clock, active, positionMillis, duration, speed) {
        val now = System.nanoTime()
        clock.report(positionMillis, now, active, speed, duration, snap = frameNanos == 0L)
        reportNanos = now
        frameNanos = now
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(clock, active, lifecycle, duration, trackWidthPx, speed) {
        val safeDuration = duration ?: return@LaunchedEffect
        if (!active || trackWidthPx <= 1f) return@LaunchedEffect
        val interval = (safeDuration / (trackWidthPx * speed)).toLong().coerceIn(34L, 250L)
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                delay(interval)
                // Extrapolate at most two player ticks if reports stop.
                val next = minOf(System.nanoTime(), reportNanos + 500_000_000L)
                if (next > frameNanos) frameNanos = next
            }
        }
    }
    val latestDuration by rememberUpdatedState(duration)
    val latestThumbRadiusPx by rememberUpdatedState(thumbRadiusPx)
    val latestTrackWidthPx by rememberUpdatedState(trackWidthPx)
    val latestRtl by rememberUpdatedState(rtl)
    fun millisAt(x: Float): Long? = latestDuration?.let {
        dev.vimivo.playback.TimelineGeometry.millisAt(x, latestThumbRadiusPx, latestTrackWidthPx, it, latestRtl)
    }
    val enabled = duration != null && seekState.canSeek
    val latestEnabled by rememberUpdatedState(enabled)
    val trackBaseColor = if (playedColor == Color.White) Color.White else MaterialTheme.colorScheme.onSurface
    val remainingColor = trackBaseColor.copy(alpha = 0.20f)
    val bufferedColor = trackBaseColor.copy(alpha = 0.38f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(hitHeight),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                // Cancel the gesture on a track change, but preserve it across layout changes.
                .pointerInput(seekController, mediaId) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (!latestEnabled || latestDuration == null) return@awaitEachGesture
                        down.consume()
                        val initial = millisAt(down.position.x) ?: return@awaitEachGesture
                        seekController.beginScrub(initial)
                        var dragging = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.singleOrNull() ?: return@awaitEachGesture
                                if (!latestEnabled || change.isConsumed || change.id != down.id) return@awaitEachGesture
                                val x = change.position.x
                                val target = millisAt(x) ?: return@awaitEachGesture
                                change.consume()
                                if (!change.pressed) {
                                    seekController.finishScrub(target, android.os.SystemClock.elapsedRealtime())
                                    break
                                }
                                if (abs(x - down.position.x) >= dragThresholdPx) dragging = true
                                if (dragging) seekController.moveScrub(target)
                            }
                        } finally {
                            seekController.cancelScrub()
                        }
                    }
                }
                .semantics {
                    contentDescription = seekLabel
                    stateDescription = timeLabel
                    if (duration != null && enabled) {
                        progressBarRangeInfo = ProgressBarRangeInfo(
                            displayedMillis.coerceIn(0, duration).toFloat(),
                            0f..duration.toFloat(),
                        )
                        setProgress { target ->
                            seekController.seekTo(target.toLong(), android.os.SystemClock.elapsedRealtime())
                            true
                        }
                    }
                },
        ) {
            val trackH = trackHeight.toPx()
            val top = (size.height - trackH) / 2
            val radius = androidx.compose.ui.geometry.CornerRadius(trackH / 2)
            val start = thumbRadiusPx
            val width = trackWidthPx

            drawRoundRect(remainingColor, androidx.compose.ui.geometry.Offset(start, top), androidx.compose.ui.geometry.Size(width, trackH), radius)

            val total = duration ?: return@Canvas
            fun x(millis: Long) = dev.vimivo.playback.TimelineGeometry.xAt(millis.toDouble(), start, width, total, rtl)

            fun span(color: Color, endPx: Float) {
                val left = if (rtl) endPx else start
                val right = if (rtl) start + width else endPx
                if (right > left) drawRoundRect(color, androidx.compose.ui.geometry.Offset(left, top), androidx.compose.ui.geometry.Size(right - left, trackH), radius)
            }

            span(bufferedColor, x(bufferedPositionMillis))

            val shown = if (active && frameNanos != 0L) clock.positionAt(frameNanos) else displayedMillis.toDouble()
            val playedPx = dev.vimivo.playback.TimelineGeometry.xAt(shown, start, width, total, rtl)
            span(playedColor, playedPx)

            chapters.forEachIndexed { index, chapter ->
                if (index == 0) return@forEachIndexed
                val chapterX = x(chapter.startPositionMillis)
                drawRect(
                    Color.Black.copy(alpha = 0.55f),
                    androidx.compose.ui.geometry.Offset(chapterX, top),
                    androidx.compose.ui.geometry.Size(1.dp.toPx(), trackH),
                )
            }

            if (alwaysShowThumb || isScrubbing || isHolding) {
                if (isScrubbing) {
                    drawCircle(
                        playedColor.copy(alpha = 0.28f),
                        thumbRadiusPx * 1.9f,
                        androidx.compose.ui.geometry.Offset(playedPx, size.height / 2),
                    )
                }
                drawCircle(
                    Color.Black.copy(alpha = 0.35f),
                    thumbRadiusPx + 1f,
                    androidx.compose.ui.geometry.Offset(playedPx, size.height / 2 + 1f),
                )
                drawCircle(
                    playedColor,
                    if (isScrubbing) thumbRadiusPx * 1.15f else thumbRadiusPx,
                    androidx.compose.ui.geometry.Offset(playedPx, size.height / 2),
                )
            }
        }
    }
}

/** Timeline endpoints with a visible toggle between total and remaining time. */
@Composable
internal fun AudioTimeLabels(positionMillis: Long, durationMillis: Long) {
    val remainingLabel = stringResource(R.string.playback_ui_remaining)
    var remaining by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            formatClock(positionMillis),
            style = style,
            color = color,
        )
        val time = when {
            durationMillis <= 0 -> "—"
            remaining -> "−" + formatClock((durationMillis - positionMillis).coerceAtLeast(0))
            else -> formatClock(durationMillis)
        }
        Text(
            text = time,
            style = style,
            color = color,
            modifier = Modifier
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                .clickable(enabled = durationMillis > 0) { remaining = !remaining }
                .padding(horizontal = 2.dp, vertical = 2.dp)
                .semantics { contentDescription = remainingLabel },
        )
    }
}

@Composable
internal fun MobilePlayButton(isPlaying: Boolean, onClick: () -> Unit, onVideo: Boolean = false) {
    val glass = onVideo && !dev.vimivo.ui.theme.LocalReducedTransparency.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "play button press scale",
    )
    val background = when {
        glass -> Color(0x3DFFFFFF)
        onVideo -> Color(0xFF132238)
        else -> MaterialTheme.colorScheme.primary
    }
    val foreground = if (onVideo) Color.White else MaterialTheme.colorScheme.onPrimary
    val borderBrush = androidx.compose.ui.graphics.Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.58f), Color.White.copy(alpha = 0.16f)),
    )
    androidx.compose.material3.Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = CircleShape,
        color = background,
        contentColor = foreground,
        border = if (onVideo) androidx.compose.foundation.BorderStroke(1.dp, borderBrush) else null,
        shadowElevation = if (onVideo) 0.dp else 2.dp,
        modifier = Modifier
            .size(if (onVideo) 68.dp else 62.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        val sheen = if (glass) {
            Modifier.background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color(0x38FFFFFF), Color(0x180B1626), Color(0x4D07101C)),
                ),
            )
        } else Modifier
        Box(sheen, contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = {
                    (fadeIn(tween(140)) + scaleIn(initialScale = 0.82f, animationSpec = tween(140))) togetherWith
                        (fadeOut(tween(110)) + scaleOut(targetScale = 0.82f, animationSpec = tween(110)))
                },
                label = "play pause icon morph",
            ) { playing ->
                Icon(
                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    if (playing) "Pause" else "Play",
                    Modifier.size(if (onVideo) 36.dp else 32.dp).offset(x = if (playing) 0.dp else 1.5.dp),
                )
            }
        }
    }
}

/** Shuffle, previous, play/pause in a ring, next and repeat. */
@Composable
internal fun TransportRow(
    isPlaying: Boolean,
    shuffle: Boolean,
    repeatMode: Int,
    onShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val idle = MaterialTheme.colorScheme.onSurface
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        IconButton(onShuffle, Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Shuffle, if (shuffle) "Disable shuffle" else "Enable shuffle", tint = if (shuffle) primary else idle.copy(alpha = 0.8f))
        }
        IconButton(onPrevious, Modifier.size(48.dp)) { Icon(Icons.Rounded.SkipPrevious, "Previous track", Modifier.size(26.dp)) }
        MobilePlayButton(isPlaying, onToggle)
        IconButton(onNext, Modifier.size(48.dp)) { Icon(Icons.Rounded.SkipNext, "Next track", Modifier.size(26.dp)) }
        IconButton(onRepeat, Modifier.size(48.dp)) {
            val active = repeatMode != Player.REPEAT_MODE_OFF
            Icon(
                if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                "Repeat mode ${when (repeatMode) { Player.REPEAT_MODE_ONE -> "one"; Player.REPEAT_MODE_ALL -> "all"; else -> "off" }}",
                tint = if (active) primary else idle.copy(alpha = 0.8f),
            )
        }
    }
}

/** A vertical gain slider for one equalizer band; drag anywhere on the track. */
@Composable
internal fun VerticalGainSlider(
    gainDb: Float,
    range: ClosedFloatingPointRange<Float>,
    label: String,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val active = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
    val zero = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
    fun valueAt(y: Float, height: Float) = range.endInclusive - (y / height).coerceIn(0f, 1f) * (range.endInclusive - range.start)
    Canvas(
        modifier
            .semantics {
                contentDescription = "$label gain"
                stateDescription = "%.1f dB".format(gainDb)
                progressBarRangeInfo = ProgressBarRangeInfo(gainDb, range)
                setProgress { target ->
                    if (enabled) onChange(target.coerceIn(range.start, range.endInclusive))
                    enabled
                }
            }
            .pointerInput(enabled, range) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { onChange(valueAt(it.y, size.height.toFloat())) },
                ) { change, _ ->
                    change.consume()
                    onChange(valueAt(change.position.y, size.height.toFloat()))
                }
            }
            .pointerInput(enabled, range) {
                if (!enabled) return@pointerInput
                detectTapGestures { onChange(valueAt(it.y, size.height.toFloat())) }
            },
    ) {
        val centreX = size.width / 2
        val span = range.endInclusive - range.start
        val thumbY = size.height * (range.endInclusive - gainDb) / span
        val zeroY = size.height * range.endInclusive / span
        drawRoundRect(track, Offset(centreX - 2.dp.toPx(), 0f), Size(4.dp.toPx(), size.height), CornerRadius(2.dp.toPx()))
        drawLine(zero, Offset(centreX - 9.dp.toPx(), zeroY), Offset(centreX + 9.dp.toPx(), zeroY), 1.dp.toPx())
        val top = minOf(thumbY, zeroY)
        drawRoundRect(
            if (enabled) active else active.copy(alpha = 0.4f),
            Offset(centreX - 2.dp.toPx(), top), Size(4.dp.toPx(), abs(thumbY - zeroY)), CornerRadius(2.dp.toPx()),
        )
        drawCircle(if (enabled) active else active.copy(alpha = 0.4f), 9.dp.toPx(), Offset(centreX, thumbY))
        drawCircle(Color.White.copy(alpha = if (enabled) 0.9f else 0.5f), 3.5.dp.toPx(), Offset(centreX, thumbY))
    }
}

/** A labelled, tappable action under the player: icon over text, with an optional count badge. */
@Composable
internal fun PlayerAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    active: Boolean = false,
) {
    Column(
        modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).clickable(onClickLabel = label, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Icon(icon, null, tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            badge?.let {
                Text(
                    it,
                    Modifier.align(Alignment.TopEnd).background(MaterialTheme.colorScheme.primary, CircleShape).padding(horizontal = 5.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}
