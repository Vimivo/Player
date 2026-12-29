@file:Suppress(
    "ArgumentListWrapping", "CyclomaticComplexMethod", "FunctionNaming", "ImportOrdering", "Indentation",
    "LongMethod", "LongParameterList", "MagicNumber", "MaximumLineLength", "MaxLineLength", "NoConsecutiveBlankLines", "TooManyFunctions", "Wrapping",
)

package dev.vimivo.desktop

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.vimivo.desktop.player.ui.DesktopCommandPalette
import dev.vimivo.desktop.sharing.DesktopWifiTransferDialog
import dev.vimivo.desktop.tools.DesktopTranscodeDialog
import dev.vimivo.core.model.AlbumItem
import dev.vimivo.core.model.ArtistItem
import dev.vimivo.core.model.MediaId
import dev.vimivo.core.model.MediaItem
import dev.vimivo.core.model.MediaKind
import dev.vimivo.desktop.diagnostics.DesktopDiagnosticExporter
import dev.vimivo.desktop.diagnostics.DesktopSmokeTest
import dev.vimivo.desktop.diagnostics.DesktopUiCapture
import dev.vimivo.desktop.diagnostics.DesktopVideoProbe
import dev.vimivo.desktop.diagnostics.StartupTrace
import dev.vimivo.desktop.diagnostics.SmokeWindowChecks
import dev.vimivo.desktop.integration.mpris.MprisService
import dev.vimivo.desktop.library.DesktopLibraryController
import dev.vimivo.desktop.library.DesktopLibraryUiState
import dev.vimivo.desktop.library.LibraryScanState
import dev.vimivo.desktop.platform.DesktopPlatform
import dev.vimivo.desktop.platform.DesktopSingleInstance
import dev.vimivo.desktop.platform.DesktopWindowChrome
import dev.vimivo.desktop.platform.MacOpenFileHandler
import dev.vimivo.desktop.platform.NativePreload
import dev.vimivo.desktop.platform.WindowsFileAssociations
import dev.vimivo.desktop.playback.DesktopPlayerCommandExecutor
import dev.vimivo.desktop.playback.DesktopPlayerShortcuts
import dev.vimivo.desktop.playback.DesktopVideoCanvas
import dev.vimivo.desktop.playback.MpvPlayerEngine
import dev.vimivo.desktop.player.FullscreenController
import dev.vimivo.desktop.player.FullscreenPanelWindow
import dev.vimivo.desktop.player.LaunchArguments
import dev.vimivo.desktop.player.ui.LocalSeekController
import dev.vimivo.desktop.player.LaunchSettingsSection
import dev.vimivo.desktop.player.PlayerIntent
import dev.vimivo.desktop.player.PlayerPresentation
import dev.vimivo.desktop.player.PlayerViewModel
import dev.vimivo.desktop.player.PlayerWindowContent
import dev.vimivo.desktop.player.ResumeToast
import dev.vimivo.desktop.player.desktopPlayerModule
import dev.vimivo.desktop.player.text
import dev.vimivo.desktop.player.ui.LocalHostWindow
import dev.vimivo.desktop.player.ui.wheelAdjustment
import dev.vimivo.desktop.player.ui.PlayerAppearance
import dev.vimivo.desktop.ui.DesktopDestination
import dev.vimivo.desktop.ui.DesktopHomeScreenView
import dev.vimivo.desktop.ui.DesktopPlaybackBarView
import dev.vimivo.desktop.ui.DesktopPlaybackErrorCard
import dev.vimivo.desktop.ui.DesktopSidebarView
import dev.vimivo.desktop.ui.DesktopTopHeaderView
import dev.vimivo.playback.AudioEnhancementSettings
import dev.vimivo.playback.EqualizerPreset
import dev.vimivo.playback.PlaybackProfile
import dev.vimivo.playback.PlaybackQueueController
import dev.vimivo.playback.PlaybackSleepTimer
import dev.vimivo.playback.PlaybackStatus
import dev.vimivo.playback.ReplayGainMode
import dev.vimivo.settings.ThemeMode
import dev.vimivo.ui.components.VimivoGlassSurface
import dev.vimivo.ui.theme.LocalReducedMotion
import dev.vimivo.ui.theme.VimivoGlassVariant
import dev.vimivo.ui.theme.VimivoMotion
import dev.vimivo.ui.theme.VimivoShell
import dev.vimivo.ui.theme.VimivoTheme
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import java.awt.Canvas
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import javax.imageio.ImageIO
import kotlin.concurrent.thread
import kotlin.system.exitProcess
import androidx.compose.foundation.lazy.grid.items as gridItems

fun main(args: Array<String>) {
    if (DesktopPlatform.detect() == DesktopPlatform.MACOS) System.setProperty("apple.laf.useScreenMenuBar", "true")
    StartupTrace.mark("main")
    // The language must be set before the first window; a failure to read preferences just keeps the system language.
    runCatching {
        val prefs = dev.vimivo.desktop.platform.DesktopPreferences(dev.vimivo.desktop.platform.DesktopDirectories.resolve().data.resolve("preferences.properties").toFile())
        dev.vimivo.desktop.platform.applyLanguage(prefs.loadLanguage())
    }
    val launch = LaunchArguments.parse(args)
    if (launch.showHelp) {
        println(LaunchArguments.helpMessage())
        exitProcess(0)
    }
    if (DesktopPlatform.detect() == DesktopPlatform.WINDOWS) {
        if ("--unregister-file-types" in args) {
            // Cleanup entry point for uninstall: removes everything the per-user registration wrote.
            exitProcess(if (runCatching { WindowsFileAssociations.unregister() }.isSuccess) 0 else 1)
        }
        if (!launch.smokeTest) registerWindowsFileTypes()
    }
    val forwarded = Channel<LaunchArguments>(Channel.UNLIMITED)
    // Verification runs are isolated; everything else is one instance per user that later launches feed.
    val instance = if (launch.smokeTest) null else DesktopSingleInstance.forCurrentUser()
    val primary = runCatching { instance?.becomePrimary { forwarded.trySend(it) } }.getOrNull()
    if (instance != null && primary == null && instance.forward(launch)) exitProcess(0)
    NativePreload.start()
    val exit = ExitStatus()
    try {
        desktopApplication(args, exit, forwarded.receiveAsFlow())
    } finally {
        primary?.close()
    }
    // Exit on the main thread once Compose has shut down: exiting from the event thread while AWT holds its
    // lock deadlocks against the X11 toolkit's shutdown hook on Linux.
    exitProcess(exit.code)
}

/** Per-user "Open with" and Default Apps registration; idempotent, off the startup path. */
private fun registerWindowsFileTypes() {
    val executable = ProcessHandle.current().info().command().orElse(null) ?: return
    thread(name = "vimivo-file-types", isDaemon = true) {
        runCatching { WindowsFileAssociations.register(executable) }
            .onFailure { DesktopDiagnosticExporter.defaultBuffer.recordError("FILE_ASSOCIATIONS", it) }
    }
}

/** The process exit code, set by verification runs before they close the application. */
private class ExitStatus {
    @Volatile var code = 0
}

