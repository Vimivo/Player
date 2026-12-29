@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
@file:Suppress(
    "ArgumentListWrapping",
    "CyclomaticComplexMethod",
    "EmptyElseBlock",
    "ImportOrdering",
    "Indentation",
    "LongMethod",
    "LongParameterList",
    "MagicNumber",
    "MaximumLineLength",
    "MaxLineLength",
    "MultiLineIfElse",
    "NoUnusedImports",
    "TooManyFunctions",
    "UnusedParameter",
    "Wrapping",
)

package dev.vimivo.platform.android.library.ui

import dev.vimivo.app.R
import androidx.compose.ui.res.stringResource
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.content.Intent
import android.graphics.Typeface
import android.provider.Settings
import android.util.TypedValue
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.ScreenRotationAlt
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import dev.vimivo.core.model.MediaItem
import dev.vimivo.platform.android.playback.AndroidAudioEnhancementController
import dev.vimivo.platform.android.playback.PlaybackUiState
import dev.vimivo.platform.android.playback.canJumpCaption
import dev.vimivo.platform.android.playback.PlaybackViewModel
import dev.vimivo.platform.android.playback.RustPlaybackSpeeds
import dev.vimivo.platform.android.ui.components.BottomSheet
import dev.vimivo.platform.android.ui.components.SettingsRow
import dev.vimivo.platform.android.ui.theme.LocalReducedMotion
import dev.vimivo.settings.AppSettings
import dev.vimivo.settings.SubtitleAppearance
import dev.vimivo.settings.VideoRotationBehavior
import dev.vimivo.settings.SubtitleEdgeStyle
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import dev.vimivo.playback.CropPreset
import dev.vimivo.playback.VideoAdjustments
import dev.vimivo.playback.VideoCropMath
import dev.vimivo.playback.VideoRotation

private enum class VideoAspect(val label: String) {
    FIT("Fit to screen"), FILL("Stretch"), ORIGINAL("Original size"), RATIO_16_9("16:9"), RATIO_4_3("4:3"), CROP("Crop")
}

/** Which part of the video options sheet is shown; quick actions open a focused panel. */
private enum class PlayerPanel { ALL, SPEED, AUDIO, SUBTITLES, QUEUE, TOOLS, DECODER, MARKS }

internal enum class DragMode {
    NONE, SEEK, BRIGHTNESS, SPEED, VOLUME, ZOOM, CAPTION;

    val multiTouch: Boolean get() = this == ZOOM || this == CAPTION
}

/** Transient overlay shown while a gesture or quick action is in progress. */
private sealed interface GestureFeedback {
    data class Seek(val targetMillis: Long, val deltaMillis: Long, val durationMillis: Long) : GestureFeedback
    data class Level(
        val icon: ImageVector,
        val percent: Int,
        val fraction: Float,
        val isVolume: Boolean,
    ) : GestureFeedback
    data class Message(val icon: ImageVector?, val text: String) : GestureFeedback
}

private const val HOLD_SPEED = 2f
private const val CONTROLS_TIMEOUT_MILLIS = 5_000L
private const val FEEDBACK_TIMEOUT_MILLIS = 700L
private const val DOUBLE_TAP_ACCUMULATE_MILLIS = 900L

