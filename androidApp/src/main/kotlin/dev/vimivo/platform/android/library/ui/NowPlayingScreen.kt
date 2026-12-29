@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
@file:Suppress(
    "ArgumentListWrapping",
    "CyclomaticComplexMethod",
    "ImportOrdering",
    "Indentation",
    "LongMethod",
    "LongParameterList",
    "MagicNumber",
    "MaximumLineLength",
    "MaxLineLength",
    "MultiLineIfElse",
    "ParameterListWrapping",
    "TooManyFunctions",
    "Wrapping",
)

package dev.vimivo.platform.android.library.ui

import dev.vimivo.app.R
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import kotlinx.coroutines.flow.runningFold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import dev.vimivo.core.model.Bookmark
import dev.vimivo.core.model.MediaItem
import dev.vimivo.platform.android.library.AndroidThumbnailRepository
import dev.vimivo.core.lyrics.LyricsDocument
import dev.vimivo.platform.android.playback.PlaybackUiState
import dev.vimivo.platform.android.playback.PlaybackViewModel
import dev.vimivo.platform.android.playback.RustPlaybackSpeeds
import dev.vimivo.platform.android.settings.SettingsViewModel
import dev.vimivo.platform.android.ui.components.MediaArtwork
import dev.vimivo.platform.android.ui.components.SettingsRow
import dev.vimivo.platform.android.ui.theme.LocalReducedMotion
import dev.vimivo.playback.SleepTimerOptions
import dev.vimivo.ui.components.VimivoGlassSurface
import dev.vimivo.ui.theme.VimivoGlassVariant

private enum class NowPlayingSheet { NONE, OPTIONS, EQUALIZER, SLEEP, CAST }

/**
 * The music player: artwork, title, format, a seek bar, transport, and shortcuts to the queue, lyrics, equalizer and
 * sleep timer. Portrait stacks everything; landscape puts the artwork on the left and the shortcuts on the right.
 */
@Composable
internal fun NowPlayingScreen(
    thumbnails: AndroidThumbnailRepository,
    viewModel: PlaybackViewModel,
    settingsViewModel: SettingsViewModel,
    artworkAccents: Boolean,
    visualizerEnabled: Boolean,
    onDismiss: () -> Unit,
    openQueue: () -> Unit,
) {
    val player by viewModel.controls.collectAsStateWithLifecycle(initialValue = viewModel.state.value)
    var sheet by remember { mutableStateOf(NowPlayingSheet.NONE) }
    var lyricsMode by rememberSaveable { mutableStateOf(false) }
    val castSession = remember { dev.vimivo.cast.CastSession() }
    androidx.compose.runtime.DisposableEffect(castSession) { onDispose { castSession.close() } }
    val current = remember(player.current) { player.current?.toDomain() }
    val accent by produceState<Int?>(null, current?.uri, current?.artworkUri, artworkAccents) {
        value = if (artworkAccents) current?.let { thumbnails.dominantColor(it.uri, it.artworkUri) } else null
    }
    Dialog(
        onDismissRequest = { if (sheet != NowPlayingSheet.NONE) sheet = NowPlayingSheet.NONE else onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val ambient = accent?.let(::Color) ?: MaterialTheme.colorScheme.primary
        val background = MaterialTheme.colorScheme.background
        val view = LocalView.current
        val window = (view.parent as? DialogWindowProvider)?.window
        val darkStatusIcons = ambient.copy(alpha = 0.28f).compositeOver(background).luminance() > 0.5f
        LaunchedEffect(window, darkStatusIcons) {
            window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = darkStatusIcons }
        }
        Surface(Modifier.fillMaxSize(), color = background) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(ambient.copy(alpha = 0.28f), background.copy(alpha = 0.96f), background)))) {
                if (current == null) return@Box
                BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                    val landscape = maxWidth > maxHeight
                    val ui = NowPlayingUi(
                        player, current, thumbnails, lyricsMode, visualizerEnabled, ambient,
                        onToggleLyrics = { lyricsMode = !lyricsMode },
                        viewModel = viewModel,
                        openQueue = openQueue,
                        openSheet = { sheet = it },
                        onDismiss = onDismiss,
                    )
                    if (landscape) LandscapeLayout(ui, maxWidth, maxHeight) else PortraitLayout(ui, maxWidth, maxHeight)
                }
                if (sheet == NowPlayingSheet.CAST) {
                    CastSheet(
                        session = castSession,
                        media = current,
                        onPausePlayback = { if (player.isPlaying) viewModel.togglePlayback() },
                        onDismiss = { sheet = NowPlayingSheet.NONE },
                    )
                } else if (sheet != NowPlayingSheet.NONE) {
                    PlayerPanel({ sheet = NowPlayingSheet.NONE }) {
                        PlayerSheetContent(sheet, viewModel.state.collectAsStateWithLifecycle().value, viewModel, settingsViewModel) { sheet = NowPlayingSheet.NONE }
                    }
                }
            }
        }
    }
}

