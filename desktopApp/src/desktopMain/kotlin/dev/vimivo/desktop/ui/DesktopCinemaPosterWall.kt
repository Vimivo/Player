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
        columns = GridCells.Adaptive(176.dp),
        modifier = modifier.fillMaxWidth().heightIn(min = 380.dp, max = 900.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(VimivoRadius.md))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(VimivoRadius.md),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
        ) {
            Box(Modifier.fillMaxSize()) {
                DesktopArtwork(
                    uri = entry.posterUri,
                    title = entry.title,
                    size = 220.dp,
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.2f),
                            0.6f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.78f),
                        ),
                    ),
                )
                Box(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                    when {
                        entry.watched -> Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = "Watched",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        entry is CinemaEntry.Series -> VimivoBadge(
                            text = "${entry.watchedEpisodes}/${entry.totalEpisodes} EP",
                            variant = VimivoBadgeVariant.CYAN,
                        )
                        entry is CinemaEntry.Movie && entry.year != null -> VimivoBadge(
                            text = entry.year.toString(),
                            variant = VimivoBadgeVariant.DEFAULT,
                        )
                    }
                }
                Column(
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (entry is CinemaEntry.Series) {
                        Text(
                            text = "Next · S%02dE%02d".format(entry.nextUp.season, entry.nextUp.episode),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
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
                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                        )
                    }
                }
            }
        }
        Text(
            text = entry.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = when (entry) {
                is CinemaEntry.Movie -> entry.year?.toString() ?: "Movie"
                is CinemaEntry.Series -> "${entry.seasons.size} Season" +
                    (if (entry.seasons.size == 1) "" else "s") +
                    " · ${entry.totalEpisodes} Episodes"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private fun resolveLocalPosterUri(item: MediaItem): String? = runCatching {
    if (!item.uri.startsWith("file:")) return@runCatching null
    val file = File(URI(item.uri))
    LocalPoster.find(file)?.toURI()?.toString()
}.getOrNull()
