package dev.vimivo.desktop.player.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vimivo.core.lyrics.LyricsDocument
import dev.vimivo.core.model.MediaItem
import dev.vimivo.desktop.ArtworkPlaceholderColors
import dev.vimivo.desktop.DesktopArtwork
import dev.vimivo.playback.PlaybackControlPolicy
import dev.vimivo.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Ordered circular stages for the minimalist slideable Audio Player canvas. */
enum class AudioStageSlide(val label: String) {
    ARTWORK("Cover"),
    SPECTRUM("Spectrum"),
    WAVEFORM("Liquid Wave"),
    HALO("Pulse Halo"),
    LYRICS("Lyrics"),
}

private const val SLIDE_DRAG_THRESHOLD_PX = 64f
private const val HORIZONTAL_WHEEL_COOLDOWN_MS = 380L
private const val STAGE_LABEL_HIDE_MS = 1150L
private val StageAuroraCyan = Color(0xFF38BDF8)
private val StageAuroraIce = Color(0xFF7DD3FC)

/**
 * Pure, clutter-free, music-reactive Audio Stage.
 *
 * Slide horizontally (mouse drag, trackpad swipe, or hover-only side chevrons) to cycle seamlessly
 * through Living Cover Art -> Aurora Spectrum -> Liquid Wave -> Pulse Halo -> Synced Lyrics -> Cover Art.
 */
