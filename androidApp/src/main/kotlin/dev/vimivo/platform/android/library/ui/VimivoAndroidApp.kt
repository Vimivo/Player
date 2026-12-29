@file:Suppress(
    "ArgumentListWrapping",
    "ComplexCondition",
    "CyclomaticComplexMethod",
    "Indentation",
    "ImportOrdering",
    "LongMethod",
    "LongParameterList",
    "MaximumLineLength",
    "MaxLineLength",
    "MultiLineIfElse",
    "NoUnusedImports",
    "ParameterListWrapping",
    "PropertyWrapping",
    "StringTemplate",
    "TooManyFunctions",
    "Wrapping",
)

package dev.vimivo.platform.android.library.ui

import android.content.Intent
import android.content.ClipboardManager
import android.app.ActivityManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import dev.vimivo.platform.android.library.AndroidMediaConverter
import dev.vimivo.platform.android.library.AndroidRingtoneHelper
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import android.net.Uri
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.FilterChip
import androidx.compose.material3.InputChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.vimivo.ui.components.VimivoTabBar
import dev.vimivo.ui.components.VimivoTabItem
import androidx.compose.ui.window.Dialog
import dev.vimivo.core.model.LibraryCategoryField
import dev.vimivo.core.model.LibrarySort
import dev.vimivo.core.model.MediaItem
import dev.vimivo.core.model.MediaKind
import dev.vimivo.core.model.Playlist
import dev.vimivo.app.R
import dev.vimivo.features.home.HomeViewModel
import dev.vimivo.platform.android.library.AndroidThumbnailRepository
import dev.vimivo.platform.android.library.LibraryUiState
import dev.vimivo.platform.android.library.LibraryViewModel
import dev.vimivo.platform.android.library.MediaPermissionPolicy
import dev.vimivo.platform.android.library.PlaylistViewModel
import dev.vimivo.platform.android.network.NetworkViewModel
import dev.vimivo.platform.android.network.StreamPlaybackStatus
import dev.vimivo.platform.android.playback.PlaybackController
import dev.vimivo.platform.android.playback.PlaybackViewModel
import dev.vimivo.platform.android.playback.RustPlaybackSpeeds
import dev.vimivo.platform.android.settings.SettingsViewModel
import dev.vimivo.platform.android.ui.components.BottomSheet
import dev.vimivo.platform.android.ui.components.EmptyState
import dev.vimivo.platform.android.ui.components.ErrorState
import dev.vimivo.platform.android.ui.components.LoadingIndicator
import dev.vimivo.platform.android.ui.components.MediaArtwork
import dev.vimivo.platform.android.ui.components.MediaCard
import dev.vimivo.platform.android.ui.components.MiniPlayer
import dev.vimivo.platform.android.ui.components.SearchBar
import dev.vimivo.platform.android.ui.components.SettingsRow
import dev.vimivo.platform.android.ui.components.SongRow
import dev.vimivo.platform.android.ui.components.VideoCard
import dev.vimivo.platform.android.ui.theme.VimivoAndroidTheme
import dev.vimivo.platform.android.ui.theme.LocalReducedMotion
import dev.vimivo.settings.HomeSection
import dev.vimivo.settings.ThemeMode
import dev.vimivo.settings.LibraryViewMode
import dev.vimivo.ui.components.VimivoGlassSurface
import dev.vimivo.ui.theme.ShellNavigationMode
import dev.vimivo.ui.theme.VimivoGlassVariant
import dev.vimivo.ui.theme.VimivoShell
import dev.vimivo.ui.theme.VimivoPlayer
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.koin.compose.viewmodel.koinViewModel

private enum class AppDestination(val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    HOME("Home", Icons.Outlined.Home, Icons.Filled.Home),
    MUSIC("Music", Icons.Outlined.MusicNote, Icons.Filled.MusicNote),
    VIDEOS("Videos", Icons.Outlined.VideoLibrary, Icons.Filled.VideoLibrary),
    PLAYLISTS("Playlists", Icons.AutoMirrored.Outlined.QueueMusic, Icons.AutoMirrored.Filled.QueueMusic),
    SETTINGS("Settings", Icons.Outlined.Settings, Icons.Filled.Settings),
}

private val appTabs = AppDestination.entries.map { VimivoTabItem(it.label, it.icon, it.selectedIcon) }

/** Height of the floating mini player and tab bar stack that scrolling content must clear. */
private val LocalBottomChromePadding = staticCompositionLocalOf { 0.dp }

@Composable
internal fun aboveBottomChrome(padding: PaddingValues = PaddingValues()): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    return PaddingValues(
        start = padding.calculateStartPadding(layoutDirection),
        top = padding.calculateTopPadding(),
        end = padding.calculateEndPadding(layoutDirection),
        bottom = padding.calculateBottomPadding() + LocalBottomChromePadding.current,
    )
}

@Composable
fun VimivoAndroidApp(
    playback: PlaybackController,
    thumbnails: AndroidThumbnailRepository,
    permissions: MediaPermissionPolicy,
    onVideoPlayerState: (Boolean, Boolean) -> Unit = { _, _ -> },
    enterPictureInPicture: () -> Unit = {},
    externalOpen: ExternalOpenRequest? = null,
    settingsViewModel: SettingsViewModel = koinViewModel(),
    playbackViewModel: PlaybackViewModel = koinViewModel(),
) {
    val settings by settingsViewModel.state.collectAsState()
    VimivoAndroidTheme(settings) {
        AppShell(
            playback,
            thumbnails,
            permissions,
            settings.homeSections,
            settings.artworkBasedAccents,
            settings.audioVisualizerEnabled,
            playbackViewModel,
            settingsViewModel,
            onVideoPlayerState,
            enterPictureInPicture,
            externalOpen,
        )
    }
}

