@file:Suppress("LongParameterList") // Composables take their state, callbacks and styling explicitly.

package dev.vimivo.desktop.player.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vimivo.playback.PlaybackControlPolicy
import dev.vimivo.ui.theme.LocalReducedMotion

/** 18 dp icon in a 32 × 32 dp target with an 8 % hover background (radius 6). */
@Composable
internal fun PlayerIconButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    size: Dp = 32.dp,
    iconSize: Dp = 18.dp,
    emphasized: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    PlayerIconFace(
        icon,
        label,
        modifier.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        selected,
        size,
        iconSize,
        emphasized,
        interaction,
    )
}

@Composable
private fun rememberTransportPressScale(emphasized: Boolean, pressed: Boolean): Float =
    if (emphasized && !LocalReducedMotion.current) {
        animateFloatAsState(
            targetValue = if (pressed) 0.91f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
            label = "Transport press scale",
        ).value
    } else {
        1f
    }

/** The look of [PlayerIconButton] without its click handling, for buttons with their own gestures. */
@Suppress("CyclomaticComplexMethod")
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun PlayerIconFace(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    size: Dp = 32.dp,
    iconSize: Dp = 18.dp,
    emphasized: Boolean = false,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val shape = if (emphasized) CircleShape else RoundedCornerShape(8.dp)
    val highlight = when {
        pressed -> 0.24f
        focused || hovered -> if (emphasized) 0.16f else 0.12f
        else -> 0f
    }
    val highlightAlpha = if (emphasized) {
        animateFloatAsState(highlight, if (LocalReducedMotion.current) snap() else tween(130), label = "Transport highlight")
    } else {
        null
    }
    val pressScale = rememberTransportPressScale(emphasized, pressed)
    // A name appears after a short hover, so an icon never has to be guessed.
    TooltipArea(
        modifier = modifier,
        tooltip = {
            Surface(color = PlayerPalette.glass, shape = RoundedCornerShape(6.dp), shadowElevation = 4.dp) {
                Text(label, color = PlayerPalette.content, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            }
        },
        delayMillis = TOOLTIP_DELAY_MILLIS,
        tooltipPlacement = TooltipPlacement.CursorPoint(alignment = Alignment.TopCenter, offset = DpOffset(0.dp, (-12).dp)),
    ) {
        Box(
            Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(shape)
                .drawBehind {
                    drawIconBackground(emphasized, focused, highlightAlpha?.value ?: highlight)
                    if (selected && !emphasized) {
                        drawCircle(
                            color = PlayerPalette.trackPlayed,
                            radius = 1.8.dp.toPx(),
                            center = Offset(this.size.width / 2f, this.size.height - 3.dp.toPx()),
                        )
                    }
                }
                .hoverable(interaction)
                .pointerHoverIcon(PointerIcon.Hand)
                .semantics {
                    contentDescription = label
                    role = Role.Button
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = when {
                    emphasized -> PlayerPalette.transportIcon
                    selected -> PlayerPalette.trackPlayed
                    else -> PlayerPalette.content
                },
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

private fun DrawScope.drawIconBackground(emphasized: Boolean, focused: Boolean, highlight: Float) {
    if (emphasized) drawRect(PlayerPalette.transport)
    if (highlight > 0f) drawRect(Color.White.copy(alpha = highlight))
    if (focused) {
        val inset = 3.dp.toPx()
        drawRoundRect(
            color = if (emphasized) PlayerPalette.transportIcon else Color.White,
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2, size.height - inset * 2),
            cornerRadius = CornerRadius(if (emphasized) center.x - inset else 5.dp.toPx()),
            style = Stroke(1.dp.toPx()),
        )
    }
}

private const val TOOLTIP_DELAY_MILLIS = 450

/**
 * A thin slider (3 dp track, 5 dp on hover, 12 dp thumb) for volume and picture settings. Double-click resets to
 * [resetValue] when given; arrow keys step by [keyStep]. Above [boostFrom] the filled part turns amber.
 */
// Keys, tap, double-tap reset, drag, wheel and semantics form one input contract; detekt counts every branch.
@Suppress("CyclomaticComplexMethod")
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun VimivoSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    label: String,
    valueText: String,
    modifier: Modifier = Modifier,
    resetValue: Float? = null,
    boostFrom: Float? = null,
    keyStep: Float = (valueRange.endInclusive - valueRange.start) / KEY_STEPS,
    onRelativeChange: ((Float) -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }
    val trackMotion = if (LocalReducedMotion.current) snap<Dp>() else spring(stiffness = Spring.StiffnessMedium)
    val track = animateDpAsState(if (hovered || dragging) 5.dp else 3.dp, trackMotion)
    val latest by rememberUpdatedState(onValueChange)
    val span = valueRange.endInclusive - valueRange.start
    fun valueAt(x: Float, width: Float) = (valueRange.start + (x / width).coerceIn(0f, 1f) * span)
    fun step(delta: Float) {
        if (onRelativeChange != null) onRelativeChange(delta) else latest((value + delta).coerceIn(valueRange))
    }

    Canvas(
        modifier
            .height(HIT_HEIGHT)
            .hoverable(interaction)
            .focusable()
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionRight, Key.DirectionUp -> true.also { step(keyStep) }
                    Key.DirectionLeft, Key.DirectionDown -> true.also { step(-keyStep) }
                    else -> false
                }
            }
            .pointerInput(valueRange, resetValue) {
                detectTapGestures(
                    onDoubleTap = { resetValue?.let(latest) },
                    onTap = { offset -> latest(valueAt(offset.x, size.width.toFloat())) },
                )
            }
            .pointerInput(valueRange) {
                detectDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, _ -> latest(valueAt(change.position.x, size.width.toFloat())) }
            }
            .onPointerEvent(PointerEventType.Scroll) { event ->
                val change = event.changes.firstOrNull() ?: return@onPointerEvent
                val delta = wheelAdjustment(event.verticalWheelRotation(), keyStep)
                if (delta != 0f && !change.isConsumed) {
                    step(delta)
                    change.consume()
                }
            }
            .semantics {
                contentDescription = label
                stateDescription = valueText
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange)
                setProgress { target ->
                    latest(target.coerceIn(valueRange))
                    true
                }
            },
    ) {
        val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
        val trackHeight = track.value.toPx()
        val top = (size.height - trackHeight) / 2
        val radius = CornerRadius(trackHeight / 2)
        drawRoundRect(PlayerPalette.trackRemaining, Offset(0f, top), Size(size.width, trackHeight), radius)
        val boostX = boostFrom?.let { ((it - valueRange.start) / span) * size.width }
        val filled = fraction * size.width
        if (boostX != null && filled > boostX) {
            drawRoundRect(PlayerPalette.boost, Offset(0f, top), Size(filled, trackHeight), radius)
            drawRoundRect(PlayerPalette.trackPlayed, Offset(0f, top), Size(boostX, trackHeight), radius)
        } else {
            drawRoundRect(PlayerPalette.trackPlayed, Offset(0f, top), Size(filled, trackHeight), radius)
        }
        boostX?.let { x ->
            drawRect(
                PlayerPalette.contentMuted,
                Offset(x - 0.5f, top - 2f),
                Size(1f, trackHeight + 4f)
            )
        }
        if (hovered || dragging) {
            drawCircle(Color.Black.copy(alpha = 0.35f), THUMB_RADIUS.toPx() + 1f, Offset(filled, size.height / 2 + 1f))
            drawCircle(PlayerPalette.trackPlayed, THUMB_RADIUS.toPx(), Offset(filled, size.height / 2))
        }
    }
}