@Composable
fun AdvancedVideoPlayer(
    controller: Player?,
    viewModel: PlaybackViewModel,
    thumbnails: dev.vimivo.platform.android.library.AndroidThumbnailRepository,
    settings: AppSettings,
    onGestureSensitivity: (Float) -> Unit,
    onPreferredSubtitleLanguage: (String) -> Unit,
    onPreferredAudioLanguage: (String) -> Unit,
    onSubtitlesEnabled: (Boolean) -> Unit,
    onSubtitleDelay: (Long) -> Unit,
    onAudioDelay: (Long) -> Unit,
    onSubtitleAppearance: (SubtitleAppearance) -> Unit,
    onPlayerState: (Boolean, Boolean) -> Unit,
    onEnterPictureInPicture: () -> Unit,
    onListenAsAudio: () -> Unit,
    onDismiss: () -> Unit,
) {
    val player by viewModel.controls.collectAsStateWithLifecycle(initialValue = viewModel.state.value)
    val context = LocalContext.current
    val view = LocalView.current
    val activity = context.findActivity()
    val inPictureInPicture = activity?.isInPictureInPictureMode == true
    val audioManager = remember { context.getSystemService(AudioManager::class.java) }
    val supportsPictureInPicture = remember(context) {
        context.packageManager.hasSystemFeature("android.software.picture_in_picture")
    }
    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            onSubtitlesEnabled(true)
            viewModel.loadExternalSubtitle(it)
        }
    }
    val orientation = LocalConfiguration.current.orientation
    var controlsVisible by remember { mutableStateOf(true) }
    var controlsInteraction by remember { mutableIntStateOf(0) }
    var controlsMenuOpen by remember { mutableStateOf(false) }
    val seekUi = viewModel.seek.state.collectAsStateWithLifecycle()
    val scrubbingTimeline by remember(seekUi) {
        androidx.compose.runtime.derivedStateOf { seekUi.value.scrubMillis != null }
    }
    var locked by remember { mutableStateOf(false) }
    var kidsLocked by remember { mutableStateOf(false) }
    val kidParticles = remember { androidx.compose.runtime.mutableStateListOf<Offset>() }
    var nightModeDim by remember { mutableFloatStateOf(settings.nightModeDimFraction) }
    var lockHintVisible by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf<PlayerPanel?>(null) }
    var aspect by remember(settings.videoAspectPreference) {
        mutableStateOf(runCatching { VideoAspect.valueOf(settings.videoAspectPreference.name) }.getOrDefault(VideoAspect.FIT))
    }
    var zoom by remember(player.current?.mediaId) { mutableFloatStateOf(1f) }
    var pan by remember(player.current?.mediaId) { mutableStateOf(Offset.Zero) }
    var captionDraft by remember(player.current?.mediaId) { mutableStateOf<SubtitleAppearance?>(null) }
    val captionDelay by rememberUpdatedState(settings.subtitleDelayMillis)
    val latestCaption by rememberUpdatedState(settings.subtitleAppearance)
    val saveCaption by rememberUpdatedState(onSubtitleAppearance)
    var videoRotation by rememberSaveable { mutableStateOf(VideoRotation.NONE) }
    var sleepSheetVisible by remember { mutableStateOf(false) }
    var castSheetVisible by remember { mutableStateOf(false) }
    val castSession = remember { dev.vimivo.cast.CastSession() }
    // A cast keeps going while this screen is open; leaving the player ends it so no server is left running.
    DisposableEffect(castSession) { onDispose(castSession::close) }
    var videoAspect by remember { mutableFloatStateOf(0f) }
    // Coming back from "listen as audio" must bring the picture back.
    LaunchedEffect(Unit) { viewModel.setVideoEnabled(true) }
    DisposableEffect(controller) {
        val active = controller
        fun update(size: androidx.media3.common.VideoSize) {
            if (size.width > 0 && size.height > 0) {
                videoAspect = size.width * size.pixelWidthHeightRatio / size.height
            }
        }
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) = update(videoSize)
        }
        if (active != null) {
            update(active.videoSize)
            active.addListener(listener)
        }
        onDispose { active?.removeListener(listener) }
    }
    var showRemaining by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<GestureFeedback?>(null) }
    var gestureActive by remember { mutableStateOf(false) }
    var holdBoostFrom by remember { mutableStateOf<Float?>(null) }
    var doubleTapSide by remember { mutableIntStateOf(0) }
    var doubleTapTotalSeconds by remember { mutableIntStateOf(0) }
    var doubleTapAt by remember { mutableLongStateOf(0L) }
    var autoAudioAppliedFor by remember { mutableStateOf<String?>(null) }
    var autoSubtitleAppliedFor by remember { mutableStateOf<String?>(null) }
    var autoExternalAppliedFor by remember { mutableStateOf<String?>(null) }
    val media = remember(player.current) { player.current?.toDomain() }
    val latestPlayer by rememberUpdatedState(player)
    val gestureSettings by rememberUpdatedState(settings)

    LaunchedEffect(media?.id?.value) {
        if (media != null) {
            viewModel.setSpeed(settings.defaultVideoSpeed)
        }
        viewModel.selectCrop(CropPreset.NONE)
        if (player.capabilities?.videoAdjustments == true) viewModel.setVideoColour(VideoAdjustments())
    }

    LaunchedEffect(media?.id?.value, player.audioTracks, settings.preferredAudioLanguage) {
        val mediaId = media?.id?.value ?: return@LaunchedEffect
        if (autoAudioAppliedFor != mediaId && settings.preferredAudioLanguage.isNotBlank()) {
            player.audioTracks.firstOrNull {
                it.language.equals(settings.preferredAudioLanguage, ignoreCase = true)
            }?.let {
                viewModel.selectAudioTrack(it.id)
                autoAudioAppliedFor = mediaId
            }
        }
    }
    LaunchedEffect(media?.id?.value, player.subtitleTracks, settings.preferredSubtitleLanguage) {
        val mediaId = media?.id?.value ?: return@LaunchedEffect
        if (settings.subtitlesEnabled && autoSubtitleAppliedFor != mediaId && settings.preferredSubtitleLanguage.isNotBlank()) {
            player.subtitleTracks.firstOrNull {
                it.language.equals(settings.preferredSubtitleLanguage, ignoreCase = true)
            }?.let {
                viewModel.selectSubtitleTrack(it.id)
                autoSubtitleAppliedFor = mediaId
            }
        }
    }
    LaunchedEffect(media?.id?.value, player.subtitleTracks, settings.subtitlesEnabled) {
        if (!settings.subtitlesEnabled && player.subtitleTracks.any { it.isSelected }) {
            viewModel.selectSubtitleTrack(null)
        }
    }
    LaunchedEffect(media?.id?.value, player.externalSubtitleCandidates, settings.subtitlesEnabled) {
        val mediaId = media?.id?.value ?: return@LaunchedEffect
        if (settings.subtitlesEnabled && autoExternalAppliedFor != mediaId) {
            val match = player.externalSubtitleCandidates.firstOrNull {
                settings.preferredSubtitleLanguage.isNotBlank() &&
                    it.language.equals(settings.preferredSubtitleLanguage, ignoreCase = true)
            } ?: player.externalSubtitleCandidates.firstOrNull { it.language == null }
            match?.let {
                viewModel.loadExternalSubtitle(it)
                autoExternalAppliedFor = mediaId
            }
        }
    }
    LaunchedEffect(media?.id?.value, player.engine, settings.subtitleDelayMillis) {
        if (player.capabilities?.subtitleDelay == true) {
            viewModel.setSubtitleDelay(settings.subtitleDelayMillis)
        }
    }
    LaunchedEffect(media?.id?.value, player.engine, settings.audioDelayMillis) {
        if (player.capabilities?.audioDelay == true) {
            viewModel.setAudioDelay(settings.audioDelayMillis)
        }
    }

    SideEffect {
        onPlayerState(true, player.isPlaying)
        view.keepScreenOn = player.isPlaying
    }
    DisposableEffect(activity) {
        val originalOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = settings.videoRotationBehavior.toRequestedOrientation()
        activity?.let { WindowCompat.getInsetsController(it.window, it.window.decorView).hide(WindowInsetsCompat.Type.systemBars()) }
        onDispose {
            onPlayerState(false, false)
            view.keepScreenOn = false
            activity?.requestedOrientation = originalOrientation
            activity?.setWindowBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
            activity?.let { WindowCompat.getInsetsController(it.window, it.window.decorView).show(WindowInsetsCompat.Type.systemBars()) }
        }
    }
    val controlsTimeout = androidx.compose.ui.platform.LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(
        originalTimeoutMillis = CONTROLS_TIMEOUT_MILLIS,
        containsIcons = true,
        containsText = true,
        containsControls = true,
    ) ?: CONTROLS_TIMEOUT_MILLIS
    LaunchedEffect(controlsVisible, player.isPlaying, locked, panel, gestureActive, scrubbingTimeline, controlsMenuOpen, controlsInteraction, controlsTimeout) {
        val idle = !locked && panel == null && !gestureActive && !scrubbingTimeline && !controlsMenuOpen
        if (controlsVisible && player.isPlaying && idle) {
            delay(controlsTimeout)
            controlsVisible = false
        }
    }
    LaunchedEffect(lockHintVisible) {
        if (lockHintVisible) {
            delay(CONTROLS_TIMEOUT_MILLIS)
            lockHintVisible = false
        }
    }
    LaunchedEffect(feedback, gestureActive) {
        if (feedback != null && !gestureActive) {
            delay(FEEDBACK_TIMEOUT_MILLIS)
            feedback = null
        }
    }
    LaunchedEffect(doubleTapAt) {
        if (doubleTapAt != 0L) {
            delay(DOUBLE_TAP_ACCUMULATE_MILLIS)
            doubleTapSide = 0
            doubleTapTotalSeconds = 0
        }
    }
    BackHandler {
        when {
            kidsLocked -> Unit
            locked -> lockHintVisible = true
            else -> onDismiss()
        }
    }

    fun showMessage(icon: ImageVector?, text: String) {
        feedback = GestureFeedback.Message(icon, text)
    }

    Surface(Modifier.fillMaxSize(), color = Color.Black) {
        Box(
            Modifier.fillMaxSize()
                .clipToBounds()
                .pointerInput(locked, kidsLocked) {
                    if (kidsLocked) {
                        detectTapGestures(onTap = { offset ->
                            kidParticles.add(offset)
                        })
                    } else if (locked) {
                        detectTapGestures(onTap = { lockHintVisible = !lockHintVisible })
                    } else detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = { offset ->
                            val current = latestPlayer
                            val side = when {
                                offset.x < size.width * 0.4f -> -1
                                offset.x > size.width * 0.6f -> 1
                                else -> 0
                            }
                            if (!doubleTapAllowed(side, gestureSettings)) return@detectTapGestures
                            if (side == 0) {
                                viewModel.togglePlayback()
                                showMessage(if (current.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (current.isPlaying) "Paused" else "Playing")
                            } else {
                                val interval = gestureSettings.doubleTapSeekSeconds
                                doubleTapTotalSeconds = if (doubleTapSide == side) doubleTapTotalSeconds + interval else interval
                                doubleTapSide = side
                                doubleTapAt = System.currentTimeMillis()
                                controlsVisible = false
                                viewModel.seekBy(side * interval * 1_000L)
                            }
                        },
                        onLongPress = {
                            val current = latestPlayer
                            if (gestureSettings.holdSpeedEnabled && current.isPlaying && holdBoostFrom == null) {
                                holdBoostFrom = current.speed
                                viewModel.setSpeed(HOLD_SPEED)
                                gestureActive = true
                                showMessage(Icons.Rounded.FastForward, "${formatSpeed(HOLD_SPEED)} speed")
                            }
                        },
                        onPress = {
                            try {
                                tryAwaitRelease()
                            } finally {
                                holdBoostFrom?.let { previous ->
                                    viewModel.setSpeed(previous)
                                    holdBoostFrom = null
                                    gestureActive = false
                                }
                            }
                        },
                    )
                }
                .pointerInput(media?.uri, locked, kidsLocked, settings.videoGestureSensitivity) {
                    try {
                        if (locked || kidsLocked) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = true)
                            val edgeGuard = 24.dp.toPx()
                            val fromEdge = down.position.y < edgeGuard || down.position.y > size.height - edgeGuard
                            var mode = DragMode.NONE
                            var captionTravel = Offset.Zero
                            var captionScale = 1f
                            var jumpLine = false
                            var travel = Offset.Zero
                            var seekStart = 0L
                            var seekTarget = 0L
                            var level = 0f
                            var volumeMax = 1
                            var lastStep = -1
                            var lastBoost = 1f
                            do {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change?.isConsumed == true && mode == DragMode.NONE) break
                                if (pressed.size >= 2) {
                                    if (!mode.multiTouch) {
                                        val captions = down.position.y > size.height * 0.72f &&
                                            (latestPlayer.capabilities?.subtitleAppearance == true || latestPlayer.canJumpCaption()) &&
                                            latestPlayer.subtitleTracks.any { it.isSelected }
                                        if (!captions && !gestureSettings.gestureZoomEnabled) return@awaitEachGesture
                                        mode = if (captions) DragMode.CAPTION else DragMode.ZOOM
                                        gestureActive = true
                                        controlsVisible = false
                                    }
                                    val motion = event.calculatePan()
                                    val scale = event.calculateZoom()
                                    if (mode == DragMode.CAPTION) {
                                        captionTravel += motion
                                        captionScale *= scale
                                        jumpLine = isCaptionSwipe(captionTravel.x, captionTravel.y, captionScale, 48.dp.toPx()) &&
                                            latestPlayer.canJumpCaption()
                                        if (jumpLine) {
                                            captionDraft = null
                                            feedback = GestureFeedback.Message(Icons.Rounded.ClosedCaption, if (captionTravel.x > 0) "Next line" else "Previous line")
                                        } else if (latestPlayer.capabilities?.subtitleAppearance == true) {
                                            val draft = adjustCaption(latestCaption, captionScale, captionTravel.y / size.height)
                                            captionDraft = draft
                                            feedback = GestureFeedback.Message(Icons.Rounded.ClosedCaption, "${draft.textSizeSp.roundToInt()} sp · ${(draft.positionFraction * 100).roundToInt()}%")
                                        }
                                    } else {
                                        zoom = (zoom * scale).coerceIn(1f, 4f)
                                        val limit = (zoom - 1f) / 2f
                                        pan = Offset(
                                            (pan.x + motion.x / size.width).coerceIn(-limit, limit),
                                            (pan.y + motion.y / size.height).coerceIn(-limit, limit),
                                        )
                                        feedback = GestureFeedback.Message(Icons.Rounded.ZoomIn, "Zoom ${(zoom * 100).roundToInt()}%")
                                    }
                                    event.changes.forEach { it.consume() }
                                } else if (change != null && !mode.multiTouch && !fromEdge) {
                                    val delta = change.positionChange()
                                    if (mode == DragMode.SPEED) travel += delta
                                    if (mode == DragMode.NONE) {
                                        travel += delta
                                        if (travel.getDistance() > viewConfiguration.touchSlop) {
                                            val current = latestPlayer
                                            mode = if (abs(travel.x) > abs(travel.y)) {
                                                if (gestureSettings.gestureSeekEnabled && current.durationMillis > 0) DragMode.SEEK else DragMode.NONE
                                            } else {
                                                verticalGesture(down.position.x / size.width, gestureSettings)
                                            }
                                            if (mode == DragMode.NONE) return@awaitEachGesture
                                            when (mode) {
                                                DragMode.SEEK -> {
                                                    seekStart = viewModel.state.value.positionMillis
                                                    seekTarget = seekStart
                                                    viewModel.seek.beginScrub(seekStart)
                                                }
                                                DragMode.SPEED -> level = current.speed
                                                DragMode.BRIGHTNESS -> level = activity?.currentWindowBrightness() ?: 0.5f
                                                // 0..1 is the device volume; 1..2 is the software boost above it.
                                                DragMode.VOLUME -> {
                                                    volumeMax = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                                    lastStep = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                                    lastBoost = viewModel.boost
                                                    level = lastStep.toFloat() / volumeMax + (lastBoost - 1f)
                                                }
                                                else -> Unit
                                            }
                                            gestureActive = mode != DragMode.NONE
                                            if (gestureActive) controlsVisible = false
                                        }
                                    }
                                    when (mode) {
                                        DragMode.SEEK -> {
                                            val duration = latestPlayer.durationMillis
                                            // Proportional swipe span: smooth on short clips (<=90s) and long movies alike.
                                            val baseSpan = minOf(duration.coerceAtLeast(1L), maxOf(90_000L, duration / 3))
                                            val span = baseSpan * settings.videoGestureSensitivity
                                            seekTarget = (seekTarget + (delta.x / size.width * span).toLong()).coerceIn(0, duration)
                                            viewModel.seek.moveScrub(seekTarget)
                                            feedback = GestureFeedback.Seek(seekTarget, seekTarget - seekStart, duration)
                                        }
                                        DragMode.SPEED -> {
                                            val speed = swipeSpeed(level, travel.y / size.height, settings.videoGestureSensitivity)
                                            feedback = GestureFeedback.Message(Icons.Rounded.Speed, formatSpeed(speed))
                                        }
                                        DragMode.BRIGHTNESS -> {
                                            level = (level - delta.y / size.height * 1.4f * settings.videoGestureSensitivity).coerceIn(0.01f, 1f)
                                            activity?.setWindowBrightness(level)
                                            feedback = GestureFeedback.Level(
                                                icon = if (level < 0.4f) Icons.Rounded.BrightnessLow else Icons.Rounded.BrightnessHigh,
                                                percent = (level * 100).roundToInt(),
                                                fraction = level,
                                                isVolume = false,
                                            )
                                        }
                                        DragMode.VOLUME -> {
                                            level = (level - delta.y / size.height * 1.4f * settings.videoGestureSensitivity)
                                                .coerceIn(0f, AndroidAudioEnhancementController.MAX_BOOST)
                                            val steps = (level.coerceAtMost(1f) * volumeMax).roundToInt()
                                            if (steps != lastStep) {
                                                lastStep = audioManager.tryMusicVolume(steps)
                                                if (lastStep != steps) level = lastStep.toFloat() / volumeMax
                                            }
                                            val boost = level.coerceAtLeast(1f)
                                            if (boost != lastBoost) {
                                                viewModel.setBoost(boost)
                                                lastBoost = boost
                                            }
                                            feedback = GestureFeedback.Level(
                                                icon = if (steps == 0) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                                percent = (level * 100).roundToInt(),
                                                fraction = level / AndroidAudioEnhancementController.MAX_BOOST,
                                                isVolume = true,
                                            )
                                        }
                                        else -> Unit
                                    }
                                    if (mode != DragMode.NONE) change.consume()
                                }
                            } while (event.changes.any { it.pressed })
                            if (mode == DragMode.SPEED) {
                                viewModel.setSpeed(swipeSpeed(level, travel.y / size.height, settings.videoGestureSensitivity))
                            }
                            if (mode == DragMode.SEEK) {
                                viewModel.seek.finishScrub(seekTarget, android.os.SystemClock.elapsedRealtime())
                            }
                            if (mode == DragMode.CAPTION) {
                                if (jumpLine) {
                                    val offset = if (latestPlayer.capabilities?.subtitleDelay == true) captionDelay else 0L
                                    viewModel.jumpCaption(captionTravel.x > 0, offset)
                                }
                                captionDraft?.takeIf { it != latestCaption }?.let(saveCaption)
                                captionDraft = null
                            }
                            if (mode != DragMode.NONE) gestureActive = false
                        }
                    } finally {
                        viewModel.seek.cancelScrub()
                        captionDraft = null
                        gestureActive = false
                    }
                },
        ) {
            val videoModifier = when (aspect) {
                VideoAspect.RATIO_16_9 -> Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(16f / 9f)
                VideoAspect.RATIO_4_3 -> Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(4f / 3f)
                else -> Modifier.fillMaxSize()
            }
            if (controller != null) AndroidView(
                factory = {
                    PlayerView(it).apply {
                        useController = false
                        // The session adapter does not relay first-frame events, so the default black
                        // shutter would never lift; the surface already sits on a black background.
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                        this.player = controller
                    }
                },
                update = {
                    it.player = controller
                    it.resizeMode = aspect.resizeMode
                    it.subtitleView?.applySubtitleAppearance(captionDraft ?: settings.subtitleAppearance)
                },
                modifier = videoModifier.graphicsLayer {
                    rotationZ = videoRotation.degrees.toFloat()
                    val turnFit = videoRotation.fitScale(size.width, size.height, videoAspect.takeIf { it > 0f } ?: DEFAULT_VIDEO_ASPECT)
                    translationX = pan.x * size.width
                    translationY = pan.y * size.height
                    scaleX = zoom * turnFit
                    scaleY = zoom * turnFit
                    val crop = player.videoCrop
                    val rect = crop?.rect
                    if (rect != null && aspect == VideoAspect.FIT) {
                        val fit = VideoCropMath.transform(size.width, size.height, crop.sourceWidth, crop.sourceHeight, rect)
                        scaleX = zoom * fit.scale * turnFit
                        scaleY = zoom * fit.scale * turnFit
                        translationX += fit.translateX * zoom
                        translationY += fit.translateY * zoom
                    }
                },
            )
            player.errorMessage?.let { message ->
                Surface(
                    Modifier.align(Alignment.Center).padding(32.dp).widthIn(max = 420.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xE6202024),
                    contentColor = Color.White,
                ) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Can't play this video", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(message, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.72f))
                    }
                }
            }
            if (doubleTapSide != 0) DoubleTapSeekIndicator(doubleTapSide, doubleTapTotalSeconds)
            feedback?.let { GestureFeedbackOverlay(it) }

            if (nightModeDim > 0f) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = nightModeDim)))
            }

            if (kidsLocked) {
                Box(Modifier.fillMaxSize()) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        kidParticles.forEach { pt ->
                            drawCircle(Color(0xFFFFD54F), radius = 28f, center = pt)
                            drawCircle(Color(0xFFFF5252), radius = 14f, center = pt)
                        }
                    }
                    Surface(
                        onClick = { kidsLocked = false; controlsVisible = true },
                        modifier = Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(24.dp),
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.25f),
                        contentColor = Color.White,
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LockOpen, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Kids Lock (Tap to unlock)", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            } else if (inPictureInPicture) {
                // Picture-in-picture shows only the video; the system provides its own controls.
            } else if (locked) {
                AnimatedVisibility(lockHintVisible, Modifier.align(Alignment.CenterStart), enter = fadeIn(), exit = fadeOut()) {
                    Surface(
                        onClick = { locked = false; lockHintVisible = false; controlsVisible = true },
                        modifier = Modifier.safeDrawingPadding().padding(24.dp),
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White,
                    ) {
                        Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LockOpen, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Tap to unlock", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            } else {
                val sleepTimerState by viewModel.sleepTimerState.collectAsStateWithLifecycle()
                val sleepRemainingLabel = when {
                    sleepTimerState.remainingMillis != null -> formatClock(sleepTimerState.remainingMillis!!)
                    sleepTimerState.stopAfterCurrent -> "End"
                    else -> null
                }
                val controls: @Composable () -> Unit = {
                    VideoControls(
                        player = player,
                        media = media,
                        aspect = aspect,
                        showRemaining = showRemaining,
                        sleepRemainingLabel = sleepRemainingLabel,
                        supportsPictureInPicture = supportsPictureInPicture,
                        hasSubtitles = player.subtitleTracks.isNotEmpty() || player.capabilities?.externalSubtitles == true,
                        onInteraction = { controlsInteraction++ },
                        onMenuVisibility = { controlsMenuOpen = it },
                        onClose = onDismiss,
                        onToggle = viewModel::togglePlayback,
                        onPrevious = viewModel::previous,
                        onNext = viewModel::next,
                        timeline = viewModel.state,
                        seekController = viewModel.seek,
                        onSkip = { seconds -> viewModel.seekBy(seconds * 1_000L) },
                        onToggleRemaining = { showRemaining = !showRemaining },
                        onLock = {
                            locked = true
                            controlsVisible = false
                            lockHintVisible = true
                        },
                        onKidsLock = {
                            kidsLocked = true
                            controlsVisible = false
                        },
                        onOrientationLock = {
                            val newOrientation = if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            }
                            activity?.requestedOrientation = newOrientation
                            val isLandscape = newOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            showMessage(
                                if (isLandscape) Icons.Rounded.ScreenRotation else Icons.Rounded.ScreenRotationAlt,
                                if (isLandscape) "Landscape" else "Portrait",
                            )
                        },
                        videoRotation = videoRotation,
                        onRotateVideo = {
                            videoRotation = videoRotation.next()
                            showMessage(Icons.Rounded.ScreenRotationAlt, "Video ${videoRotation.label}")
                        },
                        onSleepTimer = { sleepSheetVisible = true },
                        onCast = { castSheetVisible = true },
                        onListenAsAudio = {
                            viewModel.setVideoEnabled(false)
                            onListenAsAudio()
                        },
                        onAspect = {
                            aspect = VideoAspect.entries[(aspect.ordinal + 1) % VideoAspect.entries.size]
                            zoom = 1f
                            pan = Offset.Zero
                            showMessage(Icons.Rounded.AspectRatio, aspect.label)
                        },
                        onPip = onEnterPictureInPicture,
                        onPopup = {
                            activity?.let { act ->
                                dev.vimivo.platform.android.playback.AndroidFloatingPlayerService.start(act)
                            }
                            onDismiss()
                        },
                        onPanel = { panel = it },
                    )
                }
                if (LocalReducedMotion.current) {
                    if (controlsVisible) controls()
                } else AnimatedVisibility(
                    controlsVisible,
                    enter = fadeIn(androidx.compose.animation.core.tween(180)),
                    exit = fadeOut(androidx.compose.animation.core.tween(220)),
                ) { controls() }
            }
        }
    }
    if (castSheetVisible) {
        CastSheet(
            session = castSession,
            media = media,
            onPausePlayback = { if (player.isPlaying) viewModel.togglePlayback() },
            onDismiss = { castSheetVisible = false },
        )
    }
    if (sleepSheetVisible) {
        dev.vimivo.platform.android.ui.components.BottomSheet({ sleepSheetVisible = false }) {
            SleepTimerContent(viewModel) { sleepSheetVisible = false }
        }
    }
    panel?.let { selected ->
        VideoSettingsSheet(
            selected,
            player,
            media,
            aspect,
            settings,
            nightModeDim = nightModeDim,
            onNightModeDimChange = { nightModeDim = it },
            onKidsLock = {
                kidsLocked = true
                panel = null
            },
            onAspect = { aspect = it; zoom = 1f; pan = Offset.Zero },
            onSensitivity = onGestureSensitivity,
            onPreferredSubtitleLanguage = onPreferredSubtitleLanguage,
            onPreferredAudioLanguage = onPreferredAudioLanguage,
            onSubtitlesEnabled = onSubtitlesEnabled,
            onSubtitleDelay = onSubtitleDelay,
            onAudioDelay = onAudioDelay,
            onSubtitleAppearance = onSubtitleAppearance,
            onOpenSubtitle = {
                subtitlePicker.launch(
                    arrayOf("application/x-subrip", "text/vtt", "text/x-ssa", "text/plain", "application/octet-stream"),
                )
            },
            viewModel = viewModel,
            thumbnails = thumbnails,
            onPanelRequest = { panel = it },
            onDismiss = { panel = null },
        )
    }
}