/** Brings the matching player forward after another app asked Vimivo to open a file; [id] makes repeats distinct. */
data class ExternalOpenRequest(val id: Long, val kind: MediaKind)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppShell(
    playback: PlaybackController,
    thumbnails: AndroidThumbnailRepository,
    permissions: MediaPermissionPolicy,
    homeSections: List<HomeSection>,
    artworkBasedAccents: Boolean,
    audioVisualizerEnabled: Boolean,
    playbackViewModel: PlaybackViewModel,
    settingsViewModel: SettingsViewModel,
    onVideoPlayerState: (Boolean, Boolean) -> Unit,
    enterPictureInPicture: () -> Unit,
    externalOpen: ExternalOpenRequest?,
) {
    var destination by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    var searchVisible by rememberSaveable { mutableStateOf(false) }
    var nowPlayingVisible by rememberSaveable { mutableStateOf(false) }
    var queueVisible by rememberSaveable { mutableStateOf(false) }
    var videoPlayerVisible by rememberSaveable { mutableStateOf(false) }
    var openUrlVisible by rememberSaveable { mutableStateOf(false) }
    val hazeState = rememberHazeState()

    LaunchedEffect(externalOpen?.id) {
        when (externalOpen?.kind) {
            MediaKind.VIDEO -> videoPlayerVisible = true
            null -> Unit
            else -> nowPlayingVisible = true
        }
    }

    BackHandler(
        enabled = videoPlayerVisible || nowPlayingVisible || queueVisible || searchVisible || destination != AppDestination.HOME,
    ) {
        when {
            videoPlayerVisible -> videoPlayerVisible = false
            nowPlayingVisible -> nowPlayingVisible = false
            queueVisible -> queueVisible = false
            searchVisible -> searchVisible = false
            destination != AppDestination.HOME -> destination = AppDestination.HOME
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val navigationMode = VimivoShell.navigationMode(maxWidth)
        val reserveBottomBar = maxHeight < 660.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
        val useRail = navigationMode != ShellNavigationMode.BOTTOM_BAR
        val useSplitQueue = navigationMode == ShellNavigationMode.RAIL_WITH_SPLIT_VIEW
        val nav: @Composable () -> Unit = {
            if (useRail) AppRail(destination) { destination = it } else AppBottomBar(destination, hazeState) { destination = it }
        }
        Row(Modifier.fillMaxSize()) {
            if (useRail) nav()
            Scaffold(
                modifier = Modifier.weight(1f),
                topBar = {
                    TopAppBar(
                        navigationIcon = {
                            if (destination == AppDestination.HOME) {
                                androidx.compose.foundation.Image(
                                    androidx.compose.ui.res.painterResource(dev.vimivo.app.R.drawable.ic_launcher_foreground),
                                    contentDescription = null,
                                    modifier = Modifier.size(56.dp),
                                )
                            }
                        },
                        title = {
                            Text(
                                if (destination == AppDestination.HOME) "Vimivo" else destination.label,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                modifier = Modifier.semantics { heading() },
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        },
                        actions = {
                            if (destination == AppDestination.VIDEOS) {
                                IconButton(onClick = { openUrlVisible = true }) {
                                    Icon(Icons.Outlined.Link, "Open URL or NAS")
                                }
                            }
                            IconButton(onClick = { searchVisible = !searchVisible }) {
                                Icon(Icons.Outlined.Search, "Global search")
                            }
                            IconButton(onClick = { queueVisible = !queueVisible }) {
                                Icon(Icons.AutoMirrored.Outlined.QueueMusic, if (queueVisible) "Close queue" else "Open queue")
                            }
                        },
                    )
                },
                bottomBar = {
                    val player by playbackViewModel.state.collectAsState()
                    Column(if (useRail) Modifier.navigationBarsPadding() else Modifier) {
                        player.current?.let { current ->
                            val media = remember(current) { current.toDomain() }
                            MiniPlayer(
                                media = media,
                                thumbnails = thumbnails,
                                isPlaying = player.isPlaying,
                                progress = if (player.durationMillis > 0) player.positionMillis.toFloat() / player.durationMillis else 0f,
                                onOpen = {
                                    if (media.kind == MediaKind.VIDEO) videoPlayerVisible = true
                                    else nowPlayingVisible = true
                                },
                                onToggle = playbackViewModel::togglePlayback,
                                onNext = playbackViewModel::next,
                                hazeState = hazeState,
                            )
                        }
                        if (!useRail) nav()
                    }
                },
            ) { padding ->
                val layoutDirection = LocalLayoutDirection.current
                CompositionLocalProvider(LocalBottomChromePadding provides if (reserveBottomBar) 0.dp else padding.calculateBottomPadding()) {
                Column(
                    Modifier
                        .hazeSource(hazeState)
                        .padding(
                            start = padding.calculateStartPadding(layoutDirection),
                            top = padding.calculateTopPadding(),
                            bottom = if (reserveBottomBar) padding.calculateBottomPadding() else 0.dp,
                            end = padding.calculateEndPadding(layoutDirection),
                        )
                        .fillMaxSize(),
                ) {
                    AnimatedVisibility(searchVisible, enter = fadeIn(), exit = fadeOut()) {
                        GlobalSearch(
                            thumbnails = thumbnails,
                            playback = playback,
                            onOpenVideo = { videoPlayerVisible = true },
                            onOpenPlaylists = { destination = AppDestination.PLAYLISTS },
                            onClose = { searchVisible = false },
                        )
                    }
                    val destinationContent: @Composable (AppDestination) -> Unit = { selected ->
                        when (selected) {
                            AppDestination.HOME -> HomeScreen(
                                visibleSections = homeSections,
                                thumbnails = thumbnails,
                                playback = playback,
                                openNetwork = { openUrlVisible = true },
                                openVideoPlayer = { videoPlayerVisible = true },
                                openPlaylists = { destination = AppDestination.PLAYLISTS },
                            )
                            AppDestination.MUSIC -> MusicScreen(thumbnails, playback, permissions)
                            AppDestination.VIDEOS -> VideoScreen(
                                thumbnails,
                                playback,
                                permissions,
                                openPlayer = { videoPlayerVisible = true },
                            )
                            AppDestination.PLAYLISTS -> PlaylistsScreen(thumbnails, playback)
                            AppDestination.SETTINGS -> SettingsScreen(settingsViewModel)
                        }
                    }
                    if (LocalReducedMotion.current) destinationContent(destination) else {
                        AnimatedContent(destination, label = "primary destination") { selected ->
                            destinationContent(selected)
                        }
                    }
                }
                }
            }
            if (useSplitQueue && queueVisible) {
                VimivoGlassSurface(
                    variant = VimivoGlassVariant.SHEET,
                    modifier = Modifier.width(VimivoShell.desktopQueueWidth).fillMaxHeight().padding(8.dp),
                ) {
                    QueueContent(playbackViewModel, thumbnails, Modifier.fillMaxSize())
                }
            }
        }
        if (!useSplitQueue && queueVisible) QueueSheet(playbackViewModel, thumbnails) { queueVisible = false }
    }
    if (openUrlVisible) {
        ModalBottomSheet(
            onDismissRequest = { openUrlVisible = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            NetworkScreen(
                onOpenVideo = {
                    openUrlVisible = false
                    videoPlayerVisible = true
                },
            )
        }
    }
    if (nowPlayingVisible) NowPlayingScreen(
        thumbnails,
        playback,
        playbackViewModel,
        settingsViewModel,
        artworkBasedAccents,
        audioVisualizerEnabled,
        { nowPlayingVisible = false },
    ) {
        queueVisible = true
    }
    if (videoPlayerVisible) AdvancedVideoPlayer(
        controller = playback.controller.collectAsState().value,
        viewModel = playbackViewModel,
        thumbnails = thumbnails,
        settings = settingsViewModel.state.collectAsState().value,
        onGestureSensitivity = settingsViewModel::setVideoGestureSensitivity,
        onPreferredSubtitleLanguage = settingsViewModel::setPreferredSubtitleLanguage,
        onPreferredAudioLanguage = settingsViewModel::setPreferredAudioLanguage,
        onSubtitlesEnabled = settingsViewModel::setSubtitlesEnabled,
        onSubtitleDelay = settingsViewModel::setSubtitleDelay,
        onAudioDelay = settingsViewModel::setAudioDelay,
        onSubtitleAppearance = settingsViewModel::setSubtitleAppearance,
        onPlayerState = onVideoPlayerState,
        onEnterPictureInPicture = enterPictureInPicture,
        onListenAsAudio = {
            videoPlayerVisible = false
            nowPlayingVisible = true
        },
        onDismiss = { videoPlayerVisible = false },
    )
}

@Composable
private fun AppBottomBar(selected: AppDestination, hazeState: HazeState, onSelect: (AppDestination) -> Unit) {
    VimivoTabBar(
        items = appTabs,
        selectedIndex = selected.ordinal,
        onSelect = { onSelect(AppDestination.entries[it]) },
        hazeState = hazeState,
    )
}

@Composable
private fun AppRail(selected: AppDestination, onSelect: (AppDestination) -> Unit) {
    VimivoGlassSurface(
        variant = VimivoGlassVariant.NAVIGATION,
        modifier = Modifier.width(VimivoShell.navigationRailWidth).fillMaxHeight().safeDrawingPadding().padding(8.dp),
    ) {
        NavigationRail(containerColor = Color.Transparent) {
            Spacer(Modifier.height(48.dp))
            AppDestination.entries.forEach { destination ->
                NavigationRailItem(
                    selected == destination,
                    { onSelect(destination) },
                    { Icon(if (selected == destination) destination.selectedIcon else destination.icon, destination.label) },
                    label = { Text(destination.label, maxLines = 1) },
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(
    visibleSections: List<HomeSection>,
    thumbnails: AndroidThumbnailRepository,
    playback: PlaybackController,
    openNetwork: () -> Unit,
    openVideoPlayer: () -> Unit,
    openPlaylists: () -> Unit,
    viewModel: HomeViewModel = koinViewModel(),
    playlistsViewModel: PlaylistViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val playlists by playlistsViewModel.playlists.collectAsState()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = aboveBottomChrome(PaddingValues(bottom = 24.dp))) {
        item {
            Column(Modifier.padding(20.dp)) {
                Text("Good to see you", style = MaterialTheme.typography.headlineMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                Text("Your music and videos, private and on this device.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        visibleSections.forEach { section ->
            when (section) {
                HomeSection.CONTINUE_WATCHING -> mediaSection("Continue watching", state.continueWatching, thumbnails, playback, openVideoPlayer)
                HomeSection.RECENTLY_PLAYED -> mediaSection("Recently played", state.recentlyPlayed, thumbnails, playback, openVideoPlayer)
                HomeSection.RECENT_MUSIC -> mediaSection("Recently added music", state.recentlyAddedMusic, thumbnails, playback, openVideoPlayer)
                HomeSection.RECENT_VIDEOS -> mediaSection("Recently added videos", state.recentlyAddedVideos, thumbnails, playback, openVideoPlayer)
                HomeSection.FAVORITES -> mediaSection("Favorites", state.favorites, thumbnails, playback, openVideoPlayer)
                HomeSection.PLAYLISTS -> if (playlists.isNotEmpty()) item {
                    SectionTitle("Quick playlists")
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(playlists, key = { it.id }) { playlist ->
                            Surface(
                                onClick = {
                                    playlistsViewModel.load(playlist)
                                    openPlaylists()
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.width(180.dp),
                            ) {
                                Column(Modifier.padding(18.dp)) {
                                    Icon(Icons.AutoMirrored.Outlined.QueueMusic, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.height(20.dp))
                                    Text(playlist.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${playlist.items.size} items", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                HomeSection.OPEN_STREAM -> item {
                    Surface(
                        onClick = openNetwork,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = androidx.compose.foundation.shape.CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) {
                                Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Link, null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                            }
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Open network stream or NAS", style = MaterialTheme.typography.titleMedium)
                                Text("HTTP, HLS, RTSP, WebDAV, SMB & SFTP", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (visibleSections.all { sectionItems(it, state).isEmpty() } && playlists.isEmpty()) item {
            EmptyState(title = "Your home is ready", detail = "Media and playback activity will appear here as you use Vimivo.")
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.mediaSection(
    title: String,
    media: List<MediaItem>,
    thumbnails: AndroidThumbnailRepository,
    playback: PlaybackController,
    openVideoPlayer: () -> Unit,
) {
    if (media.isEmpty()) return
    item { SectionTitle(title) }
    item {
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(media, key = { it.id.value }) { item ->
                MediaCard(item, thumbnails) {
                    playback.playQueue(media, media.indexOf(item))
                    if (item.kind == MediaKind.VIDEO) openVideoPlayer()
                }
            }
        }
    }
    item { Spacer(Modifier.height(24.dp)) }
}

private fun sectionItems(section: HomeSection, state: dev.vimivo.features.home.HomeUiState) = when (section) {
    HomeSection.CONTINUE_WATCHING -> state.continueWatching
    HomeSection.RECENTLY_PLAYED -> state.recentlyPlayed
    HomeSection.RECENT_MUSIC -> state.recentlyAddedMusic
    HomeSection.RECENT_VIDEOS -> state.recentlyAddedVideos
    HomeSection.FAVORITES -> state.favorites
    else -> emptyList()
}

@Composable
private fun SectionTitle(title: String) = Text(
    title,
    style = MaterialTheme.typography.titleLarge,
    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp).semantics { heading() },
)

@Composable
private fun MusicScreen(
    thumbnails: AndroidThumbnailRepository,
    playback: PlaybackController,
    permissions: MediaPermissionPolicy,
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    var selectedAction by remember { mutableStateOf<MediaItem?>(null) }
    var sortVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.selectKind(MediaKind.AUDIO) }
    LibraryChrome(state, viewModel, permissions, MediaKind.AUDIO) {
        FilterChipRow(
            listOf(
                "All songs" to { viewModel.selectKind(MediaKind.AUDIO) },
                "Albums" to { viewModel.showCategories(LibraryCategoryField.ALBUM) },
                "Artists" to { viewModel.showCategories(LibraryCategoryField.ARTIST) },
                "Album artists" to { viewModel.showCategories(LibraryCategoryField.ALBUM_ARTIST) },
                "Genres" to { viewModel.showCategories(LibraryCategoryField.GENRE) },
                "Folders" to { viewModel.showCategories(LibraryCategoryField.FOLDER) },
                "Recently added" to viewModel::recentlyAddedMusic,
                "Recently played" to viewModel::recentlyPlayedMusic,
                "Favorites" to viewModel::favorites,
            ),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.End) {
            LibraryViewToggle(state.viewMode, viewModel::setViewMode)
            OutlinedButton({ sortVisible = true }) { Icon(Icons.AutoMirrored.Outlined.List, null); Text(" Sort") }
        }
        val detailTitle = state.query.album ?: state.query.artist ?: state.query.albumArtist ?: state.query.genre ?: state.query.folderPath
        BackHandler(enabled = detailTitle != null) { viewModel.selectKind(MediaKind.AUDIO) }
        if (detailTitle != null) MusicCollectionHeader(
            title = detailTitle,
            subtitle = collectionSubtitle(state),
            items = state.items,
            thumbnails = thumbnails,
            onPlay = { viewModel.resolveCurrentItems { playback.playQueue(it) } },
            onShuffle = { viewModel.resolveCurrentItems { playback.playQueue(it, shuffle = true) } },
            onQueue = { viewModel.resolveCurrentItems(playback::addToQueue) },
            onFavorite = if (state.query.album != null) ({ viewModel.setFavorite(state.items, state.items.any { !it.isFavorite }) }) else null,
            onBack = { viewModel.selectKind(MediaKind.AUDIO) },
        )
        CategoryOrMediaList(state, viewModel, thumbnails, playback) { selectedAction = it }
    }
    if (sortVisible) SortSheet(state.query.sort, { sort -> viewModel.sort(sort); sortVisible = false }) { sortVisible = false }
    selectedAction?.let { item -> MediaActionsSheet(item, playback, viewModel, { selectedAction = null }) }
}

@Composable
private fun VideoScreen(
    thumbnails: AndroidThumbnailRepository,
    playback: PlaybackController,
    permissions: MediaPermissionPolicy,
    openPlayer: () -> Unit,
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) { viewModel.selectKind(MediaKind.VIDEO) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<dev.vimivo.core.model.MediaId>()) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showWifiDialog by remember { mutableStateOf(false) }
    var showAddToPlaylistSheet by remember { mutableStateOf(false) }
    var propertiesMedia by remember { mutableStateOf<MediaItem?>(null) }
    var showPrivateFolderDialog by remember { mutableStateOf(false) }
    var cinemaWallMode by remember { mutableStateOf(false) }
    var currentSort by remember { mutableStateOf(LibrarySort.TITLE) }
    var isAscending by remember { mutableStateOf(true) }
    val playlistsViewModel: PlaylistViewModel = koinViewModel()
    val playlists by playlistsViewModel.playlists.collectAsState()
    val bottomChrome = LocalBottomChromePadding.current

    val lastPlayedItem = remember(state.items) {
        state.items.filter { (it.lastPlayedAtEpochMillis ?: 0L) > 0L }
            .maxByOrNull { it.lastPlayedAtEpochMillis ?: 0L }
    }

    Box(Modifier.fillMaxSize()) {
        LibraryChrome(state, viewModel, permissions, MediaKind.VIDEO) {
            FilterChipRow(
                listOf(
                    "All videos" to { viewModel.selectKind(MediaKind.VIDEO) },
                    "Folders" to { viewModel.showCategories(LibraryCategoryField.FOLDER) },
                    "Continue watching" to viewModel::continueWatching,
                    "Recently watched" to viewModel::recentlyWatched,
                    "Recently added" to viewModel::recentlyAdded,
                    "Favorites" to viewModel::favoriteVideos,
                    (if (state.vaultUnlocked) "Lock Vault" else "Private Vault") to {
                        if (state.vaultUnlocked) viewModel.lockVault() else showPrivateFolderDialog = true
                    },
                ),
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showSortSheet = true }) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, "Sort videos")
                    }
                    IconButton(onClick = { showWifiDialog = true }) {
                        Icon(Icons.Outlined.Share, "Wi-Fi Sharing")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = cinemaWallMode,
                        onClick = { cinemaWallMode = !cinemaWallMode },
                        label = { Text("Poster Wall") },
                    )
                    LibraryViewToggle(state.viewMode) { mode ->
                        cinemaWallMode = false
                        viewModel.setViewMode(mode)
                    }
                }
            }
            if (state.categories != null) {
                LazyColumn(contentPadding = aboveBottomChrome()) {
                    items(state.categories!!, key = { it.name }) { category ->
                        MxFolderRow(
                            name = category.name,
                            videoCount = category.itemCount,
                            newCount = category.newCount,
                            isHidden = category.name in state.hiddenFolders,
                            onClick = { viewModel.selectCategory(category) },
                            onToggleHidden = {
                                if (category.name in state.hiddenFolders) viewModel.unhideFolder(category.name)
                                else viewModel.hideFolder(category.name)
                            },
                        )
                    }
                }
            } else if (cinemaWallMode) {
                CinemaPosterWall(
                    state = state,
                    thumbnails = thumbnails,
                    playback = playback,
                    viewModel = viewModel,
                    openPlayer = openPlayer,
                )
            } else if (state.viewMode == LibraryViewMode.GRID) {
                VideoGrid(
                    state = state,
                    thumbnails = thumbnails,
                    playback = playback,
                    viewModel = viewModel,
                    isSelectionMode = selectionMode,
                    selectedIds = selectedIds,
                    onToggleSelect = { id ->
                        selectedIds = if (selectedIds.contains(id)) selectedIds - id else selectedIds + id
                        if (selectedIds.isEmpty()) selectionMode = false
                    },
                    onStartSelection = { id ->
                        selectionMode = true
                        selectedIds = setOf(id)
                    },
                    openPlayer = openPlayer,
                )
            } else {
                VideoList(
                    state = state,
                    thumbnails = thumbnails,
                    playback = playback,
                    viewModel = viewModel,
                    isSelectionMode = selectionMode,
                    selectedIds = selectedIds,
                    lastPlayedId = lastPlayedItem?.id,
                    onToggleSelect = { id ->
                        selectedIds = if (selectedIds.contains(id)) selectedIds - id else selectedIds + id
                        if (selectedIds.isEmpty()) selectionMode = false
                    },
                    onStartSelection = { id ->
                        selectionMode = true
                        selectedIds = setOf(id)
                    },
                    onProperties = { propertiesMedia = it },
                    openPlayer = openPlayer,
                )
            }
        }

        // Play Last Floating Button (respects floating tab bar + mini-player clearance)
        if (lastPlayedItem != null && !selectionMode && state.categories == null) {
            MxPlayLastFab(
                lastPlayedItem = lastPlayedItem,
                onClick = {
                    playback.play(lastPlayedItem)
                    openPlayer()
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = bottomChrome + 16.dp),
            )
        }

        // Multi-select bottom action bar
        if (selectionMode) {
            MxMultiSelectBottomBar(
                selectedCount = selectedIds.size,
                onClose = {
                    selectionMode = false
                    selectedIds = emptySet()
                },
                onShare = {
                    val selectedMedia = state.items.filter { selectedIds.contains(it.id) }
                    val sendIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                        type = "video/*"
                        val uris = ArrayList(selectedMedia.map { Uri.parse(it.uri) })
                        putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Share videos"))
                },
                onDelete = {
                    val selectedMedia = state.items.filter { selectedIds.contains(it.id) }
                    viewModel.deleteMedia(context, selectedMedia) { msg ->
                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                    }
                    selectionMode = false
                    selectedIds = emptySet()
                },
                onRename = {
                    val item = state.items.firstOrNull { selectedIds.contains(it.id) }
                    propertiesMedia = item
                    selectionMode = false
                },
                onAddToPlaylist = {
                    showAddToPlaylistSheet = true
                },
                onProperties = {
                    val item = state.items.firstOrNull { selectedIds.contains(it.id) }
                    propertiesMedia = item
                },
                onExtractAudio = {
                    val selectedMedia = state.items.filter { selectedIds.contains(it.id) }
                    viewModel.extractAudio(context, selectedMedia) { msg ->
                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                    }
                    selectionMode = false
                    selectedIds = emptySet()
                },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomChrome + 8.dp),
            )
        }
    }

    if (showAddToPlaylistSheet) {
        val selectedMedia = state.items.filter { selectedIds.contains(it.id) }
        BottomSheet({ showAddToPlaylistSheet = false }) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Add ${selectedMedia.size} videos to playlist", style = MaterialTheme.typography.titleLarge)
                if (playlists.isEmpty()) {
                    Text("No playlists yet. Create one in the Playlists tab first.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    playlists.forEach { playlist ->
                        SettingsRow(
                            Icons.AutoMirrored.Outlined.QueueMusic,
                            playlist.name,
                            detail = "${playlist.items.size} items",
                            onClick = {
                                playlistsViewModel.add(playlist, selectedMedia)
                                android.widget.Toast.makeText(context, "Added to ${playlist.name}", android.widget.Toast.LENGTH_SHORT).show()
                                showAddToPlaylistSheet = false
                                selectionMode = false
                                selectedIds = emptySet()
                            },
                        )
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        MxSortSheet(
            currentSort = currentSort,
            isAscending = isAscending,
            onSelectSort = { sort, asc ->
                currentSort = sort
                isAscending = asc
                viewModel.sort(sort, descending = !asc)
            },
            onDismiss = { showSortSheet = false },
        )
    }

    propertiesMedia?.let { media ->
        MxMediaPropertiesDialog(media = media, onDismiss = { propertiesMedia = null })
    }

    if (showPrivateFolderDialog) {
        MxPrivateFolderDialog(
            hasPinSet = state.hasVaultPin,
            onUnlock = viewModel::unlockVault,
            onSetPin = viewModel::setVaultPin,
            onBiometric = LocalActivity.current
                ?.takeIf { dev.vimivo.platform.android.library.VaultBiometric.isAvailable(it) }
                ?.let { activity ->
                    { dev.vimivo.platform.android.library.VaultBiometric.authenticate(activity, viewModel::unlockVaultWithBiometric) }
                },
            onDismiss = { showPrivateFolderDialog = false },
        )
    }

    if (showWifiDialog) {
        MxWifiTransferDialog(onDismiss = { showWifiDialog = false })
    }
}

@Composable
private fun PlaylistsScreen(
    thumbnails: AndroidThumbnailRepository,
    playback: PlaybackController,
    viewModel: PlaylistViewModel = koinViewModel(),
    library: LibraryViewModel = koinViewModel(),
) {
    val playlists by viewModel.playlists.collectAsState()
    val playlistItems by viewModel.selectedItems.collectAsState()
    var selectedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedAction by remember { mutableStateOf<MediaItem?>(null) }
    val selectedPlaylist = playlists.firstOrNull { it.id == selectedPlaylistId }
    BackHandler(enabled = selectedPlaylist != null) { selectedPlaylistId = null }
    if (selectedPlaylist != null) {
        PlaylistDetail(selectedPlaylist, playlistItems, thumbnails, playback, viewModel, { selectedPlaylistId = null }) {
            selectedAction = it
        }
    } else {
        PlaylistList(playlists, viewModel) { playlist ->
            selectedPlaylistId = playlist.id
            viewModel.load(playlist)
        }
    }
    selectedAction?.let { item -> MediaActionsSheet(item, playback, library, { selectedAction = null }) }
}

/** Single-select filter row; the selection survives configuration changes. */
@Composable
private fun FilterChipRow(options: List<Pair<String, () -> Unit>>) {
    var selected by rememberSaveable { mutableStateOf(options.first().first) }
    LazyRow(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(options, key = { it.first }) { (label, action) ->
            FilterChip(
                selected = selected == label,
                onClick = {
                    selected = label
                    action()
                },
                label = { Text(label) },
            )
        }
    }
}

@Composable
private fun LibraryViewToggle(viewMode: LibraryViewMode, onChange: (LibraryViewMode) -> Unit) {
    Row {
        IconButton(
            onClick = { onChange(LibraryViewMode.LIST) },
            enabled = viewMode != LibraryViewMode.LIST,
        ) { Icon(Icons.AutoMirrored.Outlined.List, "List view") }
        IconButton(
            onClick = { onChange(LibraryViewMode.GRID) },
            enabled = viewMode != LibraryViewMode.GRID,
        ) { Icon(Icons.Outlined.GridView, "Grid view") }
    }
}

@Composable
private fun LibraryChrome(
    state: LibraryUiState,
    viewModel: LibraryViewModel,
    permissions: MediaPermissionPolicy,
    kind: MediaKind,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { viewModel.permissionsChanged() }
    val file = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            viewModel.importFile(uri.toString())
        }
    }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            runCatching { context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            viewModel.importFolder(it.toString())
        }
    }
    Column(Modifier.fillMaxSize()) {
        if ((kind == MediaKind.AUDIO && state.permissions.audio.name == "DENIED") || (kind == MediaKind.VIDEO && state.permissions.video.name == "DENIED")) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.padding(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Library access is optional", style = MaterialTheme.typography.titleMedium)
                    Text("Allow access to discover shared media, or open individual files and folders with Android's picker.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({
                            val perms = (if (kind == MediaKind.AUDIO) permissions.audioRequest() else permissions.videoRequest()) + permissions.notificationRequest()
                            request.launch(perms)
                        }) { Text("Allow access") }
                        OutlinedButton({ file.launch(arrayOf("audio/*", "video/*")) }) { Text("Open files") }
                        OutlinedButton({ folder.launch(null) }) { Text("Add folder") }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                androidx.compose.material3.FilledTonalButton(
                    onClick = { file.launch(arrayOf("audio/*", "video/*")) },
                    modifier = Modifier.semantics { contentDescription = "Import local audio or video files" },
                ) {
                    Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import files")
                }
                androidx.compose.material3.FilledTonalButton(
                    onClick = { folder.launch(null) },
                    modifier = Modifier.semantics { contentDescription = "Add and scan a folder" },
                ) {
                    Icon(Icons.Outlined.CreateNewFolder, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add folder")
                }
            }
        }
        state.errorMessage?.let { ErrorState(it, viewModel::rescan) }
        content()
    }
}

@Composable
private fun CategoryOrMediaList(
    state: LibraryUiState,
    viewModel: LibraryViewModel,
    thumbnails: AndroidThumbnailRepository,
    playback: PlaybackController,
    onMore: (MediaItem) -> Unit = {},
) {
    when {
        state.isLoading && state.items.isEmpty() && state.categories == null -> LoadingIndicator()
        state.categories != null -> LazyColumn(contentPadding = aboveBottomChrome()) {
            items(state.categories, key = { it.name }) { category ->
                ListItem(
                    modifier = Modifier.clickable { viewModel.selectCategory(category) },
                    leadingContent = { Icon(Icons.Outlined.Folder, null) },
                    headlineContent = { Text(category.name) },
                    supportingContent = { Text("${category.itemCount} items") },
                )
            }
        }
        state.items.isEmpty() -> EmptyState(title = "No music found", detail = "Add a folder, open a file, or grant library access.", action = "Rescan", onAction = viewModel::rescan)
        state.viewMode == LibraryViewMode.GRID -> LazyVerticalGrid(
            columns = GridCells.Adaptive(168.dp),
            contentPadding = aboveBottomChrome(PaddingValues(16.dp)),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(state.items, key = { it.id.value }) { item ->
                MediaCard(item, thumbnails) {
                    viewModel.resolveCurrentItems { all ->
                        playback.playQueue(all, all.indexOfFirst { it.id == item.id }.coerceAtLeast(0))
                    }
                }
            }
            if (state.hasMore) item { OutlinedButton(viewModel::loadMore, Modifier.fillMaxWidth()) { Text("Load more") } }
        }
        else -> LazyColumn(contentPadding = aboveBottomChrome()) {
            items(state.items, key = { it.id.value }) { item ->
                SongRow(
                    media = item,
                    thumbnails = thumbnails,
                    onClick = {
                        viewModel.resolveCurrentItems { all ->
                            playback.playQueue(all, all.indexOfFirst { it.id == item.id }.coerceAtLeast(0))
                        }
                    },
                    onFavorite = { viewModel.toggleFavorite(item) },
                    onMore = { onMore(item) },
                )
                HorizontalDivider(Modifier.padding(start = 76.dp))
            }
            if (state.hasMore) item { OutlinedButton(viewModel::loadMore, Modifier.fillMaxWidth().padding(16.dp)) { Text("Load more") } }
        }
    }
}

@Composable
private fun VideoList(
    state: LibraryUiState,
    thumbnails: AndroidThumbnailRepository,
    playback: PlaybackController,
    viewModel: LibraryViewModel,
    isSelectionMode: Boolean,
    selectedIds: Set<dev.vimivo.core.model.MediaId>,
    lastPlayedId: dev.vimivo.core.model.MediaId?,
    onToggleSelect: (dev.vimivo.core.model.MediaId) -> Unit,
    onStartSelection: (dev.vimivo.core.model.MediaId) -> Unit,
    onProperties: (MediaItem) -> Unit,
    openPlayer: () -> Unit,
) {
    when {
        state.isLoading && state.items.isEmpty() -> LoadingIndicator("Loading videos")
        state.items.isEmpty() -> EmptyState(Icons.Outlined.VideoLibrary, "No videos found", "Add a folder, open a video, or grant library access.", "Rescan", viewModel::rescan)
        else -> LazyColumn(contentPadding = aboveBottomChrome(PaddingValues(vertical = 8.dp))) {
            items(state.items, key = { it.id.value }) { item ->
                MxVideoRow(
                    media = item,
                    thumbnails = thumbnails,
                    isSelectionMode = isSelectionMode,
                    isSelected = selectedIds.contains(item.id),
                    isLastPlayed = item.id == lastPlayedId,
                    onClick = {
                        if (isSelectionMode) {
                            onToggleSelect(item.id)
                        } else {
                            viewModel.resolveCurrentItems { videos ->
                                playback.playQueue(videos, videos.indexOfFirst { it.id == item.id }.coerceAtLeast(0))
                                openPlayer()
                            }
                        }
                    },
                    onLongClick = {
                        if (!isSelectionMode) onStartSelection(item.id)
                        else onToggleSelect(item.id)
                    },
                    onMore = { onProperties(item) },
                )
                HorizontalDivider(Modifier.padding(start = 140.dp))
            }
            if (state.hasMore) item { OutlinedButton(viewModel::loadMore, Modifier.fillMaxWidth().padding(16.dp)) { Text("Load more") } }
        }
    }
}

@Composable
private fun VideoGrid(
    state: LibraryUiState,
    thumbnails: AndroidThumbnailRepository,
    playback: PlaybackController,
    viewModel: LibraryViewModel,
    isSelectionMode: Boolean,
    selectedIds: Set<dev.vimivo.core.model.MediaId>,
    onToggleSelect: (dev.vimivo.core.model.MediaId) -> Unit,
    onStartSelection: (dev.vimivo.core.model.MediaId) -> Unit,
    openPlayer: () -> Unit,
) {
    when {
        state.isLoading && state.items.isEmpty() -> LoadingIndicator("Loading videos")
        state.items.isEmpty() -> EmptyState(Icons.Outlined.VideoLibrary, "No videos found", "Add a folder, open a video, or grant library access.", "Rescan", viewModel::rescan)
        else -> LazyVerticalGrid(
            columns = GridCells.Adaptive(200.dp),
            contentPadding = aboveBottomChrome(PaddingValues(16.dp)),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(state.items, key = { it.id.value }) { item ->
                MxVideoCard(
                    media = item,
                    thumbnails = thumbnails,
                    isSelectionMode = isSelectionMode,
                    isSelected = selectedIds.contains(item.id),
                    onClick = {
                        if (isSelectionMode) {
                            onToggleSelect(item.id)
                        } else {
                            viewModel.resolveCurrentItems { videos ->
                                playback.playQueue(videos, videos.indexOfFirst { it.id == item.id }.coerceAtLeast(0))
                                openPlayer()
                            }
                        }
                    },
                    onLongClick = {
                        if (!isSelectionMode) onStartSelection(item.id)
                        else onToggleSelect(item.id)
                    },
                )
            }
            if (state.hasMore) {
                item {
                    OutlinedButton(
                        onClick = viewModel::loadMore,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    ) { Text("Load more") }
                }
            }
        }
    }
}

@Composable
private fun MusicCollectionHeader(
    title: String,
    subtitle: String,
    items: List<MediaItem>,
    thumbnails: AndroidThumbnailRepository,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onQueue: () -> Unit,
    onFavorite: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    val representative = items.firstOrNull()
    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (onBack != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onBack) { Text("← Back") }
            }
        }
        representative?.let { MediaArtwork(it, thumbnails, Modifier.size(180.dp)) }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.headlineLarge)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onPlay) { Text("Play all") }
            OutlinedButton(onShuffle) { Icon(Icons.Outlined.Shuffle, null); Text(" Shuffle") }
            IconButton(onQueue) { Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, "Add collection to queue") }
            onFavorite?.let { action -> IconButton(action) { Icon(Icons.Outlined.Favorite, "Favorite album") } }
        }
    }
}

private fun collectionSubtitle(state: LibraryUiState): String {
    val total = state.items.sumOf { it.durationMillis ?: 0 }
    val type = when {
        state.query.album != null -> listOfNotNull(
            state.items.firstOrNull()?.artist ?: "Unknown artist",
            state.items.mapNotNull(MediaItem::releaseYear).distinct().singleOrNull()?.toString(),
        ).joinToString(" · ")
        state.query.artist != null || state.query.albumArtist != null -> "${state.items.mapNotNull(MediaItem::album).distinct().size} albums"
        state.query.folderPath != null -> "Folder"
        state.query.genre != null -> "Genre"
        else -> "Collection"
    }
    return "$type · ${state.totalCount} tracks · ${formatDuration(total)}"
}

@Composable
private fun PlaylistList(playlists: List<Playlist>, viewModel: PlaylistViewModel, onSelect: (Playlist) -> Unit) {
    var creating by remember { mutableStateOf(false) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::import) }
    Column {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ creating = true }) { Text("Create playlist") }
            OutlinedButton({ importer.launch(arrayOf("audio/x-mpegurl", "application/vnd.apple.mpegurl", "text/plain")) }) { Text("Import M3U") }
        }
    if (playlists.isEmpty()) {
        EmptyState(Icons.AutoMirrored.Outlined.QueueMusic, "No playlists", "Create playlists from your library to see them here.")
    } else {
        LazyColumn(contentPadding = aboveBottomChrome()) {
            items(playlists, key = Playlist::id) { playlist ->
                ListItem(
                    modifier = Modifier.clickable { onSelect(playlist) },
                    leadingContent = { Icon(Icons.AutoMirrored.Outlined.QueueMusic, null) },
                    headlineContent = { Text(playlist.name) },
                    supportingContent = { Text("${playlist.items.size} tracks") },
                )
            }
        }
    }
    }
    if (creating) PlaylistNameDialog("Create playlist", "New playlist", { viewModel.create(it); creating = false }) { creating = false }
}

