package dev.vimivo.desktop.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Dark player chrome keeps controls legible beside artwork and video. */
internal object PlayerPalette {
    val content = Color.White.copy(alpha = 0.90f)
    val contentMuted = Color.White.copy(alpha = 0.56f)
    val hover = Color.White.copy(alpha = 0.10f)
    val trackPlayed = Color(0xFF55CEFF)
    val trackGlow = Color(0x4755CEFF)
    val trackBuffered = Color.White.copy(alpha = 0.34f)
    val trackRemaining = Color.White.copy(alpha = 0.18f)
    val boost = Color(0xFFFFB300) // amber: volume above 100 %
    val abRange = Color(0xFF64D2FF).copy(alpha = 0.45f)
    val glass = Color(0xD6121720)
    val panelGlass = Brush.verticalGradient(listOf(Color(0xE81C2432), Color(0xEE10151F)))
    val glassBorder = Color.White.copy(alpha = 0.14f)
    val audioStage = Brush.verticalGradient(listOf(Color(0xFF1A2538), Color(0xFF0B111C), Color(0xFF07090E)))
    val artworkPlaceholder = Color(0xFF2D394D)
    val artworkLetter = Color(0xFFCEDBF1)
    val controlShape = RoundedCornerShape(18.dp)
    val transport = Color(0xFFEAF3FF)
    val transportIcon = Color(0xFF0E1B2E)

    val controlGlass = Brush.verticalGradient(listOf(Color(0xEB222D3E), Color(0xF0111620)))
    val controlSheen = Brush.verticalGradient(listOf(Color(0x26FFFFFF), Color.Transparent))
    val controlEdge = Brush.verticalGradient(listOf(Color(0x59FFFFFF), Color(0x1CFFFFFF)))
}

internal data class PlayerAppearance(
    val highContrast: Boolean,
    val reduceTransparency: Boolean,
    val amoled: Boolean,
)

internal fun Modifier.playerControlSurface(appearance: PlayerAppearance): Modifier {
    val shape = PlayerPalette.controlShape
    val fill = when {
        appearance.amoled -> background(Color(0xFF060608), shape)
        appearance.reduceTransparency || appearance.highContrast -> background(Color(0xFF171C24), shape)
        else -> background(PlayerPalette.controlGlass, shape).background(PlayerPalette.controlSheen, shape)
    }
    return if (appearance.highContrast) {
        fill.border(1.5.dp, Color(0xFFE2E8F0), shape)
    } else {
        fill.border(1.dp, PlayerPalette.controlEdge, shape)
    }
}

/** Full-width VLC-style docked bottom control bar for windowed playback (edge-to-edge below video). */
internal fun Modifier.playerDockedControlSurface(appearance: PlayerAppearance): Modifier {
    val fill = when {
        appearance.amoled -> background(Color(0xFF050608))
        appearance.reduceTransparency || appearance.highContrast -> background(Color(0xFF141A24))
        else -> background(Brush.verticalGradient(listOf(Color(0xFF151C29), Color(0xFF0C1018))))
    }
    return fill
}
