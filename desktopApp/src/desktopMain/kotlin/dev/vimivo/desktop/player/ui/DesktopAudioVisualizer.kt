package dev.vimivo.desktop.player.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vimivo.ui.theme.LocalReducedMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class VisualizerStyle {
    SPECTRUM,
    WAVEFORM,
    HALO,
}

private val AuroraCyan = Color(0xFF38BDF8)
private val AuroraIce = Color(0xFF7DD3FC)
private val AuroraSapphire = Color(0xFF60A5FA)
private val AuroraGlowWhite = Color(0xFFE0F7FF)

@Composable
fun DesktopAudioVisualizer(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    style: VisualizerStyle = VisualizerStyle.SPECTRUM,
    haloInnerDiameter: Dp = 128.dp,
    centerContent: (@Composable () -> Unit)? = null,
) {
    val animate = isPlaying && !LocalReducedMotion.current && LocalWindowInfo.current.isWindowFocused
    val phase = if (animate) {
        rememberInfiniteTransition(label = "visualizerPhase").animateFloat(
            initialValue = 0f,
            targetValue = 2f * PI.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "phaseAngle",
        )
    } else {
        null
    }
    val energy by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.08f,
        animationSpec = tween(durationMillis = 520),
        label = "visualizerEnergy",
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when (style) {
            VisualizerStyle.SPECTRUM -> SpectrumVisualizer(
                energy = { energy },
                phase = { phase?.value ?: 0.85f },
            )
            VisualizerStyle.WAVEFORM -> WaveformVisualizer(
                energy = { energy },
                phase = { phase?.value ?: 0.85f },
            )
            VisualizerStyle.HALO -> HaloVisualizer(
                energy = { energy },
                phase = { phase?.value ?: 0.85f },
                innerDiameter = haloInnerDiameter,
            )
        }
        if (style == VisualizerStyle.HALO && centerContent != null) {
            centerContent()
        }
    }
}

/** Mirrored studio spectrum with tapered aurora bars and soft glass floor reflection. */
@Composable
private fun SpectrumVisualizer(
    energy: () -> Float,
    phase: () -> Float,
    modifier: Modifier = Modifier,
) {
    val barBrush = remember {
        Brush.verticalGradient(
            colors = listOf(AuroraGlowWhite, AuroraIce, AuroraCyan, AuroraSapphire.copy(alpha = 0.72f)),
        )
    }
    val reflectionBrush = remember {
        Brush.verticalGradient(
            colors = listOf(AuroraCyan.copy(alpha = 0.24f), Color.Transparent),
        )
    }
    Canvas(modifier = modifier.fillMaxSize().padding(horizontal = 44.dp, vertical = 48.dp)) {
        val angle = phase()
        val level = energy()
        val numBars = 48
        val horizonY = size.height * 0.68f
        val maxBarHeight = size.height * 0.52f
        val slot = size.width / numBars
        val barWidth = (slot * 0.56f).coerceIn(3f, 12f)
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, AuroraIce.copy(alpha = 0.22f), Color.Transparent),
            ),
            start = Offset(0f, horizonY + 1f),
            end = Offset(size.width, horizonY + 1f),
            strokeWidth = 1.2f,
        )

        for (i in 0 until numBars) {
            val norm = i.toFloat() / (numBars - 1).coerceAtLeast(1)
            val arch = sin(norm * PI.toFloat()).coerceIn(0.18f, 1f)
            val w1 = sin(angle * 2f + i * 0.34f)
            val w2 = cos(angle * 3f - i * 0.52f)
            val w3 = sin(angle * 5f + i * 0.19f)
            val harmonic = abs(w1 * 0.50f + w2 * 0.32f + w3 * 0.18f)
            val barH = (maxBarHeight * (0.06f + harmonic * arch * 0.94f) * level).coerceAtLeast(3.5f)
            val x = i * slot + (slot - barWidth) / 2f
            val topY = horizonY - barH

            drawRoundRect(
                brush = barBrush,
                topLeft = Offset(x, topY),
                size = Size(barWidth, barH),
                cornerRadius = radius,
            )

            // Soft mirrored reflection below horizon
            val reflH = (barH * 0.32f).coerceAtMost(size.height - horizonY - 4f).coerceAtLeast(2f)
            drawRoundRect(
                brush = reflectionBrush,
                topLeft = Offset(x, horizonY + 3f),
                size = Size(barWidth, reflH),
                cornerRadius = radius,
            )
        }
    }
}

