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
    private var cueJob: Job? = null
    private var cueIndex: Pair<String, LongArray>? = null
    private var currentMediaId: String? = null
    private var bookmarkJob: Job? = null

    val seek = SeekController(
        sink = { positionMillis, exact ->
            val p = player ?: return@SeekController
            diagnostics.seekTo(positionMillis, exact).getOrElse { p.seekTo(positionMillis) }
        },
    )
    val state: StateFlow<PlaybackUiState> = mutableState.asStateFlow()
    // Position is collected by the visible scrubber only. Preserve track, lyric and command changes.
    val controls = state.map { it.copy(positionMillis = 0, bufferedPositionMillis = 0) }.distinctUntilChanged()
    val sleepTimerState = sleepTimer.state
    val audioEnhancementState = diagnostics.audio
    private val multiQueue = dev.vimivo.playback.MultiQueueManager()
    val multiQueueState = multiQueue.state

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
                    mutableState.update { state ->
                        val activeLyric = state.lyrics?.findActiveLineIndex(position) ?: -1
                        state.copy(
                            positionMillis = position,
                            bufferedPositionMillis = current.bufferedPosition.coerceAtLeast(0),
                            currentLyricIndex = activeLyric,
                        )
                    }
                    reportSeekPosition(current, position)
                }
            }
        }
        viewModelScope.launch {
            diagnostics.state.collect { engineState ->
                val mediaUriKey = engineState.media?.uri ?: currentMediaId
                mutableState.value = mutableState.value.copy(
                    engine = engineState.engine,
                    capabilities = engineState.engine?.let { engine ->
                        if (engineState.media == null) null else diagnostics.activeCapabilities() ?: diagnosticsCapabilities(engine)
                    },
                    audioTracks = engineState.audioTracks,
                    videoTracks = engineState.videoTracks,
                    subtitleTracks = engineState.subtitleTracks,
                    decoderMode = resolveDecoderMode(engineState.engine, mediaUriKey),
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
        val currentItem = state.value.current ?: return
        val mediaUri = currentItem.localConfiguration?.uri?.toString() ?: currentItem.mediaId
        dev.vimivo.playback.InMemoryDecoderPreferenceStore.shared.setDecoderForMedia(mediaUri, mode)
        mutableState.update { it.copy(decoderMode = mode) }
        val currentPos = state.value.positionMillis
        val wasPlaying = state.value.isPlaying
        viewModelScope.launch {
            diagnostics.reopenCurrent(currentPos, wasPlaying).onFailure {
                val p = player ?: return@onFailure
                p.seekTo(currentPos)
                if (wasPlaying) p.play()
            }
        }
    }

    fun setDeinterlaceMode(mode: dev.vimivo.playback.DeinterlaceMode) =
        reportTrackResult(diagnostics.setDeinterlaceMode(mode))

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

    fun switchQueueLane(targetLane: dev.vimivo.playback.QueueLane) {
        val currentSnapshot = buildQueueSnapshot()
        val restored = multiQueue.switchLane(targetLane, currentSnapshot) ?: return
        applyQueueSnapshot(restored)
    }

    fun saveQueueSnapshot(name: String) {
        val snapshot = buildQueueSnapshot() ?: return
        val lane = currentQueueLane()
        multiQueue.saveNamedSnapshot(
            name = name.ifBlank { "Queue ${System.currentTimeMillis() % 1000}" },
            snapshot = snapshot,
            lane = lane,
            nowEpochMillis = System.currentTimeMillis(),
        )
    }

    fun restoreQueueSnapshot(id: String) {
        val entry = multiQueue.findNamedSnapshot(id) ?: return
        multiQueue.recordActiveSnapshot(currentQueueLane(), buildQueueSnapshot())
        multiQueue.recordActiveSnapshot(entry.lane, entry.snapshot)
        applyQueueSnapshot(entry.snapshot)
    }

    fun deleteQueueSnapshot(id: String) = multiQueue.deleteNamedSnapshot(id)

    private fun currentQueueLane(): dev.vimivo.playback.QueueLane {
        val current = state.value.current ?: state.value.queue.firstOrNull()
        val isVideo = current?.localConfiguration?.mimeType?.startsWith("video/") == true
        return if (isVideo) dev.vimivo.playback.QueueLane.VIDEO else dev.vimivo.playback.QueueLane.MUSIC
    }

    private fun buildQueueSnapshot(): dev.vimivo.playback.PlaybackQueueSnapshot? {
        val s = state.value
        if (s.queue.isEmpty()) return null
        val items = s.queue.mapIndexed { idx, media3 ->
            dev.vimivo.playback.QueueItem(
                queueId = (idx + 1).toLong(),
                media = dev.vimivo.core.model.MediaItem(
                    id = MediaId(media3.mediaId),
                    uri = media3.localConfiguration?.uri?.toString().orEmpty(),
                    title = media3.mediaMetadata.title?.toString() ?: media3.mediaId,
                    kind = if (media3.localConfiguration?.mimeType?.startsWith("video/") == true) {
                        dev.vimivo.core.model.MediaKind.VIDEO
                    } else {
                        dev.vimivo.core.model.MediaKind.AUDIO
                    },
                    artist = media3.mediaMetadata.artist?.toString(),
                    album = media3.mediaMetadata.albumTitle?.toString(),
                    artworkUri = media3.mediaMetadata.artworkUri?.toString(),
                    durationMillis = media3.mediaMetadata.durationMs,
                ),
            )
        }
        val currentId = items.getOrNull(s.currentIndex)?.queueId ?: items.firstOrNull()?.queueId
        val repeat = when (s.repeatMode) {
            Player.REPEAT_MODE_ONE -> dev.vimivo.playback.QueueRepeatMode.ONE
            Player.REPEAT_MODE_ALL -> dev.vimivo.playback.QueueRepeatMode.ALL
            else -> dev.vimivo.playback.QueueRepeatMode.OFF
        }
        return dev.vimivo.playback.PlaybackQueueSnapshot(
            sourceItems = items,
            playbackItems = items,
            currentQueueId = currentId,
            shuffleEnabled = s.shuffleEnabled,
            repeatMode = repeat,
        )
    }

    private fun applyQueueSnapshot(snapshot: dev.vimivo.playback.PlaybackQueueSnapshot) {
        val p = player ?: return
        if (snapshot.playbackItems.isEmpty()) return
        val startIndex = snapshot.playbackItems
            .indexOfFirst { it.queueId == snapshot.currentQueueId }
            .coerceAtLeast(0)
        p.setMediaItems(snapshot.playbackItems.map { it.media.toMedia3() }, startIndex, 0L)
        p.shuffleModeEnabled = snapshot.shuffleEnabled
        p.repeatMode = when (snapshot.repeatMode) {
            dev.vimivo.playback.QueueRepeatMode.ONE -> Player.REPEAT_MODE_ONE
            dev.vimivo.playback.QueueRepeatMode.ALL -> Player.REPEAT_MODE_ALL
            dev.vimivo.playback.QueueRepeatMode.OFF -> Player.REPEAT_MODE_OFF
        }
        p.prepare()
        p.play()
    }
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
    internal val audioLevels get() = diagnostics.meter.levels

    fun setVideoEnabled(enabled: Boolean) = reportTrackResult(diagnostics.setVideoEnabled(enabled))
    fun setSubtitleDelay(delayMillis: Long) = reportTrackResult(diagnostics.setSubtitleDelay(delayMillis))
    fun setAudioDelay(delayMillis: Long) = reportTrackResult(diagnostics.setAudioDelay(delayMillis))
    fun loadExternalSubtitle(uri: android.net.Uri) {
        val mediaId = currentMediaId ?: return
        viewModelScope.launch {
            subtitles.inspect(uri).fold(
                onSuccess = { subtitle ->
                    if (currentMediaId != mediaId) return@launch
                    cueIndex = null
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
    fun jumpCaption(forward: Boolean, delayMillis: Long) {
        if (state.value.engine == EngineId.MPV) {
            cueJob?.cancel()
            reportTrackResult(diagnostics.jumpSubtitle(forward))
            return
        }
        val source = state.value.indexableCaption() ?: return
        val mediaId = currentMediaId ?: return
        cueJob?.cancel()
        cueJob = viewModelScope.launch {
            val starts = try {
                cueIndex?.takeIf { it.first == source.uri }?.second
                    ?: subtitles.cueStarts(source).also { cueIndex = source.uri to it }
            } catch (error: java.io.IOException) {
                reportTrackResult(Result.failure(error))
                return@launch
            } catch (error: SecurityException) {
                reportTrackResult(Result.failure(error))
                return@launch
            }
            if (currentMediaId != mediaId || state.value.indexableCaption() != source) return@launch
            val position = seek.current.overrideMillis ?: player?.currentPosition ?: return@launch
            val target = captionTarget(starts, position, delayMillis, forward)
            if (target == null || target > state.value.durationMillis) {
                mutableState.value = state.value.copy(trackErrorMessage = "No further subtitle in this direction")
            } else {
                clearTrackError()
                seekTo(target)
            }
        }
    }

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
        val position = seek.current.overrideMillis ?: state.value.positionMillis
        val bookmark = Bookmark(
            id = UUID.randomUUID().toString(),
            mediaId = MediaId(id),
            name = name,
            positionMillis = position,
            createdAtEpochMillis = System.currentTimeMillis(),
        )
        if (id.startsWith("external:")) {
            // A temporary ACTION_VIEW grant does not create a library row.
            mutableState.value = state.value.copy(bookmarks = state.value.bookmarks + bookmark)
            return
        }
        viewModelScope.launch {
            organization.saveBookmark(bookmark)
                .onFailure { error -> mutableState.value = state.value.copy(errorMessage = error.message) }
        }
    }

    fun renameBookmark(bookmark: Bookmark, name: String) = viewModelScope.launch {
        if (bookmark.mediaId.value.startsWith("external:")) {
            mutableState.value = state.value.copy(bookmarks = state.value.bookmarks.map {
                if (it.id == bookmark.id) it.copy(name = name.trim().ifEmpty { it.name }) else it
            })
            return@launch
        }
        organization.renameBookmark(bookmark.id, name)
            .onFailure { error -> mutableState.value = state.value.copy(errorMessage = error.message) }
    }

    fun deleteBookmark(bookmark: Bookmark) = viewModelScope.launch {
        if (bookmark.mediaId.value.startsWith("external:")) {
            mutableState.value = state.value.copy(bookmarks = state.value.bookmarks.filterNot { it.id == bookmark.id })
            return@launch
        }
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
        if (queue.isNotEmpty() && previous.queue.isNotEmpty()) {
            val prevVideo = previous.current?.localConfiguration?.mimeType?.startsWith("video/") == true
            val nowVideo = current?.localConfiguration?.mimeType?.startsWith("video/") == true
            if (prevVideo != nowVideo) {
                val prevLane = if (prevVideo) dev.vimivo.playback.QueueLane.VIDEO else dev.vimivo.playback.QueueLane.MUSIC
                val nextLane = if (nowVideo) dev.vimivo.playback.QueueLane.VIDEO else dev.vimivo.playback.QueueLane.MUSIC
                multiQueue.recordActiveSnapshot(prevLane, buildQueueSnapshot())
                multiQueue.recordActiveSnapshot(nextLane, null)
            }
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
            externalSubtitleCandidates = previous.externalSubtitleCandidates.takeIf { previous.current?.mediaId == current?.mediaId }.orEmpty(),
            trackErrorMessage = previous.trackErrorMessage,
            snapshotMessage = previous.snapshotMessage,
            bookmarks = previous.bookmarks.takeIf { previous.current?.mediaId == current?.mediaId }.orEmpty(),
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
            if (id == null || id.startsWith("external:")) {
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
            cueJob?.cancel()
            cueIndex = null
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
                    mutableState.value = state.value.copy(externalSubtitleCandidates = (state.value.externalSubtitleCandidates + candidates).distinctBy(ExternalSubtitle::uri))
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


internal fun PlaybackUiState.canJumpCaption() =
    if (engine == EngineId.MPV) subtitleTracks.any { it.isSelected } else indexableCaption() != null

internal fun PlaybackUiState.indexableCaption(): ExternalSubtitle? {
    val selected = subtitleTracks.singleOrNull { it.isSelected } ?: return null
    return externalSubtitleCandidates.singleOrNull { it.label == selected.label }
        ?.takeIf { it.mimeType == AndroidSubtitleRepository.MIME_SRT || it.mimeType == AndroidSubtitleRepository.MIME_WEBVTT }
}

internal fun captionTarget(starts: LongArray, position: Long, delay: Long, forward: Boolean): Long? {
    val time = position - delay
    // Skip the currently displayed line when moving backwards, including duplicate timestamps.
    val current = starts.lastOrNull { it <= time }
    val start = if (forward) starts.firstOrNull { it > time }
        else current?.let { active -> starts.lastOrNull { it < active } }
    return start?.let { (it + delay).coerceAtLeast(0) }
}