private val TopScrim = Brush.verticalGradient(
    0f to Color(0xD9000000),
    0.65f to Color(0x66000000),
    1f to Color.Transparent,
)
private val BottomScrim = Brush.verticalGradient(
    0f to Color.Transparent,
    0.32f to Color(0x73000000),
    1f to Color(0xEB000000),
)
private const val TABULAR_FIGURES = "tnum"
private const val DEFAULT_VIDEO_ASPECT = 16f / 9f

@Composable
private fun VideoControls(
    player: PlaybackUiState,
    timeline: kotlinx.coroutines.flow.StateFlow<PlaybackUiState>,
    media: MediaItem?,
    aspect: VideoAspect,
    showRemaining: Boolean,
    sleepRemainingLabel: String?,
    supportsPictureInPicture: Boolean,
    hasSubtitles: Boolean,
    onInteraction: () -> Unit,
    onMenuVisibility: (Boolean) -> Unit,
    onClose: () -> Unit,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    seekController: dev.vimivo.playback.SeekController,
    onSkip: (Int) -> Unit,
    onToggleRemaining: () -> Unit,
    onLock: () -> Unit,
    onKidsLock: () -> Unit,
    onOrientationLock: () -> Unit,
    videoRotation: VideoRotation,
    onRotateVideo: () -> Unit,
    onSleepTimer: () -> Unit,
    onListenAsAudio: () -> Unit,
    onCast: () -> Unit,
    onAspect: () -> Unit,
    onPip: () -> Unit,
    onPopup: () -> Unit,
    onPanel: (PlayerPanel) -> Unit,
) {
    val opaqueControls = dev.vimivo.ui.theme.LocalReducedTransparency.current
    val hasQueue = player.queue.size > 1
    val wide = LocalConfiguration.current.screenWidthDp >= 540
    val compactHeader = LocalConfiguration.current.screenWidthDp < 380
    var moreOpen by remember { mutableStateOf(false) }
    val interact by rememberUpdatedState(onInteraction)
    DisposableEffect(Unit) { onDispose { onMenuVisibility(false) } }
    val interactionModifier = Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press || event.type == PointerEventType.Release) interact()
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        // Subtle full-screen dim when HUD is open so centered transport pops effortlessly over bright scenes
        if (!opaqueControls) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.24f)),
            )
        }

        // Top Bar: Ultra-clean minimal feathered header
        Row(
            Modifier.fillMaxWidth().background(if (opaqueControls) Color.Black else Color.Transparent)
                .background(TopScrim).safeDrawingPadding()
                .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 24.dp)
                .then(interactionModifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Close video", onClick = onClose)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(
                    media?.title.orEmpty(),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                videoSubtitle(player, media)?.let {
                    Text(it, color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                }
            }
            if (!compactHeader && player.audioTracks.size > 1) {
                PlayerIconButton(Icons.Rounded.Audiotrack, "Audio track") { onPanel(PlayerPanel.AUDIO) }
            }
            if (hasSubtitles) PlayerIconButton(Icons.Rounded.ClosedCaption, "Subtitles") { onPanel(PlayerPanel.SUBTITLES) }
            PlayerIconButton(Icons.Rounded.ScreenRotation, "Rotate orientation", onClick = onOrientationLock)
            Box {
                fun closeMenu() {
                    moreOpen = false
                    onMenuVisibility(false)
                }
                PlayerIconButton(Icons.Rounded.MoreVert, "Video options") {
                    moreOpen = true
                    onMenuVisibility(true)
                }
                if (moreOpen) BottomSheet(::closeMenu) {
                    MenuHeading(Icons.Outlined.Tune, "Video options")
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                        val count = ((maxWidth.value + 8) / (156 * fontScale.coerceAtLeast(1f))).toInt().coerceIn(1, 4)
                        val cell = (maxWidth - 8.dp * (count - 1)) / count
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "Playback & Display",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                VideoMenuAction(
                                    cell,
                                    "Speed · ${formatSpeed(player.speed)}",
                                    Icons.Rounded.Speed,
                                    ::closeMenu,
                                ) { onPanel(PlayerPanel.SPEED) }
                                VideoMenuAction(cell, "Playback settings", Icons.Outlined.Settings, ::closeMenu) { onPanel(PlayerPanel.ALL) }
                                VideoMenuAction(cell, "Video tools", Icons.Outlined.AutoFixHigh, ::closeMenu) { onPanel(PlayerPanel.TOOLS) }
                                VideoMenuAction(cell, "Decoder · ${player.decoderMode.name}", Icons.Rounded.Build, ::closeMenu) { onPanel(PlayerPanel.DECODER) }
                                VideoMenuAction(cell, "Rotate · ${videoRotation.label}", Icons.Rounded.ScreenRotationAlt, ::closeMenu, onRotateVideo)
                                if (hasQueue) VideoMenuAction(cell, "Next up", Icons.AutoMirrored.Rounded.QueueMusic, ::closeMenu) { onPanel(PlayerPanel.QUEUE) }
                                if (player.audioTracks.size > 1) {
                                    VideoMenuAction(cell, "Audio track", Icons.Rounded.Audiotrack, ::closeMenu) { onPanel(PlayerPanel.AUDIO) }
                                }
                                VideoMenuAction(cell, "Bookmarks & A–B", Icons.Outlined.BookmarkAdd, ::closeMenu) { onPanel(PlayerPanel.MARKS) }
                                VideoMenuAction(
                                    cell,
                                    if (sleepRemainingLabel != null) "Sleep · $sleepRemainingLabel" else "Sleep timer",
                                    Icons.Outlined.Bedtime,
                                    ::closeMenu,
                                    onSleepTimer,
                                )
                            }
                            Text(
                                "Window, Audio & Casting",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                            )
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (supportsPictureInPicture) {
                                    VideoMenuAction(cell, "Picture in picture", Icons.Rounded.PictureInPictureAlt, ::closeMenu, onPip)
                                }
                                VideoMenuAction(cell, "Floating player", Icons.AutoMirrored.Outlined.OpenInNew, ::closeMenu, onPopup)
                                VideoMenuAction(cell, "Cast to TV", Icons.Outlined.Cast, ::closeMenu, onCast)
                                VideoMenuAction(cell, "Listen as audio", Icons.Outlined.Headphones, ::closeMenu, onListenAsAudio)
                                VideoMenuAction(cell, "Kids lock", Icons.Rounded.ChildCare, ::closeMenu, onKidsLock)
                            }
                        }
                    }
                }
            }
        }

        // Center Floating Transport Overlay (Both Portrait & Landscape): Tap-to-show, auto-hides cleanly!
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .then(interactionModifier),
            horizontalArrangement = Arrangement.spacedBy(if (wide) 36.dp else 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasQueue && wide) {
                PlayerIconButton(
                    Icons.Rounded.SkipPrevious,
                    "Previous",
                    enabled = player.currentIndex > 0,
                    size = 26,
                    onClick = onPrevious,
                )
            }
            PlayerIconButton(Icons.Rounded.Replay10, "Back 10 seconds", size = 28) { onSkip(-10) }
            MobilePlayButton(player.isPlaying, onToggle, onVideo = true)
            PlayerIconButton(Icons.Rounded.Forward10, "Forward 10 seconds", size = 28) { onSkip(10) }
            if (hasQueue && wide) {
                PlayerIconButton(
                    Icons.Rounded.SkipNext,
                    "Next",
                    enabled = player.currentIndex < player.queue.lastIndex,
                    size = 26,
                    onClick = onNext,
                )
            }
        }

        // Bottom Bar: Ultra-slim transparent feathered seekbar + minimal utility row (zero bulky box blocking video/subtitles!)
        val customSpeed = kotlin.math.abs(player.speed - 1.0f) > 0.01f
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(if (opaqueControls) Color.Black else Color.Transparent)
                .background(BottomScrim)
                .safeDrawingPadding()
                .padding(
                    start = if (wide) 24.dp else 16.dp,
                    end = if (wide) 24.dp else 16.dp,
                    top = 24.dp,
                    bottom = if (wide) 10.dp else 8.dp,
                )
                .then(interactionModifier),
        ) {
            VideoSeekBar(timeline, showRemaining, seekController, onToggleRemaining)
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PlayerIconButton(Icons.Rounded.Lock, "Lock screen controls", size = 20, onClick = onLock)
                if (hasQueue) {
                    PlayerIconButton(Icons.AutoMirrored.Rounded.QueueMusic, "Next up", size = 20) { onPanel(PlayerPanel.QUEUE) }
                }
                Spacer(Modifier.weight(1f))
                if (sleepRemainingLabel != null) {
                    PlayerPill(
                        icon = Icons.Outlined.Bedtime,
                        label = sleepRemainingLabel,
                        description = "Sleep timer $sleepRemainingLabel",
                        highlighted = true,
                        onClick = onSleepTimer,
                    )
                }
                // Only show speed pill on-screen when user actively changed speed away from 1.0x (keeps 1.0x cinema view spotless!)
                if (customSpeed) {
                    PlayerPill(
                        icon = Icons.Rounded.Speed,
                        label = formatSpeed(player.speed),
                        description = "Playback speed ${formatSpeed(player.speed)}",
                        highlighted = true,
                    ) { onPanel(PlayerPanel.SPEED) }
                }
                PlayerIconButton(Icons.Rounded.AspectRatio, "Aspect ratio ${aspect.label}", size = 20, onClick = onAspect)
            }
        }
    }
}