@Suppress("LongMethod", "LongParameterList", "CyclomaticComplexMethod")
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DesktopAudioStage(
    media: MediaItem,
    isPlaying: Boolean,
    highContrast: Boolean,
    lyrics: LyricsDocument?,
    positionMillis: Long,
    onSeek: (Long) -> Unit,
    adjustVolume: (Float) -> Unit,
    initialSlide: AudioStageSlide = AudioStageSlide.ARTWORK,
) {
    val slides = AudioStageSlide.entries
    var slideIndex by remember { mutableIntStateOf(slides.indexOf(initialSlide).coerceAtLeast(0)) }
    var slideDirection by remember { mutableIntStateOf(1) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var lastWheelSlideMs by remember { mutableLongStateOf(0L) }
    var showSlideCaption by remember { mutableStateOf(false) }

    val stageHoverSource = remember { MutableInteractionSource() }
    val stageHovered by stageHoverSource.collectIsHoveredAsState()

    fun stepSlide(delta: Int) {
        slideDirection = if (delta >= 0) 1 else -1
        slideIndex = (slideIndex + delta + slides.size) % slides.size
        showSlideCaption = true
    }

    LaunchedEffect(slideIndex, showSlideCaption) {
        if (showSlideCaption) {
            delay(STAGE_LABEL_HIDE_MS)
            showSlideCaption = false
        }
    }

    val liveDragShift by animateFloatAsState(
        targetValue = (dragOffsetPx * 0.28f).coerceIn(-48f, 48f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "audioStageDragShift",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .hoverable(stageHoverSource)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        when {
                            dragOffsetPx <= -SLIDE_DRAG_THRESHOLD_PX -> stepSlide(1)
                            dragOffsetPx >= SLIDE_DRAG_THRESHOLD_PX -> stepSlide(-1)
                        }
                        dragOffsetPx = 0f
                    },
                    onDragCancel = { dragOffsetPx = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragOffsetPx += dragAmount
                    },
                )
            }
            .onPointerEvent(PointerEventType.Scroll) { event ->
                val change = event.changes.firstOrNull() ?: return@onPointerEvent
                if (change.isConsumed) return@onPointerEvent
                val dx = change.scrollDelta.x
                val dy = change.scrollDelta.y
                if (kotlin.math.abs(dx) > kotlin.math.abs(dy) && kotlin.math.abs(dx) > 0.35f) {
                    val now = System.currentTimeMillis()
                    if (now - lastWheelSlideMs >= HORIZONTAL_WHEEL_COOLDOWN_MS) {
                        lastWheelSlideMs = now
                        stepSlide(if (dx > 0f) 1 else -1)
                    }
                    change.consume()
                } else {
                    val delta = -dy * PlaybackControlPolicy.DEFAULT_VOLUME_STEP
                    if (delta != 0f) {
                        adjustVolume(delta)
                        change.consume()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val compact = maxWidth < 680.dp || maxHeight < 440.dp
        val artworkSize = minOf(maxWidth - 112.dp, maxHeight - 196.dp).coerceIn(112.dp, 276.dp)
        val currentSlide = slides[slideIndex]

        // Living music-reactive ambient aura backdrop
        AudioAmbientBackdrop(isPlaying = isPlaying, modifier = Modifier.fillMaxSize())

        // Slideable circular stage with directional smooth slide + crossfade
        AnimatedContent(
            targetState = currentSlide,
            transitionSpec = {
                val dir = slideDirection
                (slideInHorizontally(
                    animationSpec = tween(360, easing = FastOutSlowInEasing),
                    initialOffsetX = { fullWidth -> (fullWidth * 0.24f * dir).toInt() },
                ) + fadeIn(tween(300))).togetherWith(
                    slideOutHorizontally(
                        animationSpec = tween(300, easing = FastOutSlowInEasing),
                        targetOffsetX = { fullWidth -> (-fullWidth * 0.24f * dir).toInt() },
                    ) + fadeOut(tween(240)),
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = liveDragShift },
            label = "audioStageSlide",
        ) { slide ->
            when (slide) {
                AudioStageSlide.ARTWORK -> LivingArtworkSlide(
                    media = media,
                    isPlaying = isPlaying,
                    highContrast = highContrast,
                    artworkSize = artworkSize,
                    compact = compact,
                )
                AudioStageSlide.SPECTRUM -> VisualizerSlide(
                    media = media,
                    isPlaying = isPlaying,
                    style = VisualizerStyle.SPECTRUM,
                    compact = compact,
                )
                AudioStageSlide.WAVEFORM -> VisualizerSlide(
                    media = media,
                    isPlaying = isPlaying,
                    style = VisualizerStyle.WAVEFORM,
                    compact = compact,
                )
                AudioStageSlide.HALO -> VisualizerSlide(
                    media = media,
                    isPlaying = isPlaying,
                    style = VisualizerStyle.HALO,
                    compact = compact,
                    haloArtSize = (minOf(maxWidth, maxHeight) * 0.30f).coerceIn(96.dp, 152.dp),
                )
                AudioStageSlide.LYRICS -> LyricsSlide(
                    media = media,
                    lyrics = lyrics,
                    positionMillis = positionMillis,
                    onSeek = onSeek,
                    compact = compact,
                )
            }
        }

        // Ephemeral stage label — appears briefly ONLY during slide switch, invisible at rest
        AnimatedVisibility(
            visible = showSlideCaption,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(360)),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 18.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0x880B1322),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            ) {
                Text(
                    text = currentSlide.label,
                    color = Color.White.copy(alpha = 0.90f),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                )
            }
        }

        // Whisper-minimal hover-only side chevrons (completely invisible when not hovering)
        val chevronAlpha by animateFloatAsState(
            targetValue = if (stageHovered) 1f else 0f,
            animationSpec = tween(220),
            label = "stageChevronAlpha",
        )
        if (chevronAlpha > 0.01f) {
            StageEdgeChevron(
                icon = Icons.Outlined.ChevronLeft,
                description = "Previous visual",
                onClick = { stepSlide(-1) },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 18.dp)
                    .alpha(chevronAlpha),
            )
            StageEdgeChevron(
                icon = Icons.Outlined.ChevronRight,
                description = "Next visual",
                onClick = { stepSlide(1) },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 18.dp)
                    .alpha(chevronAlpha),
            )
        }

        // Minimalist bottom micro-dots (iOS/Apple TV style — zero text clutter)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            slides.forEachIndexed { idx, slide ->
                val active = idx == slideIndex
                val dotWidth by animateDpAsState(
                    targetValue = if (active) 18.dp else 5.dp,
                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                    label = "stageDotWidth",
                )
                Box(
                    modifier = Modifier
                        .size(width = dotWidth, height = 5.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) StageAuroraCyan else Color.White.copy(alpha = 0.26f),
                        )
                        .semantics { contentDescription = slide.label }
                        .clickable {
                            if (idx != slideIndex) {
                                slideDirection = if (idx > slideIndex) 1 else -1
                                slideIndex = idx
                                showSlideCaption = true
                            }
                        },
                )
            }
        }
    }
}

