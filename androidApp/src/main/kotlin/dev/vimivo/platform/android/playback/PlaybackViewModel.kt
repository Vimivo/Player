@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
@file:Suppress(
    "ArgumentListWrapping",
    "CyclomaticComplexMethod",
    "ImportOrdering",
    "LongParameterList",
    "LoopWithTooManyJumpStatements",
    "MaximumLineLength",
    "MaxLineLength",
    "MultiLineIfElse",
    "TooManyFunctions",
    "UnstableApiUsage",
    "UnusedParameter",
)

package dev.vimivo.platform.android.playback

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import dev.vimivo.core.model.Bookmark
import dev.vimivo.core.model.MediaId
import dev.vimivo.domain.repository.MediaRepository
import dev.vimivo.domain.repository.OrganizationRepository
import dev.vimivo.core.lyrics.LyricsDocument
import dev.vimivo.playback.ABRepeatRange
import dev.vimivo.playback.CropPreset
import dev.vimivo.playback.EngineCapabilities
import dev.vimivo.playback.EngineId
import dev.vimivo.playback.ExternalSubtitle
import dev.vimivo.playback.PlaybackSleepTimer
import dev.vimivo.playback.SnapshotFormat
import dev.vimivo.playback.SnapshotNaming
import dev.vimivo.playback.TrackInfo
import dev.vimivo.playback.VideoAdjustments
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import android.os.SystemClock
import androidx.media3.common.C
import dev.vimivo.playback.SeekController
import java.util.UUID

data class PlaybackUiState(
    val connected: Boolean = false,
    val current: MediaItem? = null,
    val queue: List<MediaItem> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMillis: Long = 0,
    val durationMillis: Long = 0,
    val bufferedPositionMillis: Long = 0,
    val volume: Float = 1f,
    val speed: Float = 1f,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffleEnabled: Boolean = false,
    val errorMessage: String? = null,
    val isFavorite: Boolean = false,
    val engine: EngineId? = null,
    val capabilities: EngineCapabilities? = null,
    val audioTracks: List<TrackInfo> = emptyList(),
    val videoTracks: List<TrackInfo> = emptyList(),
    val subtitleTracks: List<TrackInfo> = emptyList(),
    val externalSubtitleCandidates: List<ExternalSubtitle> = emptyList(),
    val trackErrorMessage: String? = null,
    val snapshotMessage: String? = null,
    val bookmarks: List<Bookmark> = emptyList(),
    val lyrics: LyricsDocument? = null,
    val currentLyricIndex: Int = -1,
    val abRepeatStartMillis: Long? = null,
    val abRepeatEndMillis: Long? = null,
    val videoCrop: VideoCrop? = null,
    val videoColour: VideoAdjustments = VideoAdjustments(),
    val decoderMode: dev.vimivo.playback.MobileDecoderMode = dev.vimivo.playback.MobileDecoderMode.HW,
)