@Composable
private fun VideoMenuAction(
    width: androidx.compose.ui.unit.Dp,
    label: String,
    icon: ImageVector,
    onDismiss: () -> Unit,
    onClick: () -> Unit,
) {
    Surface(
        onClick = { onDismiss(); onClick() },
        modifier = Modifier.width(width).heightIn(min = 58.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun VideoSeekBar(
    timeline: kotlinx.coroutines.flow.StateFlow<PlaybackUiState>,
    showRemaining: Boolean,
    seekController: dev.vimivo.playback.SeekController,
    onToggleRemaining: () -> Unit,
) {
    val player by timeline.collectAsStateWithLifecycle()
    val seekState = seekController.state.collectAsStateWithLifecycle()
    val elapsedSeconds by remember(seekState) {
        androidx.compose.runtime.derivedStateOf { (seekState.value.overrideMillis ?: player.positionMillis) / 1_000 }
    }
    val remainingSeconds by remember(seekState) {
        androidx.compose.runtime.derivedStateOf {
            (player.durationMillis - (seekState.value.overrideMillis ?: player.positionMillis)).coerceAtLeast(0) / 1_000
        }
    }
    val scrubbingMs = seekState.value.scrubMillis
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (scrubbingMs != null && player.durationMillis > 0) {
            Text(
                text = "${dev.vimivo.playback.TimelineGeometry.clockLabel(scrubbingMs, player.durationMillis)} / ${formatVideoTime(player.durationMillis)}",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFeatureSettings = TABULAR_FIGURES,
                    fontWeight = FontWeight.SemiBold,
                    shadow = androidx.compose.ui.graphics.Shadow(
                        color = Color(0xD9000000),
                        offset = Offset(0f, 2f),
                        blurRadius = 10f,
                    ),
                ),
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                dev.vimivo.playback.TimelineGeometry.clockLabel(elapsedSeconds * 1_000, player.durationMillis),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TABULAR_FIGURES),
            )
            VimivoTimeline(
                mediaId = player.current?.mediaId,
                playing = player.isPlaying,
                speed = player.speed,
                positionMillis = player.positionMillis,
                durationMillis = player.durationMillis,
                bufferedPositionMillis = player.bufferedPositionMillis,
                seekController = seekController,
                alwaysShowThumb = true,
                playedColor = Color(0xFF55CEFF),
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
            )
            Text(
                if (showRemaining) "−" + dev.vimivo.playback.TimelineGeometry.clockLabel(remainingSeconds * 1_000, player.durationMillis) else formatVideoTime(player.durationMillis),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TABULAR_FIGURES),
                modifier = Modifier
                    .clickable(enabled = player.durationMillis > 0, onClickLabel = "Toggle remaining time", onClick = onToggleRemaining)
                    .widthIn(min = 48.dp).heightIn(min = 48.dp).wrapContentSize(Alignment.CenterEnd),
            )
        }
    }
}