private fun desktopApplication(
    args: Array<String>,
    exit: ExitStatus,
    forwardedLaunches: Flow<LaunchArguments>,
) = application {
    StartupTrace.mark("compose")
    val smokeTest = remember { DesktopSmokeTest.parse(args) }
    val launch = remember { if (smokeTest != null) LaunchArguments() else LaunchArguments.parse(args) }
    val koin = remember {
        startKoin { modules(desktopPlayerModule(isolated = smokeTest != null)) }.koin.also { StartupTrace.mark("koin") }
    }
    val engine = remember { koin.get<MpvPlayerEngine>().also { StartupTrace.mark("engine") } }
    val viewModel = remember { koin.get<PlayerViewModel>().also { StartupTrace.mark("viewModel") } }
    val queue = remember { koin.get<PlaybackQueueController>() }
    val recentMedia = remember { koin.get<dev.vimivo.desktop.library.DesktopRecentMediaRepository>() }
    val openFileHandler = remember { MacOpenFileHandler().also { it.install() } }
    // One video surface for the whole run, attached before anything plays; the player window hosts it. Black, so
    // nothing white ever shows before the first frame, while paused, or behind audio.
    val videoCanvas = remember {
        DesktopVideoCanvas().also(engine::attachVideoSurface)
    }
    remember {
        koin.get<MprisService>()
        viewModel.start(launch = launch, externalFiles = openFileHandler.files)
    }
    LaunchedEffect(Unit) {
        forwardedLaunches.collect { forwarded ->
            viewModel.dispatch(
                PlayerIntent.OpenFiles(forwarded.files, forwarded.startPositionMillis, forwarded.fullscreen, fromRunningInstance = true),
            )
        }
    }
    var libraryOpen by remember { mutableStateOf(false) }
    val playerState by remember(viewModel, libraryOpen) {
        if (libraryOpen) viewModel.state else viewModel.windowState
    }.collectAsState(initial = viewModel.state.value)
    val playerVisible = playerState.presentation != PlayerPresentation.LIBRARY
    // The library opens on a plain launch, or when asked for; opening a file never creates or indexes it.
    var requestedDestination by remember { mutableStateOf<DesktopDestination?>(null) }
    var openStreamRequested by remember { mutableStateOf(false) }
    val recentEntries by recentMedia.entries.collectAsState()
    val windowIcon = remember {
        runCatching {
            // macOS shows the icon in the Dock: it gets the rounded macOS shape, other systems the square artwork.
            val resource = if (DesktopPlatform.detect() == DesktopPlatform.MACOS) "macos/icon.png" else "icon.png"
            DesktopDestination::class.java.classLoader.getResourceAsStream(resource)?.use { stream ->
                ImageIO.read(stream)?.toComposeImageBitmap()?.let(::BitmapPainter)
            }
        }.getOrNull()
    }
    val applicationScope = rememberCoroutineScope()
    val exiting = remember { AtomicBoolean() }
    val exitApp: () -> Unit = {
        if (exiting.compareAndSet(false, true)) {
            applicationScope.launch {
                // AppKit may call back into Swing while native Now Playing and video resources are closing.
                // Keep the event thread available and leave the native video surface alive until teardown completes.
                withContext(Dispatchers.IO) {
                    openFileHandler.close()
                    viewModel.close()
                    stopKoin()
                }
                exitApplication()
            }
        }
    }
    LaunchedEffect(Unit) {
        if (smokeTest != null || launch.files.isNotEmpty()) return@LaunchedEffect
        // Finder delivers "Open with" files as an event just after launch rather than as arguments.
        if (DesktopPlatform.detect() == DesktopPlatform.MACOS) delay(MAC_OPEN_EVENT_GRACE_MILLIS)
        if (!openFileHandler.received && viewModel.state.value.presentation == PlayerPresentation.LIBRARY) libraryOpen = true
    }
    LaunchedEffect(playerState.libraryRequest) {
        if (playerState.libraryRequest > 0) libraryOpen = true
    }
    remember {
        // macOS keeps the app in the Dock with no window open; clicking the Dock icon brings the library back.
        if (DesktopPlatform.detect() == DesktopPlatform.MACOS) {
            runCatching {
                java.awt.Desktop.getDesktop().addAppEventListener(
                    java.awt.desktop.AppReopenedListener {
                        if (viewModel.state.value.presentation == PlayerPresentation.LIBRARY) libraryOpen = true
                    },
                )
                java.awt.Desktop.getDesktop().setQuitHandler { _, response ->
                    response.cancelQuit()
                    exitApp()
                }
                if (java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.APP_PREFERENCES)) {
                    java.awt.Desktop.getDesktop().setPreferencesHandler {
                        requestedDestination = DesktopDestination.Settings
                        libraryOpen = true
                    }
                }
                if (java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.APP_ABOUT)) {
                    java.awt.Desktop.getDesktop().setAboutHandler {
                        requestedDestination = DesktopDestination.Settings
                        libraryOpen = true
                    }
                }
            }.onFailure { DesktopDiagnosticExporter.defaultBuffer.recordError("MAC_APP_EVENTS", it) }
        }
    }
    // Closing the last window quits on Windows and Linux; on macOS the app stays in the Dock.
    val closeWindow: (otherWindowOpen: Boolean) -> Unit = { otherWindowOpen ->
        if (!otherWindowOpen && DesktopPlatform.detect() != DesktopPlatform.MACOS) exitApp()
    }
    val menuActions = AppMenuActions(
        onFitVideo = {
            val track = viewModel.state.value.playback.videoTracks.firstOrNull { it.isSelected }
            val host = javax.swing.SwingUtilities.getWindowAncestor(videoCanvas)
            if (track != null && host != null) host.fitVideo(track, videoCanvas)
        },
        onOpenFiles = { files -> if (files.isNotEmpty()) openFileHandler.submit(files) },
        onOpenStream = { openStreamRequested = true },
        onAddFolder = {
            libraryOpen = true
            koin.get<DesktopLibraryController>().addFolder()
        },
        onImportPlaylist = { file ->
            libraryOpen = true
            koin.get<DesktopLibraryController>().importPlaylistM3u(file)
        },
        onClearRecent = recentMedia::clear,
        onNavigate = { destination ->
            requestedDestination = destination
            libraryOpen = true
        },
        onShowLibrary = { viewModel.dispatch(PlayerIntent.ShowLibrary) },
        onSetTheme = { mode ->
            koin.get<DesktopLibraryController>().setThemeMode(mode)
        },
        onOpenDisc = {
            chooseDiscOrIsoFile()?.let { openFileHandler.submit(listOf(it)) }
        },
        onOpenFolder = {
            dev.vimivo.desktop.library.DesktopFolderPicker.chooseDirectory("Open a folder to play").getOrNull()?.let { folder ->
                val found = dev.vimivo.desktop.platform.FolderMedia.collect(folder)
                if (found.files.isEmpty()) {
                    viewModel.dispatch(PlayerIntent.ShowHud(dev.vimivo.desktop.player.HudMessage.NoMediaInFolder(folder.name)))
                } else {
                    val items = found.files.map(dev.vimivo.desktop.player.LaunchPlanner::mediaItemFor)
                    viewModel.dispatch(PlayerIntent.PlayFrom(items, 0, folder.name))
                    if (found.truncated) {
                        viewModel.dispatch(PlayerIntent.ShowHud(dev.vimivo.desktop.player.HudMessage.FolderTruncated(dev.vimivo.desktop.platform.FolderMedia.MAX_FILES)))
                    }
                }
            }
        },
    )
    val mediaInfoVisible by viewModel.commands.mediaInfoVisible.collectAsState()
    if (mediaInfoVisible) {
        dev.vimivo.desktop.playback.DesktopMediaInfoDialog(
            state = playerState.playback,
            containerInfo = remember(playerState.playback.media?.uri, playerState.playback.audioTracks, playerState.playback.videoTracks) {
                engine.containerInfo()
            },
            onDismiss = viewModel.commands::dismissMediaInfo,
        )
    }

    if (windowIcon != null) {
        Tray(
            icon = windowIcon,
            tooltip = "Vimivo",
            menu = {
                Item("Play / Pause", onClick = { viewModel.dispatch(PlayerIntent.TogglePlayback) })
                Item("Next", onClick = { viewModel.dispatch(PlayerIntent.Next) })
                Item("Previous", onClick = { viewModel.dispatch(PlayerIntent.Previous) })
                Separator()
                Item("Mini Player", onClick = { viewModel.dispatch(PlayerIntent.ToggleMiniPlayer) })
                Item("Command Palette", onClick = { viewModel.dispatch(PlayerIntent.ToggleCommandPalette) })
                Separator()
                Item("Quit Vimivo", onClick = exitApp)
            },
        )
    }

    val library = remember { koin.get<DesktopLibraryController>() }
    val libraryState by library.state.collectAsState()
    LaunchedEffect(library, libraryOpen) { library.setLibraryVisible(libraryOpen) }

    // A library-only session does not need a second native window. Once opened, keep its video peer stable.
    var playerWindowCreated by remember { mutableStateOf(false) }
    if (playerVisible || playerWindowCreated || smokeTest != null) {
        SideEffect { playerWindowCreated = true }
        PlayerWindow(
            viewModel = viewModel,
            engine = engine,
            queue = queue,
            videoCanvas = videoCanvas,
            visible = playerVisible,
            icon = windowIcon,
            themeMode = libraryState.themeMode,
            reduceMotion = libraryState.reduceAnimations,
            appearance = PlayerAppearance(
                highContrast = libraryState.highContrast,
                reduceTransparency = libraryState.reduceTransparency,
                amoled = libraryState.themeMode == ThemeMode.AMOLED,
            ),
            sleepTimer = remember { koin.get<PlaybackSleepTimer>() },
            menu = { VimivoMenuBar(playerState, viewModel, engine, recentEntries, menuActions) },
            openStreamRequested = openStreamRequested && playerVisible,
            onOpenStreamHandled = { openStreamRequested = false },
            onOpenFiles = openFileHandler::submit,
            preferences = remember { koin.get<dev.vimivo.desktop.platform.DesktopPreferences>() },
            onCloseRequest = {
                viewModel.dispatch(PlayerIntent.ClosePlayer)
                closeWindow(libraryOpen)
            },
        )
    }
    if (smokeTest != null) {
        // The surface is attached above, so video smoke runs exercise the real renderer.
        LaunchedEffect(smokeTest) {
            val playerWindow = { javax.swing.SwingUtilities.getWindowAncestor(videoCanvas) }
            val windowChanges = listOf(
                "fullscreen-enter" to { viewModel.dispatch(PlayerIntent.SetFullscreen(true)) },
                "fullscreen-exit" to { viewModel.dispatch(PlayerIntent.SetFullscreen(false)) },
                "resize" to { playerWindow()?.setSize(SMOKE_RESIZED_WIDTH, SMOKE_RESIZED_HEIGHT); Unit },
            )
            val captureDir = smokeTest.captureDir
            val passed = if (captureDir != null) {
                val video = smokeTest.files.firstOrNull()
                video != null && DesktopUiCapture.run(captureDir, video, viewModel.state, viewModel::dispatch, playerWindow)
            } else {
                viewModel.runSmokeTest(
                    smokeTest.files,
                    SmokeWindowChecks(windowChanges),
                    probePicture = { DesktopVideoProbe.sample(videoCanvas) },
                    isAlwaysOnTop = { playerWindow()?.isAlwaysOnTop },
                )
            }
            exit.code = if (passed) 0 else 1
            exitApp()
        }
    }
    if (libraryOpen) {
        val library = remember { koin.get<DesktopLibraryController>() }
        val libraryWindowState = rememberWindowState()
        Window(
            onCloseRequest = {
                libraryOpen = false
                closeWindow(playerVisible)
            },
            state = libraryWindowState,
            title = "Vimivo",
            icon = windowIcon,
            onKeyEvent = { event -> handleWindowKey(event, viewModel) },
        ) {
            LaunchedEffect(window) {
                StartupTrace.mark("window")
                withFrameNanos { }
                StartupTrace.mark("interactive")
            }
            val isSystemDark = androidx.compose.foundation.isSystemInDarkTheme()
            LaunchedEffect(window, libraryState.themeMode, isSystemDark) {
                val darkChrome = libraryState.themeMode == ThemeMode.DARK ||
                    libraryState.themeMode == ThemeMode.AMOLED ||
                    (libraryState.themeMode == ThemeMode.SYSTEM && isSystemDark)
                if (darkChrome) DesktopWindowChrome.applyDark(window)
            }
            LaunchedEffect(window) {
                window.minimumSize = java.awt.Dimension(
                    dev.vimivo.desktop.platform.MIN_WINDOW_WIDTH,
                    dev.vimivo.desktop.platform.MIN_WINDOW_HEIGHT,
                )
            }
            LaunchedEffect(playerState.libraryRequest) {
                if (playerState.libraryRequest > 0) window.bringToFront()
            }
            LaunchedEffect(window) { window.installFileDrop(openFileHandler::submit) }
            VimivoMenuBar(playerState, viewModel, engine, recentEntries, menuActions)
            DesktopPlayer(
                engine,
                queue,
                remember { koin.get<PlaybackSleepTimer>() },
                library,
                viewModel,
                openFileHandler,
                openStreamRequested = openStreamRequested && !playerVisible,
                onOpenStreamHandled = { openStreamRequested = false },
                requestedDestination = requestedDestination,
                onDestinationHandled = { requestedDestination = null },
                commands = viewModel.commands,
            )
            if (!playerVisible) {
                val libraryCastSession = remember { dev.vimivo.cast.CastSession() }
                DisposableEffect(Unit) { onDispose(libraryCastSession::close) }
                val libraryShareHolder = remember { dev.vimivo.network.ShareSessionHolder() }
                DisposableEffect(Unit) { onDispose(libraryShareHolder::close) }
                VimivoTheme(
                    mode = libraryState.themeMode,
                    highContrast = libraryState.highContrast,
                    reduceMotion = libraryState.reduceAnimations,
                    reduceTransparency = libraryState.reduceTransparency,
                ) {
                    DesktopSharedToolDialogs(
                        playerState = playerState,
                        viewModel = viewModel,
                        sleepTimer = remember { koin.get<PlaybackSleepTimer>() },
                        castSession = libraryCastSession,
                        shareHolder = libraryShareHolder,
                        onOpenStream = { openStreamRequested = true },
                        onOpenFiles = openFileHandler::submit,
                    )
                }
            }
        }
    }
    LaunchedEffect(openStreamRequested, playerVisible) {
        // With no player showing, the library hosts the dialog.
        if (openStreamRequested && !playerVisible) libraryOpen = true
    }
}

