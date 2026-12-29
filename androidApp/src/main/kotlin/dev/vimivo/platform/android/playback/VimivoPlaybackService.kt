@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@file:Suppress("ArgumentListWrapping", "ImportOrdering", "MaximumLineLength", "MaxLineLength", "UnstableApiUsage")

package dev.vimivo.platform.android.playback

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dev.vimivo.core.model.LibraryQuery
import dev.vimivo.core.model.MediaKind
import dev.vimivo.domain.repository.MediaRepository
import dev.vimivo.platform.android.library.externalAudioQuery
import dev.vimivo.playback.PlaybackEngineManager
import dev.vimivo.playback.EngineId
import dev.vimivo.playback.PlaybackSleepTimer
import dev.vimivo.playback.PlaybackStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import org.koin.android.ext.android.inject
import dev.vimivo.settings.SettingsRepository
import dev.vimivo.app.R
import androidx.core.content.ContextCompat
import android.widget.Toast

class VimivoPlaybackService : MediaLibraryService() {
    private val media3Factory: Media3PlayerEngineFactory by inject()
    private val libmpvFactory: LibmpvPlayerEngineFactory by inject()
    private val mediaRepository: MediaRepository by inject()
    private val stateStore: PlaybackStateStore by inject()
    private val diagnostics: PlaybackDiagnostics by inject()
    private val settingsRepository: SettingsRepository by inject()
    private val sleepTimer: PlaybackSleepTimer by inject()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val bitmapLoader = VimivoNotificationBitmapLoader(this)
    private lateinit var sessionPlayer: SessionPlayerAdapter
    private lateinit var mediaSession: MediaLibrarySession

    private var pausedByUnplug = false