@Composable
private fun PlaylistDetail(
    playlist: Playlist,
    media: List<MediaItem>,
    thumbnails: AndroidThumbnailRepository,
    playback: PlaybackController,
    viewModel: PlaylistViewModel,
    onDeleted: () -> Unit,
    onMore: (MediaItem) -> Unit,
) {
    var renaming by remember { mutableStateOf(false) }
    var duplicating by remember { mutableStateOf(false) }
    val error by viewModel.error.collectAsState()
    LaunchedEffect(playlist.id, playlist.items) { viewModel.load(playlist) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
        uri?.let { viewModel.export(it, playlist) }
    }
    Column(Modifier.fillMaxSize()) {
        error?.let { msg ->
            Text(
                msg,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }
        MusicCollectionHeader(
            playlist.name,
            "${media.size} available tracks · ${formatDuration(media.sumOf { it.durationMillis ?: 0 })}",
            media,
            thumbnails,
            { playback.playQueue(media) },
            { playback.playQueue(media, shuffle = true) },
            { playback.addToQueue(media) },
            onBack = onDeleted,
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { OutlinedButton({ renaming = true }) { Text("Rename") } }
            item { OutlinedButton({ duplicating = true }) { Text("Duplicate") } }
            item { OutlinedButton({ exporter.launch("${playlist.name}.m3u8") }) { Text("Export") } }
            item { OutlinedButton({ viewModel.delete(playlist); onDeleted() }) { Text("Delete") } }
        }
        LazyColumn(contentPadding = aboveBottomChrome()) {
            items(media, key = { it.id.value }) { item ->
                val index = media.indexOf(item)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        SongRow(item, thumbnails, { playback.playQueue(media, index) }, onMore = { onMore(item) })
                    }
                    IconButton({ if (index > 0) viewModel.move(playlist, index, index - 1) }, enabled = index > 0) { Icon(Icons.Outlined.ArrowUpward, "Move up") }
                    IconButton({ if (index < media.lastIndex) viewModel.move(playlist, index, index + 1) }, enabled = index < media.lastIndex) { Icon(Icons.Outlined.ArrowDownward, "Move down") }
                    IconButton({ viewModel.remove(playlist, index) }) { Icon(Icons.Outlined.Delete, "Remove from playlist") }
                }
            }
        }
    }
    if (renaming) PlaylistNameDialog("Rename playlist", playlist.name, { viewModel.rename(playlist, it); renaming = false }) { renaming = false }
    if (duplicating) PlaylistNameDialog("Duplicate playlist", "${playlist.name} copy", { viewModel.duplicate(playlist, it); duplicating = false }) { duplicating = false }
}