@Composable
private fun PlayerIconButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    size: Int = 22,
    glassBackdrop: Boolean = false,
    onClick: () -> Unit,
) {
    val reduced = dev.vimivo.ui.theme.LocalReducedTransparency.current
    val circleSize = if (size >= 26) 46.dp else 38.dp
    IconButton(onClick, enabled = enabled, modifier = Modifier.size(if (size >= 26) 52.dp else 46.dp)) {
        if (glassBackdrop) {
            Surface(
                shape = CircleShape,
                color = if (reduced) Color(0xCC131B28) else Color(0x4D0D1522),
                border = androidx.compose.foundation.BorderStroke(
                    0.75.dp,
                    Color.White.copy(alpha = if (enabled) 0.16f else 0.06f),
                ),
                modifier = Modifier.size(circleSize),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        icon,
                        description,
                        tint = Color.White.copy(alpha = if (enabled) 1f else 0.35f),
                        modifier = Modifier.size(size.dp),
                    )
                }
            }
        } else {
            Icon(
                icon,
                description,
                tint = Color.White.copy(alpha = if (enabled) 1f else 0.35f),
                modifier = Modifier.size(size.dp),
            )
        }
    }
}

@Composable
private fun PlayerPill(
    icon: ImageVector,
    label: String,
    description: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    // Sleek 34dp visual glass capsule centered inside a 48dp accessible hit target so it aligns cleanly with icons.
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = when {
                dev.vimivo.ui.theme.LocalReducedTransparency.current -> Color(0xFF1C2B40)
                highlighted -> Color(0xCC12304C)
                else -> Color(0xB80E1B2E)
            },
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                if (highlighted) Color(0xB855CEFF) else Color(0x6679DEFF),
            ),
            contentColor = Color.White,
            modifier = Modifier.widthIn(max = 112.dp),
        ) {
            Row(
                Modifier.background(Brush.verticalGradient(listOf(Color(0x28FFFFFF), Color.Transparent)))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, null, Modifier.size(16.dp), tint = if (highlighted) Color(0xFF55CEFF) else Color(0xFF7BE4FF))
                Spacer(Modifier.width(5.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = TABULAR_FIGURES,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private val CinemaTextShadow = androidx.compose.ui.graphics.Shadow(
    color = Color(0xE6000000),
    offset = Offset(0f, 2f),
    blurRadius = 12f,
)

@Composable
private fun ShadowedHudIcon(icon: ImageVector, tint: Color, size: androidx.compose.ui.unit.Dp) {
    Box(contentAlignment = Alignment.Center) {
        Icon(
            icon,
            null,
            tint = Color(0x99000000),
            modifier = Modifier.size(size).graphicsLayer { translationY = 2f },
        )
        Icon(icon, null, tint = tint, modifier = Modifier.size(size))
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.GestureFeedbackOverlay(feedback: GestureFeedback) {
    val wide = LocalConfiguration.current.screenWidthDp >= 540
    when (feedback) {
        is GestureFeedback.Seek -> Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                formatVideoTime(feedback.targetMillis),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFeatureSettings = TABULAR_FIGURES,
                    fontWeight = FontWeight.Bold,
                    shadow = CinemaTextShadow,
                ),
                color = Color.White,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val isForward = feedback.deltaMillis >= 0
                Text(
                    (if (isForward) "+" else "−") + formatVideoTime(abs(feedback.deltaMillis)),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFeatureSettings = TABULAR_FIGURES,
                        fontWeight = FontWeight.SemiBold,
                        shadow = CinemaTextShadow,
                    ),
                    color = if (isForward) Color(0xFF55CEFF) else Color(0xFFFBBF24),
                )
                Text(
                    "  /  ${formatVideoTime(feedback.durationMillis)}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFeatureSettings = TABULAR_FIGURES,
                        fontWeight = FontWeight.Medium,
                        shadow = CinemaTextShadow,
                    ),
                    color = Color.White.copy(alpha = 0.80f),
                )
            }
        }
        is GestureFeedback.Level -> {
            val isBoost = feedback.isVolume && feedback.percent > 100
            val activeColor = when {
                isBoost -> Color(0xFFFBBF24)
                feedback.isVolume -> Color(0xFF55CEFF)
                else -> Color.White
            }
            val edgeAlign = if (feedback.isVolume) Alignment.CenterEnd else Alignment.CenterStart
            val sideInset = if (wide) 36.dp else 22.dp
            Column(
                modifier = Modifier
                    .align(edgeAlign)
                    .safeDrawingPadding()
                    .padding(horizontal = sideInset),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ShadowedHudIcon(feedback.icon, activeColor, 22.dp)
                Spacer(Modifier.height(10.dp))
                androidx.compose.foundation.Canvas(
                    modifier = Modifier.width(6.dp).height(if (wide) 118.dp else 136.dp),
                ) {
                    val radius = androidx.compose.ui.geometry.CornerRadius(size.width / 2f, size.width / 2f)
                    // Subtle dark halo behind the slim track keeps it legible on pure white scenes without any card box.
                    drawRoundRect(
                        color = Color(0x66000000),
                        topLeft = Offset(-1.5f, -1.5f),
                        size = androidx.compose.ui.geometry.Size(size.width + 3f, size.height + 3f),
                        cornerRadius = radius,
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.28f),
                        cornerRadius = radius,
                    )
                    val filled = (size.height * feedback.fraction.coerceIn(0f, 1f))
                    if (filled > 0f) {
                        drawRoundRect(
                            color = activeColor,
                            topLeft = Offset(0f, size.height - filled),
                            size = androidx.compose.ui.geometry.Size(size.width, filled),
                            cornerRadius = radius,
                        )
                    }
                    // Subtle 100% reference notch on Volume bar so normal vs boost range is immediately intuitive.
                    if (feedback.isVolume) {
                        val midY = size.height * 0.5f
                        drawLine(
                            color = Color(0xB3000000),
                            start = Offset(0f, midY),
                            end = Offset(size.width, midY),
                            strokeWidth = 2f,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "${feedback.percent}%",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = TABULAR_FIGURES,
                        fontWeight = FontWeight.SemiBold,
                        shadow = CinemaTextShadow,
                    ),
                    color = if (isBoost) Color(0xFFFBBF24) else Color.White,
                )
            }
        }
        is GestureFeedback.Message -> Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = if (wide) 22.dp else 32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            feedback.icon?.let {
                ShadowedHudIcon(it, Color(0xFF55CEFF), 19.dp)
                Spacer(Modifier.width(7.dp))
            }
            Text(
                feedback.text,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFeatureSettings = TABULAR_FIGURES,
                    fontWeight = FontWeight.SemiBold,
                    shadow = CinemaTextShadow,
                ),
                color = Color.White,
            )
        }
    }
}