/** Fluid multi-ribbon Aurora waveform visualizer inspired by spatial audio surfaces. */
@Composable
private fun WaveformVisualizer(
    energy: () -> Float,
    phase: () -> Float,
    modifier: Modifier = Modifier,
) {
    val primaryPath = remember { Path() }
    val fillPath = remember { Path() }
    val secondaryPath = remember { Path() }
    val tertiaryPath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 40.dp)) {
        val angle = phase()
        val level = energy()
        val w = size.width
        val h = size.height
        val centerY = h * 0.50f
        val points = 96
        val step = w / points

        primaryPath.reset()
        fillPath.reset()
        secondaryPath.reset()
        tertiaryPath.reset()

        for (i in 0..points) {
            val x = i * step
            val norm = i.toFloat() / points
            val env = sin(norm * PI.toFloat())
            val envSmooth = env * env

            val amp1 = h * 0.24f * envSmooth * level
            val amp2 = h * 0.17f * envSmooth * level
            val amp3 = h * 0.12f * envSmooth * level

            val y1 = centerY +
                (sin(angle * 2f + norm * 10f) * 0.65f + cos(angle * 3f - norm * 15f) * 0.35f) * amp1
            val y2 = centerY +
                (sin(angle * 3f + norm * 13f + 1.2f) * 0.6f + sin(angle * 2f - norm * 8f) * 0.4f) * amp2
            val y3 = centerY +
                (cos(angle * 2f + norm * 7f + 2.4f) * 0.7f + sin(angle * 4f + norm * 18f) * 0.3f) * amp3

            if (i == 0) {
                primaryPath.moveTo(x, y1)
                fillPath.moveTo(x, centerY)
                fillPath.lineTo(x, y1)
                secondaryPath.moveTo(x, y2)
                tertiaryPath.moveTo(x, y3)
            } else {
                primaryPath.lineTo(x, y1)
                fillPath.lineTo(x, y1)
                secondaryPath.lineTo(x, y2)
                tertiaryPath.lineTo(x, y3)
            }
        }
        fillPath.lineTo(w, centerY)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(AuroraCyan.copy(alpha = 0.22f * level), Color.Transparent),
                startY = centerY - h * 0.26f,
                endY = centerY + h * 0.26f,
            ),
        )
        drawPath(
            path = tertiaryPath,
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, AuroraSapphire.copy(alpha = 0.48f), Color.Transparent),
            ),
            style = Stroke(width = 2.0f, cap = StrokeCap.Round),
        )
        drawPath(
            path = secondaryPath,
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, AuroraIce.copy(alpha = 0.65f), Color.Transparent),
            ),
            style = Stroke(width = 2.6f, cap = StrokeCap.Round),
        )
        drawPath(
            path = primaryPath,
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, AuroraCyan, AuroraGlowWhite, AuroraCyan, Color.Transparent),
            ),
            style = Stroke(width = 3.8f, cap = StrokeCap.Round),
        )
    }
}

/** 360-degree orbital sound halo that wraps a circular artwork centerpiece with exact DPI awareness. */
@Composable
private fun HaloVisualizer(
    energy: () -> Float,
    phase: () -> Float,
    innerDiameter: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val angle = phase()
        val level = energy()
        val center = Offset(size.width / 2f, size.height / 2f)
        val innerRadius = (innerDiameter.toPx() / 2f) + 6.dp.toPx()
        val availableRing = ((minOf(size.width, size.height) / 2f) - innerRadius - 14.dp.toPx()).coerceAtLeast(24.dp.toPx())
        val maxBeam = availableRing.coerceAtMost(84.dp.toPx())

        // Ambient radial glow behind the circular artwork
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    AuroraCyan.copy(alpha = 0.24f * level),
                    AuroraSapphire.copy(alpha = 0.10f * level),
                    Color.Transparent,
                ),
                center = center,
                radius = innerRadius + maxBeam * 1.15f,
            ),
            radius = innerRadius + maxBeam * 1.15f,
            center = center,
        )

        // Concentric breathing sonic aura rings
        val pulse1 = ((angle / (2f * PI.toFloat())) % 1f)
        val pulse2 = ((pulse1 + 0.5f) % 1f)
        listOf(pulse1, pulse2).forEach { p ->
            val r = innerRadius + maxBeam * (0.28f + p * 0.92f)
            val a = ((1f - p) * 0.28f * level).coerceIn(0f, 0.30f)
            drawCircle(
                color = AuroraIce.copy(alpha = a),
                radius = r,
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }

        // 72 radiating Aurora beams evenly around the center orb
        val rays = 72
        val beamStroke = 2.6.dp.toPx()
        for (i in 0 until rays) {
            val theta = (i.toFloat() / rays) * 2f * PI.toFloat() - (PI.toFloat() / 2f)
            val h1 = sin(angle * 2f + i * 0.28f)
            val h2 = cos(angle * 3f - i * 0.44f)
            val h3 = sin(angle * 4f + i * 0.18f)
            val mag = abs(h1 * 0.48f + h2 * 0.34f + h3 * 0.18f)
            val beamLen = (8.dp.toPx() + maxBeam * (0.14f + 0.86f * mag) * level).coerceAtLeast(5.dp.toPx())

            val startR = innerRadius + 2.dp.toPx()
            val endR = startR + beamLen
            val cosT = cos(theta)
            val sinT = sin(theta)
            val start = Offset(center.x + cosT * startR, center.y + sinT * startR)
            val end = Offset(center.x + cosT * endR, center.y + sinT * endR)

            val beamColor = when {
                mag > 0.62f -> AuroraGlowWhite
                mag > 0.32f -> AuroraIce
                else -> AuroraCyan
            }
            drawLine(
                color = beamColor.copy(alpha = (0.42f + 0.52f * mag * level).coerceIn(0.32f, 0.94f)),
                start = start,
                end = end,
                strokeWidth = beamStroke,
                cap = StrokeCap.Round,
            )
        }
    }
}
