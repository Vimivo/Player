package dev.vimivo.desktop.player

import dev.vimivo.core.lyrics.LrcLyricsParser
import dev.vimivo.core.lyrics.LyricsDocument
import dev.vimivo.core.lyrics.LyricsSidecar
import dev.vimivo.core.model.Bookmark
import dev.vimivo.core.model.MediaId
import dev.vimivo.core.model.MediaItem
import dev.vimivo.core.model.MediaKind
import dev.vimivo.core.streaming.StreamValidationResult
import dev.vimivo.core.streaming.StreamValidator
import dev.vimivo.desktop.diagnostics.AlwaysOnTopSmoke
import dev.vimivo.desktop.diagnostics.DesktopSmokeResult
import dev.vimivo.desktop.diagnostics.DesktopSmokeTest
import dev.vimivo.desktop.diagnostics.DesktopTransitionSmoke
import dev.vimivo.desktop.diagnostics.SmokeWindowChecks
import dev.vimivo.desktop.diagnostics.SnapshotSubtitleSmoke
import dev.vimivo.desktop.diagnostics.StartupTrace
import dev.vimivo.desktop.diagnostics.VideoPixelSample
import dev.vimivo.desktop.integration.mpris.MprisService
import dev.vimivo.desktop.library.DesktopPlaybackStore
import dev.vimivo.desktop.library.DesktopRecentMediaRepository
import dev.vimivo.desktop.platform.DesktopDirectories
import dev.vimivo.desktop.player.ui.DesktopToolbarConfig
import dev.vimivo.desktop.playback.DesktopFullscreenControl
import dev.vimivo.desktop.playback.DesktopPlayerCommandExecutor
import dev.vimivo.desktop.playback.MpvPlayerEngine
import dev.vimivo.desktop.playback.MpvSubtitleFiles
import dev.vimivo.desktop.playback.SnapshotPlan
import dev.vimivo.playback.PlaybackQueueController
import dev.vimivo.playback.PlaybackStatus
import dev.vimivo.playback.RecentMediaEntry
import dev.vimivo.playback.SeekController
import dev.vimivo.playback.SnapshotFormat
import dev.vimivo.playback.SnapshotOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URI

/**
 * Owns the desktop player: playback, queue, launch handling, HUD feedback and OS media-control updates.
 * The UI renders [state] and sends [PlayerIntent]s; it never drives the engine or queue for these actions.
 */
