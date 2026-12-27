package dev.vimivo.core.model

import dev.vimivo.core.util.NaturalOrder
import dev.vimivo.core.util.TitleParser

/** One video episode inside a grouped offline TV series. */
data class CinemaEpisode(
    val item: MediaItem,
    val season: Int,
    val episode: Int,
    val progressFraction: Float,
    val watched: Boolean,
)

/** One season of an offline grouped TV series. */
data class CinemaSeason(
    val seasonNumber: Int,
    val episodes: List<CinemaEpisode>,
)

/**
 * An entry on Vimivo's 100% offline Cinema Poster Wall — either a grouped TV series or a
 * standalone movie/video, parsed solely from local filenames and sibling poster files.
 */
sealed interface CinemaEntry {
    val id: String
    val title: String
    val posterUri: String?
    val watched: Boolean
    val inProgress: Boolean

    data class Movie(
        override val id: String,
        override val title: String,
        val year: Int?,
        val item: MediaItem,
        override val posterUri: String?,
        val progressFraction: Float,
        override val watched: Boolean,
    ) : CinemaEntry {
        override val inProgress: Boolean get() = !watched && progressFraction > 0.02f
    }

    data class Series(
        override val id: String,
        override val title: String,
        val seasons: List<CinemaSeason>,
        override val posterUri: String?,
        val totalEpisodes: Int,
        val watchedEpisodes: Int,
        val nextUp: CinemaEpisode,
    ) : CinemaEntry {
        override val watched: Boolean get() = totalEpisodes > 0 && watchedEpisodes >= totalEpisodes
        override val inProgress: Boolean get() = !watched && (watchedEpisodes > 0 || nextUp.progressFraction > 0.02f)
    }
}

/**
 * Groups local video libraries into Movies and TV Series (by Season & Episode) without any cloud
 * APIs, trackers, or metadata uploads.
 */
object CinemaOrganizer {
    private const val WATCHED_THRESHOLD = 0.92f
    private const val MIN_PROGRESS = 0.02f

    fun organize(
        videos: List<MediaItem>,
        posterResolver: (MediaItem) -> String? = { it.artworkUri },
    ): List<CinemaEntry> {
        val seriesBuckets = linkedMapOf<String, MutableList<Pair<String, CinemaEpisode>>>()
        val movies = mutableListOf<CinemaEntry.Movie>()

        videos.forEach { item ->
            val rawName = item.fileName?.takeIf { it.isNotBlank() } ?: item.title
            val parsed = TitleParser.clean(rawName)
            val progress = progressFraction(item)
            val watched = isWatched(item, progress)

            if (parsed.season != null && parsed.episode != null) {
                val showKey = parsed.title.lowercase().trim()
                val episode = CinemaEpisode(
                    item = item,
                    season = parsed.season,
                    episode = parsed.episode,
                    progressFraction = progress,
                    watched = watched,
                )
                seriesBuckets.getOrPut(showKey) { mutableListOf() }.add(parsed.title to episode)
            } else {
                movies += CinemaEntry.Movie(
                    id = "movie:${item.id.value}",
                    title = parsed.title.ifBlank { item.title },
                    year = parsed.year,
                    item = item,
                    posterUri = posterResolver(item) ?: item.artworkUri,
                    progressFraction = progress,
                    watched = watched,
                )
            }
        }

        val seriesEntries = seriesBuckets.map { (key, pairs) ->
            val displayTitle = pairs.first().first
            val sortedEpisodes = pairs.map { it.second }
                .sortedWith(compareBy<CinemaEpisode>({ it.season }, { it.episode }))
            val seasons = sortedEpisodes
                .groupBy { it.season }
                .entries
                .sortedBy { it.key }
                .map { (seasonNumber, eps) -> CinemaSeason(seasonNumber, eps) }
            val watchedCount = sortedEpisodes.count { it.watched }
            val nextUp = sortedEpisodes.firstOrNull { !it.watched } ?: sortedEpisodes.first()
            val poster = sortedEpisodes.firstNotNullOfOrNull { posterResolver(it.item) ?: it.item.artworkUri }
            CinemaEntry.Series(
                id = "series:$key",
                title = displayTitle,
                seasons = seasons,
                posterUri = poster,
                totalEpisodes = sortedEpisodes.size,
                watchedEpisodes = watchedCount,
                nextUp = nextUp,
            )
        }

        return (seriesEntries + movies).sortedWith { a, b ->
            NaturalOrder.compare(a.title, b.title)
        }
    }

    private fun progressFraction(item: MediaItem): Float {
        val duration = item.durationMillis ?: return 0f
        if (duration <= 0L) return 0f
        val pos = item.lastPlaybackPositionMillis ?: 0L
        return (pos.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }

    private fun isWatched(item: MediaItem, progress: Float): Boolean {
        if (progress >= WATCHED_THRESHOLD) return true
        return item.lastPlayedAtEpochMillis != null && progress < MIN_PROGRESS && (item.lastPlaybackPositionMillis ?: 0L) == 0L
    }
}