/** Soft, slowly drifting Aurora light aura that breathes subtly when music plays. */
@Composable
private fun AudioAmbientBackdrop(isPlaying: Boolean, modifier: Modifier = Modifier) {
    val animate = isPlaying && !LocalReducedMotion.current && LocalWindowInfo.current.isWindowFocused
    val drift = if (animate) {
        rememberInfiniteTransition(label = "ambientDrift").animateFloat(
            initialValue = 0f,
            targetValue = 2f * PI.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "ambientAngle",
        )
    } else {
        null
    }
    val glowStrength by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.42f,
        animationSpec = tween(650),
        label = "ambientStrength",
    )

    Canvas(modifier = modifier) {
        val a = drift?.value ?: 0.5f
        val cx = size.width * (0.50f + cos(a) * 0.06f)
        val cy = size.height * (0.44f + sin(a) * 0.05f)
        val radius = maxOf(size.width, size.height) * 0.72f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    StageAuroraCyan.copy(alpha = 0.17f * glowStrength),
                    Color(0xFF10243F).copy(alpha = 0.28f * glowStrength),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = radius,
            ),
        )
    }
}

/** Slide 0: Iconic, pure Living Album Art with breathing beat aura and zero UI clutter. */
@Suppress("CyclomaticComplexMethod")
@Composable
private fun LivingArtworkSlide(
    media: MediaItem,
    isPlaying: Boolean,
    highContrast: Boolean,
    artworkSize: Dp,
    compact: Boolean,
) {
    val animate = isPlaying && !LocalReducedMotion.current && LocalWindowInfo.current.isWindowFocused
    val breathPhase = if (animate) {
        rememberInfiniteTransition(label = "coverBreath").animateFloat(
            initialValue = 0f,
            targetValue = 2f * PI.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "coverPhase",
        )
    } else {
        null
    }
    val restScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "coverPlayScale",
    )
    val waveAlpha by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(550),
        label = "coverWaveAlpha",
    )
    val subtitle = remember(media.artist, media.album) {
        listOfNotNull(media.artist, media.album).filter(String::isNotBlank).joinToString(" · ")
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // Ultra-soft musical silk ribbon breathing behind the cover art when playing
        if (waveAlpha > 0.01f) {
            CoverBacklightRibbon(
                phase = { breathPhase?.value ?: 0f },
                alpha = waveAlpha,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 40.dp, end = 40.dp, top = if (compact) 12.dp else 20.dp, bottom = if (compact) 34.dp else 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val pulseScale = if (animate) 1f + sin(breathPhase?.value ?: 0f) * 0.012f else 1f
            val corner = if (compact) 18.dp else 22.dp

            Box(contentAlignment = Alignment.Center) {
                // Soft dynamic halo directly behind cover art
                Canvas(Modifier.size(artworkSize + if (compact) 32.dp else 52.dp)) {
                    val p = sin(breathPhase?.value ?: 0f) * 0.5f + 0.5f
                    val haloAlpha = if (isPlaying) 0.16f + p * 0.10f else 0.07f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                StageAuroraCyan.copy(alpha = haloAlpha),
                                StageAuroraIce.copy(alpha = haloAlpha * 0.45f),
                                Color.Transparent,
                            ),
                        ),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(corner),
                    shadowElevation = if (isPlaying) 28.dp else 14.dp,
                    border = BorderStroke(
                        1.dp,
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.06f)),
                        ),
                    ),
                    color = Color.Transparent,
                    modifier = Modifier.graphicsLayer {
                        val s = restScale * pulseScale
                        scaleX = s
                        scaleY = s
                    },
                ) {
                    DesktopArtwork(
                        uri = media.artworkUri,
                        title = media.title,
                        size = artworkSize,
                        cornerRadius = corner,
                        placeholder = ArtworkPlaceholderColors(
                            background = PlayerPalette.artworkPlaceholder,
                            foreground = if (highContrast) Color.White else PlayerPalette.artworkLetter,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(if (compact) 10.dp else 18.dp))

            Text(
                text = media.title,
                color = Color.White,
                fontSize = if (compact) 19.sp else 25.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 520.dp),
            )
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = if (highContrast) Color.White else Color(0xFFA8B9D0),
                    fontSize = if (compact) 13.sp else 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 520.dp),
                )
            }
        }
    }
}