@Suppress("LargeClass")
internal class PlayerViewModel(
    private val engine: MpvPlayerEngine,
    private val queue: PlaybackQueueController,
    private val store: DesktopPlaybackStore,
    private val recentMedia: DesktopRecentMediaRepository,
    private val scope: CoroutineScope,
    private val preferences: dev.vimivo.desktop.platform.DesktopPreferences,
) : AutoCloseable {
    private val local = MutableStateFlow(
        LocalState(
            toolbarConfig = preferences.loadToolbar(),
            videoQuality = preferences.loadVideoQuality(),
            hotkeyPreset = preferences.loadHotkeyPreset(),
            language = preferences.loadLanguage(),
        ),
    )

    private data class SeekRequest(val session: Long, val position: Long, val exact: Boolean)

    /** Coalesced async seek queue so mouse drags never block the Compose/AWT UI thread. */
    private val seekRequests = kotlinx.coroutines.channels.Channel<SeekRequest>(
        kotlinx.coroutines.channels.Channel.CONFLATED,
    )

    init {
        // The renderer starts at its defaults; bring it to the choices saved last time.
        engine.applyVideoQuality(local.value.videoQuality)
        dev.vimivo.desktop.playback.DesktopPlayerShortcuts.preset = local.value.hotkeyPreset
        dev.vimivo.desktop.playback.DesktopPlayerShortcuts.setCustomOverrides(preferences.loadCustomHotkeys())
        scope.launch(Dispatchers.IO) {
            for ((session, positionMillis, exact) in seekRequests) {
                if (session == engine.state.value.sessionId) engine.seekTo(positionMillis, exact)
            }
        }
    }
    private var mediaControls: MprisService? = null
    private val multiQueue = dev.vimivo.playback.MultiQueueManager()
    internal val multiQueueState = multiQueue.state

    fun switchQueueLane(targetLane: dev.vimivo.playback.QueueLane) {
        scope.launch {
            val currentSnap = queue.snapshot()
            val restored = multiQueue.switchLane(targetLane, currentSnap) ?: return@launch
            queue.restore(restored)
            val idx = restored.playbackItems.indexOfFirst { it.queueId == restored.currentQueueId }.coerceAtLeast(0)
            queue.playAt(idx)
        }
    }

    fun saveQueueSnapshot(name: String) {
        scope.launch {
            val snap = queue.snapshot()
            val lane = snap.playbackItems.firstOrNull()?.media?.kind?.let(dev.vimivo.playback.QueueLane::forKind)
                ?: multiQueue.state.value.activeLane
            multiQueue.saveNamedSnapshot(name, snap, lane, System.currentTimeMillis())
        }
    }

    fun restoreQueueSnapshot(id: String) {
        scope.launch {
            val entry = multiQueue.findNamedSnapshot(id) ?: return@launch
            val currentSnap = queue.snapshot()
            val currentLane = currentSnap.playbackItems.firstOrNull()?.media?.kind?.let(dev.vimivo.playback.QueueLane::forKind)
                ?: multiQueue.state.value.activeLane
            multiQueue.recordActiveSnapshot(currentLane, currentSnap)
            multiQueue.recordActiveSnapshot(entry.lane, entry.snapshot)
            queue.restore(entry.snapshot)
            val idx = entry.snapshot.playbackItems.indexOfFirst { it.queueId == entry.snapshot.currentQueueId }.coerceAtLeast(0)
            queue.playAt(idx)
        }
    }

    fun deleteQueueSnapshot(id: String) = multiQueue.deleteNamedSnapshot(id)

    /** The one seek path: the timeline, keyboard shortcuts, the wheel and chapter jumps all go through it. */
    internal val seek: SeekController = SeekController(
        sink = { positionMillis, exact -> seekRequests.trySend(SeekRequest(engine.state.value.sessionId, positionMillis, exact)) }
    )

    internal val commands = DesktopPlayerCommandExecutor(
        engine = engine,
        togglePlayback = { scope.launch { togglePlayback() } },
        seekBy = { delta -> seek.seekBy(delta, engine.state.value.positionMillis, monotonicMillis()) },
        toggleShuffle = queue::toggleShuffle,
        cycleRepeat = queue::cycleRepeat,
        snapshots = SnapshotPlan(options = { local.value.snapshot }) { target, options, session, done ->
            scope.launch(Dispatchers.IO) {
                val directory = runCatching { target.parentFile?.mkdirs() }
                val error = directory.exceptionOrNull()
                done(if (error != null) Result.failure(error) else engine.captureSnapshot(target.path, options, session))
            }
        },
        fullscreen = object : DesktopFullscreenControl {
            override fun toggle() = local.update { it.copy(fullscreen = !it.fullscreen) }
            override fun exit(): Boolean = local.value.fullscreen.also { wasFullscreen ->
                if (wasFullscreen) local.update { it.copy(fullscreen = false) }
            }
        },
    )

    val state: StateFlow<PlayerState> = combine(
        engine.state,
        queue.state,
        commands.status,
        commands.mediaInfoVisible,
        local,
    ) { playback, queueState, hud, mediaInfo, localState ->
        PlayerState(
            playback = playback,
            queue = queueState,
            hud = hud,
            fullscreen = localState.fullscreen,
            mediaInfoVisible = mediaInfo,
            lyrics = localState.lyrics,
            maxVolume = engine.capabilities.maxVolume,
            presentation = localState.presentation,
            libraryRequest = localState.libraryRequest,
            bookmarks = localState.bookmarks,
            loadingTitle = localState.loadingTitle,
            resumePrompt = localState.resumePrompt,
            focusRequest = localState.focusRequest,
            openMode = localState.openMode,
            folderSiblings = localState.folderSiblings,
            panel = localState.panel,
            showRemainingTime = localState.showRemainingTime,
            controllerOffset = localState.controllerOffset,
            alwaysOnTop = localState.alwaysOnTop,
            wallpaperMode = localState.wallpaperMode,
            autoHideControls = localState.autoHideControls,
            snapshot = localState.snapshot,
            miniPlayer = localState.miniPlayer,
            pipMode = localState.pipMode,
            audioOnlyMode = localState.audioOnlyMode,
            videoRotation = localState.videoRotation,
            videoQuality = localState.videoQuality,
            hotkeyPreset = localState.hotkeyPreset,
            language = localState.language,
            commandPaletteVisible = localState.commandPaletteVisible,
            wifiSharingVisible = localState.wifiSharingVisible,
            transcodeVisible = localState.transcodeVisible,
            radioPodcastVisible = localState.radioPodcastVisible,
            webRemoteVisible = localState.webRemoteVisible,
            scriptsVisible = localState.scriptsVisible,
            isRecording = localState.isRecording,
            captureDeviceVisible = localState.captureDeviceVisible,
            networkShareVisible = localState.networkShareVisible,
            castingVisible = localState.castingVisible,
            toolbarCustomizeVisible = localState.toolbarCustomizeVisible,
            toolbarConfig = localState.toolbarConfig,
            audioPassthrough = localState.audioPassthrough,
            sleepTimerVisible = localState.sleepTimerVisible,
            statsHudVisible = localState.statsHudVisible,
            dialogueClarity = localState.dialogueClarity,
            jumpToTimeVisible = localState.jumpToTimeVisible,
        )
    }.stateIn(scope, SharingStarted.Eagerly, PlayerState(maxVolume = engine.capabilities.maxVolume))

    // Keep high-frequency clock updates in the transport, away from native menus and window chrome.
    val windowState: Flow<PlayerState> = state.distinctUntilChanged { old, new ->
        old.copy(
            playback = old.playback.copy(
                positionMillis = new.playback.positionMillis,
                bufferedPositionMillis = new.playback.bufferedPositionMillis,
            ),
        ) == new
    }

    /**
     * Starts background observers, opens the files the app was launched with, then follows files the OS
     * hands over later ([externalFiles]: Finder/"Open with", drag and drop, the Open menu).
     */
    fun start(launch: LaunchArguments, externalFiles: Flow<List<File>>) {
        LaunchPlanner.initialPresentation(launch.files)?.let { presentation ->
            // The player window shows in the first frame; the plan and resume position follow.
            val title = launch.files.first().nameWithoutExtension
            local.update { it.copy(presentation = presentation, loadingTitle = title) }
        }
        scope.launch {
            StartupTrace.mark("startRunning")
            loadPreferences()
            StartupTrace.mark("preferences")
            // Restore first so explicitly opened files replace, rather than race with, the saved paused queue.
            store.restoredQueue()?.let { snapshot -> runCatching { queue.restore(snapshot) } }
            StartupTrace.mark("restoredQueue")
            launch {
                queue.state.drop(1).collect { q ->
                    val snap = queue.snapshot()
                    store.saveQueue(snap)
                    val lane = q.currentMedia?.kind?.let(dev.vimivo.playback.QueueLane::forKind)
                        ?: q.items.firstOrNull()?.media?.kind?.let(dev.vimivo.playback.QueueLane::forKind)
                    if (lane != null) multiQueue.recordActiveSnapshot(lane, snap)
                }
            }
            if (launch.files.isNotEmpty()) {
                if (launch.audioOnly) local.update { it.copy(audioOnlyMode = true) }
                openFiles(
                    PlayerIntent.OpenFiles(
                        files = launch.files,
                        startPositionMillis = launch.startPositionMillis,
                        fullscreen = launch.fullscreen,
                        fromRunningInstance = launch.enqueue,
                    ),
                )
                launch.volume?.let { commands.setVolumeLevel(it) }
                launch.speed?.let { engine.setPlaybackSpeed(it) }
                launch.subtitleFile?.let(dev.vimivo.desktop.playback.MpvSubtitleFiles::forFile)?.let(engine::addExternalSubtitle)
                launch.audioTrack?.let { engine.selectAudioTrack(it) }
                if (launch.loop) queue.setRepeatMode(dev.vimivo.playback.QueueRepeatMode.ONE)
                if (launch.audioOnly) engine.setVideoEnabled(false)
            }
            externalFiles.collect { files -> openFiles(PlayerIntent.OpenFiles(files, fromRunningInstance = true)) }
        }
        scope.launch { clearLoadingOnceMediaPlays() }
        scope.launch { followMediaKind() }
        scope.launch { trackBookmarks() }
        scope.launch { queue.skipped.collect { commands.report(HudMessage.Skipped(it.fileName ?: it.title)) } }
        scope.launch { store.observePlayback(engine.state) }
        scope.launch { recordRecentMedia() }
        scope.launch { loadLyricsForCurrentMedia() }
        scope.launch { followSeeks() }
        scope.launch {
            seek.state.collectLatest { state ->
                if (state.pendingMillis != null) {
                    delay(SeekController.CONFIRM_TIMEOUT_MILLIS)
                    seek.expirePending(state.seeksIssued, monotonicMillis())
                }
            }
        }
        scope.launch(Dispatchers.IO) { deleteLegacyWaveformCache() }
        scope.launch { clearHudAfterDelay() }
    }

    /** OS media controls (Now Playing, SMTC, MPRIS) follow playback once attached. */
    internal fun attachMediaControls(service: MprisService) {
        mediaControls = service
        scope.launch { engine.state.collect(service::updatePlayback) }
        scope.launch { queue.state.collect(service::updateQueue) }
    }

    fun seekBy(deltaMillis: Long) {
        seek.seekBy(deltaMillis, engine.state.value.positionMillis, monotonicMillis())
    }

    fun adjustVolume(delta: Float) {
        commands.setVolumeLevel(engine.state.value.volume + delta)
    }

    fun dispatch(intent: PlayerIntent) {
        when (intent) {
            is PlayerIntent.Command -> commands.execute(intent.command)
            PlayerIntent.TogglePlayback -> scope.launch { togglePlayback() }
            PlayerIntent.Next -> scope.launch { queue.next() }
            PlayerIntent.Previous -> scope.launch { queue.previous() }
            PlayerIntent.Stop -> engine.stop()
            is PlayerIntent.Seek -> seek.seekTo(intent.positionMillis, monotonicMillis())
            is PlayerIntent.SetAbRepeat -> commands.perform("Repeat region") { engine.setABRepeat(intent.range) }
            is PlayerIntent.SetVolume -> commands.setVolumeLevel(intent.volume)
            is PlayerIntent.SetSpeed -> engine.setPlaybackSpeed(intent.speed)
            else -> dispatchNavigation(intent)
        }
    }

    /** Opening media, presentation, prompts and launch preferences. */
    private fun dispatchNavigation(intent: PlayerIntent) {
        when (intent) {
            is PlayerIntent.OpenFiles -> scope.launch { openFiles(intent) }
            is PlayerIntent.OpenLink -> scope.launch { openLink(intent.text) }
            is PlayerIntent.PlayLibraryItem -> scope.launch { playFrom(listOf(intent.media), 0, null) }
            is PlayerIntent.PlayFrom -> scope.launch { playFrom(intent.items, intent.index, intent.label) }
            is PlayerIntent.SetFullscreen -> local.update { it.copy(fullscreen = intent.enabled) }
            PlayerIntent.DismissMediaInfo -> commands.dismissMediaInfo()
            PlayerIntent.StartOver -> {
                engine.seekTo(0)
                local.update { it.copy(resumePrompt = null) }
            }
            PlayerIntent.DismissResume -> local.update { it.copy(resumePrompt = null) }
            PlayerIntent.ShowLibrary -> local.update { it.copy(libraryRequest = it.libraryRequest + 1) }
            PlayerIntent.ClosePlayer -> {
                // The player window hides; its video surface stays alive for the next video (see PlayerWindow).
                engine.stop()
                local.update {
                    it.copy(
                        presentation = PlayerPresentation.LIBRARY,
                        fullscreen = false,
                        loadingTitle = null,
                        loadingUri = null
                    )
                }
            }
            is PlayerIntent.SetOpenMode -> {
                local.update { it.copy(openMode = intent.mode) }
                scope.launch { store.setUiSetting(OPEN_MODE_KEY, intent.mode.name) }
            }
            is PlayerIntent.SetFolderSiblings -> {
                local.update { it.copy(folderSiblings = intent.enabled) }
                scope.launch { store.setUiSetting(FOLDER_SIBLINGS_KEY, intent.enabled.toString()) }
            }
            else -> dispatchPlayerUi(intent)
        }
    }

    /** Side panel, time display and fullscreen controller position; the last two are remembered. */
    @Suppress("CyclomaticComplexMethod")
    private fun dispatchPlayerUi(intent: PlayerIntent) {
        when (intent) {
            is PlayerIntent.ShowPanel -> local.update { it.copy(panel = intent.panel) }
            PlayerIntent.ToggleAlwaysOnTop -> local.update { it.copy(alwaysOnTop = !it.alwaysOnTop, wallpaperMode = if (!it.alwaysOnTop) false else it.wallpaperMode) }
            PlayerIntent.ToggleWallpaperMode -> local.update { it.copy(wallpaperMode = !it.wallpaperMode, alwaysOnTop = if (!it.wallpaperMode) false else it.alwaysOnTop) }
            is PlayerIntent.SetSnapshotOptions -> {
                local.update { it.copy(snapshot = intent.options) }
                scope.launch {
                    store.setUiSetting(SNAPSHOT_FORMAT_KEY, intent.options.format.name)
                    store.setUiSetting(SNAPSHOT_SUBTITLES_KEY, intent.options.includeSubtitles.toString())
                    store.setUiSetting(SNAPSHOT_FOLDER_KEY, intent.options.folder.orEmpty())
                }
            }
            PlayerIntent.ToggleAutoHideControls -> {
                val enabled = !local.value.autoHideControls
                local.update { it.copy(autoHideControls = enabled) }
                scope.launch { store.setUiSetting(AUTO_HIDE_CONTROLS_KEY, enabled.toString()) }
            }
            PlayerIntent.ToggleRemainingTime -> {
                val remaining = !local.value.showRemainingTime
                local.update { it.copy(showRemainingTime = remaining) }
                scope.launch { store.setUiSetting(REMAINING_TIME_KEY, remaining.toString()) }
            }
            is PlayerIntent.MoveController -> {
                local.update { it.copy(controllerOffset = intent.offset) }
                scope.launch { store.setUiSetting(CONTROLLER_OFFSET_KEY, "${intent.offset.x},${intent.offset.y}") }
            }
            PlayerIntent.ToggleMiniPlayer -> local.update {
                val next = !it.miniPlayer
                it.copy(miniPlayer = next, pipMode = false)
            }
            PlayerIntent.TogglePipMode -> local.update {
                val next = !it.pipMode
                it.copy(pipMode = next, miniPlayer = false)
            }
            PlayerIntent.ToggleAudioOnlyMode -> {
                val next = !local.value.audioOnlyMode
                local.update { it.copy(audioOnlyMode = next) }
                engine.selectVideoTrack(if (next) null else engine.state.value.videoTracks.firstOrNull()?.id)
            }
            is PlayerIntent.SetVideoQuality -> {
                local.update { it.copy(videoQuality = intent.settings) }
                engine.applyVideoQuality(intent.settings)
                preferences.saveVideoQuality(intent.settings)
            }
            is PlayerIntent.ShowHud -> commands.report(intent.message)
            is PlayerIntent.SetLanguage -> {
                local.update { it.copy(language = intent.code) }
                preferences.saveLanguage(intent.code)
            }
            is PlayerIntent.SetHotkeyPreset -> {
                dev.vimivo.desktop.playback.DesktopPlayerShortcuts.preset = intent.preset
                local.update { it.copy(hotkeyPreset = intent.preset) }
                preferences.saveHotkeyPreset(intent.preset)
            }
            PlayerIntent.RotateVideo -> {
                val next = local.value.videoRotation.next()
                local.update { it.copy(videoRotation = next) }
                engine.setVideoRotation(next)
            }
            PlayerIntent.ToggleCommandPalette -> local.update { it.copy(commandPaletteVisible = !it.commandPaletteVisible) }
            PlayerIntent.ToggleWifiSharing -> local.update { it.copy(wifiSharingVisible = !it.wifiSharingVisible) }
            PlayerIntent.ToggleTranscodeDialog -> local.update { it.copy(transcodeVisible = !it.transcodeVisible) }
            PlayerIntent.ToggleRadioPodcast -> local.update { it.copy(radioPodcastVisible = !it.radioPodcastVisible) }
            PlayerIntent.ToggleWebRemote -> local.update { it.copy(webRemoteVisible = !it.webRemoteVisible) }
            PlayerIntent.ToggleScripts -> local.update { it.copy(scriptsVisible = !it.scriptsVisible) }
            PlayerIntent.ToggleRecording -> {
                val next = engine.toggleStreamRecording().getOrDefault(!local.value.isRecording)
                local.update { it.copy(isRecording = next) }
            }
            PlayerIntent.ToggleCaptureDevice -> local.update { it.copy(captureDeviceVisible = !it.captureDeviceVisible) }
            PlayerIntent.ToggleNetworkShare -> local.update { it.copy(networkShareVisible = !it.networkShareVisible) }
            PlayerIntent.ToggleCasting -> local.update { it.copy(castingVisible = !it.castingVisible) }
            PlayerIntent.ToggleToolbarCustomize -> local.update { it.copy(toolbarCustomizeVisible = !it.toolbarCustomizeVisible) }
            is PlayerIntent.SetToolbarConfig -> {
                local.update { it.copy(toolbarConfig = intent.config) }
                preferences.saveToolbar(intent.config)
            }
            PlayerIntent.ToggleAudioPassthrough -> {
                val next = !local.value.audioPassthrough
                engine.setAudioPassthrough(next)
                local.update { it.copy(audioPassthrough = next) }
            }
            PlayerIntent.ToggleSleepTimer -> local.update { it.copy(sleepTimerVisible = !it.sleepTimerVisible) }
            PlayerIntent.ToggleStatsHud -> local.update { it.copy(statsHudVisible = !it.statsHudVisible) }
            PlayerIntent.ToggleDialogueClarity -> {
                val next = !local.value.dialogueClarity
                val current = engine.audioEnhancementState.value.settings
                engine.applyAudioEnhancements(current.copy(dialogueClarityEnabled = next))
                local.update { it.copy(dialogueClarity = next) }
            }
            PlayerIntent.SkipIntro -> {
                val playback = engine.state.value
                dispatch(PlayerIntent.Seek(dev.vimivo.playback.IntroSkip.target(playback.positionMillis, engine.getChapters(), playback.durationMillis)))
            }
            PlayerIntent.ToggleJumpToTime -> local.update { it.copy(jumpToTimeVisible = !it.jumpToTimeVisible) }
            else -> dispatchBookmark(intent)
        }
    }

    private fun dispatchBookmark(intent: PlayerIntent) {
        when (intent) {
            is PlayerIntent.AddBookmark -> engine.state.value.media?.let { media ->
                scope.launch { store.addBookmark(media.id, engine.state.value.positionMillis, intent.label) }
            }
            is PlayerIntent.RenameBookmark -> scope.launch { store.renameBookmark(intent.id, intent.label) }
            is PlayerIntent.DeleteBookmark -> scope.launch { store.deleteBookmark(intent.id) }
            else -> Unit
        }
    }

    /** Pauses active playback, resumes loaded media, or opens a restored queue entry only after a user action. */
    suspend fun togglePlayback() {
        val playback = engine.state.value
        when {
            playback.status == PlaybackStatus.Playing -> engine.pause()
            playback.media != null -> engine.play()
            else -> queue.state.value.currentMedia?.let { media ->
                val start = store.preparePlayback(media).getOrNull()?.startPositionMillis ?: 0
                queue.playCurrent(start)
            }
        }
    }

    /** The player window shows video for video and switches to the audio layout when an audio item follows. */
    private suspend fun followMediaKind() {
        engine.state.map { it.media?.kind }.distinctUntilChanged().collect { kind ->
            local.update { it.copy(presentation = nextPresentation(it.presentation, kind)) }
        }
    }

    private suspend fun trackBookmarks() {
        val currentMedia = engine.state.map { it.media?.id }.distinctUntilChanged()
        val refreshes = merge(currentMedia.map { }, store.changes)
        refreshes.collect {
            val id = engine.state.value.media?.id
            val bookmarks = if (id == null) {
                emptyList()
            } else {
                withContext(
                    Dispatchers.IO
                ) { runCatching { store.bookmarks(id) }.getOrDefault(emptyList()) }
            }
            local.update { it.copy(bookmarks = bookmarks) }
        }
    }

    /** Plays each file through the real queue and engine and reports whether playback advanced. */
    suspend fun runSmokeTest(
        files: List<File>,
        windowChecks: SmokeWindowChecks = SmokeWindowChecks(),
        probePicture: () -> VideoPixelSample? = { null },
        isAlwaysOnTop: () -> Boolean? = { null },
    ): Boolean {
        val play: suspend (MediaItem) -> Result<Unit> = { media ->
            local.update {
                it.copy(
                    presentation = if (media.kind == MediaKind.VIDEO) PlayerPresentation.VIDEO else PlayerPresentation.AUDIO,
                )
            }
            queue.play(listOf(media))
        }
        val results = DesktopSmokeTest.run(files, engine.state, ::mediaItemFor, play, probePicture = probePicture)
        // The picture must survive fullscreen and resize too; replay the first video for each window change.
        val video = files.firstOrNull { mediaItemFor(it).kind == MediaKind.VIDEO }
        val transitions = video?.let { file ->
            DesktopTransitionSmoke.checkTransitions(
                file,
                windowChecks,
                // Replaying mid-animation makes the system cancel the fullscreen change.
                replay = {
                    while (engine.windowTransitioning()) delay(SMOKE_TRANSITION_POLL_MILLIS)
                    play(mediaItemFor(file))
                },
                probePicture = probePicture,
                presentedFrame = engine::presentedFrame,
            )
        }.orEmpty()
        val snapshots = files.firstOrNull { it.name == SUBTITLED_SMOKE_FILE }?.let { file ->
            listOf(
                SnapshotSubtitleSmoke.check(
                    file,
                    replay = { play(mediaItemFor(file)) },
                    playback = { engine.state.value },
                    selectSubtitles = { engine.selectSubtitleTrack("1") },
                    pause = { engine.pause() },
                    snapshot = { subtitles, destination ->
                        withContext(Dispatchers.IO) {
                            engine.captureSnapshot(destination.path, SnapshotOptions(includeSubtitles = subtitles), engine.state.value.sessionId)
                        }
                    },
                ),
            )
        }.orEmpty()
        val onTop = video?.let { file ->
            listOf(
                AlwaysOnTopSmoke.check(
                    file,
                    toggle = { dispatch(PlayerIntent.ToggleAlwaysOnTop) },
                    isOnTop = isAlwaysOnTop,
                ),
            )
        }.orEmpty()
        val all = results + transitions + snapshots + onTop
        DesktopSmokeTest.publish(all, System.getenv("VIMIVO_SMOKE_REPORT"))
        // What the Info panel reports as the renderer (software rendering switches to performance mode).
        engine.containerInfo()?.rendering?.let { println("VIMIVO_SMOKE INFO rendering=$it") }
        return all.isNotEmpty() && all.all { it is DesktopSmokeResult.Passed }
    }

    private suspend fun openFiles(request: PlayerIntent.OpenFiles) {
        val files = expandInputFiles(request.files)
        attachSubtitles(files)
        val plan = LaunchPlanner.plan(files, local.value.folderSiblings)
            ?: return local.update { it.copy(loadingTitle = null, loadingUri = null) }
        StartupTrace.mark("plan")
        if (request.fromRunningInstance) local.update { it.copy(focusRequest = it.focusRequest + 1) }
        val enqueue = request.fromRunningInstance && local.value.openMode == OpenMode.ADD_TO_QUEUE
        if (enqueue && engine.state.value.media != null) {
            queue.addToQueue(plan.items)
            commands.report(HudMessage.AddedToQueue(plan.items.size))
            return
        }
        val first = plan.items[plan.startIndex]
        val resumeAt = request.startPositionMillis ?: savedPosition(first)
        StartupTrace.mark("resume")
        local.update {
            it.copy(
                presentation = plan.presentation,
                loadingTitle = first.title,
                loadingUri = first.uri,
                resumePrompt = null,
                fullscreen = it.fullscreen || request.fullscreen,
            )
        }
        queue.play(plan.items, startIndex = plan.startIndex, startPositionMillis = resumeAt)
            .onFailure { local.update { it.copy(loadingTitle = null, loadingUri = null) } }
        if (request.startPositionMillis == null && resumeAt > 0) showResumePrompt(first.title, resumeAt)
    }

    private fun expandInputFiles(entries: List<File>): List<File> = entries.flatMap { entry ->
        when {
            entry.isFile -> listOf(entry)
            entry.isDirectory -> {
                val discFile = dev.vimivo.desktop.platform.DesktopDiscMedia.resolveDiscMedia(entry)
                    ?.let { media -> runCatching { File(URI(media.uri)) }.getOrNull() }
                    ?.takeIf(File::isFile)
                if (discFile != null) listOf(discFile)
                else dev.vimivo.desktop.platform.FolderMedia.collect(entry).files
            }
            else -> emptyList()
        }
    }

    /** Subtitle files dropped or opened while something plays attach to it instead of replacing it. */
    private fun attachSubtitles(files: List<File>) {
        if (engine.state.value.media == null) return
        files.mapNotNull(MpvSubtitleFiles::forFile).forEach { subtitle ->
            engine.addExternalSubtitle(subtitle)
                .onSuccess { commands.report(HudMessage.SubtitleLoaded(subtitle.label)) }
                .onFailure { commands.report(HudMessage.SubtitleFailed(subtitle.label)) }
        }
    }

    /** Local files resume where they were left, using the shared resume rules; streams always start fresh. */
    private suspend fun savedPosition(media: MediaItem): Long =
        if (media.uri.startsWith("file:")) store.preparePlayback(media).getOrNull()?.startPositionMillis ?: 0 else 0

    private fun showResumePrompt(title: String, positionMillis: Long) {
        val prompt = ResumePrompt(title, positionMillis)
        local.update { it.copy(resumePrompt = prompt) }
        scope.launch {
            delay(RESUME_PROMPT_MILLIS)
            local.update { if (it.resumePrompt == prompt) it.copy(resumePrompt = null) else it }
        }
    }

    private suspend fun openLink(text: String) {
        val link = text.trim()
        val local = if (link.startsWith("file:", ignoreCase = true)) {
            runCatching { File(java.net.URI(link)) }.getOrNull()?.takeIf { it.exists() && it.isFile }
        } else {
            File(link).takeIf { it.isAbsolute && it.isFile }
        }
        if (local != null) return openFiles(PlayerIntent.OpenFiles(listOf(local), fromRunningInstance = true))
        when (val result = StreamValidator.validate(link)) {
            is StreamValidationResult.Valid -> {
                val item = MediaItem(
                    MediaId(result.normalizedUrl),
                    result.normalizedUrl,
                    result.displayTitle,
                    MediaKind.STREAM
                )
                this.local.update {
                    it.copy(
                        presentation = PlayerPresentation.VIDEO,
                        loadingTitle = item.title,
                        loadingUri = item.uri,
                        resumePrompt = null,
                        focusRequest = it.focusRequest + 1,
                    )
                }
                commands.report(HudMessage.StreamOpened)
                queue.play(
                    listOf(item)
                ).onFailure { this.local.update { it.copy(loadingTitle = null, loadingUri = null) } }
            }
            else -> commands.report(HudMessage.ClipboardNotUrl)
        }
    }

    /** The loading card stays until the opened item actually plays (or fails), never on a black surface. */
    private suspend fun clearLoadingOnceMediaPlays() {
        engine.state.collect { playback ->
            val loading = local.value.loadingUri ?: return@collect
            val sameMedia = playback.media?.uri == loading
            val started = playback.status == PlaybackStatus.Playing && playback.positionMillis > 0
            if (sameMedia && (started || playback.status is PlaybackStatus.Error)) {
                local.update { it.copy(loadingTitle = null, loadingUri = null) }
            }
        }
    }

    private suspend fun loadPreferences() {
        val keys = listOf(
            OPEN_MODE_KEY,
            FOLDER_SIBLINGS_KEY,
            REMAINING_TIME_KEY,
            CONTROLLER_OFFSET_KEY,
            AUTO_HIDE_CONTROLS_KEY,
            SNAPSHOT_FORMAT_KEY,
            SNAPSHOT_SUBTITLES_KEY,
            SNAPSHOT_FOLDER_KEY,
        )
        val saved = withContext(Dispatchers.IO) {
            StartupTrace.mark("preferencesIo")
            keys.associateWith(store::uiSetting)
        }
        local.update {
            it.copy(
                openMode = saved[OPEN_MODE_KEY]?.let { name -> runCatching { OpenMode.valueOf(name) }.getOrNull() }
                    ?: OpenMode.REPLACE,
                folderSiblings = saved[FOLDER_SIBLINGS_KEY]?.toBooleanStrictOrNull() ?: true,
                showRemainingTime = saved[REMAINING_TIME_KEY]?.toBooleanStrictOrNull() ?: false,
                autoHideControls = saved[AUTO_HIDE_CONTROLS_KEY]?.toBooleanStrictOrNull() ?: false,
                snapshot = SnapshotOptions(
                    format = saved[SNAPSHOT_FORMAT_KEY]
                        ?.let { name -> runCatching { SnapshotFormat.valueOf(name) }.getOrNull() }
                        ?: SnapshotFormat.PNG,
                    includeSubtitles = saved[SNAPSHOT_SUBTITLES_KEY]?.toBooleanStrictOrNull() ?: false,
                    folder = saved[SNAPSHOT_FOLDER_KEY]?.takeIf(String::isNotBlank),
                ),
                controllerOffset = saved[CONTROLLER_OFFSET_KEY]?.split(',')?.mapNotNull(String::toIntOrNull)
                    ?.takeIf { offset -> offset.size == 2 }?.let { (x, y) -> ControllerOffset(x, y) }
                    ?: ControllerOffset(0, 0),
            )
        }
    }

    private suspend fun playFrom(items: List<MediaItem>, index: Int, label: String?) {
        val start = items.getOrNull(index) ?: return
        if (start.kind == MediaKind.VIDEO) local.update { it.copy(presentation = PlayerPresentation.VIDEO) }
        val resumeAt = store.preparePlayback(start).getOrNull()?.startPositionMillis ?: 0
        queue.play(items, startIndex = index, startPositionMillis = resumeAt, sourceLabel = label)
    }

    private suspend fun recordRecentMedia() {
        // Only local files the user opened are remembered; stream URLs stay in the redacted stream history.
        engine.state.collect { playback ->
            val media = playback.media ?: return@collect
            if (media.uri.startsWith("file:") && playback.status == PlaybackStatus.Playing) {
                recentMedia.record(RecentMediaEntry(media.uri, media.title, media.kind == MediaKind.VIDEO))
            }
        }
    }

    /** Engine reports confirm (or keep holding) the timeline's seek target; a new file drops any hold. */
    private suspend fun followSeeks() {
        var session: Long? = null
        engine.state.collect { playback ->
            if (playback.sessionId != session) {
                session = playback.sessionId
                seek.reset()
            }
            seek.onEngineReport(
                playback.positionMillis,
                playback.durationMillis,
                playback.isSeekable,
                playback.isSeeking,
                monotonicMillis(),
            )
        }
    }

    /** Earlier versions cached timeline peaks on disk; the waveform is gone, so is its cache. */
    private fun deleteLegacyWaveformCache() {
        val dir = DesktopDirectories.resolve().legacyWaveformCache.toFile()
        if (dir.exists() && !dir.deleteRecursively()) System.err.println("Could not delete $dir")
    }

    private suspend fun loadLyricsForCurrentMedia() {
        engine.state.distinctUntilChangedBy { it.media?.uri }.collect { playback ->
            val lyrics = playback.media?.uri?.let { uri -> withContext(Dispatchers.IO) { sidecarLyrics(uri) } }
            local.update { it.copy(lyrics = lyrics) }
        }
    }

    private suspend fun clearHudAfterDelay() {
        commands.status.collect { message ->
            if (message != null) {
                delay(HUD_VISIBLE_MILLIS)
                if (commands.status.value === message) commands.clearStatus()
            }
        }
    }

    private var closed = false

    /** Idempotent: called explicitly at exit and again by Koin when the graph closes. */
    override fun close() {
        if (closed) return
        closed = true
        mediaControls?.close()
        queue.close()
        engine.close()
    }

    private data class LocalState(
        val fullscreen: Boolean = false,
        val lyrics: LyricsDocument? = null,
        val presentation: PlayerPresentation = PlayerPresentation.LIBRARY,
        val loadingTitle: String? = null,
        val loadingUri: String? = null,
        val resumePrompt: ResumePrompt? = null,
        val focusRequest: Int = 0,
        val libraryRequest: Int = 0,
        val bookmarks: List<Bookmark> = emptyList(),
        val openMode: OpenMode = OpenMode.REPLACE,
        val folderSiblings: Boolean = true,
        val panel: PlayerPanel? = null,
        val showRemainingTime: Boolean = false,
        val controllerOffset: ControllerOffset = ControllerOffset(0, 0),
        val alwaysOnTop: Boolean = false,
        val wallpaperMode: Boolean = false,
        val autoHideControls: Boolean = false,
        val snapshot: SnapshotOptions = SnapshotOptions(),
        val miniPlayer: Boolean = false,
        val pipMode: Boolean = false,
        val audioOnlyMode: Boolean = false,
        val videoRotation: dev.vimivo.playback.VideoRotation = dev.vimivo.playback.VideoRotation.NONE,
        val videoQuality: dev.vimivo.playback.VideoQualitySettings = dev.vimivo.playback.VideoQualitySettings(),
        val hotkeyPreset: dev.vimivo.desktop.playback.HotkeyPreset = dev.vimivo.desktop.playback.HotkeyPreset.VIMIVO,
        val language: String = "system",
        val commandPaletteVisible: Boolean = false,
        val wifiSharingVisible: Boolean = false,
        val transcodeVisible: Boolean = false,
        val radioPodcastVisible: Boolean = false,
        val webRemoteVisible: Boolean = false,
        val scriptsVisible: Boolean = false,
        val isRecording: Boolean = false,
        val captureDeviceVisible: Boolean = false,
        val networkShareVisible: Boolean = false,
        val castingVisible: Boolean = false,
        val toolbarCustomizeVisible: Boolean = false,
        val toolbarConfig: DesktopToolbarConfig = DesktopToolbarConfig(),
        val audioPassthrough: Boolean = false,
        val sleepTimerVisible: Boolean = false,
        val statsHudVisible: Boolean = false,
        val dialogueClarity: Boolean = false,
        val jumpToTimeVisible: Boolean = false,
    )

    internal companion object {
        /** The smoke fixture with an embedded subtitle track, used to prove subtitles reach saved snapshots. */
        private const val SUBTITLED_SMOKE_FILE = "video_sample.mkv"

        const val HUD_VISIBLE_MILLIS = 2_000L
        const val RESUME_PROMPT_MILLIS = 4_000L
        const val OPEN_MODE_KEY = "launch_open_mode"
        const val FOLDER_SIBLINGS_KEY = "launch_folder_siblings"
        const val REMAINING_TIME_KEY = "player_show_remaining_time"
        const val SMOKE_TRANSITION_POLL_MILLIS = 50L
        const val CONTROLLER_OFFSET_KEY = "player_fullscreen_controller_offset"
        const val AUTO_HIDE_CONTROLS_KEY = "player_auto_hide_controls"
        const val SNAPSHOT_FORMAT_KEY = "player_snapshot_format"
        const val SNAPSHOT_SUBTITLES_KEY = "player_snapshot_subtitles"
        const val SNAPSHOT_FOLDER_KEY = "player_snapshot_folder"

        fun mediaItemFor(file: File): MediaItem = LaunchPlanner.mediaItemFor(file)

        /** "Song.lrc" or "Song.en.lrc" beside a local file. */
        fun sidecarLyrics(uri: String): LyricsDocument? {
            if (!uri.startsWith("file:")) return null
            return runCatching {
                val mediaFile = File(URI(uri))
                val folder = mediaFile.parentFile ?: return@runCatching null
                val chosen = LyricsSidecar.best(mediaFile.name, folder.list()?.toList().orEmpty())
                chosen?.let { File(folder, it) }?.takeIf { it.isFile && it.canRead() }?.let { lrc ->
                    LrcLyricsParser.parse(lrc.readBoundedText(1_048_576), lrc.toURI().toString())
                }
            }.getOrNull()
        }
    }
}

/** Monotonic milliseconds for [SeekController]; never the wall clock, which can jump. */
internal fun monotonicMillis(): Long = System.nanoTime() / 1_000_000