class PlaybackViewModel(
    private val connection: PlaybackController,
    private val mediaRepository: MediaRepository,
    private val diagnostics: PlaybackDiagnostics,
    private val subtitles: AndroidSubtitleRepository,
    private val organization: OrganizationRepository,
    private val sleepTimer: PlaybackSleepTimer,
    private val lyricsRepository: LyricsRepository,
    private val snapshots: AndroidSnapshotStore,
) : ViewModel() {
    private val mutableState = MutableStateFlow(PlaybackUiState())
    private var player: Player? = null
    private var loadedFavoriteId: String? = null
    private var detectedSubtitleMediaId: String? = null
    private var bookmarkMediaId: String? = null
    private var lyricMediaId: String? = null
    private var currentMediaId: String? = null
    private var bookmarkJob: Job? = null

    val seek = SeekController(
        sink = { positionMillis, exact ->
            val p = player ?: return@SeekController
            diagnostics.seekTo(positionMillis, exact).getOrElse { p.seekTo(positionMillis) }
        },
    )
    val state: StateFlow<PlaybackUiState> = mutableState.asStateFlow()
    val sleepTimerState = sleepTimer.state
    val audioEnhancementState = diagnostics.audio

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = publish(
            player,
            queueChanged = events.contains(Player.EVENT_TIMELINE_CHANGED),
        )
    }

    init {
        viewModelScope.launch {
            connection.controller.collect { connected ->
                player?.removeListener(listener)
                player = connected
                connected?.addListener(listener)
                if (connected == null) {
                    currentMediaId = null
                    seek.reset()
                    mutableState.value = PlaybackUiState()
                } else {
                    publish(connected)
                }
            }
        }
        viewModelScope.launch {
            // Position does not have a player callback. Idle screens need updates only while a seek is pending.
            val playing = mutableState.map { it.isPlaying }.distinctUntilChanged()
            val pending = seek.state.map { it.pendingMillis != null }.distinctUntilChanged()
            combine(playing, pending) { active, seeking -> active || seeking }.distinctUntilChanged().collectLatest { active ->
                if (!active) return@collectLatest
                while (isActive) {
                    delay(POSITION_TICK_MILLIS)
                    val current = player ?: break
                    val position = current.currentPosition.coerceAtLeast(0)
                    mutableState.update {
                        it.copy(positionMillis = position, bufferedPositionMillis = current.bufferedPosition.coerceAtLeast(0))
                    }
                    reportSeekPosition(current, position)
                }
            }
        }
        viewModelScope.launch {
            diagnostics.state.collect { engineState ->
                mutableState.value = mutableState.value.copy(
                    engine = engineState.engine,
                    capabilities = engineState.engine?.let { engine ->
                        if (engineState.media == null) null else diagnosticsCapabilities(engine)
                    },
                    audioTracks = engineState.audioTracks,
                    videoTracks = engineState.videoTracks,
                    subtitleTracks = engineState.subtitleTracks,
                    decoderMode = resolveDecoderMode(engineState.engine, currentMediaId),
                )
            }
        }
    }

    private fun resolveDecoderMode(engine: EngineId?, uri: String?): dev.vimivo.playback.MobileDecoderMode {
        if (uri != null) {
            dev.vimivo.playback.InMemoryDecoderPreferenceStore.shared.getDecoderForMedia(uri)?.let { return it }
        }
        return if (engine == EngineId.MPV) dev.vimivo.playback.MobileDecoderMode.HW_PLUS else dev.vimivo.playback.MobileDecoderMode.HW
    }

    fun setDecoderMode(mode: dev.vimivo.playback.MobileDecoderMode) {
        val currentUri = state.value.current?.mediaId ?: return
        dev.vimivo.playback.InMemoryDecoderPreferenceStore.shared.setDecoderForMedia(currentUri, mode)
        mutableState.update { it.copy(decoderMode = mode) }
        val currentPos = state.value.positionMillis
        val wasPlaying = state.value.isPlaying
        viewModelScope.launch {
            val p = player ?: return@launch
            p.seekTo(currentPos)
            if (wasPlaying) p.play()
        }
    }

    fun togglePlayback() = player?.let {
        when {
            it.isPlaying -> it.pause()
            it.playbackState == Player.STATE_ENDED -> {
                it.seekTo(0)
                it.play()
            }
            else -> it.play()
        }
    }
    fun stop() = player?.stop()
    fun next() = player?.seekToNext()
    fun previous() = player?.seekToPrevious()
    fun seekTo(positionMillis: Long, exact: Boolean = true) {
        seek.seekTo(positionMillis, SystemClock.elapsedRealtime())
    }
    fun seekBy(deltaMillis: Long) {
        val current = seek.current.overrideMillis ?: player?.currentPosition ?: 0L
        seek.seekBy(deltaMillis, current, SystemClock.elapsedRealtime())
    }
    fun playQueueIndex(index: Int) = player?.seekToDefaultPosition(index)
    fun removeQueueItem(index: Int) = player?.removeMediaItem(index)
    fun moveQueueItem(from: Int, to: Int) = player?.moveMediaItem(from, to)
    fun toggleShuffle() { player?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }

    /** Loop on repeats the current item; off returns to no repeat. */
    fun toggleLoop() {
        player?.let {
            it.repeatMode = if (it.repeatMode == Player.REPEAT_MODE_ONE) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
        }
    }

    fun cycleRepeat() {
        player?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }
    fun setSpeed(speed: Float) { player?.setPlaybackSpeed(speed) }
    fun setVolume(volume: Float) { player?.volume = volume.coerceIn(0f, 1f) }

    /** The software boost above the device volume (1 = none, up to 2 = 200 %), limited so it does not clip. */
    val boost: Float get() = diagnostics.state.value.volume.coerceAtLeast(1f)

    fun setBoost(multiplier: Float) {
        diagnostics.setVolume(multiplier.coerceIn(1f, AndroidAudioEnhancementController.MAX_BOOST))
    }
    fun setAbRepeatStart() {
        val position = state.value.positionMillis
        mutableState.value = state.value.copy(abRepeatStartMillis = position, abRepeatEndMillis = null)
    }

    fun setAbRepeatEnd() {
        val start = state.value.abRepeatStartMillis ?: return
        val end = state.value.positionMillis
        if (end <= start + MIN_AB_REPEAT_MILLIS) {
            mutableState.value = state.value.copy(trackErrorMessage = "Choose an end point at least one second after A")
            return
        }
        val applied = diagnostics.setAbRepeat(ABRepeatRange(start, end, enabled = true))
        mutableState.value = state.value.copy(
            abRepeatEndMillis = end.takeIf { applied.isSuccess },
            trackErrorMessage = applied.exceptionOrNull()?.message,
        )
    }

    fun clearAbRepeat() {
        diagnostics.setAbRepeat(ABRepeatRange())
        mutableState.value = state.value.copy(abRepeatStartMillis = null, abRepeatEndMillis = null)
    }
    fun startSleepTimer(minutes: Int) = sleepTimer.start(minutes)
    fun stopAfterCurrent() = sleepTimer.afterCurrent()
    fun cancelSleepTimer() = sleepTimer.cancel()
    fun loadLyrics(uri: android.net.Uri) {
        viewModelScope.launch {
            lyricsRepository.load(uri).fold(
                onSuccess = { lyrics -> mutableState.value = state.value.copy(lyrics = lyrics) },
                onFailure = { error -> mutableState.value = state.value.copy(trackErrorMessage = error.message) },
            )
        }
    }
    fun selectAudioTrack(id: String?) { diagnostics.selectAudioTrack(id) }
    fun selectSubtitleTrack(id: String?) { diagnostics.selectSubtitleTrack(id) }

    /** Hides or restores the picture; with it hidden the video plays on as audio. */
    fun setVideoEnabled(enabled: Boolean) = reportTrackResult(diagnostics.setVideoEnabled(enabled))
    fun setSubtitleDelay(delayMillis: Long) = reportTrackResult(diagnostics.setSubtitleDelay(delayMillis))
    fun setAudioDelay(delayMillis: Long) = reportTrackResult(diagnostics.setAudioDelay(delayMillis))
    fun loadExternalSubtitle(uri: android.net.Uri) {
        viewModelScope.launch {
            subtitles.inspect(uri).fold(
                onSuccess = { subtitle ->
                    reportTrackResult(diagnostics.addExternalSubtitle(subtitle))
                    mutableState.value = state.value.copy(
                        externalSubtitleCandidates = (state.value.externalSubtitleCandidates + subtitle)
                            .distinctBy(ExternalSubtitle::uri),
                    )
                },
                onFailure = { error ->
                    mutableState.value = state.value.copy(
                        trackErrorMessage = error.message ?: "Subtitle loading failed",
                    )
                },
            )
        }
    }
    fun loadExternalSubtitle(subtitle: ExternalSubtitle) = reportTrackResult(diagnostics.addExternalSubtitle(subtitle))
    fun clearTrackError() { mutableState.value = state.value.copy(trackErrorMessage = null) }

    /** Steps one frame while paused; the engine decides how (exact seek on Media3, `frame-step` on libmpv). */
    fun stepFrame(forward: Boolean) = reportTrackResult(diagnostics.frameStep(forward))

    /** Saves the frame on screen as a PNG in Pictures/Vimivo and says where it went (or why it could not). */
    fun saveSnapshot() {
        val title = state.value.current?.mediaMetadata?.title?.toString()
        val position = state.value.positionMillis
        viewModelScope.launch {
            val name = SnapshotNaming.fileName(title, position, System.currentTimeMillis(), SnapshotFormat.PNG)
            val saved = diagnostics.captureFrame().mapCatching { bitmap ->
                snapshots.save(bitmap, name, SnapshotFormat.PNG).getOrThrow()
            }
            mutableState.value = state.value.copy(
                trackErrorMessage = saved.exceptionOrNull()?.message,
                snapshotMessage = saved.getOrNull()?.let { "Snapshot saved to Pictures/Vimivo" },
            )
        }
    }

    /** Applies brightness, contrast, saturation and hue (-100..100 each); a default [VideoAdjustments] resets them. */
    fun setVideoColour(adjustments: VideoAdjustments) {
        val applied = diagnostics.applyVideoAdjustments(adjustments)
        mutableState.value = state.value.copy(
            videoColour = if (applied.isSuccess) adjustments else state.value.videoColour,
            trackErrorMessage = applied.exceptionOrNull()?.message,
        )
    }

    /** Crops the picture to a ratio or to its content; needs a frame on screen to measure. [CropPreset.NONE] resets. */
    fun selectCrop(preset: CropPreset) {
        if (preset == CropPreset.NONE) {
            mutableState.value = state.value.copy(videoCrop = null)
            return
        }
        viewModelScope.launch {
            val result = diagnostics.captureFrame().map { frame ->
                try {
                    withContext(Dispatchers.Default) { VideoCropping.crop(preset, frame) }
                } finally {
                    frame.recycle()
                }
            }
            val crop = result.getOrNull()
            mutableState.value = state.value.copy(
                videoCrop = crop?.takeIf { it.rect != null },
                trackErrorMessage = result.exceptionOrNull()?.message
                    ?: if (crop?.rect == null) "No black bars or crop to apply" else null,
            )
        }
    }

    fun toggleFavorite() {
        val id = state.value.current?.mediaId ?: return
        val favorite = !state.value.isFavorite
        mutableState.value = state.value.copy(isFavorite = favorite)
        viewModelScope.launch { mediaRepository.setFavorite(MediaId(id), favorite) }
    }

    fun addBookmark(name: String = "Bookmark") {
        val id = state.value.current?.mediaId ?: return
        viewModelScope.launch {
            organization.saveBookmark(
                Bookmark(
                    id = UUID.randomUUID().toString(),
                    mediaId = MediaId(id),
                    name = name,
                    positionMillis = state.value.positionMillis,
                    createdAtEpochMillis = System.currentTimeMillis(),
                ),
            ).onFailure { error -> mutableState.value = state.value.copy(errorMessage = error.message) }
        }
    }

    fun renameBookmark(bookmark: Bookmark, name: String) = viewModelScope.launch {
        organization.renameBookmark(bookmark.id, name)
            .onFailure { error -> mutableState.value = state.value.copy(errorMessage = error.message) }
    }

    fun deleteBookmark(bookmark: Bookmark) = viewModelScope.launch {
        organization.deleteBookmark(bookmark.id)
            .onFailure { error -> mutableState.value = state.value.copy(errorMessage = error.message) }
    }

    fun seekToBookmark(bookmark: Bookmark) = seekTo(bookmark.positionMillis)

    private fun reportSeekPosition(player: Player, positionMillis: Long) {
        seek.onEngineReport(
            positionMillis = positionMillis,
            durationMillis = player.duration.takeIf { it != C.TIME_UNSET && it > 0 },
            isSeekable = player.isCurrentMediaItemSeekable,
            isSeeking = player.playbackState == Player.STATE_BUFFERING,
            nowMillis = SystemClock.elapsedRealtime(),
        )
    }

    private fun publish(player: Player, queueChanged: Boolean = true) {
        val previous = mutableState.value
        val current = player.currentMediaItem
        val currentIndex = player.currentMediaItemIndex.coerceAtLeast(0)
        val count = player.mediaItemCount
        val queue = if (queueChanged || count != previous.queue.size || current != previous.queue.getOrNull(currentIndex)) {
            List(count, player::getMediaItemAt)
        } else {
            previous.queue
        }
        mutableState.value = PlaybackUiState(
            connected = true,
            current = current,
            queue = queue,
            currentIndex = currentIndex,
            isPlaying = player.isPlaying,
            positionMillis = player.currentPosition.coerceAtLeast(0),
            durationMillis = player.duration.takeIf { it > 0 } ?: 0,
            bufferedPositionMillis = player.bufferedPosition.coerceAtLeast(0),
            volume = player.volume.coerceIn(0f, 1f),
            speed = player.playbackParameters.speed,
            repeatMode = player.repeatMode,
            shuffleEnabled = player.shuffleModeEnabled,
            errorMessage = player.playerError?.message,
            isFavorite = previous.isFavorite
                .takeIf { previous.current?.mediaId == player.currentMediaItem?.mediaId }
                ?: false,
            engine = previous.engine,
            capabilities = previous.capabilities,
            audioTracks = previous.audioTracks,
            videoTracks = previous.videoTracks,
            subtitleTracks = previous.subtitleTracks,
            externalSubtitleCandidates = previous.externalSubtitleCandidates,
            trackErrorMessage = previous.trackErrorMessage,
            snapshotMessage = previous.snapshotMessage,
            bookmarks = previous.bookmarks,
            lyrics = previous.lyrics.takeIf { previous.current?.mediaId == player.currentMediaItem?.mediaId },
            currentLyricIndex = previous.lyrics.takeIf {
                previous.current?.mediaId == player.currentMediaItem?.mediaId
            }?.findActiveLineIndex(player.currentPosition) ?: -1,
            abRepeatStartMillis = previous.abRepeatStartMillis,
            abRepeatEndMillis = previous.abRepeatEndMillis,
            videoCrop = previous.videoCrop,
            videoColour = previous.videoColour,
        )
        val id = player.currentMediaItem?.mediaId
        if (id != bookmarkMediaId) {
            clearAbRepeat()
            bookmarkMediaId = id
            bookmarkJob?.cancel()
            if (id == null) {
                mutableState.value = state.value.copy(bookmarks = emptyList())
            } else {
                bookmarkJob = viewModelScope.launch {
                    organization.observeBookmarks(MediaId(id)).collect { bookmarks ->
                        if (state.value.current?.mediaId == id) {
                            mutableState.value = state.value.copy(bookmarks = bookmarks)
                        }
                    }
                }
            }
        }
        if (id != null && id != loadedFavoriteId) {
            loadedFavoriteId = id
            viewModelScope.launch {
                mediaRepository.media(listOf(MediaId(id))).getOrNull()?.firstOrNull()?.let { media ->
                    if (state.value.current?.mediaId == id) {
                        mutableState.value = state.value.copy(isFavorite = media.isFavorite)
                    }
                }
            }
        }
        val currentId = player.currentMediaItem?.mediaId
        if (currentId != currentMediaId) {
            currentMediaId = currentId
            seek.reset()
        }
        reportSeekPosition(player, player.currentPosition.coerceAtLeast(0))
        if (id != lyricMediaId) {
            lyricMediaId = id
            val uri = player.currentMediaItem?.localConfiguration?.uri
            if (id != null && uri != null) viewModelScope.launch {
                lyricsRepository.autoDetect(uri)?.let { detected ->
                    if (state.value.current?.mediaId == id && state.value.lyrics == null) {
                        mutableState.value = state.value.copy(lyrics = detected)
                    }
                }
            }
        }
        if (id != null && id != detectedSubtitleMediaId) {
            detectedSubtitleMediaId = id
            val uri = player.currentMediaItem?.localConfiguration?.uri?.toString() ?: return
            val title = player.currentMediaItem?.mediaMetadata?.title?.toString() ?: id
            viewModelScope.launch {
                val candidates = subtitles.matching(
                    dev.vimivo.core.model.MediaItem(
                        id = MediaId(id),
                        uri = uri,
                        title = title,
                        kind = dev.vimivo.core.model.MediaKind.VIDEO,
                    ),
                )
                if (state.value.current?.mediaId == id) {
                    mutableState.value = state.value.copy(externalSubtitleCandidates = candidates)
                }
            }
        }
    }

    private fun reportTrackResult(result: Result<Unit>) {
        mutableState.value = state.value.copy(trackErrorMessage = result.exceptionOrNull()?.message)
    }

    private fun diagnosticsCapabilities(engine: EngineId): EngineCapabilities = when (engine) {
        EngineId.MEDIA3 -> Media3PlayerEngine.CAPABILITIES
        EngineId.MPV -> LibmpvPlayerEngine.CAPABILITIES
    }

    override fun onCleared() {
        player?.removeListener(listener)
        bookmarkJob?.cancel()
    }

    private companion object {
        const val MIN_AB_REPEAT_MILLIS = 1_000L
    }
}

private const val POSITION_TICK_MILLIS = 250L