/** Razor-thin, whisper-subtle silk sound wave floating peacefully behind the cover art. */
@Composable
private fun CoverBacklightRibbon(
    phase: () -> Float,
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    val path1 = remember { Path() }
    val path2 = remember { Path() }
    Canvas(modifier = modifier) {
        val a = phase()
        val w = size.width
        val cy = size.height * 0.45f
        val points = 72
        val step = w / points
        path1.reset()
        path2.reset()
        for (i in 0..points) {
            val x = i * step
            val norm = i.toFloat() / points
            val env = sin(norm * PI.toFloat())
            val y1 = cy + sin(a * 2f + norm * 9f) * size.height * 0.055f * env
            val y2 = cy + cos(a * 2f - norm * 11f + 1.1f) * size.height * 0.038f * env
            if (i == 0) {
                path1.moveTo(x, y1)
                path2.moveTo(x, y2)
            } else {
                path1.lineTo(x, y1)
                path2.lineTo(x, y2)
            }
        }
        drawPath(
            path = path1,
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, StageAuroraCyan.copy(alpha = 0.22f * alpha), Color.Transparent),
            ),
            style = Stroke(width = 2.2f, cap = StrokeCap.Round),
        )
        drawPath(
            path = path2,
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, StageAuroraIce.copy(alpha = 0.14f * alpha), Color.Transparent),
            ),
            style = Stroke(width = 1.4f, cap = StrokeCap.Round),
        )
    }
}

/** Full-stage immersive Visualizer slide with minimalist floating track caption at bottom. */
@Composable
private fun VisualizerSlide(
    media: MediaItem,
    isPlaying: Boolean,
    style: VisualizerStyle,
    compact: Boolean,
    haloArtSize: Dp = 128.dp,
) {
    val subtitle = remember(media.artist, media.album) {
        listOfNotNull(media.artist, media.album).filter(String::isNotBlank).joinToString(" · ")
    }
    Box(Modifier.fillMaxSize().padding(bottom = 34.dp)) {
        DesktopAudioVisualizer(
            isPlaying = isPlaying,
            style = style,
            haloInnerDiameter = haloArtSize,
            modifier = Modifier.fillMaxSize().padding(bottom = 44.dp),
            centerContent = if (style == VisualizerStyle.HALO) {
                {
                    Surface(
                        shape = CircleShape,
                        shadowElevation = 20.dp,
                        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.26f)),
                        color = Color.Transparent,
                    ) {
                        DesktopArtwork(
                            uri = media.artworkUri,
                            title = media.title,
                            size = haloArtSize,
                            cornerRadius = haloArtSize / 2,
                            placeholder = ArtworkPlaceholderColors(
                                background = PlayerPalette.artworkPlaceholder,
                                foreground = PlayerPalette.artworkLetter,
                            ),
                        )
                    }
                }
            } else {
                null
            },
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = media.title,
                color = Color.White.copy(alpha = 0.92f),
                fontSize = if (compact) 15.sp else 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    color = Color(0xFF94A7C0),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Slide 4: Full-stage Apple Music-style centered synced lyrics. */
@Composable
private fun LyricsSlide(
    media: MediaItem,
    lyrics: LyricsDocument?,
    positionMillis: Long,
    onSeek: (Long) -> Unit,
    compact: Boolean,
) {
    val activeIndex = remember(lyrics, positionMillis) {
        lyrics?.findActiveLineIndex(positionMillis) ?: -1
    }
    if (lyrics == null || lyrics.lines.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 32.dp), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Outlined.Lyrics,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.34f),
                    modifier = Modifier.size(34.dp),
                )
                Text(
                    text = "No synced lyrics",
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = if (compact) 17.sp else 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${media.title} — add a matching .lrc file beside this track",
                    color = Color(0xFF8FA3BD),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 420.dp),
                )
            }
        }
        return
    }

    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) {
            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 56.dp, vertical = 48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(lyrics.lines.size) { index ->
            val line = lyrics.lines[index]
            val active = index == activeIndex
            val alpha by animateFloatAsState(
                targetValue = if (active) 1f else 0.36f,
                animationSpec = tween(260),
                label = "lyricAlpha",
            )
            Text(
                text = line.text.ifBlank { "♪" },
                color = Color.White.copy(alpha = alpha),
                fontSize = if (active) (if (compact) 21.sp else 27.sp) else (if (compact) 16.sp else 19.sp),
                lineHeight = if (active) (if (compact) 28.sp else 36.sp) else (if (compact) 22.sp else 26.sp),
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = line.timeMillis != null) {
                        line.timeMillis?.let(onSeek)
                    }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun StageEdgeChevron(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color(0x550C1424),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = modifier.size(38.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = description,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