/** Volume: speaker icon (click mutes), 0–max slider with 100% mark + amber boost above it, and live % readout. */
@Composable
internal fun PlayerVolumeControl(
    volume: Float,
    maxVolume: Float,
    muteIcon: ImageVector,
    volumeIcon: ImageVector,
    label: String,
    onVolume: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onRelativeVolume: (Float) -> Unit,
    sliderWidth: Dp = 84.dp,
) {
    val percent = (volume * PERCENT).toInt()
    val boosted = percent > PERCENT
    PlayerIconButton(if (volume == 0f) muteIcon else volumeIcon, label, onClick = onToggleMute)
    VimivoSlider(
        value = volume,
        onValueChange = onVolume,
        valueRange = 0f..maxVolume,
        label = label,
        valueText = "$percent%",
        resetValue = 1f,
        boostFrom = if (maxVolume > 1f) 1f else null,
        keyStep = PlaybackControlPolicy.DEFAULT_VOLUME_STEP,
        onRelativeChange = onRelativeVolume,
        modifier = Modifier.size(width = sliderWidth, height = HIT_HEIGHT),
    )
    Text(
        text = "$percent%",
        color = if (boosted) PlayerPalette.boost else PlayerPalette.contentMuted,
        style = TextStyle(fontSize = 11.sp, fontWeight = if (boosted) FontWeight.SemiBold else FontWeight.Normal, fontFeatureSettings = "tnum"),
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.padding(start = 6.dp).widthIn(min = 32.dp),
    )
}

private val HIT_HEIGHT = 20.dp
private val THUMB_RADIUS = 6.dp
private const val KEY_STEPS = 20f
private const val PERCENT = 100

/** High-resolution wheels send partial rotations. Ignore horizontal and zero movement, and limit momentum bursts. */
internal fun wheelAdjustment(rotation: Double, step: Float): Float =
    if (rotation == 0.0 || !rotation.isFinite()) 0f else (-rotation.coerceIn(-MAX_WHEEL_ROTATIONS, MAX_WHEEL_ROTATIONS) * step).toFloat()

private const val MAX_WHEEL_ROTATIONS = 3.0

@OptIn(ExperimentalComposeUiApi::class)
internal fun PointerEvent.verticalWheelRotation(): Double {
    val vertical = changes.firstOrNull()?.scrollDelta?.y ?: 0f
    if (vertical == 0f) return 0.0
    return (nativeEvent as? java.awt.event.MouseWheelEvent)?.preciseWheelRotation ?: vertical.toDouble()
}
