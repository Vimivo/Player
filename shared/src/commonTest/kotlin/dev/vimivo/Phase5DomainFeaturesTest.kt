package dev.vimivo

import dev.vimivo.audio.DeviceAudioProfileCatalog
import dev.vimivo.core.model.CinemaEntry
import dev.vimivo.core.model.CinemaOrganizer
import dev.vimivo.core.model.MediaId
import dev.vimivo.core.model.MediaItem
import dev.vimivo.core.model.MediaKind
import dev.vimivo.playback.AudioEnhancementSettings
import dev.vimivo.playback.AudioRouteType
import dev.vimivo.playback.EqualizerBand
import dev.vimivo.playback.EqualizerPreset
import dev.vimivo.playback.MultiQueueManager
import dev.vimivo.playback.PlaybackQueueSnapshot
import dev.vimivo.playback.QueueItem
import dev.vimivo.playback.QueueLane
import dev.vimivo.playback.QueueRepeatMode
import dev.vimivo.playback.ReplayGainMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Phase5DomainFeaturesTest {

    @Test
    fun deviceAudioProfilesRoundTripAndRespectAutoSwitch() {
        val btKey = DeviceAudioProfileCatalog.routeKey(AudioRouteType.BLUETOOTH)
        val btSettings = AudioEnhancementSettings(
            enabled = true,
            preset = EqualizerPreset.CUSTOM,
            bands = listOf(EqualizerBand(60, 3.5f), EqualizerBand(1000, -1.5f)),
            preampDb = -2.0f,
            bassStrength = 0.4f,
            trebleGainDb = 1.5f,
            replayGainMode = ReplayGainMode.TRACK,
            monoDownmix = true,
            volumeNormalization = true,
        )
        val catalog = DeviceAudioProfileCatalog()
            .remember(btKey, "Sony WH-1000XM5", btSettings)

        val encoded = DeviceAudioProfileCatalog.encode(catalog)
        val decoded = DeviceAudioProfileCatalog.decode(encoded)

        assertTrue(decoded.autoSwitchEnabled)
        val resolved = decoded.resolve(btKey)
        assertNotNull(resolved)
        assertEquals("Sony WH-1000XM5", resolved.displayName)
        assertEquals(EqualizerPreset.CUSTOM, resolved.settings.preset)
        assertEquals(2, resolved.settings.bands.size)
        assertEquals(3.5f, resolved.settings.bands.first().gainDb)
        assertEquals(ReplayGainMode.TRACK, resolved.settings.replayGainMode)
        assertTrue(resolved.settings.monoDownmix)

        val disabled = decoded.copy(autoSwitchEnabled = false)
        assertNull(disabled.resolve(btKey))
    }

    @Test
    fun multiQueuePreservesSeparateMusicAndVideoLanesAndNamedSnapshots() {
        val manager = MultiQueueManager()
        val song = sampleMedia("s1", "Track One.flac", MediaKind.AUDIO)
        val movie = sampleMedia("v1", "Dune.2021.1080p.mkv", MediaKind.VIDEO)

        val musicSnap = PlaybackQueueSnapshot(
            sourceItems = listOf(QueueItem(1L, song)),
            playbackItems = listOf(QueueItem(1L, song)),
            currentQueueId = 1L,
            shuffleEnabled = false,
            repeatMode = QueueRepeatMode.ALL,
            sourceLabel = "Favorites",
        )
        val videoSnap = PlaybackQueueSnapshot(
            sourceItems = listOf(QueueItem(2L, movie)),
            playbackItems = listOf(QueueItem(2L, movie)),
            currentQueueId = 2L,
            shuffleEnabled = false,
            repeatMode = QueueRepeatMode.OFF,
            sourceLabel = "Movies",
        )

        manager.recordActiveSnapshot(QueueLane.MUSIC, musicSnap)
        assertNull(manager.switchLane(QueueLane.VIDEO, musicSnap))
        manager.recordActiveSnapshot(QueueLane.VIDEO, videoSnap)

        assertTrue(manager.state.value.hasSuspendedOtherLane())
        val restoredMusic = manager.switchLane(QueueLane.MUSIC, videoSnap)
        assertNotNull(restoredMusic)
        assertEquals("Favorites", restoredMusic.sourceLabel)
        assertEquals(song.id, restoredMusic.playbackItems.first().media.id)

        val saved = manager.saveNamedSnapshot("Night Drive", musicSnap, QueueLane.MUSIC, nowEpochMillis = 1234L)
        assertNotNull(saved)
        assertEquals(1, manager.state.value.savedSnapshots.size)
        assertEquals(saved.id, manager.findNamedSnapshot(saved.id)?.id)

        manager.deleteNamedSnapshot(saved.id)
        assertTrue(manager.state.value.savedSnapshots.isEmpty())
    }

    @Test
    fun cinemaOrganizerGroupsSeriesEpisodesAndMoviesOffline() {
        val videos = listOf(
            sampleMedia(
                id = "ep2",
                fileName = "Planet.Earth.S01E02.1080p.BluRay.mkv",
                kind = MediaKind.VIDEO,
                durationMillis = 3_600_000L,
                positionMillis = 1_800_000L,
            ),
            sampleMedia(
                id = "ep1",
                fileName = "Planet.Earth.S01E01.1080p.BluRay.mkv",
                kind = MediaKind.VIDEO,
                durationMillis = 3_600_000L,
                positionMillis = 3_500_000L,
                lastPlayedAt = 9_999L,
            ),
            sampleMedia(
                id = "mov1",
                fileName = "Arrival.2016.2160p.REMUX.mkv",
                kind = MediaKind.VIDEO,
                durationMillis = 6_960_000L,
                positionMillis = 0L,
            ),
        )

        val entries = CinemaOrganizer.organize(videos)
        assertEquals(2, entries.size)

        val movie = assertIs<CinemaEntry.Movie>(entries[0])
        assertEquals("Arrival", movie.title)
        assertEquals(2016, movie.year)
        assertFalse(movie.watched)

        val series = assertIs<CinemaEntry.Series>(entries[1])
        assertEquals("Planet Earth", series.title)
        assertEquals(2, series.totalEpisodes)
        assertEquals(1, series.watchedEpisodes)
        assertEquals(1, series.seasons.size)
        assertEquals(2, series.nextUp.episode)
        assertTrue(series.inProgress)
    }

    @Suppress("LongParameterList")
    private fun sampleMedia(
        id: String,
        fileName: String,
        kind: MediaKind,
        durationMillis: Long? = 180_000L,
        positionMillis: Long? = null,
        lastPlayedAt: Long? = null,
    ) = MediaItem(
        id = MediaId(id),
        uri = "file:///media/$fileName",
        title = fileName,
        fileName = fileName,
        kind = kind,
        mimeType = if (kind == MediaKind.AUDIO) "audio/flac" else "video/x-matroska",
        durationMillis = durationMillis,
        lastPlaybackPositionMillis = positionMillis ?: 0L,
        lastPlayedAtEpochMillis = lastPlayedAt,
    )
}