@Composable
internal fun PlaylistNameDialog(title: String, initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember(initial) { mutableStateOf(initial) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onDismiss) { Text("Cancel") }
                    Button({ onConfirm(name) }, enabled = name.isNotBlank()) { Text("Save") }
                }
            }
        }
    }
}

@Composable
private fun SortSheet(selected: LibrarySort, onSelect: (LibrarySort) -> Unit, onDismiss: () -> Unit) {
    BottomSheet(onDismiss) {
        Text("Sort music", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(20.dp))
        listOf(
            LibrarySort.TITLE to "Title",
            LibrarySort.ARTIST to "Artist",
            LibrarySort.ALBUM to "Album",
            LibrarySort.DURATION to "Duration",
            LibrarySort.DATE_ADDED to "Date added",
            LibrarySort.FILE_SIZE to "File size",
            LibrarySort.TRACK_NUMBER to "Track number",
        ).forEach { (sort, label) ->
            SettingsRow(Icons.AutoMirrored.Outlined.List, label, checked = selected == sort) { onSelect(sort) }
        }
    }
}

@Composable
private fun MediaActionsSheet(
    item: MediaItem,
    playback: PlaybackController,
    library: LibraryViewModel,
    onDismiss: () -> Unit,
    playlistsViewModel: PlaylistViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    val playlists by playlistsViewModel.playlists.collectAsState()
    BottomSheet(onDismiss) {
        Text(item.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(20.dp))
        SettingsRow(Icons.Outlined.SkipNext, "Play next", onClick = { playback.playNext(listOf(item)); onDismiss() })
        SettingsRow(Icons.AutoMirrored.Outlined.PlaylistAdd, "Add to queue", onClick = { playback.addToQueue(listOf(item)); onDismiss() })
        if (playlists.isNotEmpty()) {
            Text("Add to playlist", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            playlists.forEach { playlist ->
                SettingsRow(Icons.AutoMirrored.Outlined.QueueMusic, playlist.name, detail = "${playlist.items.size} items", onClick = {
                    playlistsViewModel.add(playlist, listOf(item))
                    onDismiss()
                })
            }
        }
        SettingsRow(Icons.Outlined.Favorite, if (item.isFavorite) "Remove favorite" else "Add favorite", onClick = { library.toggleFavorite(item); onDismiss() })
        if (item.kind == MediaKind.AUDIO) {
            SettingsRow(Icons.Filled.MusicNote, "Set as phone ringtone", onClick = {
                val uri = android.net.Uri.parse(item.uri)
                val res = AndroidRingtoneHelper.setAsRingtone(context, uri)
                res.onSuccess { changed ->
                    if (changed) {
                        android.widget.Toast.makeText(context, "Ringtone set successfully", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }.onFailure { err ->
                    android.widget.Toast.makeText(context, "Could not set ringtone: ${err.message}", android.widget.Toast.LENGTH_SHORT).show()
                }
                onDismiss()
            })
        }
        if (item.kind == MediaKind.VIDEO) {
            SettingsRow(Icons.Filled.MusicNote, "Extract audio (M4A)", onClick = {
                library.extractAudio(context, listOf(item)) { msg ->
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                }
                onDismiss()
            })
        }
        if (item.uri.startsWith("content://") || item.uri.startsWith("http://") || item.uri.startsWith("https://")) {
            SettingsRow(Icons.Outlined.Share, "Share media reference", onClick = {
                val uri = android.net.Uri.parse(item.uri)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    if (uri.scheme == "content") {
                        type = item.mimeType ?: "*/*"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = android.content.ClipData.newRawUri(item.title, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } else {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, item.uri)
                    }
                }
                context.startActivity(Intent.createChooser(intent, "Share ${item.title}"))
                onDismiss()
            })
        }
        ListItem(
            leadingContent = { Icon(Icons.Outlined.Info, null) },
            headlineContent = { Text("Media information") },
            supportingContent = {
                Text(
                    listOfNotNull(
                        item.fileName?.let { "File: $it" },
                        item.artist ?: "Unknown artist",
                        item.album ?: "Unknown album",
                        item.mimeType,
                        item.durationMillis?.let(::formatDuration),
                        item.sizeBytes?.let(::formatBytes),
                        item.width?.let { width -> item.height?.let { height -> "${width}×$height" } },
                        item.frameRate?.let { "$it fps" },
                        item.bitrate?.let { "${it / 1_000} kbps" },
                        item.folderPath?.let { "Folder: $it" },
                        item.trackNumber?.let { "Track $it" },
                        item.discNumber?.let { "Disc $it" },
                        item.dateAddedEpochSeconds?.let { "Added: $it" },
                        item.dateModifiedEpochSeconds?.let { "Modified: $it" },
                    ).joinToString(" · ") +
                        "\nMetadata is read-only for this source. Vimivo never modifies the file without reliable write access and explicit confirmation.",
                )
            },
        )
    }
}

private fun formatDuration(milliseconds: Long): String {
    val totalSeconds = milliseconds.coerceAtLeast(0) / 1_000
    return if (totalSeconds >= 3_600) "%d:%02d:%02d".format(totalSeconds / 3_600, totalSeconds / 60 % 60, totalSeconds % 60)
    else "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_073_741_824 -> "%.1f GB".format(bytes / 1_073_741_824.0)
    bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0)
    else -> "${bytes / 1024} KB"
}

@Composable
private fun NetworkScreen(
    onOpenVideo: () -> Unit = {},
    viewModel: NetworkViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var addingLocation by remember { mutableStateOf(false) }
    if (addingLocation) {
        NetworkLocationDialog(
            onDismiss = { addingLocation = false },
            onSave = { protocol, name, endpoint, username, password ->
                when (protocol) {
                    dev.vimivo.network.NetworkProtocol.SMB -> viewModel.addSmbLocation(name, endpoint, username, password)
                    dev.vimivo.network.NetworkProtocol.SFTP -> viewModel.addSftpLocation(name, endpoint, username, password)
                    else -> viewModel.addWebDavLocation(name, endpoint, username, password)
                }
                addingLocation = false
            },
        )
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Network locations", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
                OutlinedButton({ addingLocation = true }) { Text("Add NAS / Share") }
            }
            Text("Supports SMB, SFTP, and HTTPS WebDAV. Passwords are encrypted with Android Keystore and never exported.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.locations.isNotEmpty()) {
            items(state.locations, key = { "location:${it.id}" }) { location ->
                ListItem(
                    modifier = Modifier.clickable { viewModel.browse(location) },
                    headlineContent = { Text(location.name) },
                    supportingContent = { Text(location.endpoint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingContent = { Icon(Icons.Outlined.Folder, null) },
                    trailingContent = { IconButton({ viewModel.removeLocation(location) }) { Icon(Icons.Outlined.Delete, "Remove location") } },
                )
            }
        }
        state.browsingLocation?.let { activeLocation ->
            item { SectionTitle("${activeLocation.name} files") }
            if (state.isBrowsing) item { LoadingIndicator("Browsing network folder") }
            state.browserMessage?.let { message -> item { ErrorState(message) } }
            state.pendingTrust?.let { trust ->
                item {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = viewModel::dismissTrust,
                        title = { Text("Trust this server?") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("First time connecting to ${trust.host}. Check that this key matches your server; if it does not, someone may be pretending to be it.")
                                Text(trust.fingerprint, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace))
                            }
                        },
                        confirmButton = { androidx.compose.material3.TextButton(viewModel::trustPendingHost) { Text("Trust and connect") } },
                        dismissButton = { androidx.compose.material3.TextButton(viewModel::dismissTrust) { Text("Cancel") } },
                    )
                }
            }
            items(state.directoryEntries, key = { it.uri }) { entry ->
                ListItem(
                    modifier = Modifier.clickable {
                        viewModel.openRemote(entry)
                        if (!entry.isDirectory && entry.media != null) onOpenVideo()
                    },
                    headlineContent = { Text(entry.name) },
                    supportingContent = { Text(if (entry.isDirectory) "Folder" else "Media file") },
                    leadingContent = { Icon(if (entry.isDirectory) Icons.Outlined.Folder else Icons.Outlined.PlayArrow, null) },
                )
            }
        }
        item {
            Text("Open network stream", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp).semantics { heading() })
            OutlinedTextField(
                value = state.url,
                onValueChange = viewModel::setUrl,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("https://example.com/video.m3u8") },
                leadingIcon = { Icon(Icons.Outlined.Link, null) },
                trailingIcon = if (state.url.isNotEmpty()) ({ IconButton({ viewModel.setUrl("") }) { Icon(Icons.Outlined.Close, "Clear address") } }) else null,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
                    imeAction = androidx.compose.ui.text.input.ImeAction.Go,
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = { if (state.url.isNotBlank()) viewModel.open() }),
            )
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ viewModel.open() }, enabled = state.url.isNotBlank()) { Text("Play stream") }
                OutlinedButton({
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.let(viewModel::setUrl)
                }) { Text("Paste") }
            }
            state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        if (state.currentUrl != null) {
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(state.currentUrl!!, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            buildString {
                                append(state.status.name.lowercase().replaceFirstChar(Char::uppercase))
                                if (state.isLive) append(" · Live")
                                else append(if (state.isSeekable) " · Seekable" else " · Not seekable")
                                if (state.retryAttempt > 0) append(" · Reconnect ${state.retryAttempt}/3")
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.status in setOf(StreamPlaybackStatus.CONNECTING, StreamPlaybackStatus.BUFFERING)) {
                            LoadingIndicator(if (state.status == StreamPlaybackStatus.BUFFERING) "Buffering stream" else "Connecting")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(viewModel::togglePlayback) {
                                Text(if (state.status == StreamPlaybackStatus.PLAYING) "Pause" else "Resume")
                            }
                            if (state.status == StreamPlaybackStatus.ERROR) {
                                Button(viewModel::retry) { Icon(Icons.Outlined.Refresh, null); Text(" Retry") }
                            }
                        }
                    }
                }
            }
        }
        if (state.favorites.isNotEmpty()) {
            item { SectionTitle("Favorite streams") }
            items(state.favorites.toList(), key = { "favorite:$it" }) { url ->
                StreamRow(url, true, viewModel::open, { viewModel.toggleFavorite(url) })
            }
        }
        if (state.recent.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { SectionTitle("Recent streams") }
                    OutlinedButton(viewModel::clearHistory) { Text("Clear history") }
                }
            }
            items(state.recent, key = { "recent:$it" }) { url ->
                StreamRow(url, url in state.favorites, viewModel::open, { viewModel.toggleFavorite(url) }) {
                    viewModel.removeRecent(url)
                }
            }
        } else item { EmptyState(Icons.Outlined.Link, "No recent streams", "Authorized HTTP and HTTPS streams you open will appear here.") }
    }
}