private class NowPlayingUi(
    val player: PlaybackUiState,
    val media: MediaItem,
    val thumbnails: AndroidThumbnailRepository,
    val lyricsMode: Boolean,
    val visualizerEnabled: Boolean,
    val ambientColor: Color,
    val onToggleLyrics: () -> Unit,
    val viewModel: PlaybackViewModel,
    val openQueue: () -> Unit,
    val openSheet: (NowPlayingSheet) -> Unit,
    val onDismiss: () -> Unit,
)

@Composable
private fun PortraitLayout(ui: NowPlayingUi, width: Dp, height: Dp) {
    val artSize = minOf(320.dp, (width - 48.dp).coerceAtLeast(0.dp), height * if (height < 620.dp) 0.36f else 0.42f)
    Column(
        Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Header(ui, Modifier.widthIn(max = 520.dp).fillMaxWidth())
        Box(
            Modifier.weight(1f).widthIn(max = 520.dp).fillMaxWidth().padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Stage(ui, Modifier.size(artSize))
        }
        Box(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 8.dp)) { TrackInfo(ui) }
        Spacer(Modifier.height(8.dp))
        MusicControlsDock(ui, Modifier.widthIn(max = 520.dp).fillMaxWidth())
    }
}

@Composable
private fun LandscapeLayout(ui: NowPlayingUi, width: Dp, height: Dp) {
    val artSize = minOf(320.dp, width * 0.38f, (height - 58.dp).coerceAtLeast(0.dp))
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Header(ui, Modifier.fillMaxWidth())
        Row(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Stage(ui, Modifier.size(artSize).heightIn(max = (height - 48.dp).coerceAtLeast(0.dp)))
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
            ) {
                TrackInfo(ui)
                Spacer(Modifier.height(8.dp))
                MusicControlsDock(ui, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun MusicControlsDock(ui: NowPlayingUi, modifier: Modifier) {
    VimivoGlassSurface(
        variant = VimivoGlassVariant.FLOATING_PLAYER,
        ambientTint = ui.ambientColor,
        modifier = modifier,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Scrubber(ui)
            Spacer(Modifier.height(10.dp))
            Transport(ui)
            Spacer(Modifier.height(10.dp))
            androidx.compose.material3.HorizontalDivider(
                Modifier.padding(horizontal = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
            )
            Spacer(Modifier.height(6.dp))
            Shortcuts(ui)
        }
    }
}

@Composable
private fun Header(ui: NowPlayingUi, modifier: Modifier) {
    Box(modifier.heightIn(min = 48.dp)) {
        IconButton(ui.onDismiss, Modifier.align(Alignment.CenterStart)) {
            Icon(Icons.Rounded.KeyboardArrowDown, "Close player")
        }
        Text(
            "Now Playing",
            Modifier.align(Alignment.Center).semantics { heading() },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PlaybackSpeedMenu(ui, Modifier.align(Alignment.CenterEnd))
    }
}

@Composable
private fun PlaybackSpeedMenu(ui: NowPlayingUi, modifier: Modifier) {
    var expanded by remember { mutableStateOf(false) }
    val rate = formatSpeed(ui.player.speed)
    val speedLabel = stringResource(R.string.playback_ui_rate, rate)
    Box(modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
        Surface(
            onClick = { expanded = true },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            ),
            modifier = Modifier.semantics { contentDescription = speedLabel },
        ) {
            Row(
                Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Speed, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Text(
                    rate,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.playback_ui_options)) },
                leadingIcon = { Icon(Icons.Outlined.Tune, null) },
                onClick = { expanded = false; ui.openSheet(NowPlayingSheet.OPTIONS) },
            )
            androidx.compose.material3.HorizontalDivider()
            val supportedRange = ui.player.capabilities?.supportedSpeedRange
            RustPlaybackSpeeds.presets.filter { supportedRange == null || it in supportedRange }.forEach { speed ->
                DropdownMenuItem(
                    text = { Text(formatSpeed(speed)) },
                    trailingIcon = if (kotlin.math.abs(speed - ui.player.speed) < 0.01f) {
                        { Icon(Icons.Rounded.Check, "Selected") }
                    } else null,
                    onClick = { expanded = false; ui.viewModel.setSpeed(speed) },
                )
            }
        }
    }
}

@Composable
private fun Stage(ui: NowPlayingUi, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
        if (ui.lyricsMode) {
            LyricsPanel(
                ui.player.lyrics, ui.player.currentLyricIndex, LocalReducedMotion.current, ui.viewModel::seekTo, ui.viewModel::loadLyrics,
            )
        } else {
            MediaArtwork(ui.media, ui.thumbnails, Modifier.fillMaxSize())
            if (ui.visualizerEnabled && ui.player.isPlaying && !LocalReducedMotion.current) {
                LevelHistory(ui, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(58.dp))
            }
        }
    }
}

