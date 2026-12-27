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
    val content = Color.White.copy(alpha = 0.85f)
    val contentMuted = Color.White.copy(alpha = 0.50f)
    val hover = Color.White.copy(alpha = 0.08f)
    val trackPlayed = Color.White
    val trackBuffered = Color.White.copy(alpha = 0.35f)
    val trackRemaining = Color.White.copy(alpha = 0.18f)
    val boost = Color(0xFFFFB300) // amber: volume above 100 %
    val abRange = Color(0xFF64D2FF).copy(alpha = 0.45f)
    val glass = Color(0xB81C1C1E) // #1C1C1E at 72 %
    val glassBorder = Color.White.copy(alpha = 0.08f)
    val audioStage = Brush.verticalGradient(listOf(Color(0xFF202A3B), Color(0xFF0B111B), Color(0xFF090B0F)))
    val artworkPlaceholder = Color(0xFF2D394D)
    val artworkLetter = Color(0xFFCEDBF1)
    val controlShape = RoundedCornerShape(20.dp)
    val transport = Color(0xFFE4ECFF)
    val transportIcon = Color(0xFF15233D)

    val controlGlass = Brush.verticalGradient(listOf(Color(0xEB364052), Color(0xEB151A24)))
    val controlSheen = Brush.verticalGradient(listOf(Color(0x1CFFFFFF), Color.Transparent))
    val controlEdge = Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x1CFFFFFF)))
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