@Composable
private fun NetworkLocationDialog(
    onDismiss: () -> Unit,
    onSave: (dev.vimivo.network.NetworkProtocol, String, String, String?, CharArray?) -> Unit,
) {
    var protocol by remember { mutableStateOf(dev.vimivo.network.NetworkProtocol.SMB) }
    var name by remember { mutableStateOf("") }
    var endpoint by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val placeholder = when (protocol) {
        dev.vimivo.network.NetworkProtocol.SMB -> "smb://192.168.1.10/Media"
        dev.vimivo.network.NetworkProtocol.SFTP -> "sftp://192.168.1.10/media"
        else -> "https://nas.local/webdav"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add network share") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        dev.vimivo.network.NetworkProtocol.SMB to "SMB",
                        dev.vimivo.network.NetworkProtocol.SFTP to "SFTP",
                        dev.vimivo.network.NetworkProtocol.WEBDAV to "WebDAV",
                    ).forEach { (proto, label) ->
                        FilterChip(
                            selected = protocol == proto,
                            onClick = { protocol = proto },
                            label = { Text(label) },
                        )
                    }
                }
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(endpoint, { endpoint = it }, label = { Text("Address") }, placeholder = { Text(placeholder) }, singleLine = true)
                OutlinedTextField(username, { username = it }, label = { Text("Username (optional)") }, singleLine = true)
                OutlinedTextField(
                    password,
                    { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        protocol,
                        name,
                        endpoint,
                        username.takeIf { it.isNotBlank() },
                        password.takeIf { it.isNotEmpty() }?.toCharArray(),
                    )
                },
                enabled = endpoint.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = { OutlinedButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun StreamRow(
    url: String,
    favorite: Boolean,
    play: (String) -> Unit,
    toggleFavorite: () -> Unit,
    remove: (() -> Unit)? = null,
) {
    ListItem(
        modifier = Modifier.clickable { play(url) },
        headlineContent = { Text(url, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingContent = { Icon(Icons.Outlined.Link, null) },
        trailingContent = {
            Row {
                IconButton(toggleFavorite) { Icon(Icons.Outlined.Favorite, if (favorite) "Remove favorite" else "Favorite", tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
                remove?.let { action -> IconButton(action) { Icon(Icons.Outlined.Delete, "Remove from history") } }
            }
        },
    )
}

@Composable
private fun SettingsScreen(
    viewModel: SettingsViewModel,
    networkViewModel: NetworkViewModel = koinViewModel(),
) {
    val settings by viewModel.state.collectAsState()
    val operations by viewModel.operations.collectAsState()
    val audio by viewModel.audio.collectAsState()
    val context = LocalContext.current
    var appearance by remember { mutableStateOf(false) }
    var confirmAction by remember { mutableStateOf<String?>(null) }
    var confirmationText by remember { mutableStateOf("") }
    var exclusionDialog by remember { mutableStateOf(false) }
    var exclusionPath by remember { mutableStateOf("") }
    var noticesVisible by remember { mutableStateOf(false) }
    var feedbackVisible by remember { mutableStateOf(false) }
    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        it?.let(viewModel::exportBackup)
    }
    val restoreBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        it?.let(viewModel::restoreBackup)
    }
    val version = remember {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = aboveBottomChrome(PaddingValues(bottom = 32.dp))) {
        operations.message?.let { message ->
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(message, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.weight(1f))
                        IconButton(viewModel::clearMessage) { Icon(Icons.Outlined.Close, "Dismiss") }
                    }
                }
            }
        }
        item { SectionTitle(stringResource(R.string.settings_appearance)) }
        item {
            val langLabel = when (settings.appLanguage) {
                "en" -> "English"
                "bn" -> "বাংলা"
                else -> stringResource(R.string.system_default)
            }
            SettingsRow(
                Icons.Outlined.Info,
                "Language / ভাষা",
                langLabel,
                onClick = {
                    val next = when (settings.appLanguage) {
                        "system" -> "en"
                        "en" -> "bn"
                        else -> "system"
                    }
                    viewModel.setAppLanguage(next)
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        val localeManager = context.getSystemService(android.app.LocaleManager::class.java)
                        localeManager?.applicationLocales = if (next == "system") {
                            android.os.LocaleList.getEmptyLocaleList()
                        } else {
                            android.os.LocaleList.forLanguageTags(next)
                        }
                    }
                },
            )
        }
        item { SettingsRow(Icons.Outlined.Palette, stringResource(R.string.theme), settingLabel(settings.themeMode), onClick = { appearance = true }) }
        item { SettingsRow(Icons.Outlined.Palette, stringResource(R.string.accent_color), settingLabel(settings.accentColor), onClick = { viewModel.setAccentColor(settings.accentColor.next()) }) }
        item { SettingsRow(Icons.Outlined.DarkMode, stringResource(R.string.dynamic_color), checked = settings.dynamicColor) { viewModel.setDynamicColor(!settings.dynamicColor) } }
        item { SettingsRow(Icons.Outlined.Palette, stringResource(R.string.artwork_accents), checked = settings.artworkBasedAccents) { viewModel.setArtworkAccents(!settings.artworkBasedAccents) } }
        item { SettingsRow(Icons.Outlined.Palette, stringResource(R.string.reduce_animations), checked = settings.reduceAnimations) { viewModel.setReduceAnimations(!settings.reduceAnimations) } }
        item { SettingsRow(Icons.Outlined.Palette, stringResource(R.string.reduce_transparency), checked = settings.reduceTransparency) { viewModel.setReduceTransparency(!settings.reduceTransparency) } }
        item { SettingsRow(Icons.Outlined.Palette, stringResource(R.string.high_contrast), checked = settings.highContrast) { viewModel.setHighContrast(!settings.highContrast) } }
        item { SettingsRow(Icons.Outlined.Palette, stringResource(R.string.larger_targets), checked = settings.largerTouchTargets) { viewModel.setLargerTouchTargets(!settings.largerTouchTargets) } }

        item { SectionTitle(stringResource(R.string.settings_music)) }
        item { SettingsRow(Icons.Outlined.Shuffle, stringResource(R.string.shuffle_behavior), settingLabel(settings.shuffleBehavior), onClick = { viewModel.setShuffleBehavior(settings.shuffleBehavior.next()) }) }
        item { SettingsRow(Icons.Outlined.Repeat, stringResource(R.string.repeat_behavior), settingLabel(settings.repeatBehavior), onClick = { viewModel.setRepeatBehavior(settings.repeatBehavior.next()) }) }
        item { SettingsRow(Icons.Outlined.Refresh, stringResource(R.string.resume_behavior), settingLabel(settings.musicResumeBehavior), onClick = { viewModel.setMusicResume(settings.musicResumeBehavior.next()) }) }
        item { SettingsRow(Icons.AutoMirrored.Outlined.List, stringResource(R.string.default_sort), settingLabel(settings.defaultLibrarySort), onClick = { viewModel.setDefaultSort(settings.defaultLibrarySort.next()) }) }
        item { SettingsRow(Icons.AutoMirrored.Outlined.QueueMusic, stringResource(R.string.queue_restoration), checked = settings.restoreQueue) { viewModel.setQueueRestoration(!settings.restoreQueue) } }

        item { SectionTitle(stringResource(R.string.settings_video)) }
        item { SettingsRow(Icons.Outlined.VideoLibrary, stringResource(R.string.default_speed), "${settings.defaultVideoSpeed}×", onClick = { viewModel.setDefaultVideoSpeed(nextSpeed(settings.defaultVideoSpeed)) }) }
        item { SettingsRow(Icons.Outlined.SkipNext, stringResource(R.string.double_tap_seek), "${settings.doubleTapSeekSeconds} s", onClick = { viewModel.setDoubleTapSeekSeconds(nextSeek(settings.doubleTapSeekSeconds)) }) }
        item { SettingsRow(Icons.Outlined.Refresh, stringResource(R.string.auto_rotation), settingLabel(settings.videoRotationBehavior), onClick = { viewModel.setVideoRotation(settings.videoRotationBehavior.next()) }) }
        item { SettingsRow(Icons.Outlined.Refresh, stringResource(R.string.resume_behavior), settingLabel(settings.videoResumeBehavior), onClick = { viewModel.setVideoResume(settings.videoResumeBehavior.next()) }) }
        item { SettingsRow(Icons.Outlined.VideoLibrary, stringResource(R.string.aspect_ratio), settingLabel(settings.videoAspectPreference), onClick = { viewModel.setVideoAspect(settings.videoAspectPreference.next()) }) }
        item { SettingsRow(Icons.Outlined.Settings, stringResource(R.string.decoder), settingLabel(settings.decoderPreference), onClick = { viewModel.setDecoder(settings.decoderPreference.next()) }) }
        item {
            Text(stringResource(R.string.gesture_sensitivity), Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            Slider(settings.videoGestureSensitivity, viewModel::setVideoGestureSensitivity, valueRange = 0.5f..2f, modifier = Modifier.padding(horizontal = 20.dp))
        }

        item { SectionTitle(stringResource(R.string.settings_audio)) }
        item { EditableLanguageRow(stringResource(R.string.preferred_audio_language), settings.preferredAudioLanguage, viewModel::setPreferredAudioLanguage) }
        item { SettingsRow(Icons.Outlined.MusicNote, stringResource(R.string.audio_delay), "${settings.audioDelayMillis} ms", onClick = { viewModel.setAudioDelay(nextDelay(settings.audioDelayMillis)) }) }
        if (audio.capabilities.graphicEqualizer) {
            item {
                SettingsRow(
                    Icons.Outlined.MusicNote,
                    stringResource(R.string.equalizer),
                    audio.route.name.lowercase().replace('_', ' '),
                    checked = settings.audioEnhancements.enabled,
                ) { viewModel.setAudioEnhancements(settings.audioEnhancements.copy(enabled = !settings.audioEnhancements.enabled)) }
            }
            item {
                SettingsRow(
                    Icons.Outlined.MusicNote,
                    stringResource(R.string.equalizer_preset),
                    settings.audioEnhancements.preset.name.lowercase().replace('_', ' '),
                    onClick = {
                        viewModel.setAudioEnhancements(
                            settings.audioEnhancements.copy(preset = settings.audioEnhancements.preset.next()),
                        )
                    },
                )
            }
            if (audio.capabilities.bassEnhancement) item {
                AudioSlider(stringResource(R.string.bass_enhancement), settings.audioEnhancements.bassStrength, 0f..1f) {
                    viewModel.setAudioEnhancements(settings.audioEnhancements.copy(bassStrength = it))
                }
            }
            if (audio.capabilities.trebleAdjustment) item {
                AudioSlider(stringResource(R.string.treble), settings.audioEnhancements.trebleGainDb, -6f..6f) {
                    viewModel.setAudioEnhancements(settings.audioEnhancements.copy(trebleGainDb = it))
                }
            }
            if (audio.capabilities.attenuatingPreamp) item {
                AudioSlider(stringResource(R.string.preamp), settings.audioEnhancements.preampDb, -12f..0f) {
                    viewModel.setAudioEnhancements(settings.audioEnhancements.copy(preampDb = it))
                }
            }
            if (audio.capabilities.replayGain) item {
                SettingsRow(
                    Icons.Outlined.MusicNote,
                    stringResource(R.string.replay_gain),
                    settings.audioEnhancements.replayGainMode.name.lowercase(),
                    onClick = {
                        viewModel.setAudioEnhancements(
                            settings.audioEnhancements.copy(replayGainMode = settings.audioEnhancements.replayGainMode.next()),
                        )
                    },
                )
            }
            if (settings.audioEnhancements.preset == dev.vimivo.playback.EqualizerPreset.CUSTOM) {
                audio.availableBandsHz.forEach { frequency ->
                    item {
                        val current = settings.audioEnhancements.bands.minByOrNull {
                            kotlin.math.abs(it.centerFrequencyHz - frequency)
                        }?.gainDb ?: 0f
                        AudioSlider("${frequency} Hz", current, audio.minimumBandGainDb..audio.maximumBandGainDb) { gain ->
                            val bands = settings.audioEnhancements.bands.filterNot { it.centerFrequencyHz == frequency } +
                                dev.vimivo.playback.EqualizerBand(frequency, gain)
                            viewModel.setAudioEnhancements(settings.audioEnhancements.copy(bands = bands))
                        }
                    }
                }
            }
            audio.message?.let { message -> item { Text(message, Modifier.padding(horizontal = 20.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        } else {
            item { Text(audio.capabilities.limitation, Modifier.padding(horizontal = 20.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        item { SettingsRow(Icons.Outlined.MusicNote, stringResource(R.string.audio_visualizer), checked = settings.audioVisualizerEnabled) { viewModel.setAudioVisualizer(!settings.audioVisualizerEnabled) } }

        item { SectionTitle(stringResource(R.string.settings_subtitles)) }
        item { SettingsRow(Icons.Outlined.Info, stringResource(R.string.subtitles_enabled), checked = settings.subtitlesEnabled) { viewModel.setSubtitlesEnabled(!settings.subtitlesEnabled) } }
        item { EditableLanguageRow(stringResource(R.string.preferred_subtitle_language), settings.preferredSubtitleLanguage, viewModel::setPreferredSubtitleLanguage) }
        item { SettingsRow(Icons.Outlined.Info, stringResource(R.string.subtitle_size), "${settings.subtitleAppearance.textSizeSp.toInt()} sp", onClick = { viewModel.setSubtitleAppearance(settings.subtitleAppearance.copy(textSizeSp = nextSubtitleSize(settings.subtitleAppearance.textSizeSp))) }) }
        item { SettingsRow(Icons.Outlined.Info, stringResource(R.string.subtitle_position), "${(settings.subtitleAppearance.positionFraction * 100).toInt()}%", onClick = { viewModel.setSubtitleAppearance(settings.subtitleAppearance.copy(positionFraction = nextSubtitlePosition(settings.subtitleAppearance.positionFraction))) }) }
        item { SettingsRow(Icons.Outlined.Info, stringResource(R.string.subtitle_style), settingLabel(settings.subtitleAppearance.edgeStyle), onClick = { viewModel.setSubtitleAppearance(settings.subtitleAppearance.copy(edgeStyle = settings.subtitleAppearance.edgeStyle.next())) }) }

        item { SectionTitle(stringResource(R.string.settings_library)) }
        item { SettingsRow(Icons.Outlined.Refresh, stringResource(R.string.rescan_library), onClick = viewModel::rescan) }
        item { SettingsRow(Icons.Outlined.Folder, stringResource(R.string.folder_exclusions), "${operations.exclusions.size}", onClick = { exclusionDialog = true }) }
        operations.exclusions.forEach { path -> item { SettingsRow(Icons.Outlined.Folder, path, stringResource(R.string.remove), onClick = { viewModel.includeFolder(path) }) } }
        item { SettingsRow(Icons.Outlined.Info, stringResource(R.string.hidden_media), settingLabel(settings.hiddenMediaBehavior), onClick = { viewModel.setHiddenMedia(settings.hiddenMediaBehavior.next()) }) }
        item { SettingsRow(Icons.Outlined.Delete, stringResource(R.string.clear_thumbnails), onClick = viewModel::clearArtworkCache) }
        item { SettingsRow(Icons.Outlined.Delete, stringResource(R.string.clean_missing), onClick = { confirmAction = "missing" }) }

        item { SectionTitle(stringResource(R.string.settings_network)) }
        item { SettingsRow(Icons.Outlined.Refresh, stringResource(R.string.auto_reconnect), checked = settings.autoReconnectStreams) { viewModel.setAutoReconnect(!settings.autoReconnectStreams) } }

        item { SectionTitle(stringResource(R.string.settings_privacy)) }
        item { Text(stringResource(R.string.privacy_summary), Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        item { SettingsRow(Icons.Outlined.Delete, stringResource(R.string.clear_history), onClick = { confirmAction = "history" }) }
        item { SettingsRow(Icons.Outlined.Delete, stringResource(R.string.clear_streams), onClick = { confirmAction = "streams" }) }
        item { SettingsRow(Icons.Outlined.Refresh, stringResource(R.string.reset_settings), onClick = { confirmAction = "reset" }) }
        item { SettingsRow(Icons.Outlined.Delete, stringResource(R.string.clear_app_data), onClick = { confirmAction = "data" }) }

        item { SectionTitle(stringResource(R.string.settings_backup)) }
        item { Text(stringResource(R.string.backup_detail), Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        item { SettingsRow(Icons.Outlined.Share, stringResource(R.string.export_backup), onClick = { exportBackup.launch("vimivo-backup.json") }) }
        item { SettingsRow(Icons.Outlined.Refresh, stringResource(R.string.restore_backup), onClick = { restoreBackup.launch(arrayOf("application/json", "text/plain")) }) }

        item { SectionTitle(stringResource(R.string.settings_about)) }
        item { SettingsRow(Icons.Outlined.Info, stringResource(R.string.app_version), version) }
        item { SettingsRow(Icons.Outlined.Info, stringResource(R.string.developer), stringResource(R.string.developer_value)) }
        item { SettingsRow(Icons.Outlined.Info, stringResource(R.string.licenses), onClick = { noticesVisible = true }) }
        item { SettingsRow(Icons.Outlined.Link, stringResource(R.string.privacy_policy), onClick = { context.openUrl("https://github.com/Vimivo/Player/blob/main/docs/PRIVACY.md") }) }
        item { SettingsRow(Icons.Outlined.Link, stringResource(R.string.project_website), "github.com/Vimivo/Player", onClick = { context.openUrl("https://github.com/Vimivo/Player") }) }
        item {
            SettingsRow(
                Icons.Outlined.Info,
                "Help & Community Feedback",
                "Report playback defects, suggest features, or export safe diagnostics",
                onClick = { feedbackVisible = true },
            )
        }
        operations.message?.let { message -> item { Text(message, Modifier.padding(20.dp), color = MaterialTheme.colorScheme.primary) } }
    }
    if (appearance) BottomSheet({ appearance = false }) {
        Text("Choose theme", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(20.dp))
        ThemeMode.entries.forEach { mode ->
            SettingsRow(
                when (mode) { ThemeMode.LIGHT -> Icons.Outlined.LightMode; ThemeMode.DARK, ThemeMode.AMOLED -> Icons.Outlined.DarkMode; else -> Icons.Outlined.Palette },
                settingLabel(mode),
                checked = settings.themeMode == mode,
            ) { viewModel.setTheme(mode); appearance = false }
        }
    }
    if (exclusionDialog) PlaylistNameDialog(stringResource(R.string.add_exclusion), exclusionPath, {
        exclusionPath = it
        viewModel.excludeFolder(it)
        exclusionDialog = false
    }) { exclusionDialog = false }
    confirmAction?.let { action ->
        AlertDialog(
            onDismissRequest = { confirmAction = null; confirmationText = "" },
            title = { Text(stringResource(R.string.confirm)) },
            text = {
                Column {
                    Text(if (action == "data") stringResource(R.string.type_confirm) else stringResource(R.string.irreversible_warning))
                    if (action == "data") OutlinedTextField(confirmationText, { confirmationText = it })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (action) {
                            "history" -> viewModel.clearPlaybackHistory()
                            "streams" -> networkViewModel.clearHistory()
                            "reset" -> viewModel.reset()
                            "missing" -> viewModel.cleanMissing()
                            "data" -> context.getSystemService(ActivityManager::class.java).clearApplicationUserData()
                        }
                        confirmAction = null
                        confirmationText = ""
                    },
                    enabled = action != "data" || confirmationText == "CONFIRM",
                ) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = { OutlinedButton({ confirmAction = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (noticesVisible) {
        dev.vimivo.platform.android.ui.components.AndroidLicensesDialog(onDismiss = { noticesVisible = false })
    }
    if (feedbackVisible) {
        dev.vimivo.platform.android.ui.components.AndroidFeedbackDialog(
            onDismiss = { feedbackVisible = false },
        )
    }
}

@Composable
private fun EditableLanguageRow(title: String, value: String, onChange: (String) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    SettingsRow(Icons.Outlined.Info, title, value.ifBlank { stringResource(R.string.system_default) }, onClick = { editing = true })
    if (editing) PlaylistNameDialog(title, value, { onChange(it.trim()); editing = false }) { editing = false }
}

private inline fun <reified T : Enum<T>> T.next(): T {
    val values = enumValues<T>()
    return values[(ordinal + 1) % values.size]
}

@Composable
private fun settingLabel(value: Enum<*>): String = stringResource(
    when (value.name) {
        "SYSTEM" -> R.string.value_system
        "LIGHT" -> R.string.value_light
        "DARK" -> R.string.value_dark
        "AMOLED" -> R.string.value_amoled
        "AURORA" -> R.string.value_aurora
        "VIOLET" -> R.string.value_violet
        "BLUE" -> R.string.value_blue
        "GREEN" -> R.string.value_green
        "ORANGE" -> R.string.value_orange
        "PINK" -> R.string.value_pink
        "OFF" -> R.string.value_off
        "ON" -> R.string.value_on
        "REMEMBER" -> R.string.value_remember
        "ALL" -> R.string.value_all
        "ONE" -> R.string.value_one
        "NEVER" -> R.string.value_never
        "ALWAYS" -> R.string.value_always
        "AUTOMATIC" -> R.string.value_automatic
        "HARDWARE" -> R.string.value_hardware
        "SOFTWARE" -> R.string.value_software
        "FOLLOW_SYSTEM" -> R.string.value_follow_system
        "SENSOR" -> R.string.value_sensor
        "LOCK_CURRENT" -> R.string.value_lock_current
        "FIT" -> R.string.value_fit
        "FILL" -> R.string.value_fill
        "ORIGINAL" -> R.string.value_original
        "RATIO_16_9" -> R.string.value_ratio_16_9
        "RATIO_4_3" -> R.string.value_ratio_4_3
        "CROP" -> R.string.value_crop
        "HIDE" -> R.string.value_hide
        "SHOW" -> R.string.value_show
        "OUTLINE" -> R.string.value_outline
        "DROP_SHADOW" -> R.string.value_drop_shadow
        "NONE" -> R.string.value_none
        "TITLE" -> R.string.value_title
        "ARTIST" -> R.string.value_artist
        "ALBUM" -> R.string.value_album
        "DURATION" -> R.string.value_duration
        "DATE_ADDED" -> R.string.value_date_added
        "DATE_MODIFIED" -> R.string.value_date_modified
        "FILE_SIZE" -> R.string.value_file_size
        "TRACK_NUMBER" -> R.string.value_track_number
        "LAST_PLAYED" -> R.string.value_last_played
        else -> R.string.value_automatic
    },
)
private fun nextSpeed(value: Float): Float = RustPlaybackSpeeds.presets.let { values ->
    val current = values.indexOf(value)
    if (current < 0) 1f else values[(current + 1) % values.size]
}
private fun nextSeek(value: Int) = listOf(5, 10, 15, 30, 60).let { it[(it.indexOf(value).coerceAtLeast(0) + 1) % it.size] }
private fun nextDelay(value: Long) = if (value >= 2_000) -2_000 else value + 500
private fun nextSubtitleSize(value: Float) = if (value >= 32f) 14f else value + 2f
private fun nextSubtitlePosition(value: Float) = if (value >= 0.24f) 0.04f else value + 0.04f

@Composable
private fun AudioSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onValueChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
        Text("$label · ${"%.1f".format(value)}")
        Slider(value, onValueChange, valueRange = range)
    }
}

private fun android.content.Context.openUrl(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
}

@Composable
private fun GlobalSearch(
    thumbnails: AndroidThumbnailRepository,
    playback: PlaybackController,
    onOpenVideo: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onClose: () -> Unit,
    viewModel: LibraryViewModel = koinViewModel(),
    playlistViewModel: PlaylistViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val playlistResults by playlistViewModel.searchResults.collectAsState()
    LaunchedEffect(state.query.text) { playlistViewModel.search(state.query.text) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        SearchBar(state.query.text, viewModel::search, onClose)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(selected = state.query.kind == null, onClick = { viewModel.filterSearch(kind = null) }, label = { Text("All") }) }
            item { FilterChip(selected = state.query.kind == MediaKind.AUDIO, onClick = { viewModel.filterSearch(kind = MediaKind.AUDIO) }, label = { Text("Audio") }) }
            item { FilterChip(selected = state.query.kind == MediaKind.VIDEO, onClick = { viewModel.filterSearch(kind = MediaKind.VIDEO) }, label = { Text("Video") }) }
            item { FilterChip(selected = state.query.favoritesOnly, onClick = { viewModel.filterSearch(favoritesOnly = !state.query.favoritesOnly) }, label = { Text("Favorites") }) }
            item { FilterChip(selected = state.query.sort == LibrarySort.DATE_ADDED, onClick = { viewModel.filterSearch(recentlyAdded = true) }, label = { Text("Recently added") }) }
        }
        if (state.query.text.isNotBlank()) {
            LazyColumn(Modifier.fillMaxWidth().height(320.dp)) {
                items(playlistResults, key = { "playlist:${it.id}" }) { playlist ->
                    ListItem(
                        leadingContent = { Icon(Icons.AutoMirrored.Outlined.QueueMusic, null) },
                        headlineContent = { Text(playlist.name) },
                        supportingContent = { Text("Playlist · ${playlist.items.size} items") },
                        modifier = Modifier.clickable {
                            playlistViewModel.load(playlist)
                            onOpenPlaylists()
                            onClose()
                        },
                    )
                }
                val visibleResults = state.items.take(30)
                items(visibleResults, key = { it.id.value }) { result ->
                    SongRow(result, thumbnails, {
                        playback.playQueue(visibleResults, visibleResults.indexOf(result))
                        if (result.kind == MediaKind.VIDEO) onOpenVideo()
                        onClose()
                    })
                }
                if (!state.isLoading && state.items.isEmpty() && playlistResults.isEmpty()) item { EmptyState(title = "No results", detail = "Try a different title, artist, album, folder, filename, or playlist.") }
            }
        }
    }
}

@Composable
private fun QueueSheet(
    viewModel: PlaybackViewModel,
    thumbnails: AndroidThumbnailRepository,
    onDismiss: () -> Unit,
) {
    BottomSheet(onDismiss) {
        QueueContent(viewModel, thumbnails)
    }
}

@Composable
private fun QueueContent(
    viewModel: PlaybackViewModel,
    thumbnails: AndroidThumbnailRepository,
    modifier: Modifier = Modifier,
) {
    val initial = viewModel.state.value
    val queueState = remember(viewModel) {
        viewModel.state.map { QueueDisplay(it.current, it.queue, it.currentIndex, it.isPlaying) }.distinctUntilChanged()
    }
    val player by queueState.collectAsState(QueueDisplay(initial.current, initial.queue, initial.currentIndex, initial.isPlaying))
    val multiQueue by viewModel.multiQueueState.collectAsState()
    val keys = remember(player.queue) { queueOccurrenceKeys(player.queue) }
    var snapshotNameDialog by remember { mutableStateOf(false) }
    var snapshotDraft by remember { mutableStateOf("") }
    LazyColumn(modifier.fillMaxWidth().heightIn(max = 720.dp)) {
        item {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Queue", style = MaterialTheme.typography.headlineMedium)
                    if (player.queue.isNotEmpty()) {
                        OutlinedButton(onClick = { snapshotDraft = ""; snapshotNameDialog = true }) {
                            Text("Save snapshot")
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val musicCount = multiQueue.musicQueue?.playbackItems?.size ?: 0
                    val videoCount = multiQueue.videoQueue?.playbackItems?.size ?: 0
                    FilterChip(
                        selected = multiQueue.activeLane == dev.vimivo.playback.QueueLane.MUSIC,
                        onClick = { viewModel.switchQueueLane(dev.vimivo.playback.QueueLane.MUSIC) },
                        label = { Text(if (musicCount > 0) "Music ($musicCount)" else "Music") },
                    )
                    FilterChip(
                        selected = multiQueue.activeLane == dev.vimivo.playback.QueueLane.VIDEO,
                        onClick = { viewModel.switchQueueLane(dev.vimivo.playback.QueueLane.VIDEO) },
                        label = { Text(if (videoCount > 0) "Video ($videoCount)" else "Video") },
                    )
                }
                if (multiQueue.savedSnapshots.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(multiQueue.savedSnapshots.size) { idx ->
                            val snap = multiQueue.savedSnapshots[idx]
                            InputChip(
                                selected = false,
                                onClick = { viewModel.restoreQueueSnapshot(snap.id) },
                                label = { Text("${snap.name} (${snap.itemCount})") },
                                trailingIcon = {
                                    Icon(
                                        Icons.Outlined.Close,
                                        contentDescription = "Delete snapshot",
                                        modifier = Modifier.size(16.dp).clickable { viewModel.deleteQueueSnapshot(snap.id) },
                                    )
                                },
                            )
                        }
                    }
                }
                player.current?.let { current ->
                    VimivoGlassSurface(VimivoGlassVariant.FLOATING_PLAYER, Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            MediaArtwork(current.toDomain(), thumbnails, Modifier.size(VimivoPlayer.queueArtwork))
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(current.mediaMetadata.title?.toString() ?: current.mediaId, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Now playing", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                Text("Playing Next", style = MaterialTheme.typography.titleLarge)
            }
        }
        if (player.queue.isEmpty()) {
            item { Text("Your queue is empty.", modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) }
        }
        itemsIndexed(player.queue, key = { index, _ -> keys[index] }) { index, item ->
            ListItem(
                modifier = Modifier.clickable { viewModel.playQueueIndex(index) },
                leadingContent = { MediaArtwork(item.toDomain(), thumbnails, Modifier.size(VimivoPlayer.queueArtwork)) },
                headlineContent = { Text(item.mediaMetadata.title?.toString() ?: item.mediaId, maxLines = 1) },
                supportingContent = {
                    Text(if (index == player.currentIndex) "Playing now" else item.mediaMetadata.artist?.toString() ?: "Queued", color = if (index == player.currentIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                },
                trailingContent = {
                    Row {
                        IconButton({ if (index > 0) viewModel.moveQueueItem(index, index - 1) }, enabled = index > 0) { Icon(Icons.Outlined.ArrowUpward, "Move up") }
                        IconButton({ if (index < player.queue.lastIndex) viewModel.moveQueueItem(index, index + 1) }, enabled = index < player.queue.lastIndex) { Icon(Icons.Outlined.ArrowDownward, "Move down") }
                        IconButton({ viewModel.removeQueueItem(index) }) { Icon(Icons.Outlined.Delete, "Remove from queue") }
                    }
                },
            )
        }
        item {
            VimivoGlassSurface(VimivoGlassVariant.CONTROL, Modifier.fillMaxWidth().padding(12.dp)) {
                Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(viewModel::previous) { Icon(Icons.Outlined.SkipPrevious, "Previous track") }
                    IconButton(viewModel::togglePlayback, Modifier.size(VimivoPlayer.primaryTransportButton)) {
                        Icon(if (player.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, if (player.isPlaying) "Pause" else "Play")
                    }
                    IconButton(viewModel::next) { Icon(Icons.Outlined.SkipNext, "Next track") }
                }
            }
        }
    }
    if (snapshotNameDialog) {
        AlertDialog(
            onDismissRequest = { snapshotNameDialog = false },
            title = { Text("Save queue snapshot") },
            text = {
                OutlinedTextField(
                    value = snapshotDraft,
                    onValueChange = { snapshotDraft = it },
                    label = { Text("Snapshot name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveQueueSnapshot(snapshotDraft.ifBlank { "Saved Queue" })
                        snapshotNameDialog = false
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { snapshotNameDialog = false }) { Text("Cancel") } },
        )
    }
}

private data class QueueDisplay(
    val current: androidx.media3.common.MediaItem?,
    val queue: List<androidx.media3.common.MediaItem>,
    val currentIndex: Int,
    val isPlaying: Boolean,
)

internal fun queueOccurrenceKeys(queue: List<androidx.media3.common.MediaItem>): List<String> {
    val counts = mutableMapOf<String, Int>()
    return queue.map { item ->
        val occurrence = counts.getOrDefault(item.mediaId, 0) + 1
        counts[item.mediaId] = occurrence
        "${item.mediaId}#$occurrence"
    }
}

internal fun androidx.media3.common.MediaItem.toDomain() = MediaItem(
    id = dev.vimivo.core.model.MediaId(mediaId),
    uri = localConfiguration?.uri?.toString().orEmpty(),
    title = mediaMetadata.title?.toString() ?: mediaId,
    kind = if (localConfiguration?.mimeType?.startsWith("video/") == true) MediaKind.VIDEO else MediaKind.AUDIO,
    artist = mediaMetadata.artist?.toString(),
    album = mediaMetadata.albumTitle?.toString(),
    artworkUri = mediaMetadata.artworkUri?.toString(),
    durationMillis = mediaMetadata.durationMs,
)

private fun HomeSection.label() = name.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercase)

private fun dev.vimivo.playback.ReplayGainMode.next() = dev.vimivo.playback.ReplayGainMode.entries[(ordinal + 1) % dev.vimivo.playback.ReplayGainMode.entries.size]