@Composable
private fun LevelHistory(ui: NowPlayingUi, modifier: Modifier) {
    val history = remember(ui.media.uri, ui.viewModel) {
        ui.viewModel.audioLevels.runningFold(FloatArray(40)) { previous, level ->
            previous.copyInto(FloatArray(previous.size), startIndex = 1).apply { this[lastIndex] = kotlin.math.sqrt(level) }
        }
    }
    val bars = history.collectAsStateWithLifecycle(initialValue = FloatArray(0))
    val shade = remember { Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.64f))) }
    androidx.compose.foundation.Canvas(modifier) {
        val values = bars.value
        if (values.none { it > 0f }) return@Canvas
        drawRect(shade)
        val step = size.width / (values.size + 4)
        val center = size.height * 0.58f
        values.forEachIndexed { index, value ->
            val x = step * (index + 2.5f)
            val extent = size.height * 0.26f * value
            drawLine(
                Color.White, androidx.compose.ui.geometry.Offset(x, center - extent),
                androidx.compose.ui.geometry.Offset(x, center + extent), step * 0.45f, androidx.compose.ui.graphics.StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun TrackInfo(ui: NowPlayingUi) {
    val item = ui.player.current ?: return
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    item.mediaMetadata.title?.toString() ?: item.mediaId,
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    item.mediaMetadata.artist?.toString() ?: "Unknown artist",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(ui.viewModel::toggleFavorite) {
                Icon(
                    if (ui.player.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (ui.player.isFavorite) "Remove favorite" else "Add favorite",
                    tint = if (ui.player.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        FormatBadges(ui)
    }
}

@Composable
private fun FormatBadges(ui: NowPlayingUi) {
    val track = ui.player.audioTracks.firstOrNull { it.isSelected } ?: ui.player.audioTracks.firstOrNull()
    val codec = (track?.codec ?: track?.mimeType)?.substringAfterLast('/')?.substringAfterLast('.')?.uppercase()?.takeIf { it.isNotBlank() }
    val kbps = (track?.bitrate ?: ui.media.bitrate)?.takeIf { it > 0 }?.let { "${it / 1_000} kbps" }
    val hz = track?.sampleRate?.takeIf { it > 0 }?.let { "%.1f kHz".format(it / 1_000f) }
    val parts = listOfNotNull(kbps, hz)
    if (codec == null && parts.isEmpty()) return
    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        codec?.let {
            Text(
                it,
                Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
            )
        }
        if (parts.isNotEmpty()) Text(parts.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Scrubber(ui: NowPlayingUi) {
    val timeline by ui.viewModel.state.collectAsStateWithLifecycle()
    val seekState by ui.viewModel.seek.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth()) {
        VimivoTimeline(
            mediaId = timeline.current?.mediaId,
            playing = timeline.isPlaying,
            speed = timeline.speed,
            positionMillis = timeline.positionMillis,
            durationMillis = ui.player.durationMillis,
            bufferedPositionMillis = timeline.bufferedPositionMillis,
            seekController = ui.viewModel.seek,
            alwaysShowThumb = true,
            playedColor = MaterialTheme.colorScheme.primary,
            hitHeight = 28.dp,
        )
        AudioTimeLabels(seekState.overrideMillis ?: timeline.positionMillis, ui.player.durationMillis)
    }
}

@Composable
private fun Transport(ui: NowPlayingUi) {
    val vm = ui.viewModel
    TransportRow(ui.player.isPlaying, ui.player.shuffleEnabled, ui.player.repeatMode, vm::toggleShuffle, vm::previous, vm::togglePlayback, vm::next, vm::cycleRepeat)
    ui.player.errorMessage?.let { Text(it, Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
}

@Composable
private fun Shortcuts(ui: NowPlayingUi) {
    val sleepTimer by ui.viewModel.sleepTimerState.collectAsStateWithLifecycle()
    val sleepBadge = when {
        sleepTimer.remainingMillis != null -> formatClock(sleepTimer.remainingMillis!!)
        sleepTimer.stopAfterCurrent -> "End"
        else -> null
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        PlayerAction(Icons.AutoMirrored.Outlined.QueueMusic, "Queue", ui.openQueue, modifier = Modifier.weight(1f), badge = ui.player.queue.size.takeIf { it > 1 }?.toString())
        PlayerAction(Icons.Outlined.Lyrics, "Lyrics", ui.onToggleLyrics, modifier = Modifier.weight(1f), active = ui.lyricsMode)
        PlayerAction(Icons.Outlined.GraphicEq, "EQ", { ui.openSheet(NowPlayingSheet.EQUALIZER) }, Modifier.weight(1f))
        PlayerAction(Icons.Outlined.Cast, "Cast", { ui.openSheet(NowPlayingSheet.CAST) }, Modifier.weight(1f))
        PlayerAction(
            Icons.Outlined.Bedtime,
            "Sleep",
            { ui.openSheet(NowPlayingSheet.SLEEP) },
            Modifier.weight(1f),
            active = sleepBadge != null,
            badge = sleepBadge,
        )
    }
}

/** Synced lyrics as a centred, fading list around the current line; or a prompt to load a file when there are none. */
@Composable
private fun LyricsPanel(
    lyrics: LyricsDocument?,
    currentIndex: Int,
    reducedMotion: Boolean,
    onSeek: (Long) -> Unit,
    onLoad: (android.net.Uri) -> Unit,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(onLoad) }
    if (lyrics == null || lyrics.lines.isEmpty()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.MusicNote, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.playback_ui_no_lyrics), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.playback_ui_load_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button({ picker.launch(arrayOf("text/plain", "application/octet-stream")) }, Modifier.padding(top = 16.dp)) { Text(stringResource(R.string.playback_ui_load)) }
        }
        return
    }
    val state = rememberLazyListState()
    LaunchedEffect(currentIndex, lyrics.lines.size) {
        if (currentIndex >= 0) {
            val target = (currentIndex - 2).coerceAtLeast(0)
            if (reducedMotion) state.scrollToItem(target) else state.animateScrollToItem(target)
        }
    }
    LazyColumn(state = state, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        itemsIndexed(lyrics.lines, key = { index, line -> "${line.timeMillis ?: -1}:$index" }) { index, line ->
            val distance = if (currentIndex < 0) 1 else kotlin.math.abs(index - currentIndex)
            val active = index == currentIndex
            Text(
                line.text.ifBlank { "♪" },
                Modifier.fillMaxWidth().alpha(if (active) 1f else (0.62f - 0.12f * distance).coerceAtLeast(0.22f))
                    .clickable(enabled = line.timeMillis != null) { line.timeMillis?.let(onSeek) },
                style = if (active) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** A bottom panel drawn over the player with a scrim; tapping the scrim closes it. */
@Composable
private fun PlayerPanel(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.5f)).clickable(onClickLabel = "Dismiss playback options", onClick = onDismiss))
        Surface(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().heightIn(max = 640.dp),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(bottom = 16.dp),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 12.dp, bottom = 4.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f), CircleShape),
                )
                content()
            }
        }
    }
}

@Composable
private fun PlayerSheetContent(
    sheet: NowPlayingSheet,
    player: PlaybackUiState,
    viewModel: PlaybackViewModel,
    settingsViewModel: SettingsViewModel,
    onDismiss: () -> Unit,
) {
    when (sheet) {
        NowPlayingSheet.EQUALIZER -> {
            val settings by settingsViewModel.state.collectAsStateWithLifecycle()
            val audio by settingsViewModel.audio.collectAsStateWithLifecycle()
            EqualizerContent(
                settings = settings.audioEnhancements,
                audio = audio,
                onChange = settingsViewModel::setAudioEnhancements,
                perDeviceAutoEq = settings.deviceAudioProfiles.autoSwitchEnabled,
                onTogglePerDeviceAutoEq = settingsViewModel::setPerDeviceAutoEq,
            )
        }
        NowPlayingSheet.SLEEP -> SleepSheet(viewModel, onDismiss)
        else -> OptionsSheet(player, viewModel, onDismiss)
    }
}

@Composable
private fun SleepSheet(viewModel: PlaybackViewModel, onDismiss: () -> Unit) = SleepTimerContent(viewModel, onDismiss)

@Composable
private fun OptionsSheet(player: PlaybackUiState, viewModel: PlaybackViewModel, onDismiss: () -> Unit) {
    val lyricsPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::loadLyrics) }
    Column {
        Text(stringResource(R.string.playback_ui_options), Modifier.padding(20.dp), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.playback_ui_speed), Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.titleSmall)
        androidx.compose.foundation.lazy.LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(RustPlaybackSpeeds.presets.size) { index ->
                val speed = RustPlaybackSpeeds.presets[index]
                FilterChip(kotlin.math.abs(player.speed - speed) < 0.01f, { viewModel.setSpeed(speed) }, { Text(formatSpeed(speed)) })
            }
        }
        SettingsRow(Icons.Outlined.Lyrics, stringResource(R.string.playback_ui_lrc), detail = stringResource(R.string.playback_ui_lrc_detail), onClick = {
            lyricsPicker.launch(arrayOf("text/plain", "application/octet-stream"))
        })
        RepeatRegion(player, viewModel, onDismiss)
        PlaybackBookmarks(player, viewModel, onDismiss)
    }
}

