@file:Suppress(
    "ArgumentListWrapping",
    "CyclomaticComplexMethod",
    "ImportOrdering",
    "LongMethod",
    "MagicNumber",
    "MaximumLineLength",
    "MaxLineLength",
    "Wrapping",
)

package dev.vimivo.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vimivo.core.model.CinemaEntry
import dev.vimivo.core.model.CinemaOrganizer
import dev.vimivo.core.model.MediaItem
import dev.vimivo.desktop.DesktopArtwork
import dev.vimivo.desktop.platform.LocalPoster
import dev.vimivo.ui.components.VimivoBadge
import dev.vimivo.ui.components.VimivoBadgeVariant
import dev.vimivo.ui.theme.VimivoRadius
import java.io.File
import java.net.URI

/**
 * 100% offline Desktop Cinema Poster Wall: 2:3 movie & series cards using local `poster.jpg`/`folder.jpg`
 * artwork and local filename series grouping — zero cloud APIs or metadata uploads.
 */
@Composable
internal fun DesktopCinemaPosterWall(
    videos: List<MediaItem>,
    onPlayQueue: (List<MediaItem>, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val entries = remember(videos) {
        CinemaOrganizer.organize(videos) { item ->
            resolveLocalPosterUri(item) ?: item.artworkUri
        }
    }
    var selectedSeries by remember { mutableStateOf<CinemaEntry.Series?>(null) }

    if (entries.isEmpty()) {
        Text(
            text = "No videos yet. Add and scan a folder to build your offline Cinema Poster Wall.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(16.dp),
        )
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(248.dp),
        modifier = modifier.fillMaxWidth().heightIn(min = 380.dp, max = 960.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        items(entries, key = { it.id }) { entry ->
            DesktopCinemaCard(
                entry = entry,
                onClick = {
                    when (entry) {
                        is CinemaEntry.Movie -> onPlayQueue(listOf(entry.item), 0)
                        is CinemaEntry.Series -> selectedSeries = entry
                    }
                },
            )
        }
    }

    selectedSeries?.let { series ->
        AlertDialog(
            onDismissRequest = { selectedSeries = null },
            title = { Text(series.title) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val allEpisodes = series.seasons.flatMap { s -> s.episodes.map { it.item } }
                    Button(
                        onClick = {
                            val idx = allEpisodes.indexOfFirst { it.id == series.nextUp.item.id }.coerceAtLeast(0)
                            onPlayQueue(allEpisodes, idx)
                            selectedSeries = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.PlayArrow, null)
                        Text(" Play Next · S%02dE%02d".format(series.nextUp.season, series.nextUp.episode))
                    }
                    series.seasons.forEach { season ->
                        Text(
                            text = "Season ${season.seasonNumber}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        season.episodes.forEach { ep ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    val idx = allEpisodes.indexOfFirst { it.id == ep.item.id }.coerceAtLeast(0)
                                    onPlayQueue(allEpisodes, idx)
                                    selectedSeries = null
                                },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "E%02d · ${ep.item.title}".format(ep.episode),
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            when {
                                                ep.watched -> "Watched"
                                                ep.progressFraction > 0.02f -> "${(ep.progressFraction * 100).toInt()}% watched"
                                                else -> "Unwatched"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (ep.watched) {
                                        Icon(Icons.Outlined.CheckCircle, "Watched", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedSeries = null }) { Text("Close") } },
        )
    }
}

@Composable
private fun DesktopCinemaCard(entry: CinemaEntry, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)),
            ) {
                DesktopArtwork(
                    uri = entry.posterUri,
                    title = entry.title,
                    size = 240.dp,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 0.dp,
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.12f),
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.78f),
                        ),
                    ),
                )
                // Top-right badge (4K / 1080p / Series episodes / Watched)
                Box(Modifier.align(Alignment.TopEnd).padding(10.dp)) {
                    when {
                        entry.watched -> Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = "Watched",
                            tint = colors.primary,
                        )
                        entry is CinemaEntry.Series -> Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xCC0A1626),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x6655CEFF)),
                        ) {
                            Text(
                                "${entry.watchedEpisodes}/${entry.totalEpisodes} EP",
                                color = Color(0xFF9BE7FF),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                        entry is CinemaEntry.Movie -> {
                            val quality = entry.item.width?.let { w ->
                                when {
                                    w >= 3800 -> "4K"
                                    w >= 1900 -> "1080p"
                                    w >= 1200 -> "720p"
                                    else -> null
                                }
                            } ?: entry.year?.toString()
                            if (quality != null) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xCC0A1626),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x5555CEFF)),
                                ) {
                                    Text(
                                        quality,
                                        color = Color(0xFFD9F3FF),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                // Bottom-left Play orb + Bottom-right Duration / Next episode
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = Color(0x660B1626),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                        modifier = Modifier.size(30.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    when (entry) {
                        is CinemaEntry.Movie -> entry.item.durationMillis?.takeIf { it > 0 }?.let { dur ->
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = Color(0xCC000000),
                            ) {
                                Text(
                                    dev.vimivo.desktop.player.ui.playerClock(dur),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        is CinemaEntry.Series -> Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = Color(0xCC0A1626),
                        ) {
                            Text(
                                "Next · S%02dE%02d".format(entry.nextUp.season, entry.nextUp.episode),
                                color = Color(0xFF7DD3FC),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                val progress = when (entry) {
                    is CinemaEntry.Movie -> entry.progressFraction
                    is CinemaEntry.Series -> if (entry.totalEpisodes > 0) {
                        entry.watchedEpisodes.toFloat() / entry.totalEpisodes.toFloat()
                    } else {
                        0f
                    }
                }
                if (progress > 0.02f && !entry.watched) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                        color = colors.primary,
                        trackColor = Color.White.copy(alpha = 0.2f),
                    )
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when (entry) {
                        is CinemaEntry.Movie -> listOfNotNull(
                            entry.year?.toString(),
                            entry.item.artist?.takeIf { it.isNotBlank() },
                            entry.item.album?.takeIf { it.isNotBlank() },
                        ).ifEmpty { listOf("Movie") }.joinToString(" · ")
                        is CinemaEntry.Series -> "${entry.seasons.size} Season" +
                            (if (entry.seasons.size == 1) "" else "s") +
                            " · ${entry.totalEpisodes} Episodes"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun resolveLocalPosterUri(item: MediaItem): String? = runCatching {
    if (!item.uri.startsWith("file:")) return@runCatching null
    val file = File(URI(item.uri))
    LocalPoster.find(file)?.toURI()?.toString()
}.getOrNull()