@Composable
private fun DoubleTapSeekIndicator(side: Int, seconds: Int) {
    val forward = side > 0
    Box(Modifier.fillMaxSize(), contentAlignment = if (forward) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(0.34f).background(
                Color.White.copy(alpha = 0.08f),
                if (forward) RoundedCornerShape(topStartPercent = 50, bottomStartPercent = 50) else RoundedCornerShape(topEndPercent = 50, bottomEndPercent = 50),
            ),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ShadowedHudIcon(
                    if (forward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                    Color.White,
                    34.dp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${if (forward) "+" else "−"}${seconds}s",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = TABULAR_FIGURES,
                        fontWeight = FontWeight.Bold,
                        shadow = CinemaTextShadow,
                    ),
                )
            }
        }
    }
}

private fun videoSubtitle(player: PlaybackUiState, media: MediaItem?): String? {
    val parts = buildList {
        if (player.queue.size > 1) add("${player.currentIndex + 1} of ${player.queue.size}")
        media?.let { item -> item.width?.let { w -> item.height?.let { h -> add(resolutionLabel(w, h)) } } }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString("  ·  ")
}

private fun resolutionLabel(width: Int, height: Int): String = when (minOf(width, height)) {
    in 2_000..Int.MAX_VALUE -> "4K"
    in 1_400 until 2_000 -> "1440p"
    in 1_000 until 1_400 -> "1080p"
    in 700 until 1_000 -> "720p"
    else -> "${minOf(width, height)}p"
}

private fun VideoRotationBehavior.toRequestedOrientation(): Int = when (this) {
    VideoRotationBehavior.FOLLOW_SYSTEM -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    VideoRotationBehavior.SENSOR -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
    VideoRotationBehavior.LOCK_CURRENT -> ActivityInfo.SCREEN_ORIENTATION_LOCKED
}

private fun Activity.currentWindowBrightness(): Float {
    val override = window.attributes.screenBrightness
    if (override >= 0f) return override
    return runCatching { Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f }
        .getOrDefault(0.5f)
}

private fun AudioManager.tryMusicVolume(step: Int): Int {
    if (!isVolumeFixed) {
        try {
            setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
        } catch (denied: SecurityException) {
            android.util.Log.w("Vimivo", "Music volume change denied", denied)
        }
    }
    return getStreamVolume(AudioManager.STREAM_MUSIC)
}

private fun Activity.setWindowBrightness(value: Float) {
    val previous = window.attributes.screenBrightness
    if (value >= 0f && previous >= 0f && (previous * 100).roundToInt() == (value * 100).roundToInt()) return
    window.attributes = window.attributes.apply { screenBrightness = value }
}

internal fun formatSpeed(speed: Float): String =
    if (speed % 1f == 0f) "%.1f×".format(speed) else "%s×".format(speed.toString().trimEnd('0'))

@Composable
private fun VideoSettingsSheet(
    panel: PlayerPanel,
    player: PlaybackUiState,
    media: MediaItem?,
    aspect: VideoAspect,
    settings: AppSettings,
    nightModeDim: Float,
    onNightModeDimChange: (Float) -> Unit,
    onKidsLock: () -> Unit,
    onAspect: (VideoAspect) -> Unit,
    onSensitivity: (Float) -> Unit,
    onPreferredSubtitleLanguage: (String) -> Unit,
    onPreferredAudioLanguage: (String) -> Unit,
    onSubtitlesEnabled: (Boolean) -> Unit,
    onSubtitleDelay: (Long) -> Unit,
    onAudioDelay: (Long) -> Unit,
    onSubtitleAppearance: (SubtitleAppearance) -> Unit,
    onOpenSubtitle: () -> Unit,
    viewModel: PlaybackViewModel,
    thumbnails: dev.vimivo.platform.android.library.AndroidThumbnailRepository,
    onPanelRequest: (PlayerPanel) -> Unit,
    onDismiss: () -> Unit,
) {
    val all = panel == PlayerPanel.ALL
    BottomSheet(onDismiss) {
        if (panel == PlayerPanel.MARKS) {
            val live by viewModel.state.collectAsStateWithLifecycle()
            MenuHeading(Icons.Outlined.BookmarkAdd, "Bookmarks & repeat")
            PlaybackBookmarks(live, viewModel, onDismiss)
            SettingsRow(Icons.Outlined.Repeat, "Loop video", checked = live.repeatMode == Player.REPEAT_MODE_ONE, onClick = viewModel::toggleLoop)
            RepeatRegion(live, viewModel, onDismiss)
            return@BottomSheet
        }
        if (panel == PlayerPanel.QUEUE) {
            NextUpList(player, viewModel, thumbnails, onDismiss)
            return@BottomSheet
        }
        if (panel == PlayerPanel.DECODER) {
            DecoderSection(player, viewModel, onDismiss)
            return@BottomSheet
        }
        if (panel == PlayerPanel.TOOLS) {
            ToolsSection(
                player = player,
                nightModeDim = nightModeDim,
                onNightModeDimChange = onNightModeDimChange,
                onKidsLock = onKidsLock,
                onPanelRequest = onPanelRequest,
                onDismiss = onDismiss,
                viewModel = viewModel,
            )
            return@BottomSheet
        }
        Text(
            when (panel) {
                PlayerPanel.ALL -> "Playback settings"
                PlayerPanel.SPEED -> "Playback speed"
                PlayerPanel.AUDIO -> "Audio"
                else -> "Subtitles"
            },
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
        if (all) PlaybackSummary(player, viewModel, onOpen = onPanelRequest)
        if (all || panel == PlayerPanel.SPEED) SpeedControls(player.speed, viewModel::setSpeed, showHeading = all)
        if (all || panel == PlayerPanel.AUDIO) AudioSection(player, settings, onPreferredAudioLanguage, onAudioDelay, viewModel)
        if (all || panel == PlayerPanel.SUBTITLES) SubtitleSection(
            player, settings, onPreferredSubtitleLanguage, onSubtitlesEnabled, onSubtitleDelay, onSubtitleAppearance, onOpenSubtitle, viewModel, showHeading = all,
        )
        if (all) GeneralSection(player, media, aspect, settings, onAspect, onSensitivity, viewModel, onPanelRequest)
    }
}

@Composable
private fun DecoderSection(
    player: PlaybackUiState,
    viewModel: PlaybackViewModel,
    onDismiss: () -> Unit,
) {
    Text(
        "Decoder Mode",
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
    )
    SettingsRow(
        icon = Icons.Outlined.Info,
        title = "Hardware (HW)",
        detail = "Standard Android hardware decoder (MediaCodec). Best battery and performance.",
        checked = player.decoderMode == dev.vimivo.playback.MobileDecoderMode.HW,
        onClick = {
            viewModel.setDecoderMode(dev.vimivo.playback.MobileDecoderMode.HW)
            onDismiss()
        },
    )
    SettingsRow(
        icon = Icons.Outlined.Info,
        title = "Hardware+ (HW+)",
        detail = "libmpv with hardware acceleration. Wider container and subtitle support.",
        checked = player.decoderMode == dev.vimivo.playback.MobileDecoderMode.HW_PLUS,
        onClick = {
            viewModel.setDecoderMode(dev.vimivo.playback.MobileDecoderMode.HW_PLUS)
            onDismiss()
        },
    )
    SettingsRow(
        icon = Icons.Outlined.Info,
        title = "Software (SW)",
        detail = "libmpv software decoding. Maximum compatibility for complex formats.",
        checked = player.decoderMode == dev.vimivo.playback.MobileDecoderMode.SW,
        onClick = {
            viewModel.setDecoderMode(dev.vimivo.playback.MobileDecoderMode.SW)
            onDismiss()
        },
    )
}

@Composable
private fun ToolsSection(
    player: PlaybackUiState,
    nightModeDim: Float,
    onNightModeDimChange: (Float) -> Unit,
    onKidsLock: () -> Unit,
    onPanelRequest: (PlayerPanel) -> Unit,
    onDismiss: () -> Unit,
    viewModel: PlaybackViewModel,
) {
    Text(
        "Tools & Effects",
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
    )
    MenuHeading(Icons.Rounded.Nightlight, "Night Mode")
    Text("Dim screen filter: ${(nightModeDim * 100).roundToInt()}%", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall)
    Slider(
        value = nightModeDim,
        onValueChange = onNightModeDimChange,
        valueRange = 0f..0.8f,
        modifier = Modifier.padding(horizontal = 20.dp),
    )
    SettingsRow(
        icon = Icons.Rounded.ChildCare,
        title = "Kids Lock",
        detail = "Locks touches and shows fun tap bubbles",
        onClick = onKidsLock,
    )
    SettingsRow(
        icon = Icons.Outlined.Speed,
        title = "Playback Speed",
        detail = formatSpeed(player.speed),
        onClick = { onPanelRequest(PlayerPanel.SPEED) },
    )
    SettingsRow(
        icon = Icons.AutoMirrored.Outlined.VolumeUp,
        title = "Audio Tracks & Sync",
        detail = "Select track, delay, and effects",
        onClick = { onPanelRequest(PlayerPanel.AUDIO) },
    )
    SettingsRow(
        icon = Icons.Outlined.Subtitles,
        title = "Subtitles",
        detail = "Tracks, sync, appearance, external files",
        onClick = { onPanelRequest(PlayerPanel.SUBTITLES) },
    )
    if (player.capabilities?.screenshots == true) {
        SettingsRow(
            icon = Icons.Outlined.Info,
            title = "Take Screenshot",
            detail = "Save frame to Pictures/Vimivo",
            onClick = {
                viewModel.saveSnapshot()
                onDismiss()
            },
        )
    }
}

/** The settings people reach for most, as rows that show their current value; each opens its own panel. */
@Composable
private fun PlaybackSummary(player: PlaybackUiState, viewModel: PlaybackViewModel, onOpen: (PlayerPanel) -> Unit) {
    val audio = player.audioTracks.firstOrNull { it.isSelected }
    val subtitle = player.subtitleTracks.firstOrNull { it.isSelected }
    SettingsRow(Icons.Outlined.Speed, "Speed", formatSpeed(player.speed)) { onOpen(PlayerPanel.SPEED) }
    SettingsRow(Icons.AutoMirrored.Outlined.VolumeUp, "Audio track", audio?.label?.takeUnless { it.equals("und", ignoreCase = true) } ?: "Default") { onOpen(PlayerPanel.AUDIO) }
    SettingsRow(Icons.Outlined.Info, "Subtitles", subtitle?.label ?: "Off") { onOpen(PlayerPanel.SUBTITLES) }
    SettingsRow(Icons.Outlined.Repeat, "Loop", checked = player.repeatMode == Player.REPEAT_MODE_ONE, onClick = viewModel::toggleLoop)
    if (player.queue.size > 1) SettingsRow(Icons.AutoMirrored.Outlined.QueueMusic, "Next up", "${player.queue.size} videos") { onOpen(PlayerPanel.QUEUE) }
}

@Composable
private fun SpeedControls(speed: Float, onSpeed: (Float) -> Unit, showHeading: Boolean) {
    if (showHeading) MenuHeading(Icons.Outlined.Speed, "Playback speed")
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(formatSpeed(speed), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.widthIn(min = 72.dp))
        Slider(
            value = speed,
            onValueChange = { onSpeed((it * 20).roundToInt() / 20f) },
            valueRange = 0.25f..4f,
            modifier = Modifier.weight(1f).semantics { contentDescription = "Playback speed" },
        )
    }
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RustPlaybackSpeeds.presets.forEach { value ->
            FilterChip(selected = abs(speed - value) < 0.01f, onClick = { onSpeed(value) }, label = { Text(formatSpeed(value)) })
        }
    }
}