    private val audioDeviceCallback = object : android.media.AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out android.media.AudioDeviceInfo>?) {
            serviceScope.launch {
                val settings = settingsRepository.settings.first()
                if (pausedByUnplug && settings.resumeOnHeadsetReconnect) {
                    pausedByUnplug = false
                    sessionPlayer.play()
                }
            }
        }
    }

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                serviceScope.launch {
                    val settings = settingsRepository.settings.first()
                    if (settings.pauseOnHeadsetUnplug) {
                        pausedByUnplug = true
                        sessionPlayer.pause()
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val engineManager = PlaybackEngineManager(
            factories = mapOf(EngineId.MEDIA3 to media3Factory, EngineId.MPV to libmpvFactory),
            scope = serviceScope,
        )
        diagnostics.attach(engineManager)
        sessionPlayer = SessionPlayerAdapter(engineManager, serviceScope, stateStore, sleepTimer).also { player ->
            player.skippedListener = { item ->
                val name = item.mediaMetadata.title ?: item.mediaId
                // The adapter reports from its playback scope; toasts must be shown on the main thread.
                ContextCompat.getMainExecutor(this).execute {
                    Toast.makeText(this, getString(R.string.playback_skipped, name), Toast.LENGTH_SHORT).show()
                }
            }
        }
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .build()
                .apply { setSmallIcon(R.drawable.ic_launcher_monochrome) },
        )
        mediaSession = MediaLibrarySession.Builder(this, sessionPlayer, LibraryCallback())
            .setSessionActivity(buildSessionActivityIntent())
            .setBitmapLoader(bitmapLoader)
            .build()
        registerNoisyReceiver()
        val audioManager = getSystemService(AudioManager::class.java)
        audioManager?.registerAudioDeviceCallback(audioDeviceCallback, android.os.Handler(android.os.Looper.getMainLooper()))
        serviceScope.launch {
            val settings = settingsRepository.settings.first()
            if (settings.restoreQueue) sessionPlayer.restoreWithoutPlaying()
            sessionPlayer.applyDefaults(settings.shuffleBehavior, settings.repeatBehavior)
        }
        serviceScope.launch {
            settingsRepository.settings.collect { settings ->
                engineManager.applyAudioEnhancements(settings.audioEnhancements)
            }
        }
        serviceScope.launch {
            engineManager.activeEngine.flatMapLatest { engine ->
                engine?.audioEnhancementState ?: flowOf(
                    dev.vimivo.playback.AudioEnhancementState(
                        dev.vimivo.playback.AudioEnhancementCapabilities(limitation = "No active playback engine"),
                    ),
                )
            }.collect(diagnostics::publishAudio)
        }
        observePlaybackState(engineManager)
    }

    private fun observePlaybackState(engineManager: PlaybackEngineManager) {
        serviceScope.launch {
            var lastSavedAt = 0L
            var lastWidgetUpdateAt = 0L
            var lastWidgetFingerprint: Pair<String?, PlaybackStatus>? = null
            engineManager.state.collect { state ->
                diagnostics.publish(state)
                val now = SystemClock.elapsedRealtime()
                val widgetFingerprint = state.media?.id?.value to state.status
                val progressRefreshDue = state.status == PlaybackStatus.Playing &&
                    now - lastWidgetUpdateAt >= WIDGET_PROGRESS_INTERVAL_MILLIS
                if (
                    widgetFingerprint != lastWidgetFingerprint ||
                    progressRefreshDue
                ) {
                    VimivoPlaybackWidget.requestUpdateAll(this@VimivoPlaybackService)
                    lastWidgetFingerprint = widgetFingerprint
                    lastWidgetUpdateAt = now
                }
                val media = state.media ?: return@collect
                val completed = state.status == PlaybackStatus.Completed
                if (!completed && state.status != PlaybackStatus.Playing && state.status != PlaybackStatus.Paused) {
                    return@collect
                }
                if (completed || now - lastSavedAt >= HISTORY_SAVE_INTERVAL_MILLIS) {
                    mediaRepository.recordPlayback(media.id, state.positionMillis, completed)
                    lastSavedAt = now
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!sessionPlayer.playWhenReady) stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        val audioManager = getSystemService(AudioManager::class.java)
        audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback)
        unregisterReceiver(noisyReceiver)
        mediaSession.release()
        bitmapLoader.close()
        sessionPlayer.release()
        diagnostics.detach()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun buildSessionActivityIntent(): PendingIntent {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            ?: Intent(Intent.ACTION_MAIN).setPackage(packageName)
        return PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun registerNoisyReceiver() {
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(noisyReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(noisyReceiver, filter)
        }
    }

    private inner class LibraryCallback : MediaLibrarySession.Callback {
        private var headsetClickCount = 0
        private var lastHeadsetClickTime = 0L
        private var headsetJob: kotlinx.coroutines.Job? = null

        override fun onMediaButtonEvent(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            intent: Intent,
        ): Boolean {
            @Suppress("DEPRECATION")
            val keyEvent = intent.getParcelableExtra<android.view.KeyEvent>(Intent.EXTRA_KEY_EVENT)
            if (keyEvent != null && keyEvent.action == android.view.KeyEvent.ACTION_UP) {
                val code = keyEvent.keyCode
                if (code == android.view.KeyEvent.KEYCODE_HEADSETHOOK || code == android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
                    val now = SystemClock.uptimeMillis()
                    if (now - lastHeadsetClickTime > 400L) {
                        headsetClickCount = 0
                    }
                    lastHeadsetClickTime = now
                    headsetClickCount++

                    headsetJob?.cancel()
                    headsetJob = serviceScope.launch {
                        kotlinx.coroutines.delay(350L)
                        when (headsetClickCount) {
                            1 -> {
                                if (sessionPlayer.playWhenReady) sessionPlayer.pause() else sessionPlayer.play()
                            }
                            2 -> {
                                sessionPlayer.seekToNextMediaItem()
                            }
                            3 -> {
                                sessionPlayer.seekToPreviousMediaItem()
                            }
                        }
                        headsetClickCount = 0
                    }
                    return true
                }
            }
            return super.onMediaButtonEvent(session, controllerInfo, intent)
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> = Futures.immediateFuture(
            LibraryResult.ofItem(folder(ROOT_ID, "Vimivo library"), params),
        )

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = serviceScope.future(Dispatchers.IO) {
            val result = when (parentId) {
                ROOT_ID -> listOf(folder(AUDIO_ID, "Songs"), folder(VIDEO_ID, "Videos"))
                AUDIO_ID -> libraryPage(MediaKind.AUDIO, page, pageSize)
                VIDEO_ID -> libraryPage(MediaKind.VIDEO, page, pageSize)
                else -> emptyList()
            }
            LibraryResult.ofItemList(result, params)
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> {
            val query = mediaItems.singleOrNull()?.requestMetadata?.searchQuery
                ?: return super.onAddMediaItems(mediaSession, controller, mediaItems)
            return serviceScope.future(Dispatchers.IO) {
                val hiddenFolders = settingsRepository.settings.first().hiddenFolders
                mediaRepository.page(externalAudioQuery(query, hiddenFolders)).getOrThrow().items.map { it.toMedia3() }
            }
        }

        private suspend fun libraryPage(kind: MediaKind, page: Int, pageSize: Int): List<MediaItem> =
            mediaRepository.page(
                LibraryQuery(
                    kind = kind,
                    excludedFolderPaths = settingsRepository.settings.first().hiddenFolders,
                    offset = page * pageSize,
                    limit = pageSize.coerceAtMost(500),
                ),
            ).getOrThrow().items.map { it.toMedia3() }
    }

    private companion object {
        const val ROOT_ID = "root"
        const val AUDIO_ID = "audio"
        const val VIDEO_ID = "video"
        const val HISTORY_SAVE_INTERVAL_MILLIS = 5_000L
        const val WIDGET_PROGRESS_INTERVAL_MILLIS = 30_000L

        fun folder(id: String, title: String) = MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setIsBrowsable(true).setIsPlayable(false).build())
            .build()
    }
}
