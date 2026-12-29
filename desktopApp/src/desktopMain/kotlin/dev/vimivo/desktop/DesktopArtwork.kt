package dev.vimivo.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

internal data class ArtworkPlaceholderColors(val background: Color, val foreground: Color)

@Suppress("LongParameterList")
@Composable
internal fun DesktopArtwork(
    uri: String?,
    title: String,
    size: Dp = 48.dp,
    contentDescription: String? = null,
    placeholder: ArtworkPlaceholderColors = ArtworkPlaceholderColors(
        MaterialTheme.colorScheme.surfaceContainerHighest,
        MaterialTheme.colorScheme.onSurface,
    ),
    modifier: Modifier = Modifier,
    cornerRadius: Dp = (size / 6).coerceIn(6.dp, 20.dp),
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val fallbackLetter = remember(title) { title.trim().firstOrNull()?.uppercase() ?: "♪" }
    val sizingModifier = if (modifier === Modifier) Modifier.size(size) else modifier
    Box(
        modifier = sizingModifier
            .clip(shape)
            .background(placeholder.background),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            fallbackLetter,
            color = placeholder.foreground,
            style = MaterialTheme.typography.titleMedium,
            fontSize = (size.value / 4).coerceIn(16f, 56f).sp,
            modifier = Modifier.clearAndSetSemantics {},
        )
        if (uri != null) {
            AsyncImage(
                model = uri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}
