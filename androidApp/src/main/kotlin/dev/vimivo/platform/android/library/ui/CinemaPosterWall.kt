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

package dev.vimivo.platform.android.library.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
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
import dev.vimivo.platform.android.library.AndroidThumbnailRepository
import dev.vimivo.platform.android.library.LibraryUiState
import dev.vimivo.platform.android.library.LibraryViewModel
import dev.vimivo.platform.android.playback.PlaybackController
import dev.vimivo.platform.android.ui.components.EmptyState
import dev.vimivo.platform.android.ui.components.LoadingIndicator
import dev.vimivo.platform.android.ui.components.MediaArtwork
import dev.vimivo.ui.components.VimivoBadge
import dev.vimivo.ui.components.VimivoBadgeVariant
import dev.vimivo.ui.theme.VimivoRadius

/**
 * 100% offline Cinema Poster Wall for Android: 2:3 movie & TV series posters grouped locally from
 * file names with zero cloud lookups, plus Season/Episode drill-down and watched/resume badges.
 */
@Composable
internal fun CinemaPosterWall(
    state: LibraryUiState,
    thumbnails: AndroidThumbnailRepository,
    playback: PlaybackController,
    viewModel: LibraryViewModel,
    openPlayer: () -> Unit,
) {
    val entries = remember(state.items) { CinemaOrganizer.organize(state.items) }
    var activeSeries by remember { mutableStateOf<CinemaEntry.Series?>(null) }

    when {
        state.isLoading && state.items.isEmpty() -> LoadingIndicator("Loading cinema library")
        entries.isEmpty() -> EmptyState(
            Icons.Outlined.Movie,
            "No movies or shows yet",
            "Scan your video folders to build your offline Cinema Poster Wall.",
            "Rescan",
            viewModel::rescan,
        )
        else -> LazyVerticalGrid(
            columns = GridCells.Adaptive(148.dp),
            contentPadding = aboveBottomChrome(PaddingValues(16.dp)),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(entries, key = { it.id }) { entry ->
                CinemaPosterCard(
                    entry = entry,
                    thumbnails = thumbnails,
                    onClick = {
                        when (entry) {
                            is CinemaEntry.Movie -> {
                                playback.playQueue(listOf(entry.item), 0)
                                openPlayer()
                            }
                            is CinemaEntry.Series -> activeSeries = entry
                        }
                    },
                )
            }
        }
    }

    activeSeries?.let { series ->
        SeriesEpisodesDialog(
            series = series,
            onPlayEpisode = { episodeItem ->
                val allEpisodes = series.seasons.flatMap { s -> s.episodes.map { it.item } }
                val startIndex = allEpisodes.indexOfFirst { it.id == episodeItem.id }.coerceAtLeast(0)
                playback.playQueue(allEpisodes, startIndex)
                activeSeries = null
                openPlayer()
            },
            onDismiss = { activeSeries = null },
        )
    }
}

@Composable
private fun CinemaPosterCard(
    entry: CinemaEntry,
    thumbnails: AndroidThumbnailRepository,
    onClick: () -> Unit,
) {
    val coverItem = when (entry) {
        is CinemaEntry.Movie -> entry.item
        is CinemaEntry.Series -> entry.nextUp.item
    }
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
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
        ) {
            Box(Modifier.fillMaxSize()) {
                MediaArtwork(coverItem, thumbnails, Modifier.fillMaxSize())
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.25f),
                                0.55f to Color.Transparent,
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
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(10.dp),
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp)),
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

@Composable
private fun SeriesEpisodesDialog(
    series: CinemaEntry.Series,
    onPlayEpisode: (MediaItem) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(series.title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Button(
                    onClick = { onPlayEpisode(series.nextUp.item) },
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
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    season.episodes.forEach { ep ->
                        ListItem(
                            modifier = Modifier.clickable { onPlayEpisode(ep.item) },
                            headlineContent = {
                                Text(
                                    "E%02d · ${ep.item.title}".format(ep.episode),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            supportingContent = {
                                Text(
                                    when {
                                        ep.watched -> "Watched"
                                        ep.progressFraction > 0.02f -> "${(ep.progressFraction * 100).toInt()}% watched"
                                        else -> "Unwatched"
                                    },
                                )
                            },
                            trailingContent = {
                                if (ep.watched) {
                                    Icon(Icons.Outlined.CheckCircle, "Watched", tint = MaterialTheme.colorScheme.primary)
                                }
                            },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