@Composable
private fun AudioSection(
    player: PlaybackUiState,
    settings: AppSettings,
    onPreferredAudioLanguage: (String) -> Unit,
    onAudioDelay: (Long) -> Unit,
    viewModel: PlaybackViewModel,
) {
    MenuHeading(Icons.AutoMirrored.Outlined.VolumeUp, "Audio tracks")
    if (player.audioTracks.isEmpty()) Text("No selectable audio tracks reported", Modifier.padding(horizontal = 20.dp))
    player.audioTracks.forEach { track ->
        SettingsRow(Icons.AutoMirrored.Outlined.VolumeUp, track.label, track.language ?: "Language not reported", track.isSelected) {
            viewModel.selectAudioTrack(track.id)
            track.language?.let(onPreferredAudioLanguage)
        }
    }
    if (player.capabilities?.audioDelay == true) {
        DelayControl("Audio synchronization", settings.audioDelayMillis) { value ->
            onAudioDelay(value)
            viewModel.setAudioDelay(value)
        }
    } else Text("Audio delay is unavailable with this engine", Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SubtitleSection(
    player: PlaybackUiState,
    settings: AppSettings,
    onPreferredSubtitleLanguage: (String) -> Unit,
    onSubtitlesEnabled: (Boolean) -> Unit,
    onSubtitleDelay: (Long) -> Unit,
    onSubtitleAppearance: (SubtitleAppearance) -> Unit,
    onOpenSubtitle: () -> Unit,
    viewModel: PlaybackViewModel,
    showHeading: Boolean,
) {
    if (showHeading) MenuHeading(Icons.Outlined.Subtitles, "Subtitles")
    if (player.canJumpCaption()) {
        if (player.engine == dev.vimivo.playback.EngineId.MPV) {
            Text("Embedded subtitles can only jump to lines already loaded by the decoder.",
                Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall)
        }
        Text("Swipe with two fingers near the bottom to jump between lines.",
            Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall)
        val delay = if (player.capabilities?.subtitleDelay == true) settings.subtitleDelayMillis else 0L
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            androidx.compose.material3.TextButton(onClick = { viewModel.jumpCaption(false, delay) }) { Text("Previous line") }
            androidx.compose.material3.TextButton(onClick = { viewModel.jumpCaption(true, delay) }) { Text("Next line") }
        }
    }
    SettingsRow(Icons.Outlined.Subtitles, "Off", checked = !settings.subtitlesEnabled) {
        onSubtitlesEnabled(false)
        viewModel.selectSubtitleTrack(null)
    }
    player.subtitleTracks.forEach { track ->
        SettingsRow(Icons.Outlined.Subtitles, track.label, track.language ?: "Language not reported", track.isSelected) {
            viewModel.selectSubtitleTrack(track.id)
            onSubtitlesEnabled(true)
            track.language?.let(onPreferredSubtitleLanguage)
        }
    }
    if (player.capabilities?.externalSubtitles == true) {
        SettingsRow(Icons.Outlined.Subtitles, "Open subtitle file", "SRT, ASS, SSA, or WebVTT", onClick = onOpenSubtitle)
        player.externalSubtitleCandidates.filterNot { candidate -> player.subtitleTracks.any { it.label == candidate.label } }.forEach { subtitle ->
            SettingsRow(
                Icons.Outlined.Subtitles,
                subtitle.label,
                subtitle.language?.let { "Detected · $it" } ?: "Detected in an authorized folder",
                onClick = {
                    onSubtitlesEnabled(true)
                    viewModel.loadExternalSubtitle(subtitle)
                },
            )
        }
    } else Text("External subtitles are unavailable with this engine", Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (player.capabilities?.subtitleDelay == true) {
        DelayControl("Subtitle synchronization", settings.subtitleDelayMillis) { value ->
            onSubtitleDelay(value)
            viewModel.setSubtitleDelay(value)
        }
    } else Text("Subtitle delay is unavailable with this engine", Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    player.trackErrorMessage?.let { error ->
        Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(20.dp))
    }
    if (player.capabilities?.subtitleAppearance == true) {
        SubtitleAppearanceControls(settings.subtitleAppearance, onSubtitleAppearance)
    } else {
        Text(
            "Subtitle appearance is controlled by the active native renderer. ASS/SSA styling support varies by engine.",
            Modifier.padding(20.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GeneralSection(
    player: PlaybackUiState,
    media: MediaItem?,
    aspect: VideoAspect,
    settings: AppSettings,
    onAspect: (VideoAspect) -> Unit,
    onSensitivity: (Float) -> Unit,
    viewModel: PlaybackViewModel,
    onPanelRequest: (PlayerPanel) -> Unit,
) {
    MenuHeading(Icons.Outlined.AspectRatio, "Aspect ratio")
    androidx.compose.foundation.lazy.LazyRow(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(VideoAspect.entries.size) { index ->
            val value = VideoAspect.entries[index]
            FilterChip(selected = value == aspect, onClick = { onAspect(value) }, label = { Text(value.label) })
        }
    }
    if (player.capabilities?.screenshots == true && aspect == VideoAspect.FIT) {
        MenuHeading(Icons.Outlined.FitScreen, "Crop")
        androidx.compose.foundation.lazy.LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(CropPreset.entries.size) { index ->
                val preset = CropPreset.entries[index]
                FilterChip(
                    selected = (player.videoCrop?.preset ?: CropPreset.NONE) == preset,
                    onClick = { viewModel.selectCrop(preset) },
                    label = { Text(preset.label) },
                )
            }
        }
    }
    if (player.capabilities?.videoAdjustments == true) {
        val colour = player.videoColour
        MenuHeading(Icons.Outlined.FitScreen, "Picture colour")
        ColourSlider("Brightness", colour.brightness) { viewModel.setVideoColour(colour.copy(brightness = it)) }
        ColourSlider("Contrast", colour.contrast) { viewModel.setVideoColour(colour.copy(contrast = it)) }
        ColourSlider("Saturation", colour.saturation) { viewModel.setVideoColour(colour.copy(saturation = it)) }
        ColourSlider("Hue", colour.hue) { viewModel.setVideoColour(colour.copy(hue = it)) }
        if (player.engine == dev.vimivo.playback.EngineId.MPV) {
            ColourSlider("Gamma", colour.gamma) { viewModel.setVideoColour(colour.copy(gamma = it)) }
        }
        SettingsRow(Icons.Outlined.Close, "Reset colour", onClick = { viewModel.setVideoColour(VideoAdjustments()) })
    }
    if (player.engine == dev.vimivo.playback.EngineId.MPV) {
        MenuHeading(Icons.Outlined.FitScreen, "Deinterlace")
        val deinterlaceModes = listOf(
            dev.vimivo.playback.DeinterlaceMode.OFF,
            dev.vimivo.playback.DeinterlaceMode.AUTO,
            dev.vimivo.playback.DeinterlaceMode.YADIF,
        )
        androidx.compose.foundation.lazy.LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(deinterlaceModes.size) { idx ->
                val mode = deinterlaceModes[idx]
                AssistChip(
                    onClick = { viewModel.setDeinterlaceMode(mode) },
                    label = { Text(mode.name.lowercase().replaceFirstChar(Char::uppercase)) },
                )
            }
        }
    }
    if (player.capabilities?.videoAdjustments == false && player.videoColour != VideoAdjustments()) {
        MenuHeading(Icons.Outlined.FitScreen, "Colour (debug build)")
        Text(
            "Colour effects rendered no video on this device. Restart the app to restore the picture.",
            Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.error,
        )
    }
    if (player.capabilities?.frameStepping == true || player.capabilities?.screenshots == true) {
        MenuHeading(Icons.Outlined.Info, "Frames")
        if (player.capabilities.frameStepping) {
            SettingsRow(Icons.Outlined.Repeat, "Previous frame", onClick = { viewModel.stepFrame(false) })
            SettingsRow(Icons.Outlined.Repeat, "Next frame", onClick = { viewModel.stepFrame(true) })
        }
        if (player.capabilities.screenshots) {
            SettingsRow(Icons.Outlined.Info, "Save snapshot", "PNG in Pictures/Vimivo", onClick = viewModel::saveSnapshot)
        }
        player.snapshotMessage?.let { Text(it, Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.primary) }
    }
    MenuHeading(Icons.Outlined.FitScreen, "Gesture sensitivity")
    Slider(settings.videoGestureSensitivity, onSensitivity, valueRange = 0.5f..2f, modifier = Modifier.padding(horizontal = 20.dp))
    SettingsRow(Icons.Outlined.BookmarkAdd, "Bookmarks & repeat", "Save positions or loop a section") { onPanelRequest(PlayerPanel.MARKS) }
    MenuHeading(Icons.Outlined.Info, "Decoder and video information")
    InfoLine("Engine", player.engine?.name)
    InfoLine("Decoder", player.engine?.let { if (player.capabilities?.hardwareDecoding == true) "$it · hardware when available" else it.name })
    InfoLine("Codec", player.videoTracks.firstOrNull { it.isSelected }?.codec ?: player.videoTracks.firstOrNull()?.codec)
    InfoLine("Resolution", media?.let { item -> item.width?.let { width -> item.height?.let { height -> "$width × $height" } } })
    InfoLine("Frame rate", media?.frameRate?.let { "%.2f fps".format(it) })
    InfoLine("Duration", media?.durationMillis?.let(::formatVideoTime))
    InfoLine("Bitrate", media?.bitrate?.let { "${it / 1_000} kbps" })
    InfoLine("Audio codec", player.audioTracks.firstOrNull { it.isSelected }?.codec)
    InfoLine("Subtitle tracks", player.subtitleTracks.takeIf { it.isNotEmpty() }?.size?.toString())
    InfoLine("File size", media?.sizeBytes?.let(::formatVideoBytes))
}

@Composable
private fun ColourSlider(label: String, value: Int, onChange: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp)) {
        Text("$label  $value", style = MaterialTheme.typography.labelLarge)
        Slider(value.toFloat(), { onChange(it.roundToInt()) }, valueRange = -100f..100f)
    }
}

@Composable
private fun MenuHeading(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String) {
    Row(Modifier.padding(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null)
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun DelayControl(label: String, value: Long, onChange: (Long) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("$label: ${if (value > 0) "+" else ""}$value ms", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip({ onChange((value - 500).coerceAtLeast(-10_000)) }, { Text("−0.5 s") })
            AssistChip({ onChange(0) }, { Text("Reset") })
            AssistChip({ onChange((value + 500).coerceAtMost(10_000)) }, { Text("+0.5 s") })
        }
    }
}

@Composable
private fun SubtitleAppearanceControls(
    appearance: SubtitleAppearance,
    onChange: (SubtitleAppearance) -> Unit,
) {
    MenuHeading(Icons.Outlined.Subtitles, "Subtitle appearance")
    Text("With subtitles on, pinch near the bottom to resize or drag with two fingers to reposition.",
        Modifier.padding(horizontal = 20.dp, vertical = 8.dp), style = MaterialTheme.typography.bodySmall)
    Text("Size · ${appearance.textSizeSp.toInt()} sp", Modifier.padding(horizontal = 20.dp))
    Slider(
        appearance.textSizeSp,
        { onChange(appearance.copy(textSizeSp = it)) },
        valueRange = 12f..40f,
        modifier = Modifier.padding(horizontal = 20.dp),
    )
    Text("Position", Modifier.padding(horizontal = 20.dp))
    Slider(
        appearance.positionFraction,
        { onChange(appearance.copy(positionFraction = it)) },
        valueRange = 0.02f..0.35f,
        modifier = Modifier.padding(horizontal = 20.dp),
    )
    androidx.compose.foundation.lazy.LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { AssistChip({ onChange(appearance.copy(textColorArgb = 0xFFFFFFFF)) }, { Text("White") }) }
        item { AssistChip({ onChange(appearance.copy(textColorArgb = 0xFFFFFF00)) }, { Text("Yellow") }) }
        item { AssistChip({ onChange(appearance.copy(backgroundColorArgb = 0x00000000)) }, { Text("No background") }) }
        item { AssistChip({ onChange(appearance.copy(backgroundColorArgb = 0x99000000)) }, { Text("Dark background") }) }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SubtitleEdgeStyle.entries.forEach { style ->
            AssistChip(
                { onChange(appearance.copy(edgeStyle = style)) },
                { Text(if (appearance.edgeStyle == style) "✓ ${style.label}" else style.label) },
            )
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String?) {
    if (value != null) Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value)
    }
}

private val VideoAspect.resizeMode: Int get() = when (this) {
    VideoAspect.FIT, VideoAspect.RATIO_16_9, VideoAspect.RATIO_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    VideoAspect.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    VideoAspect.ORIGINAL -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
    VideoAspect.CROP -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
}

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun androidx.media3.ui.SubtitleView.applySubtitleAppearance(appearance: SubtitleAppearance) {
    setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, appearance.textSizeSp)
    setBottomPaddingFraction(appearance.positionFraction)
    setApplyEmbeddedStyles(true)
    setApplyEmbeddedFontSizes(true)
    setStyle(
        CaptionStyleCompat(
            appearance.textColorArgb.toInt(),
            appearance.backgroundColorArgb.toInt(),
            Color.Transparent.toArgb(),
            when (appearance.edgeStyle) {
                SubtitleEdgeStyle.NONE -> CaptionStyleCompat.EDGE_TYPE_NONE
                SubtitleEdgeStyle.OUTLINE -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
                SubtitleEdgeStyle.DROP_SHADOW -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
            },
            appearance.edgeColorArgb.toInt(),
            Typeface.DEFAULT,
        ),
    )
}

private val SubtitleEdgeStyle.label: String get() = when (this) {
    SubtitleEdgeStyle.NONE -> "No outline"
    SubtitleEdgeStyle.OUTLINE -> "Outline"
    SubtitleEdgeStyle.DROP_SHADOW -> "Shadow"
}

private fun formatVideoTime(milliseconds: Long): String {
    val seconds = milliseconds.coerceAtLeast(0) / 1_000
    return if (seconds >= 3_600) "%d:%02d:%02d".format(seconds / 3_600, seconds / 60 % 60, seconds % 60)
    else "%d:%02d".format(seconds / 60, seconds % 60)
}

private fun formatVideoBytes(bytes: Long): String = when {
    bytes >= 1_073_741_824 -> "%.1f GB".format(bytes / 1_073_741_824.0)
    bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0)
    else -> "${bytes / 1_024} KB"
}