@Composable
internal fun PlaybackBookmarks(player: PlaybackUiState, viewModel: PlaybackViewModel, onDismiss: () -> Unit) {
    var editing by remember(player.current?.mediaId) { mutableStateOf<Bookmark?>(null) }
    Column {
        if (player.current?.mediaId?.startsWith("external:") == true) {
            Text("Bookmarks for this file last until you switch media or close the session.",
                Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall)
        }
        val bookmarkLabel = stringResource(R.string.playback_ui_at, formatClock(player.positionMillis))
        SettingsRow(Icons.Outlined.BookmarkAdd, stringResource(R.string.playback_ui_save), detail = formatClock(player.positionMillis), onClick = {
            viewModel.addBookmark(bookmarkLabel)
        })
        if (player.bookmarks.isNotEmpty()) {
            Text(stringResource(R.string.playback_ui_bookmarks), Modifier.padding(20.dp), style = MaterialTheme.typography.titleSmall)
            player.bookmarks.forEach { bookmark ->
                ListItem(
                    modifier = Modifier.clickable { viewModel.seekToBookmark(bookmark); onDismiss() },
                    headlineContent = { Text(bookmark.name) },
                    supportingContent = { Text(formatClock(bookmark.positionMillis)) },
                    trailingContent = {
                        Row {
                            IconButton({ editing = bookmark }) { Icon(Icons.Outlined.Edit, stringResource(R.string.playback_ui_rename)) }
                            IconButton({ viewModel.deleteBookmark(bookmark) }) { Icon(Icons.Outlined.Delete, stringResource(R.string.playback_ui_delete)) }
                        }
                    },
                )
            }
        }
    }
    editing?.let { bookmark ->
        PlaylistNameDialog(stringResource(R.string.playback_ui_rename), bookmark.name, { viewModel.renameBookmark(bookmark, it); editing = null }) { editing = null }
    }
}