/** The player window keeps its native video surface after the first playback session. */
@OptIn(kotlinx.coroutines.FlowPreview::class)
@Composable
private fun PlayerWindow(
    viewModel: PlayerViewModel,
    engine: MpvPlayerEngine,
    queue: PlaybackQueueController,
    videoCanvas: Canvas,
    visible: Boolean,
    icon: BitmapPainter?,
    themeMode: ThemeMode,
    reduceMotion: Boolean,
    appearance: PlayerAppearance,
    sleepTimer: PlaybackSleepTimer,
    menu: @Composable FrameWindowScope.() -> Unit,
    openStreamRequested: Boolean,
    onOpenStreamHandled: () -> Unit,
    onOpenFiles: (List<File>) -> Unit,
    preferences: dev.vimivo.desktop.platform.DesktopPreferences,
    onCloseRequest: () -> Unit,
) {
    val castSession = remember { dev.vimivo.cast.CastSession() }
    DisposableEffect(Unit) { onDispose(castSession::close) }
    val shareHolder = remember { dev.vimivo.network.ShareSessionHolder() }
    DisposableEffect(Unit) { onDispose(shareHolder::close) }
    val playerState by viewModel.windowState.collectAsState(initial = viewModel.state.value)
    val media = playerState.playback.media
    val title = remember(media?.uri, media?.title, media?.artist, playerState.loadingTitle) {
        val name = media?.title?.takeIf(String::isNotBlank) ?: playerState.loadingTitle
        val videoFile = media?.fileName?.takeIf { media.kind == MediaKind.VIDEO }
        when {
            // Video shows its file name, like other players; on macOS with the file's proxy icon beside it.
            videoFile != null -> videoFile
            name == null -> "Vimivo"
            media?.artist.isNullOrBlank() -> "$name — Vimivo"
            else -> "$name — ${media.artist} — Vimivo"
        }
    }
    // Open where and how big the window was left, as long as that is still on a screen; a first run gets a roomy default.
    val savedWindow = remember { preferences.loadWindow()?.takeIf { it.isOnScreen() } }
    val restoredSize = remember { savedWindow?.let { DpSize(it.width.dp, it.height.dp) } ?: DpSize(DEFAULT_WINDOW_WIDTH.dp, DEFAULT_WINDOW_HEIGHT.dp) }
    val windowState = rememberWindowState(
        size = restoredSize,
        position = savedWindow?.takeIf { it.x != null && it.y != null }?.let { WindowPosition(it.x!!.dp, it.y!!.dp) }
            ?: WindowPosition.PlatformDefault,
    )
    // The ViewModel owns the fullscreen decision; the window follows it and reports OS-initiated changes back.
    // One transition at a time: macOS ignores a fullscreen toggle issued while the previous one is still animating,
    // and cancels one when the window's content changes under it. The next request therefore waits until the system's
    // transition is over (and the window has stopped changing size), and is compared with the window's real state, not
    // with the remembered placement, which can be stale after a cancelled transition. If the system did not do what
    // was asked, the state follows the window. The flow is conflated, so only the latest request is applied.
    LaunchedEffect(playerState.fullscreen) {
        val target = if (playerState.fullscreen) WindowPlacement.Fullscreen else WindowPlacement.Floating
        if ((windowState.placement == WindowPlacement.Fullscreen) != playerState.fullscreen) {
            windowState.placement = target
        }
    }
    LaunchedEffect(windowState) {
        snapshotFlow { windowState.placement == WindowPlacement.Fullscreen }
            .collect { fullscreen ->
                if (playerState.fullscreen != fullscreen) {
                    viewModel.dispatch(PlayerIntent.SetFullscreen(fullscreen))
                }
            }
    }
    LaunchedEffect(playerState.miniPlayer, playerState.pipMode) {
        val window = javax.swing.SwingUtilities.getWindowAncestor(videoCanvas)
        if (playerState.miniPlayer) {
            windowState.size = DpSize(420.dp, 120.dp)
            window?.setSize(420, 120)
        } else if (playerState.pipMode) {
            windowState.size = DpSize(480.dp, 270.dp)
            window?.setSize(480, 270)
        } else if (!playerState.fullscreen) {
            windowState.size = restoredSize
            window?.setSize(restoredSize.width.value.toInt(), restoredSize.height.value.toInt())
        }
    }
    Window(
        onCloseRequest = onCloseRequest,
        state = windowState,
        visible = visible,
        alwaysOnTop = playerState.alwaysOnTop || playerState.miniPlayer || playerState.pipMode,
        title = title,
        icon = icon,
        onKeyEvent = { event -> handleWindowKey(event, viewModel) },
    ) {
        LaunchedEffect(visible) { if (visible) StartupTrace.mark("window") }
        val showingVideo = playerState.presentation == PlayerPresentation.VIDEO &&
            !playerState.miniPlayer && !playerState.audioOnlyMode
        val playingVideo = showingVideo && playerState.playback.status == PlaybackStatus.Playing
        val visiblePlayback = visible && !windowState.isMinimized && playingVideo
        if (visiblePlayback && DesktopPlatform.detect() == DesktopPlatform.MACOS) {
            DisposableEffect(window) {
                dev.vimivo.desktop.platform.MacWindows.keepDisplayAwake(true)
                onDispose { dev.vimivo.desktop.platform.MacWindows.keepDisplayAwake(false) }
            }
        }
        val compactWindow = playerState.miniPlayer || playerState.pipMode
        val videoTrack = playerState.playback.videoTracks.firstOrNull { it.isSelected }
        var fitted by remember(media?.uri) { mutableStateOf(false) }
        LaunchedEffect(window, showingVideo, compactWindow, visible, videoTrack, playerState.fullscreen) {
            val area = window.workArea()
            val limit = when {
                compactWindow -> java.awt.Dimension(1, 1)
                showingVideo -> videoMinimum
                else -> java.awt.Dimension(dev.vimivo.desktop.platform.MIN_WINDOW_WIDTH, dev.vimivo.desktop.platform.MIN_WINDOW_HEIGHT)
            }
            window.minimumSize = java.awt.Dimension(minOf(limit.width, area.width), minOf(limit.height, area.height))
            val normalVideo = visible && showingVideo && !compactWindow && !playerState.fullscreen
            val needsFit = normalVideo && !fitted && windowState.placement == WindowPlacement.Floating
            if (needsFit && videoTrack?.width != null && videoTrack.height != null) {
                withFrameNanos { }
                window.fitVideo(videoTrack, videoCanvas)
                fitted = true
            }
        }
        // Remember the window once it has stopped moving or resizing, but not while it is a mini or PiP window.
        LaunchedEffect(windowState) {
            snapshotFlow { Triple(windowState.size, windowState.position, windowState.placement) }
                .debounce(WINDOW_SAVE_DELAY_MILLIS)
                .collect { (size, position, placement) ->
                    val shown = viewModel.state.value
                    if (shouldRememberWindow(placement, shown, size)) {
                        val absolute = position as? WindowPosition.Absolute
                        preferences.saveWindow(
                            dev.vimivo.desktop.platform.SavedWindow(
                                size.width.value.toInt(), size.height.value.toInt(),
                                absolute?.x?.value?.toInt(), absolute?.y?.value?.toInt(),
                            ),
                        )
                    }
                }
        }
        LaunchedEffect(window, visible) { if (visible) DesktopWindowChrome.applyDark(window) }
        LaunchedEffect(media?.uri) {
            val localFile = media?.uri?.takeIf { it.startsWith("file:") }?.let { runCatching { File(java.net.URI(it)) }.getOrNull() }
            DesktopWindowChrome.setRepresentedFile(window, localFile?.takeIf(File::isFile))
        }
        if (StartupTrace.enabled && visible) {
            LaunchedEffect(window) {
                withFrameNanos { }
                StartupTrace.mark("interactive")
            }
            LaunchedEffect(media?.uri, playerState.presentation) {
                if (media == null) return@LaunchedEffect
                val video = playerState.presentation == PlayerPresentation.VIDEO
                if (!video && playerState.presentation != PlayerPresentation.AUDIO) return@LaunchedEffect
                var verified = false
                while (true) {
                    val playback = viewModel.state.value.playback
                    val playing = playback.status == PlaybackStatus.Playing && playback.positionMillis > 0
                    val count = if (video) engine.presentedFrame()?.count else null
                    if (!verified && playing) {
                        verified = !video || ((count == null || count > 0L) &&
                            withContext(Dispatchers.IO) { DesktopVideoProbe.sample(videoCanvas)?.showsPicture == true })
                        if (verified) StartupTrace.mark(if (video) "videoPresented" else "audioStarted")
                    }
                    if (verified) {
                        if (!StartupTrace.benchmarking) break
                        println("VIMIVO_PROGRESS ${playback.status} ${playback.positionMillis} ${count ?: -1L}")
                    }
                    delay(if (verified) 500L else 50L)
                }
            }
        }
        // Another app handed over a file: bring the player forward.
        LaunchedEffect(playerState.focusRequest) {
            if (playerState.focusRequest > 0) window.bringToFront()
        }
        LaunchedEffect(playerState.wallpaperMode) {
            if (playerState.wallpaperMode) {
                window.isAlwaysOnTop = false
                window.toBack()
            }
        }
        LaunchedEffect(window) { window.installFileDrop(onOpenFiles) }
        DisposableEffect(videoCanvas) {
            fun maybeShowPopup(event: java.awt.event.MouseEvent) {
                if (event.isPopupTrigger) {
                    dev.vimivo.desktop.player.ui.showDesktopVideoContextMenu(
                        invoker = event.component,
                        x = event.x,
                        y = event.y,
                        state = viewModel.state.value,
                        engine = engine,
                        commands = viewModel.commands,
                        onIntent = viewModel::dispatch,
                    )
                }
            }
            val mouseAdapter = object : java.awt.event.MouseAdapter() {
                override fun mousePressed(event: java.awt.event.MouseEvent) = maybeShowPopup(event)
                override fun mouseReleased(event: java.awt.event.MouseEvent) = maybeShowPopup(event)
                override fun mouseClicked(event: java.awt.event.MouseEvent) {
                    when {
                        event.button == java.awt.event.MouseEvent.BUTTON1 && event.clickCount == 2 -> {
                            viewModel.dispatch(PlayerIntent.SetFullscreen(!viewModel.state.value.fullscreen))
                        }
                        event.button == java.awt.event.MouseEvent.BUTTON2 -> {
                            viewModel.dispatch(PlayerIntent.TogglePlayback)
                        }
                    }
                }
            }
            val wheelAdapter = java.awt.event.MouseWheelListener { event ->
                val rotation = event.preciseWheelRotation
                if (event.isShiftDown) {
                    val delta = wheelAdjustment(rotation, 5_000f).toLong()
                    if (delta != 0L) viewModel.seekBy(delta)
                } else {
                    val delta = wheelAdjustment(rotation, dev.vimivo.playback.PlaybackControlPolicy.DEFAULT_VOLUME_STEP)
                    if (delta != 0f) viewModel.adjustVolume(delta)
                }
            }
            videoCanvas.addMouseListener(mouseAdapter)
            videoCanvas.addMouseWheelListener(wheelAdapter)
            onDispose {
                videoCanvas.removeMouseListener(mouseAdapter)
                videoCanvas.removeMouseWheelListener(wheelAdapter)
            }
        }
        menu()
        VimivoTheme(
            mode = themeMode,
            highContrast = appearance.highContrast,
            reduceMotion = reduceMotion,
            reduceTransparency = appearance.reduceTransparency,
        ) {
            CompositionLocalProvider(LocalSeekController provides viewModel.seek) {
                CompositionLocalProvider(LocalHostWindow provides window) {
                    val sleepState by sleepTimer.state.collectAsState()
                    val sleepLabel = when {
                        sleepState.remainingMillis != null -> dev.vimivo.desktop.player.ui.playerClock(sleepState.remainingMillis!!)
                        sleepState.stopAfterCurrent -> "End"
                        else -> null
                    }
                    PlayerWindowContent(
                        state = viewModel.state.collectAsState().value,
                        appearance = appearance,
                        videoSurface = { modifier ->
                            SwingPanel(background = Color.Black, factory = { videoCanvas }, modifier = modifier)
                        },
                        engine = engine,
                        commands = viewModel.commands,
                        onIntent = viewModel::dispatch,
                        videoComponent = videoCanvas,
                        sleepRemainingLabel = sleepLabel,
                        adjustVolume = viewModel::adjustVolume,
                    )
                }
                var streamDialogOpen by remember { mutableStateOf(false) }
                if (openStreamRequested || streamDialogOpen) {
                    OpenStreamDialog(
                        queue,
                        engine,
                        onDismiss = {
                            onOpenStreamHandled()
                            streamDialogOpen = false
                        },
                    )
                }
                DesktopSharedToolDialogs(
                    playerState = playerState,
                    viewModel = viewModel,
                    sleepTimer = sleepTimer,
                    castSession = castSession,
                    shareHolder = shareHolder,
                    onOpenStream = { streamDialogOpen = true },
                    onOpenFiles = onOpenFiles,
                )
                if (visible && playerState.fullscreen && playerState.presentation == PlayerPresentation.VIDEO) {
                    FullscreenController(viewModel.state.collectAsState().value, appearance, window, videoCanvas, viewModel::dispatch, viewModel::adjustVolume)
                    playerState.panel?.let { panel ->
                        FullscreenPanelWindow(playerState, panel, window, engine, viewModel.commands, viewModel::dispatch)
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopSharedToolDialogs(
    playerState: dev.vimivo.desktop.player.PlayerState,
    viewModel: PlayerViewModel,
    sleepTimer: PlaybackSleepTimer,
    castSession: dev.vimivo.cast.CastSession,
    shareHolder: dev.vimivo.network.ShareSessionHolder,
    onOpenStream: () -> Unit,
    onOpenFiles: (List<File>) -> Unit,
) {
    if (playerState.commandPaletteVisible) {
        DesktopCommandPalette(
            state = playerState,
            onIntent = viewModel::dispatch,
            onDismiss = { viewModel.dispatch(PlayerIntent.ToggleCommandPalette) },
            onOpenStream = {
                viewModel.dispatch(PlayerIntent.ToggleCommandPalette)
                onOpenStream()
            },
            onOpenDisc = {
                viewModel.dispatch(PlayerIntent.ToggleCommandPalette)
                chooseDiscOrIsoFile()?.let { onOpenFiles(listOf(it)) }
            },
        )
    }
    if (playerState.jumpToTimeVisible) {
        dev.vimivo.desktop.player.ui.DesktopJumpToTimeDialog(
            currentPositionMillis = playerState.playback.positionMillis,
            durationMillis = playerState.playback.durationMillis,
            onJump = { target -> viewModel.dispatch(PlayerIntent.Seek(target)) },
            onDismiss = { viewModel.dispatch(PlayerIntent.ToggleJumpToTime) },
        )
    }
    if (playerState.wifiSharingVisible) {
        DesktopWifiTransferDialog(
            onDismiss = { viewModel.dispatch(PlayerIntent.ToggleWifiSharing) },
        )
    }
    if (playerState.transcodeVisible) {
        DesktopTranscodeDialog(
            currentMedia = playerState.playback.media,
            onDismiss = { viewModel.dispatch(PlayerIntent.ToggleTranscodeDialog) },
        )
    }
    if (playerState.radioPodcastVisible) {
        dev.vimivo.desktop.radio.DesktopRadioPodcastDialog(
            onPlayMedia = { media ->
                viewModel.dispatch(PlayerIntent.PlayLibraryItem(media))
            },
            onDismiss = { viewModel.dispatch(PlayerIntent.ToggleRadioPodcast) },
        )
    }
    if (playerState.webRemoteVisible) {
        dev.vimivo.desktop.remote.DesktopWebRemoteDialog(
            stateProvider = { playerState },
            onIntent = viewModel::dispatch,
            onDismiss = { viewModel.dispatch(PlayerIntent.ToggleWebRemote) },
        )
    }
    if (playerState.scriptsVisible) {
        dev.vimivo.desktop.scripts.DesktopScriptsDialog(
            onDismiss = { viewModel.dispatch(PlayerIntent.ToggleScripts) },
        )
    }
    if (playerState.captureDeviceVisible) {
        dev.vimivo.desktop.capture.DesktopCaptureDeviceDialog(
            onOpenCapture = { uri, _ ->
                viewModel.dispatch(PlayerIntent.OpenLink(uri))
            },
            onDismiss = { viewModel.dispatch(PlayerIntent.ToggleCaptureDevice) },
        )
    }
    if (playerState.networkShareVisible) {
        dev.vimivo.desktop.network.DesktopNetworkShareDialog(
            holder = shareHolder,
            onOpenUrl = { uri, _ ->
                viewModel.dispatch(PlayerIntent.OpenLink(uri))
            },
            onDismiss = { viewModel.dispatch(PlayerIntent.ToggleNetworkShare) },
        )
    }
    if (playerState.castingVisible) {
        dev.vimivo.desktop.casting.DesktopCastingDialog(
            session = castSession,
            currentMedia = playerState.playback.media,
            onPausePlayback = {
                if (playerState.playback.status == dev.vimivo.playback.PlaybackStatus.Playing) {
                    viewModel.dispatch(PlayerIntent.TogglePlayback)
                }
            },
            onDismiss = { viewModel.dispatch(PlayerIntent.ToggleCasting) },
        )
    }
    if (playerState.toolbarCustomizeVisible) {
        dev.vimivo.desktop.player.ui.DesktopToolbarCustomizationDialog(
            currentConfig = playerState.toolbarConfig,
            onSave = { config ->
                viewModel.dispatch(PlayerIntent.SetToolbarConfig(config))
            },
            onDismiss = { viewModel.dispatch(PlayerIntent.ToggleToolbarCustomize) },
        )
    }
    if (playerState.sleepTimerVisible) {
        dev.vimivo.desktop.playback.DesktopSleepTimerDialog(
            sleepTimer = sleepTimer,
            onDismiss = { viewModel.dispatch(PlayerIntent.ToggleSleepTimer) },
        )
    }
}

@Composable
private fun OpenStreamDialog(queue: PlaybackQueueController, engine: MpvPlayerEngine, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val streamHistoryRepository = remember { dev.vimivo.desktop.streaming.DesktopStreamHistoryRepository() }
    dev.vimivo.desktop.streaming.DesktopOpenStreamDialog(
        onDismissRequest = onDismiss,
        onPlayStream = { mediaItem -> scope.launch { queue.play(listOf(mediaItem)) } },
        onAddToQueue = { mediaItem -> queue.addToQueue(listOf(mediaItem)) },
        onSetLiveLatencyMode = engine::setLiveLatencyMode,
        historyRepository = streamHistoryRepository,
    )
}

/** Paste opens a link; single-key shortcuts run only for keys no focused component consumed (text fields type). */
private fun handleWindowKey(event: androidx.compose.ui.input.key.KeyEvent, viewModel: PlayerViewModel): Boolean {
    if (event.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) return false
    val primary = if (DesktopPlatform.detect() == DesktopPlatform.MACOS) event.isMetaPressed else event.isCtrlPressed
    if (primary && event.key == androidx.compose.ui.input.key.Key.V) {
        clipboardText()?.let { viewModel.dispatch(PlayerIntent.OpenLink(it)) }
        return true
    }
    if (primary && event.key == androidx.compose.ui.input.key.Key.K) {
        viewModel.dispatch(PlayerIntent.ToggleCommandPalette)
        return true
    }
    if (primary && event.key == androidx.compose.ui.input.key.Key.M) {
        viewModel.dispatch(PlayerIntent.ToggleMiniPlayer)
        return true
    }
    if (event.isShiftPressed && event.key == androidx.compose.ui.input.key.Key.I) {
        viewModel.dispatch(PlayerIntent.ToggleStatsHud)
        return true
    }
    return DesktopPlayerShortcuts.resolve(
        key = event.key,
        shift = event.isShiftPressed,
        ctrl = event.isCtrlPressed,
        alt = event.isAltPressed,
        meta = event.isMetaPressed,
    )?.let(viewModel.commands::execute) == true
}

private fun java.awt.Window.bringToFront() {
    (this as? java.awt.Frame)?.let { if (it.state == java.awt.Frame.ICONIFIED) it.state = java.awt.Frame.NORMAL }
    toFront()
    requestFocus()
}

/** Files dropped anywhere on a window open in the player. */
private fun java.awt.Window.installFileDrop(onFiles: (List<File>) -> Unit) {
    val uriListFlavor = runCatching {
        java.awt.datatransfer.DataFlavor("text/uri-list;class=java.lang.String")
    }.getOrNull()
    dropTarget = java.awt.dnd.DropTarget(this, object : java.awt.dnd.DropTargetAdapter() {
        override fun drop(dtde: java.awt.dnd.DropTargetDropEvent) {
            runCatching {
                dtde.acceptDrop(java.awt.dnd.DnDConstants.ACTION_COPY)
                val transferable = dtde.transferable
                val files = when {
                    transferable.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor) -> {
                        (transferable.getTransferData(java.awt.datatransfer.DataFlavor.javaFileListFlavor) as? List<*>)
                            ?.filterIsInstance<File>()
                            .orEmpty()
                    }
                    uriListFlavor != null && transferable.isDataFlavorSupported(uriListFlavor) -> {
                        (transferable.getTransferData(uriListFlavor) as? String)
                            .orEmpty()
                            .lineSequence()
                            .map(String::trim)
                            .filter { it.isNotEmpty() && !it.startsWith("#") }
                            .mapNotNull { line -> runCatching { File(java.net.URI(line)) }.getOrNull() }
                            .filter(File::exists)
                            .toList()
                    }
                    else -> emptyList()
                }
                if (files.isNotEmpty()) onFiles(files)
            }.onFailure { DesktopDiagnosticExporter.defaultBuffer.recordError("FILE_DROP", it) }
        }
    })
}

private const val MAC_OPEN_EVENT_GRACE_MILLIS = 400L
private const val SMOKE_RESIZED_WIDTH = 720
private const val SMOKE_RESIZED_HEIGHT = 480


@Composable
private fun DesktopPlayer(
    engine: MpvPlayerEngine,
    queue: PlaybackQueueController,
    sleepTimer: PlaybackSleepTimer,
    library: DesktopLibraryController,
    viewModel: PlayerViewModel,
    openFileHandler: MacOpenFileHandler,
    openStreamRequested: Boolean = false,
    onOpenStreamHandled: () -> Unit = {},
    requestedDestination: DesktopDestination? = null,
    onDestinationHandled: () -> Unit = {},
    commands: DesktopPlayerCommandExecutor,
) {
    val playerState by viewModel.windowState.collectAsState(initial = viewModel.state.value)
    val state = playerState.playback
    val commandStatus = playerState.hud
    val scope = rememberCoroutineScope()
    val queueState by queue.state.collectAsState()
    val libraryState by library.state.collectAsState()
    var destination by remember { mutableStateOf(DesktopDestination.Home) }
    var selectedAlbum by remember { mutableStateOf<AlbumItem?>(null) }
    var selectedArtist by remember { mutableStateOf<ArtistItem?>(null) }
    var activeProfile by remember { mutableStateOf(PlaybackProfile.DEFAULT) }
    var activePreset by remember { mutableStateOf(EqualizerPreset.FLAT) }
    var activeReplayGain by remember { mutableStateOf(ReplayGainMode.OFF) }
    var showDiagnostics by remember { mutableStateOf(false) }
    var showEqualizerPanel by remember { mutableStateOf(false) }
    var audioSettings by remember { mutableStateOf(AudioEnhancementSettings()) }
    var diagnosticsStatus by remember { mutableStateOf<String?>(null) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var showLyrics by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var showOpenStreamDialog by remember { mutableStateOf(false) }
    var sidebarCollapsed by remember { mutableStateOf(false) }
    var queuePanelVisible by remember { mutableStateOf(false) }
    var gridView by remember { mutableStateOf(library.uiSetting("library_view_mode") == "GRID") }
    var descendingSort by remember { mutableStateOf(false) }
    val streamHistoryRepository = remember { dev.vimivo.desktop.streaming.DesktopStreamHistoryRepository() }
    val lyricsDoc = playerState.lyrics

    LaunchedEffect(requestedDestination) {
        requestedDestination?.let {
            destination = it
            selectedAlbum = null
            selectedArtist = null
            onDestinationHandled()
        }
    }

    LaunchedEffect(openStreamRequested) {
        if (openStreamRequested) {
            showOpenStreamDialog = true
            onOpenStreamHandled()
        }
    }

    val playMedia: (MediaItem) -> Unit = { media -> viewModel.dispatch(PlayerIntent.PlayLibraryItem(media)) }
    val playFrom: (
        List<MediaItem>,
        Int
    ) -> Unit = { items, index -> viewModel.dispatch(PlayerIntent.PlayFrom(items, index)) }
    VimivoTheme(
        mode = libraryState.themeMode,
        highContrast = libraryState.highContrast,
        reduceMotion = libraryState.reduceAnimations,
        reduceTransparency = libraryState.reduceTransparency,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            dev.vimivo.desktop.ui.LocalDesktopStrings provides dev.vimivo.desktop.ui.DesktopStrings.forLanguage(playerState.language),
        ) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val isVeryCompact = maxWidth < 640.dp
                val isCompact = maxWidth < 840.dp
                val queueTakesContentSpace = queuePanelVisible && maxWidth < 1_000.dp
                val targetSidebarWidth = when {
                    sidebarCollapsed -> VimivoShell.collapsedSidebarWidth
                    isVeryCompact -> 110.dp
                    isCompact -> 196.dp
                    else -> VimivoShell.expandedSidebarWidth
                }
                val sidebarWidth by animateDpAsState(
                    targetValue = targetSidebarWidth,
                    animationSpec = if (LocalReducedMotion.current) snap() else tween(VimivoMotion.navigationMillis),
                    label = "desktop sidebar width",
                )
                val contentPadding = if (isVeryCompact) 10.dp else if (isCompact) 16.dp else 24.dp
                val contentScrollState = rememberScrollState()
                Column(Modifier.fillMaxSize()) {
                    // 1. Playback Error Card (Top Banner)
                    (state.status as? PlaybackStatus.Error)?.let { error ->
                        DesktopPlaybackErrorCard(
                            error = error,
                            onRetry = { scope.launch { queue.retryCurrent() } },
                            onOpenOtherMedia = {
                                val files = chooseMediaFiles()
                                if (files.isNotEmpty()) {
                                    scope.launch { queue.play(files.map { it.toMediaItem() }) }
                                }
                            },
                            onSkipNext = if (queueState.items.size > 1) { { scope.launch { queue.next() } } } else null,
                            onDismiss = { engine.stop() },
                            onReportIssue = { showFeedbackDialog = true },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }

                    // 2. Main Work Area: Sidebar + Screen Canvas + Slide-out Queue Drawer
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        DesktopSidebarView(
                            selected = destination,
                            onDestinationSelected = {
                                destination = it
                                if (queueTakesContentSpace) queuePanelVisible = false
                                selectedAlbum = null
                                selectedArtist = null
                            },
                            collapsed = sidebarCollapsed,
                            onToggleCollapse = { sidebarCollapsed = !sidebarCollapsed },
                            modifier = Modifier.width(sidebarWidth),
                        )
                        if (!queueTakesContentSpace) Column(Modifier.weight(1f).fillMaxHeight()) {
                            DesktopTopHeaderView(
                                destination = destination,
                                search = libraryState.search,
                                showLibraryControls = destination in setOf(DesktopDestination.Music, DesktopDestination.Videos),
                                gridView = gridView,
                                descendingSort = descendingSort,
                                queueVisible = queuePanelVisible,
                                queueItemCount = queueState.items.size,
                                onToggleSidebar = { sidebarCollapsed = !sidebarCollapsed },
                                onSearch = library::setSearch,
                                onToggleView = {
                                    val next = !gridView
                                    gridView = next
                                    library.setLibraryViewMode(if (next) dev.vimivo.settings.LibraryViewMode.GRID else dev.vimivo.settings.LibraryViewMode.LIST)
                                },
                                onToggleSort = { descendingSort = !descendingSort },
                                onToggleQueue = { queuePanelVisible = !queuePanelVisible },
                            )
                            Column(
                                Modifier.fillMaxSize().then(
                                    Modifier.verticalScroll(contentScrollState).padding(contentPadding),
                                ),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                if (destination == DesktopDestination.Home) {
                                    DesktopHomeScreenView(
                                        state = libraryState,
                                        onPlay = playMedia,
                                        onPlayFrom = playFrom,
                                        onOpenFile = {
                                            val files = chooseMediaFiles()
                                            if (files.isNotEmpty()) {
                                                scope.launch { queue.play(files.map { it.toMediaItem() }) }
                                            }
                                        },
                                        onAddFolder = library::addFolder,
                                        onOpenStreamDialog = { showOpenStreamDialog = true },
                                        onOpenShare = { viewModel.dispatch(PlayerIntent.ToggleNetworkShare) },
                                        onDismissRecommendation = library::dismissRecommendation,
                                        onTogglePersonalization = library::setPersonalizationEnabled,
                                        onScan = library::scan,
                                        onCancelScan = library::cancelScan,
                                        onRemoveRoot = library::removeRoot,
                                        onSelectAlbum = { album ->
                                            selectedAlbum = album
                                            destination = DesktopDestination.Albums
                                        },
                                        onSelectArtist = { artist ->
                                            selectedArtist = artist
                                            destination = DesktopDestination.Artists
                                        },
                                    )
                                }
            if (destination in setOf(DesktopDestination.Music, DesktopDestination.Videos)) {
                DesktopLibraryPanel(
                    destination = destination,
                    state = libraryState,
                    onAddFolder = library::addFolder,
                    onScan = library::scan,
                    onCancelScan = library::cancelScan,
                    onRemoveRoot = library::removeRoot,
                    onRefreshAvailability = library::refreshAvailability,
                    onPlay = playFrom,
                    onPlayNext = { queue.playNext(listOf(it)) },
                    onAddToQueue = { queue.addToQueue(listOf(it)) },
                    onToggleFavorite = library::toggleFavorite,
                    onAddToPlaylist = library::addToPlaylist,
                    gridView = gridView,
                    descendingSort = descendingSort,
                    onOpenFile = { chooseMediaFiles().let(openFileHandler::submit) },
                    onImportPlaylist = { choosePlaylistFile()?.let { library.importPlaylistM3u(it) } },
                    onToggleSelect = library::toggleMediaSelection,
                    onSelectAll = library::selectAll,
                    onClearSelection = library::clearSelection,
                    onPlaySelected = { items -> scope.launch { queue.play(items) } },
                    onQueueSelected = { items -> queue.addToQueue(items) },
                    onEditSelectedMetadata = { destination = DesktopDestination.MetadataEditor },
                )
            }
            if (destination == DesktopDestination.Albums) {
                if (selectedAlbum != null) {
                    val details = remember(selectedAlbum, libraryState) { library.albumDetails(selectedAlbum!!.id) }
                    if (details != null) {
                        DesktopAlbumDetailsPanel(
                            details = details,
                            playlists = libraryState.playlists,
                            onBack = { selectedAlbum = null },
                            onPlayAll = { tracks, title -> scope.launch { queue.play(tracks, sourceLabel = title) } },
                            onShufflePlay = { tracks, title -> scope.launch { queue.play(tracks, shuffle = true, sourceLabel = title) } },
                            onPlayNext = { tracks -> queue.playNext(tracks) },
                            onAddToQueue = { tracks -> queue.addToQueue(tracks) },
                            onPlayTrack = playFrom,
                            onToggleFavorite = library::toggleFavorite,
                            onAddToPlaylist = library::addToPlaylist,
                        )
                    } else {
                        selectedAlbum = null
                    }
                } else {
                    DesktopAlbumsPanel(
                        albums = libraryState.albums,
                        onSelectAlbum = { selectedAlbum = it },
                        onPlayAll = { tracks, title -> scope.launch { queue.play(tracks, sourceLabel = title) } },
                        onShufflePlay = { tracks, title -> scope.launch { queue.play(tracks, shuffle = true, sourceLabel = title) } },
                        onAddToQueue = { tracks -> queue.addToQueue(tracks) },
                        loadTracks = { id -> library.albumDetails(id)?.tracks.orEmpty() },
                    )
                }
            }
            if (destination == DesktopDestination.Artists) {
                if (selectedArtist != null) {
                    val details = remember(selectedArtist, libraryState) { library.artistDetails(selectedArtist!!.id) }
                    if (details != null) {
                        DesktopArtistDetailsPanel(
                            details = details,
                            playlists = libraryState.playlists,
                            onBack = { selectedArtist = null },
                            onSelectAlbum = { album ->
                                selectedAlbum = album
                                destination = DesktopDestination.Albums
                            },
                            onPlayAll = { tracks, title -> scope.launch { queue.play(tracks, sourceLabel = title) } },
                            onShufflePlay = { tracks, title -> scope.launch { queue.play(tracks, shuffle = true, sourceLabel = title) } },
                            onPlayNext = { tracks -> queue.playNext(tracks) },
                            onAddToQueue = { tracks -> queue.addToQueue(tracks) },
                            onPlayTrack = playFrom,
                            onToggleFavorite = library::toggleFavorite,
                            onAddToPlaylist = library::addToPlaylist,
                        )
                    } else {
                        selectedArtist = null
                    }
                } else {
                    DesktopArtistsPanel(
                        artists = libraryState.artists,
                        onSelectArtist = { selectedArtist = it },
                        onPlayAll = { tracks, title -> scope.launch { queue.play(tracks, sourceLabel = title) } },
                        onShufflePlay = { tracks, title -> scope.launch { queue.play(tracks, shuffle = true, sourceLabel = title) } },
                        onAddToQueue = { tracks -> queue.addToQueue(tracks) },
                        loadTracks = { id -> library.artistDetails(id)?.tracks.orEmpty() },
                    )
                }
            }
            if (destination == DesktopDestination.Playlists) {
                DesktopPlaylistsPanel(
                    state = libraryState,
                    onCreate = library::createPlaylist,
                    onRename = library::renamePlaylist,
                    onDelete = library::deletePlaylist,
                    onDuplicate = library::duplicatePlaylist,
                    onRemove = library::removeFromPlaylist,
                    onMove = library::movePlaylistItem,
                    onPlay = { playlistId ->
                        scope.launch {
                            library.playlistMedia(playlistId).onSuccess { items ->
                                items.firstOrNull()?.let { first ->
                                    library.preparePlayback(first).onSuccess { request ->
                                        queue.play(items, startPositionMillis = request.startPositionMillis)
                                    }
                                }
                            }
                        }
                    },
                    onShufflePlay = { playlistId ->
                        scope.launch {
                            library.playlistMedia(playlistId).onSuccess { items ->
                                if (items.isNotEmpty()) queue.play(items, shuffle = true)
                            }
                        }
                    },
                    onPlayNext = { playlistId ->
                        scope.launch {
                            library.playlistMedia(playlistId).onSuccess { items ->
                                queue.playNext(items)
                            }
                        }
                    },
                    onAddToQueue = { playlistId ->
                        scope.launch {
                            library.playlistMedia(playlistId).onSuccess { items ->
                                queue.addToQueue(items)
                            }
                        }
                    },
                    onPlayMedia = playFrom,
                    onPlayMediaNext = { queue.playNext(listOf(it)) },
                    onAddMediaToQueue = { queue.addToQueue(listOf(it)) },
                    onExportM3u = { playlistId, file -> library.exportPlaylistM3u(playlistId, file) },
                    onImportM3u = { file -> library.importPlaylistM3u(file) },
                )
            }
            if (destination == DesktopDestination.Favorites) {
                DesktopFavoritesPanel(
                    items = libraryState.favorites,
                    onPlay = playFrom,
                    onPlayNext = { queue.playNext(listOf(it)) },
                    onAddToQueue = { queue.addToQueue(listOf(it)) },
                    onToggle = library::toggleFavorite,
                )
            }
            if (destination == DesktopDestination.History) {
                DesktopHistoryPanel(
                    items = libraryState.history,
                    onPlay = playFrom,
                    onPlayNext = { queue.playNext(listOf(it)) },
                    onAddToQueue = { queue.addToQueue(listOf(it)) },
                    onRemove = library::removeHistory,
                    onClear = library::clearHistory,
                )
            }
            if (destination == DesktopDestination.SmartPlaylists) {
                DesktopSmartPlaylistsPanel(
                    state = libraryState,
                    controller = library,
                    onPlay = playFrom,
                )
            }
            if (destination == DesktopDestination.Duplicates) {
                DesktopDuplicatesPanel(
                    state = libraryState,
                    controller = library,
                    onPlay = playMedia,
                )
            }
            if (destination == DesktopDestination.Insights) {
                DesktopInsightsPanel(state = libraryState)
            }
            if (destination == DesktopDestination.MetadataEditor) {
                DesktopMetadataEditorPanel(state = libraryState, controller = library)
            }
            if (destination == DesktopDestination.BatchRename) {
                DesktopBatchRenamePanel(state = libraryState, controller = library)
            }
            if (destination == DesktopDestination.MissingMedia) {
                DesktopMissingMediaPanel(state = libraryState, controller = library)
            }
            if (destination == DesktopDestination.Automation) {
                DesktopAutomationHealthPanel(state = libraryState, controller = library)
            }
            if (destination == DesktopDestination.Network) {
                dev.vimivo.desktop.streaming.DesktopNetworkStreamPanel(
                    onOpenStreamDialog = { showOpenStreamDialog = true },
                    onPlayStream = { mediaItem ->
                        scope.launch { queue.play(listOf(mediaItem)) }
                    },
                    onAddToQueue = { mediaItem ->
                        queue.addToQueue(listOf(mediaItem))
                    },
                    historyRepository = streamHistoryRepository,
                )
            }
            if (destination == DesktopDestination.Settings) {
                LaunchSettingsSection(playerState, viewModel::dispatch)
                DesktopSettingsPanel(
                    state = libraryState,
                    videoQuality = playerState.videoQuality,
                    onVideoQualityChanged = { viewModel.dispatch(PlayerIntent.SetVideoQuality(it)) },
                    language = playerState.language,
                    onLanguageSelected = { viewModel.dispatch(PlayerIntent.SetLanguage(it)) },
                    hotkeyPreset = playerState.hotkeyPreset,
                    onHotkeyPresetSelected = { viewModel.dispatch(PlayerIntent.SetHotkeyPreset(it)) },
                    onThemeSelected = library::setThemeMode,
                    onAddFolder = library::addFolder,
                    onRefreshAvailability = library::refreshAvailability,
                    onPlaybackProfileSelected = { profile ->
                        activeProfile = profile
                        activePreset = profile.equalizerPreset
                        activeReplayGain = profile.replayGainMode
                        profile.applyTo(engine)
                    },
                    onEqualizerPresetSelected = { preset ->
                        activePreset = preset
                        engine.applyAudioEnhancements(
                            AudioEnhancementSettings(
                                enabled = preset != EqualizerPreset.FLAT || activeReplayGain != ReplayGainMode.OFF,
                                preset = preset,
                                replayGainMode = activeReplayGain,
                            ),
                        )
                    },
                    onReplayGainModeSelected = { mode ->
                        activeReplayGain = mode
                        engine.setReplayGainMode(mode)
                        engine.applyAudioEnhancements(
                            AudioEnhancementSettings(
                                enabled = activePreset != EqualizerPreset.FLAT || mode != ReplayGainMode.OFF,
                                preset = activePreset,
                                replayGainMode = mode,
                            ),
                        )
                    },
                    sleepTimer = sleepTimer,
                    onExportDiagnostics = {
                        val exporter = dev.vimivo.desktop.diagnostics.DesktopDiagnosticExporter()
                        val userHome = System.getProperty("user.home")
                        val desktop = File(userHome, "Desktop").takeIf { it.isDirectory } ?: File(userHome)
                        val target = File(desktop, "vimivo_diagnostics_${System.currentTimeMillis()}.md")
                        exporter.exportToPath(target.toPath()).onSuccess {
                            diagnosticsStatus = "Diagnostics exported to Desktop: ${target.name}"
                        }.onFailure {
                            diagnosticsStatus = "Export failed: ${it.message}"
                        }
                    },
                    onCheckForUpdates = {
                        val updateService = dev.vimivo.desktop.update.DesktopUpdateService()
                        scope.launch {
                            updateStatus = "Checking for updates..."
                            val checkResult = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                updateService.checkFromUrl()
                            }
                            checkResult.onSuccess { result ->
                                updateStatus = when (result) {
                                    is dev.vimivo.core.update.UpdateCheckResult.UpdateAvailable -> "Update available: v${result.newVersion}"
                                    is dev.vimivo.core.update.UpdateCheckResult.UpToDate -> "Vimivo is up to date (v${result.currentVersion})"
                                    is dev.vimivo.core.update.UpdateCheckResult.DowngradeBlocked -> "Version is newer than release manifest"
                                    is dev.vimivo.core.update.UpdateCheckResult.ArchitectureMismatch -> "No compatible package for ${result.currentPlatform} ${result.currentArchitecture}"
                                    is dev.vimivo.core.update.UpdateCheckResult.IncompatibleDatabaseVersion -> "Database migration required: ${result.reason}"
                                    is dev.vimivo.core.update.UpdateCheckResult.SignatureVerificationFailed -> "Update signature verification failed: ${result.reason}"
                                    is dev.vimivo.core.update.UpdateCheckResult.Error -> "Check failed: ${result.reason}"
                                }
                            }.onFailure {
                                updateStatus = "Could not reach update server (offline or local-only network)"
                            }
                        }
                    },
                    activeProfile = activeProfile,
                    activePreset = activePreset,
                    activeReplayGain = activeReplayGain,
                    diagnosticsStatus = diagnosticsStatus,
                    updateStatus = updateStatus,
                    onOpenFeedback = { showFeedbackDialog = true },
                    onLibraryViewModeSelected = { mode ->
                        gridView = mode == dev.vimivo.settings.LibraryViewMode.GRID
                        library.setLibraryViewMode(mode)
                    },
                    onDefaultSortSelected = library::setDefaultSort,
                    onReduceAnimationsToggled = library::setReduceAnimations,
                    onHighContrastToggled = library::setHighContrast,
                    onReduceTransparencyToggled = library::setReduceTransparency,
                    onResumePlaybackToggled = library::setResumePlayback,
                    onDefaultSpeedSelected = { speed ->
                        library.setDefaultSpeed(speed)
                        engine.setPlaybackSpeed(speed)
                    },
                    onRepeatBehaviorSelected = library::setRepeatBehavior,
                    onShuffleBehaviorSelected = library::setShuffleBehavior,
                    onResetSettings = library::resetSettings,
                )
            }
            if (showEqualizerPanel) {
                dev.vimivo.desktop.playback.DesktopEqualizerPanel(
                    engine = engine,
                    currentSettings = audioSettings,
                    onSettingsChanged = { audioSettings = it },
                    onDismiss = { showEqualizerPanel = false },
                )
            }
                                if (showDiagnostics) {
                                    val diag = engine.getDiagnosticsSnapshot()
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Technical playback diagnostics" },
                                    ) {
                                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("Technical Playback Diagnostics", style = MaterialTheme.typography.titleSmall)
                                            if (diag != null) {
                                                Text(
                                                    "Video: ${diag.activeVideoCodec ?: "none"} · Audio: ${diag.activeAudioCodec ?: "none"} · HWDEC: ${diag.activeDecoder ?: "none"} (${diag.hwdecActive?.let { if (it) "Active" else "Inactive" } ?: "Unknown"})",
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                                Text(
                                                    "VO: ${diag.activeRenderer ?: "none"} · FPS: ${diag.estimatedFps ?: "—"} · Dropped Frames: ${diag.droppedFrames ?: "—"} / ${diag.totalFrames ?: "—"}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                                Text(
                                                    "A/V Sync Drift: ${diag.avDriftMillis?.toLong() ?: "—"} ms · Cache: ${diag.cacheBufferBytes?.let { formatBytes(it) } ?: "—"}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            } else {
                                                Text("Diagnostics available during active playback.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }

                                if (showLyrics && state.media?.kind == MediaKind.AUDIO) {
                                    DesktopLyricsCard(lyricsDoc = lyricsDoc, positionMillis = state.positionMillis)
                                }
                            }
                        }

                        // Right: Slide-out Queue Drawer
                        if (queuePanelVisible) {
                            Surface(
                                modifier = (if (queueTakesContentSpace) Modifier.weight(1f) else Modifier.width(320.dp))
                                    .fillMaxHeight(),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Playback Queue",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        IconButton(
                                            onClick = { queuePanelVisible = false },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(
                                                Icons.Outlined.Close,
                                                contentDescription = "Close queue",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    val mqState by viewModel.multiQueueState.collectAsState()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        val musicCount = mqState.musicQueue?.playbackItems?.size ?: 0
                                        val videoCount = mqState.videoQueue?.playbackItems?.size ?: 0
                                        FilterChip(
                                            selected = mqState.activeLane == dev.vimivo.playback.QueueLane.MUSIC,
                                            onClick = { viewModel.switchQueueLane(dev.vimivo.playback.QueueLane.MUSIC) },
                                            label = { Text(if (musicCount > 0) "Music ($musicCount)" else "Music") },
                                        )
                                        FilterChip(
                                            selected = mqState.activeLane == dev.vimivo.playback.QueueLane.VIDEO,
                                            onClick = { viewModel.switchQueueLane(dev.vimivo.playback.QueueLane.VIDEO) },
                                            label = { Text(if (videoCount > 0) "Video ($videoCount)" else "Video") },
                                        )
                                        if (queueState.items.isNotEmpty()) {
                                            TextButton(
                                                onClick = {
                                                    val label = queueState.sourceLabel ?: "Queue ${mqState.savedSnapshots.size + 1}"
                                                    viewModel.saveQueueSnapshot(label)
                                                },
                                            ) { Text("Save") }
                                        }
                                    }
                                    if (mqState.savedSnapshots.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            mqState.savedSnapshots.forEach { snap ->
                                                AssistChip(
                                                    onClick = { viewModel.restoreQueueSnapshot(snap.id) },
                                                    label = { Text("${snap.name} (${snap.itemCount})") },
                                                    trailingIcon = {
                                                        Icon(
                                                            Icons.Outlined.Close,
                                                            contentDescription = "Delete snapshot",
                                                            modifier = Modifier.size(14.dp).clickable { viewModel.deleteQueueSnapshot(snap.id) },
                                                        )
                                                    },
                                                )
                                            }
                                        }
                                    }
                                    if (queueState.items.isEmpty()) {
                                        Box(
                                            modifier = Modifier.weight(1f).fillMaxWidth(),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "Queue is empty\nAdd tracks from your library",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    } else {
                                        DesktopQueuePanel(
                                            state = queueState,
                                            onRemove = queue::remove,
                                            onMove = queue::move,
                                            onClear = queue::clear,
                                            onPlayAt = { index -> scope.launch { queue.playAt(index) } },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    playerState.resumePrompt?.let { prompt ->
                        ResumeToast(
                            prompt = prompt,
                            onStartOver = { viewModel.dispatch(PlayerIntent.StartOver) },
                            onDismiss = { viewModel.dispatch(PlayerIntent.DismissResume) },
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 6.dp),
                        )
                    }
                    commandStatus?.let { message ->
                        Surface(
                            color = MaterialTheme.colorScheme.inverseSurface,
                            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 6.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        ) {
                            Text(message.text(), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                    }

                    // 3. Persistent Playback Bar (Docked at Bottom)
                    DesktopPlaybackBarView(
                        state = state,
                        queueState = queueState,
                        onTogglePlayback = { viewModel.dispatch(PlayerIntent.TogglePlayback) },
                        onPrevious = { scope.launch { queue.previous() } },
                        onNext = { scope.launch { queue.next() } },
                        onStop = { engine.stop() },
                        onSeek = { engine.seekTo(it) },
                        onSetVolume = commands::setVolumeLevel,
                        maxVolume = engine.capabilities.maxVolume,
                        onSetSpeed = { engine.setPlaybackSpeed(it) },
                        onToggleShuffle = queue::toggleShuffle,
                        onCycleRepeat = queue::cycleRepeat,
                        onToggleFavorite = library::toggleFavorite,
                        onToggleEqualizer = { showEqualizerPanel = !showEqualizerPanel },
                        showEqualizer = showEqualizerPanel,
                        onToggleDiagnostics = { showDiagnostics = !showDiagnostics },
                        showDiagnostics = showDiagnostics,
                        onToggleQueue = { queuePanelVisible = !queuePanelVisible },
                        queueVisible = queuePanelVisible,
                        onOpenMedia = {
                            val files = chooseMediaFiles()
                            if (files.isNotEmpty()) {
                                scope.launch { queue.play(files.map { it.toMediaItem() }) }
                            }
                        },
                        onToggleLyrics = { showLyrics = !showLyrics },
                        showLyrics = showLyrics,
                    )
                }
            }
        }
        }
    }

    if (showFeedbackDialog) {
        dev.vimivo.desktop.feedback.DesktopFeedbackDialog(
            onDismissRequest = { showFeedbackDialog = false },
            diagnosticReport = remember { dev.vimivo.desktop.diagnostics.DesktopDiagnosticExporter().createReport() },
            initialPlaybackContext = (state.status as? PlaybackStatus.Error)?.let { err ->
                dev.vimivo.core.feedback.MediaPlaybackContext(
                    playbackEngine = state.engine?.name,
                    errorMessage = err.error.message,
                )
            },
        )
    }

    if (showOpenStreamDialog) {
        dev.vimivo.desktop.streaming.DesktopOpenStreamDialog(
            onDismissRequest = { showOpenStreamDialog = false },
            onPlayStream = { mediaItem ->
                scope.launch { queue.play(listOf(mediaItem)) }
            },
            onAddToQueue = { mediaItem ->
                queue.addToQueue(listOf(mediaItem))
            },
            onSetLiveLatencyMode = { mode ->
                engine.setLiveLatencyMode(mode)
            },
            historyRepository = streamHistoryRepository,
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun DesktopLibraryPanel(
    destination: DesktopDestination,
    state: DesktopLibraryUiState,
    onAddFolder: () -> Unit,
    onScan: (String) -> Unit,
    onCancelScan: (String) -> Unit,
    onRemoveRoot: (String) -> Unit,
    onRefreshAvailability: () -> Unit,
    onPlay: (List<MediaItem>, Int) -> Unit,
    onPlayNext: (MediaItem) -> Unit,
    onAddToQueue: (MediaItem) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onAddToPlaylist: (String, MediaItem) -> Unit,
    gridView: Boolean,
    descendingSort: Boolean,
    onOpenFile: () -> Unit,
    onImportPlaylist: () -> Unit,
    onToggleSelect: (MediaId) -> Unit,
    onSelectAll: (List<MediaItem>) -> Unit,
    onClearSelection: () -> Unit,
    onPlaySelected: (List<MediaItem>) -> Unit,
    onQueueSelected: (List<MediaItem>) -> Unit,
    onEditSelectedMetadata: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Button(onClick = onOpenFile) { Text("Open File(s)") }
        OutlinedButton(onClick = onAddFolder) { Text("Add Folder") }
        OutlinedButton(onClick = onImportPlaylist) { Text("Import Playlist…") }
        OutlinedButton(onClick = onRefreshAvailability) { Text("Refresh Availability") }
    }
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    if (destination == DesktopDestination.Home) {
        if (state.roots.isEmpty()) Text("No library folders configured.")
        state.roots.forEach { root ->
            val scan = state.scanStates[root.id] ?: LibraryScanState.Idle
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(root.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(root.path.toString(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${root.mediaCount} indexed media items")
                        Text(if (root.available) scan.label() else "Unavailable")
                    }
                    if (scan is LibraryScanState.Scanning) {
                        OutlinedButton(onClick = { onCancelScan(root.id) }) { Text("Cancel") }
                    } else {
                        OutlinedButton(onClick = { onScan(root.id) }) { Text("Rescan") }
                    }
                    OutlinedButton(onClick = { onRemoveRoot(root.id) }) { Text("Remove") }
                }
            }
        }
    } else {
        val source = if (destination == DesktopDestination.Music) state.audio else state.video
        val media = remember(source, descendingSort) {
            if (descendingSort) source.sortedByDescending { it.title.lowercase() } else source.sortedBy { it.title.lowercase() }
        }
        val selectedItems = remember(media, state.selectedMediaIds) {
            media.filter { it.id in state.selectedMediaIds }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The search box lives once, in the page header; a second copy here only confused people.
            Spacer(Modifier.weight(1f))
            if (media.isNotEmpty()) {
                if (state.selectedMediaIds.isEmpty()) {
                    OutlinedButton(onClick = { onSelectAll(media) }) {
                        Text("Select All")
                    }
                } else {
                    OutlinedButton(onClick = onClearSelection) {
                        Text("Deselect (${state.selectedMediaIds.size})")
                    }
                }
            }
        }

        if (state.selectedMediaIds.isNotEmpty() && selectedItems.isNotEmpty()) {
            VimivoGlassSurface(
                variant = VimivoGlassVariant.POPOVER,
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                    contentDescription = "Batch actions for ${selectedItems.size} selected items"
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${selectedItems.size} selected",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.weight(1f))
                    Button(onClick = { onPlaySelected(selectedItems) }) {
                        Text("Play Selected")
                    }
                    OutlinedButton(onClick = { onQueueSelected(selectedItems) }) {
                        Text("Queue")
                    }
                    OutlinedButton(onClick = onEditSelectedMetadata) {
                        Text("Edit Metadata")
                    }
                    OutlinedButton(onClick = onClearSelection) {
                        Text("Clear")
                    }
                }
            }
        }

        if (!state.loading && media.isEmpty()) Text(if (state.search.isBlank()) "No media found. Add and scan a folder." else "No matching media.")
        var viewTab by remember(destination) { mutableStateOf("all") } // "all", "folders", "posters"
        var activeFolder by remember(destination) { mutableStateOf<String?>(null) }
        val folderBuckets = remember(media) {
            media.groupBy { item ->
                runCatching {
                    if (item.uri.startsWith("file:")) java.io.File(java.net.URI(item.uri)).parentFile?.name else null
                }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Local Media"
            }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
        }
        if (media.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = viewTab == "all",
                    onClick = { viewTab = "all"; activeFolder = null },
                    label = { Text(if (gridView) "All (Grid)" else "All (List)") },
                )
                FilterChip(
                    selected = viewTab == "folders",
                    onClick = { viewTab = "folders"; activeFolder = null },
                    label = { Text("Folders (${folderBuckets.size})") },
                )
                if (destination == DesktopDestination.Videos) {
                    FilterChip(
                        selected = viewTab == "posters",
                        onClick = { viewTab = "posters"; activeFolder = null },
                        label = { Text("Cinema Poster Wall") },
                    )
                }
            }
        }
        val visibleMedia = remember(media, viewTab, activeFolder, folderBuckets) {
            if (viewTab == "folders" && activeFolder != null) folderBuckets[activeFolder].orEmpty() else media
        }
        if (viewTab == "folders" && activeFolder != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { activeFolder = null }) { Text("← All Folders") }
                Text(
                    "$activeFolder (${visibleMedia.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (destination == DesktopDestination.Videos && viewTab == "posters") {
            dev.vimivo.desktop.ui.DesktopCinemaPosterWall(
                videos = media,
                onPlayQueue = { items, idx -> onPlay(items, idx) },
            )
        } else if (viewTab == "folders" && activeFolder == null) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(210.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 360.dp, max = 900.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                gridItems(folderBuckets.entries.toList(), key = { it.key }) { (folderName, itemsInFolder) ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { activeFolder = folderName },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(folderName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${itemsInFolder.size} ${if (itemsInFolder.size == 1) "item" else "items"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        } else if (gridView) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(240.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 360.dp, max = 900.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                gridItems(visibleMedia, key = { it.id.value }) { item ->
                    val isSelected = item.id in state.selectedMediaIds
                    DesktopMediaGridCard(
                        item = item,
                        destination = destination,
                        state = state,
                        isSelected = isSelected,
                        onToggleSelect = onToggleSelect,
                        onPlay = { clicked -> onPlay(visibleMedia, visibleMedia.indexOf(clicked)) },
                        onAddToQueue = onAddToQueue,
                        onToggleFavorite = onToggleFavorite,
                        onAddToPlaylist = onAddToPlaylist,
                    )
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxWidth().heightIn(min = 360.dp, max = 900.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(visibleMedia, key = { it.id.value }) { item ->
                    val isSelected = item.id in state.selectedMediaIds
                    DesktopMediaListRow(
                        item = item,
                        destination = destination,
                        state = state,
                        isSelected = isSelected,
                        onToggleSelect = onToggleSelect,
                        onPlay = { clicked -> onPlay(visibleMedia, visibleMedia.indexOf(clicked)) },
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue,
                        onToggleFavorite = onToggleFavorite,
                        onAddToPlaylist = onAddToPlaylist,
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopMediaListRow(
    item: MediaItem,
    destination: DesktopDestination,
    state: DesktopLibraryUiState,
    isSelected: Boolean,
    onToggleSelect: (MediaId) -> Unit,
    onPlay: (MediaItem) -> Unit,
    onPlayNext: (MediaItem) -> Unit,
    onAddToQueue: (MediaItem) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onAddToPlaylist: (String, MediaItem) -> Unit,
) {
    val subtitle = remember(item.artist, item.album, item.durationMillis) {
        listOfNotNull(item.artist, item.album, item.durationMillis?.let(::formatTime)).joinToString(" · ")
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = if (isSelected) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
        } else {
            CardDefaults.cardColors()
        },
    ) {
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelect(item.id) },
                modifier = Modifier.semantics { contentDescription = "Select ${item.title}" },
            )
            DesktopArtwork(item.artworkUri, item.title, if (destination == DesktopDestination.Videos) 80.dp else 48.dp)
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button({ onPlay(item) }, modifier = Modifier.semantics { contentDescription = "Play ${item.title}" }) { Text("Play") }
            OutlinedButton({ onPlayNext(item) }) { Text("Next") }
            OutlinedButton({ onAddToQueue(item) }) { Text("Queue") }
            OutlinedButton({ onToggleFavorite(item) }) { Text(if (item.isFavorite) "★" else "☆") }
            AddToPlaylistButton(state.playlists, item, onAddToPlaylist)
        }
    }
}

@Composable
private fun DesktopMediaGridCard(
    item: MediaItem,
    destination: DesktopDestination,
    state: DesktopLibraryUiState,
    isSelected: Boolean,
    onToggleSelect: (MediaId) -> Unit,
    onPlay: (MediaItem) -> Unit,
    onAddToQueue: (MediaItem) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onAddToPlaylist: (String, MediaItem) -> Unit,
) {
    val subtitle = remember(item.artist, item.album) { item.artist ?: item.album ?: "Local media" }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = if (isSelected) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
        } else {
            CardDefaults.cardColors()
        },
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DesktopArtwork(item.artworkUri, item.title, if (destination == DesktopDestination.Videos) 120.dp else 88.dp)
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect(item.id) },
                    modifier = Modifier.semantics { contentDescription = "Select ${item.title}" },
                )
            }
            Text(item.title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button({ onPlay(item) }) { Text("Play") }
                OutlinedButton({ onAddToQueue(item) }) { Text("Queue") }
                OutlinedButton({ onToggleFavorite(item) }) { Text(if (item.isFavorite) "★" else "☆") }
            }
            AddToPlaylistButton(state.playlists, item, onAddToPlaylist)
        }
    }
}

private fun LibraryScanState.label(): String = when (this) {
    LibraryScanState.Idle -> "Idle"
    is LibraryScanState.Scanning -> "Scanning · $discovered discovered"
    is LibraryScanState.Completed -> "Completed · ${result.indexed} indexed · ${result.errors} errors"
    is LibraryScanState.Failed -> "Failed · $message"
}

private fun formatBytes(bytes: Long): String = if (bytes < 1_048_576) "${bytes / 1024} KB" else "${bytes / 1_048_576} MB"



internal fun chooseMediaFiles(): List<File> {
    val dialog = FileDialog(null as Frame?, "Open media", FileDialog.LOAD)
    dialog.isMultipleMode = true
    dialog.isVisible = true
    return dialog.files.orEmpty().toList()
}

internal fun clipboardText(): String? = runCatching {
    java.awt.Toolkit.getDefaultToolkit().systemClipboard.getData(java.awt.datatransfer.DataFlavor.stringFlavor) as? String
}.getOrNull()?.takeIf(String::isNotBlank)

internal fun choosePlaylistFile(): File? {
    val dialog = FileDialog(null as Frame?, "Import Playlist (M3U, PLS, XSPF)", FileDialog.LOAD)
    dialog.setFilenameFilter { _, name -> PLAYLIST_EXTENSIONS.any { name.endsWith(it, ignoreCase = true) } }
    dialog.isVisible = true
    return dialog.files?.firstOrNull() ?: dialog.file?.let { File(dialog.directory, it) }
}

internal fun chooseDiscOrIsoFile(): File? {
    val dialog = FileDialog(null as Frame?, "Open Optical Disc / ISO (.iso)", FileDialog.LOAD)
    dialog.setFilenameFilter { _, name ->
        name.endsWith(".iso", true) || name.endsWith(".img", true) || name.endsWith(".vob", true)
    }
    dialog.isVisible = true
    return dialog.files?.firstOrNull() ?: dialog.file?.let { File(dialog.directory, it) }
}

private fun File.toMediaItem() = MediaItem(
    id = MediaId(toPath().toUri().toString()),
    uri = toPath().toUri().toString(),
    title = nameWithoutExtension,
    kind = if (extension.lowercase() in VIDEO_EXTENSIONS) MediaKind.VIDEO else MediaKind.AUDIO,
    fileName = name,
)

private fun PlaybackStatus.label() = when (this) {
    PlaybackStatus.Idle -> "Idle"
    PlaybackStatus.Preparing -> "Preparing"
    PlaybackStatus.Buffering -> "Buffering"
    PlaybackStatus.Ready -> "Ready"
    PlaybackStatus.Playing -> "Playing"
    PlaybackStatus.Paused -> "Paused"
    PlaybackStatus.Completed -> "Completed"
    is PlaybackStatus.Error -> "Playback error"
}

private fun formatTime(milliseconds: Long): String {
    val seconds = milliseconds.coerceAtLeast(0) / 1_000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "mov", "avi", "webm", "m4v", "ts", "m2ts")

@Composable
private fun DesktopLyricsCard(lyricsDoc: dev.vimivo.core.lyrics.LyricsDocument?, positionMillis: Long) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Lyrics", style = MaterialTheme.typography.titleSmall)
            if (lyricsDoc == null || lyricsDoc.lines.isEmpty()) {
                Text(
                    "No synchronized .lrc lyrics found for this track. Place a .lrc file in the same directory.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val activeIdx = lyricsDoc.findActiveLineIndex(positionMillis)
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 160.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(lyricsDoc.lines.size) { idx ->
                        val line = lyricsDoc.lines[idx]
                        val isActive = idx == activeIdx
                        Text(
                            text = line.text,
                            style = if (isActive) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private const val DEFAULT_WINDOW_WIDTH = 1040
private const val DEFAULT_WINDOW_HEIGHT = 680
private const val WINDOW_SAVE_DELAY_MILLIS = 600L

private val DpSize.isSpecified: Boolean get() = width.value > 0f && height.value > 0f

/** True if at least a usable corner of this window would be on a connected screen (a monitor may have been unplugged). */
private fun dev.vimivo.desktop.platform.SavedWindow.isOnScreen(): Boolean {
    val x = x ?: return true
    val y = y ?: return true
    val bounds = java.awt.Rectangle(x, y, width, height)
    return java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.any { device ->
        val visible = device.defaultConfiguration.bounds.intersection(bounds)
        visible.width >= MIN_VISIBLE_PIXELS && visible.height >= MIN_VISIBLE_PIXELS
    }
}

private const val MIN_VISIBLE_PIXELS = 120

/** Only a normal, floating window is worth remembering: not fullscreen, and not the small mini-player or PiP window. */
private fun shouldRememberWindow(placement: WindowPlacement, shown: dev.vimivo.desktop.player.PlayerState, size: DpSize): Boolean {
    val normal = !shown.miniPlayer && !shown.pipMode
    return placement == WindowPlacement.Floating && normal && size.isSpecified
}

private val PLAYLIST_EXTENSIONS = listOf(".m3u", ".m3u8", ".pls", ".xspf")