internal fun adjustCaption(current: SubtitleAppearance, scale: Float, verticalFraction: Float) =
    current.copy(
        textSizeSp = (current.textSizeSp * scale).coerceIn(12f, 40f),
        positionFraction = (current.positionFraction - verticalFraction).coerceIn(0.02f, 0.35f),
    )

@Composable
internal fun RepeatRegion(player: PlaybackUiState, viewModel: PlaybackViewModel, onDismiss: () -> Unit) {
    MenuHeading(Icons.Outlined.Repeat, "A–B repeat")
    val abStart = player.abRepeatStartMillis
    val abEnd = player.abRepeatEndMillis
    when {
        abStart == null -> SettingsRow(Icons.Outlined.Repeat, "Set A at current position", onClick = { viewModel.setAbRepeatStart(); onDismiss() })
        abEnd == null -> {
            SettingsRow(Icons.Outlined.Repeat, "A: ${formatVideoTime(abStart)}", "Tap to seek to A · choose B at least 1s later", onClick = { viewModel.seekTo(abStart) })
            SettingsRow(Icons.Outlined.Repeat, "Set B at current position", onClick = viewModel::setAbRepeatEnd)
            SettingsRow(Icons.Outlined.Close, "Clear A–B repeat", onClick = viewModel::clearAbRepeat)
        }
        else -> {
            SettingsRow(Icons.Outlined.Repeat, "Repeating ${formatVideoTime(abStart)} – ${formatVideoTime(abEnd)}", onClick = viewModel::clearAbRepeat)
        }
    }
}

internal fun isCaptionSwipe(dx: Float, dy: Float, scale: Float, threshold: Float): Boolean =
    abs(dx) >= threshold && abs(dx) > abs(dy) * 2f && abs(scale - 1f) < 0.08f


internal fun swipeSpeed(start: Float, verticalFraction: Float, sensitivity: Float): Float {
    val steps = (-verticalFraction * 20f * sensitivity).roundToInt()
    return ((start * 20).roundToInt() + steps * 2).coerceIn(5, 80) / 20f
}

internal fun doubleTapAllowed(side: Int, settings: AppSettings): Boolean =
    if (side == 0) settings.doubleTapPlayEnabled else settings.doubleTapSeekEnabled

internal fun verticalGesture(fraction: Float, settings: AppSettings): DragMode {
    if (fraction >= 1f / 3 && fraction < 2f / 3) {
        return if (settings.gestureSpeedEnabled) DragMode.SPEED else DragMode.NONE
    }
    val volume = (fraction >= 2f / 3) != settings.swapVolumeBrightnessSides
    return when {
        volume && settings.gestureVolumeEnabled -> DragMode.VOLUME
        !volume && settings.gestureBrightnessEnabled -> DragMode.BRIGHTNESS
        else -> DragMode.NONE
    }
}
