@file:Suppress(
    "ArgumentListWrapping",
    "CyclomaticComplexMethod",
    "FunctionNaming",
    "ImportOrdering",
    "Indentation",
    "LongMethod",
    "LongParameterList",
    "MagicNumber",
    "MaximumLineLength",
    "MaxLineLength",
    "NoConsecutiveBlankLines",
    "TooManyFunctions",
    "UnusedParameter",
    "Wrapping",
)

package dev.vimivo.desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.VolumeMute
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Podcasts
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VolumeMute
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vimivo.core.model.AlbumItem
import dev.vimivo.core.model.ArtistItem
import dev.vimivo.core.model.MediaItem
import dev.vimivo.core.model.MediaKind
import dev.vimivo.desktop.DesktopArtwork
import dev.vimivo.desktop.library.DesktopLibraryUiState
import dev.vimivo.desktop.library.LibraryScanState
import dev.vimivo.playback.PlaybackErrorCode
import dev.vimivo.playback.PlaybackQueueState
import dev.vimivo.playback.PlaybackState
import dev.vimivo.playback.PlaybackStatus
import dev.vimivo.playback.QueueRepeatMode
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import kotlin.math.roundToInt

// Destination Enum with Icon mappings
internal enum class DesktopDestination(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val emptyTitle: String,
    val emptyDetail: String,
) {
    Home("Home", "Your private media dashboard", Icons.Outlined.Home, "Open media to begin", "Vimivo keeps your media on this device."),
    Music("Music", "Tracks in your local library", Icons.Outlined.MusicNote, "Your music library is empty", "Add and scan a folder to index your music."),
    Albums("Albums", "Browse albums and discographies", Icons.Outlined.Album, "No albums yet", "Add and scan music folders with album metadata."),
    Artists("Artists", "Musicians, bands, and composers", Icons.Outlined.Person, "No artists yet", "Add and scan music folders with artist metadata."),
    Videos("Videos", "Local videos and resume points", Icons.Outlined.Videocam, "Your video library is empty", "Add a video folder or open a video directly."),
    Playlists("Playlists", "Custom local playlists", Icons.AutoMirrored.Outlined.QueueMusic, "No playlists yet", "Create a playlist to organize your tracks."),
    SmartPlaylists("Smart Playlists", "Dynamic rule-based collections", Icons.Outlined.AutoAwesome, "No smart playlists yet", "Create a rule-based smart collection."),
    Favorites("Favorites", "Quick-access starred media", Icons.Default.Favorite, "No favorites yet", "Click the star or heart icon on any media card."),
    History("History", "Recently played and watched", Icons.Outlined.History, "No playback history", "Played library media appears here."),
    Duplicates("Duplicates", "Duplicate detector and cleaner", Icons.Outlined.ContentCopy, "No duplicate groups found", "Scan your library to detect duplicates."),
    MetadataEditor("Metadata", "Embedded tags and overrides", Icons.Outlined.DriveFileRenameOutline, "No media selected", "Select items to view or edit metadata."),
    BatchRename("Rename", "Pattern-based file renaming", Icons.Outlined.DriveFileRenameOutline, "No files ready for renaming", "Select a pattern to preview renames."),
    MissingMedia("Relink", "Reconcile moved or missing files", Icons.Outlined.Link, "All library media is available", "No missing files detected."),
    Automation("Automation", "Automated library maintenance", Icons.Outlined.Build, "Library is healthy", "Configure maintenance automation."),
    Insights("Insights", "Private listening and watching statistics", Icons.Outlined.Insights, "No playback history", "Insights appear as you play media offline."),
    Network("Network", "Authorized streams and remote feeds", Icons.Outlined.Podcasts, "Open an authorized stream", "Paste an HTTP, HTTPS, or RTSP address."),
    Settings("Settings", "Preferences and audio profiles", Icons.Outlined.Settings, "Settings", "Configure theme, profiles, and persistence."),
}

internal data class DesktopNavGroup(
    val title: String,
    val destinations: List<DesktopDestination>,
)

internal val DesktopNavGroups = listOf(
    DesktopNavGroup(
        title = "LIBRARY",
        destinations = listOf(
            DesktopDestination.Home,
            DesktopDestination.Music,
            DesktopDestination.Albums,
            DesktopDestination.Artists,
            DesktopDestination.Videos,
        ),
    ),
    DesktopNavGroup(
        title = "COLLECTIONS",
        destinations = listOf(
            DesktopDestination.Playlists,
            DesktopDestination.SmartPlaylists,
            DesktopDestination.Favorites,
            DesktopDestination.History,
        ),
    ),
    DesktopNavGroup(
        title = "TOOLS",
        destinations = listOf(
            DesktopDestination.Duplicates,
            DesktopDestination.MetadataEditor,
            DesktopDestination.BatchRename,
            DesktopDestination.MissingMedia,
            DesktopDestination.Automation,
            DesktopDestination.Insights,
        ),
    ),
    DesktopNavGroup(
        title = "SYSTEM",
        destinations = listOf(
            DesktopDestination.Network,
            DesktopDestination.Settings,
        ),
    ),
)

/**
 * Modern, polished macOS-style application sidebar.
 */
@Composable
internal fun DesktopSidebarView(
    selected: DesktopDestination,
    onDestinationSelected: (DesktopDestination) -> Unit,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val colors = MaterialTheme.colorScheme
    val strings = desktopStrings()

    val isMacOs = remember { System.getProperty("os.name").orEmpty().lowercase().contains("mac") }

    Surface(
        modifier = modifier.fillMaxHeight(),
        color = colors.surfaceContainerLow,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (collapsed) 8.dp else 12.dp,
                    end = if (collapsed) 8.dp else 12.dp,
                    top = if (isMacOs) 32.dp else 12.dp,
                    bottom = 12.dp,
                ),
        ) {
            // Brand Header Area
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (collapsed) 4.dp else 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Glossy Vimivo brand squircle with precision vector Play-V mark
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                androidx.compose.ui.graphics.Brush.linearGradient(
                                    listOf(Color(0xFF0E233A), Color(0xFF091524)),
                                ),
                            )
                            .border(
                                1.dp,
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(Color(0x8855CEFF), Color(0x2238BDF8)),
                                ),
                                RoundedCornerShape(9.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(Modifier.size(18.dp)) {
                            val w = size.width
                            val h = size.height
                            val path = androidx.compose.ui.graphics.Path().apply {
                                moveTo(w * 0.14f, h * 0.18f)
                                lineTo(w * 0.44f, h * 0.84f)
                                lineTo(w * 0.56f, h * 0.84f)
                                lineTo(w * 0.88f, h * 0.22f)
                                lineTo(w * 0.68f, h * 0.22f)
                                lineTo(w * 0.50f, h * 0.60f)
                                lineTo(w * 0.34f, h * 0.18f)
                                close()
                            }
                            drawPath(
                                path = path,
                                brush = androidx.compose.ui.graphics.Brush.linearGradient(
                                    listOf(Color(0xFF7BE4FF), Color(0xFF38BDF8), Color(0xFF0284C7)),
                                ),
                            )
                        }
                    }
                    if (!collapsed) {
                        Column {
                            Text(
                                text = "Vimivo",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.4.sp,
                                ),
                                color = colors.onSurface,
                            )
                            Text(
                                text = "Every Sound. Every Frame.",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Navigation groups (TOOLS collapses by default so the sidebar stays focused and uncluttered)
            var toolsExpanded by remember(selected) {
                mutableStateOf(
                    DesktopNavGroups.firstOrNull { it.title == "TOOLS" }?.destinations?.contains(selected) == true,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DesktopNavGroups.forEach { group ->
                    val isCollapsible = group.title == "TOOLS" && !collapsed
                    val showItems = !isCollapsible || toolsExpanded
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (!collapsed) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .then(
                                        if (isCollapsible) {
                                            Modifier.clickable { toolsExpanded = !toolsExpanded }
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = strings.groupTitle(group.title),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.2.sp,
                                        fontSize = 10.sp,
                                    ),
                                    color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                                )
                                if (isCollapsible) {
                                    Text(
                                        text = if (toolsExpanded) "▾" else "▸",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                                    )
                                }
                            }
                        }
                        if (showItems) {
                            group.destinations.forEach { dest ->
                                DesktopSidebarRow(
                                    destination = dest,
                                    isSelected = selected == dest,
                                    collapsed = collapsed,
                                    onClick = { onDestinationSelected(dest) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopSidebarRow(
    destination: DesktopDestination,
    isSelected: Boolean,
    collapsed: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val strings = desktopStrings()
    val label = strings.destinationTitle(destination)
    val backgroundColor = if (isSelected) {
        colors.primary.copy(alpha = 0.14f)
    } else {
        Color.Transparent
    }
    val contentColor = if (isSelected) {
        colors.primary
    } else {
        colors.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = backgroundColor,
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .semantics { contentDescription = "Navigate to ${destination.title}" },
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (collapsed) 8.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.spacedBy(10.dp),
        ) {
            if (isSelected && !collapsed) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.primary),
                )
            }
            Icon(
                imageVector = destination.icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            if (!collapsed) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Top application header: Search, view switcher, queue toggle.
 */
@Composable
internal fun DesktopTopHeaderView(
    destination: DesktopDestination,
    search: String,
    showLibraryControls: Boolean,
    gridView: Boolean,
    descendingSort: Boolean,
    queueVisible: Boolean,
    queueItemCount: Int,
    onToggleSidebar: () -> Unit,
    onSearch: (String) -> Unit,
    onToggleView: () -> Unit,
    onToggleSort: () -> Unit,
    onToggleQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val strings = desktopStrings()

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surfaceContainerLowest,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.25f)),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            val compactHeader = maxWidth < 580.dp
            val title: @Composable (Modifier) -> Unit = { titleModifier ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = titleModifier,
                ) {
                    IconButton(
                        onClick = onToggleSidebar,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Toggle sidebar",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column {
                        Text(
                            text = strings.destinationTitle(destination),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = destination.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            val libraryControls: @Composable (Modifier) -> Unit = { controlsModifier ->
                Row(
                    modifier = controlsModifier,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val searchModifier = Modifier.weight(1f)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surfaceContainerHigh.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
                        modifier = searchModifier.height(36.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = colors.onSurfaceVariant,
                            )
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (search.isEmpty()) {
                                    Text(
                                        "Search library…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                                        maxLines = 1,
                                    )
                                }
                                BasicTextField(
                                    value = search,
                                    onValueChange = onSearch,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(color = colors.onSurface),
                                    cursorBrush = SolidColor(colors.primary),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (search.isNotBlank()) {
                                IconButton(onClick = { onSearch("") }, modifier = Modifier.size(20.dp)) {
                                    Icon(Icons.Outlined.Close, "Clear", modifier = Modifier.size(14.dp), tint = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = onToggleView,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = if (gridView) Icons.AutoMirrored.Outlined.List else Icons.Outlined.GridView,
                            contentDescription = if (gridView) "Switch to list view" else "Switch to grid view",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    OutlinedButton(
                        onClick = onToggleSort,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(36.dp),
                    ) {
                        Text(if (descendingSort) "Z → A" else "A → Z", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            val queueButton: @Composable () -> Unit = {
                BadgedBox(
                    badge = {
                        if (queueItemCount > 0) {
                            Badge(containerColor = colors.primary, contentColor = colors.onPrimary) {
                                Text("$queueItemCount")
                            }
                        }
                    },
                ) {
                    Button(
                        onClick = onToggleQueue,
                        shape = RoundedCornerShape(8.dp),
                        colors = if (queueVisible) {
                            ButtonDefaults.buttonColors(containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
                        } else {
                            ButtonDefaults.outlinedButtonColors()
                        },
                        border = if (!queueVisible) BorderStroke(1.dp, colors.outline.copy(alpha = 0.5f)) else null,
                        contentPadding = if (compactHeader) PaddingValues(horizontal = 10.dp) else ButtonDefaults.ContentPadding,
                        modifier = Modifier.height(36.dp)
                            .semantics { contentDescription = if (queueVisible) "Hide the play queue" else "Show the play queue" },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.QueueMusic,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        if (!compactHeader) {
                            Spacer(Modifier.width(6.dp))
                            Text(if (queueVisible) "Hide Queue" else "Queue", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    title(Modifier.weight(1f))
                    if (showLibraryControls && !compactHeader) libraryControls(Modifier.width(328.dp))
                    queueButton()
                }
                if (showLibraryControls && compactHeader) libraryControls(Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * Human-friendly, non-intrusive playback error presentation.
 * Replaces the raw 20-line JNA dlopen stack trace with concise actionable UI.
 */
@Composable
internal fun DesktopPlaybackErrorCard(
    error: PlaybackStatus.Error,
    onRetry: () -> Unit,
    onOpenOtherMedia: () -> Unit,
    onSkipNext: (() -> Unit)?,
    onDismiss: () -> Unit,
    onReportIssue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var expandedDiagnostics by remember { mutableStateOf(false) }
    var copiedToClipboard by remember { mutableStateOf(false) }

    val userMessage = when (error.error.code) {
        PlaybackErrorCode.ENGINE_INITIALIZATION ->
            "Vimivo could not initialize the video playback engine. On macOS, ensure libmpv is installed via Homebrew ('brew install mpv') or bundled with the application."
        PlaybackErrorCode.NETWORK ->
            "The network stream could not be reached. Verify your network connection and streaming URL."
        PlaybackErrorCode.UNSUPPORTED_CONTAINER, PlaybackErrorCode.UNSUPPORTED_CODEC ->
            "This media format or codec is not supported by the playback engine."
        else ->
            "The selected media file could not be played. Check that the source file is accessible."
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = colors.errorContainer.copy(alpha = 0.85f),
            contentColor = colors.onErrorContainer,
        ),
        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = "Playback Error",
                    tint = colors.error,
                    modifier = Modifier.size(24.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Playback couldn't start",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.onErrorContainer,
                    )
                    Text(
                        text = userMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onErrorContainer.copy(alpha = 0.9f),
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss error",
                        tint = colors.onErrorContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // Action Buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onError),
                ) {
                    Text("Retry", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onOpenOtherMedia,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onErrorContainer),
                    border = BorderStroke(1.dp, colors.onErrorContainer.copy(alpha = 0.5f)),
                ) {
                    Text("Open Media", style = MaterialTheme.typography.labelSmall)
                }
                if (onSkipNext != null) {
                    OutlinedButton(
                        onClick = onSkipNext,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onErrorContainer),
                        border = BorderStroke(1.dp, colors.onErrorContainer.copy(alpha = 0.5f)),
                    ) {
                        Text("Skip to Next", style = MaterialTheme.typography.labelSmall)
                    }
                }
                OutlinedButton(
                    onClick = { expandedDiagnostics = !expandedDiagnostics },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onErrorContainer),
                    border = BorderStroke(1.dp, colors.onErrorContainer.copy(alpha = 0.5f)),
                ) {
                    Text(
                        if (expandedDiagnostics) "Hide Technical Details" else "View Technical Details",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                OutlinedButton(
                    onClick = onReportIssue,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onErrorContainer),
                    border = BorderStroke(1.dp, colors.onErrorContainer.copy(alpha = 0.5f)),
                ) {
                    Text("Report Issue", style = MaterialTheme.typography.labelSmall)
                }
            }

            // Expandable Technical Diagnostics
            AnimatedVisibility(visible = expandedDiagnostics) {
                Surface(
                    color = colors.surfaceContainerLowest,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Technical Diagnostic Output (${error.error.code.name})",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.onSurface,
                            )
                            Button(
                                onClick = {
                                    runCatching {
                                        val sel = StringSelection("${error.error.code.name}: ${error.error.message}")
                                        Toolkit.getDefaultToolkit().systemClipboard.setContents(sel, sel)
                                        copiedToClipboard = true
                                    }
                                },
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.height(28.dp),
                            ) {
                                Text(
                                    if (copiedToClipboard) "Copied!" else "Copy Diagnostics",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                )
                            }
                        }
                        Text(
                            text = error.error.message,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = colors.onSurfaceVariant,
                            maxLines = 10,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Redesigned Home Media Dashboard:
 * - Empty state when no media exists (intentional, clean, privacy-focused)
 * - Populated dashboard with Recently Played, Insights stat chips, and Quick Shortcuts.
 */
@Composable
internal fun DesktopHomeScreenView(
    state: DesktopLibraryUiState,
    onPlay: (MediaItem) -> Unit,
    onPlayFrom: (List<MediaItem>, Int) -> Unit = { items, index -> onPlay(items[index]) },
    onOpenFile: () -> Unit,
    onAddFolder: () -> Unit,
    onOpenStreamDialog: () -> Unit,
    onOpenShare: () -> Unit = {},
    onDismissRecommendation: (String, String) -> Unit,
    onTogglePersonalization: (Boolean) -> Unit,
    onScan: (String) -> Unit,
    onCancelScan: (String) -> Unit,
    onRemoveRoot: (String) -> Unit,
    onSelectAlbum: (AlbumItem) -> Unit,
    onSelectArtist: (ArtistItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val hasMedia = state.audio.isNotEmpty() || state.video.isNotEmpty() || state.roots.isNotEmpty()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (!hasMedia) {
            // Intentional, beautiful empty state card
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f)),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(colors.primaryContainer.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Headphones,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(36.dp),
                        )
                    }

                    Text(
                        text = "Your music and videos, in one place.",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.onSurface,
                    )

                    Text(
                        text = "Add a folder or open local audio and video files to begin playback.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    ) {
                        Button(
                            onClick = onOpenFile,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Outlined.FolderOpen, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open Media Files", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = onAddFolder,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Add Media Folder", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = onOpenStreamDialog,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Outlined.Link, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Network Stream", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = onOpenShare,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Outlined.Dns, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Network Share (NAS)", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        } else {
            // Quick Action Toolbar (Glossy primary CTA + clean frosted secondary pills)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = onOpenFile,
                    shape = RoundedCornerShape(10.dp),
                    color = colors.primary,
                    contentColor = colors.onPrimary,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                ) {
                    Row(
                        Modifier
                            .background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                                ),
                            )
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.FolderOpen, null, modifier = Modifier.size(16.dp))
                        Text("Open Media", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, softWrap = false)
                    }
                }
                OutlinedButton(
                    onClick = onAddFolder,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)),
                ) {
                    Text("Add Folder", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onOpenStreamDialog,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)),
                ) {
                    Icon(Icons.Outlined.Link, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Stream", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onOpenShare,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)),
                ) {
                    Icon(Icons.Outlined.Dns, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Network Share", maxLines = 1, softWrap = false)
                }
            }

            // Responsive Library Summary, Videos & Music rows (4 columns wide, 2 columns compact)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val cols = if (maxWidth >= 780.dp) 4 else 2
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    val statCards = listOf(
                        Triple(Icons.Outlined.Videocam, "Videos", "${state.video.size}"),
                        Triple(Icons.Outlined.MusicNote, "Music Tracks", "${state.audio.size}"),
                        Triple(Icons.Outlined.Album, "Albums", "${state.albums.size}"),
                        Triple(Icons.Outlined.FolderOpen, "Media Folders", "${state.roots.size}"),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        statCards.chunked(cols).forEach { chunk ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                chunk.forEach { (icon, label, value) ->
                                    DesktopStatCard(icon = icon, label = label, value = value, modifier = Modifier.weight(1f))
                                }
                                repeat(cols - chunk.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }

                    // Videos Spotlight Row
                    if (state.video.isNotEmpty()) {
                        Text(
                            text = "Continue Watching & Videos",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.onSurface,
                        )
                        val featuredVideos = state.video.take(4)
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            featuredVideos.chunked(cols).forEach { rowVideos ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    rowVideos.forEach { video ->
                                        val idx = featuredVideos.indexOf(video).coerceAtLeast(0)
                                        Surface(
                                            onClick = { onPlayFrom(featuredVideos, idx) },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(14.dp),
                                            color = colors.surfaceContainerLow,
                                            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
                                        ) {
                                            Column {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(118.dp)
                                                        .background(colors.surfaceContainerHighest),
                                                ) {
                                                    DesktopArtwork(
                                                        uri = video.artworkUri,
                                                        title = video.title,
                                                        size = 240.dp,
                                                        modifier = Modifier.fillMaxSize(),
                                                        cornerRadius = 0.dp,
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .background(
                                                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                                                                ),
                                                            ),
                                                    )
                                                    video.width?.let { w ->
                                                        val res = if (w >= 3800) "4K" else if (w >= 1900) "1080p" else "HD"
                                                        Surface(
                                                            shape = RoundedCornerShape(6.dp),
                                                            color = Color(0xB809121F),
                                                            border = BorderStroke(1.dp, Color(0x4455CEFF)),
                                                            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                                                        ) {
                                                            Text(
                                                                res,
                                                                color = Color(0xFF9BE7FF),
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                            )
                                                        }
                                                    }
                                                    video.durationMillis?.let { dur ->
                                                        Surface(
                                                            shape = RoundedCornerShape(5.dp),
                                                            color = Color(0xCC000000),
                                                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                                                        ) {
                                                            Text(
                                                                formatDuration(dur),
                                                                color = Color.White,
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontFeatureSettings = "tnum"),
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                                Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = video.title,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                        color = colors.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = listOfNotNull(video.album, video.artist).joinToString(" · ").ifBlank { "Local video" },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    repeat(cols - rowVideos.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }

                    // Music Quick-Play Row
                    if (state.audio.isNotEmpty()) {
                        Text(
                            text = "Recently Added Music",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.onSurface,
                        )
                        val featuredAudio = state.audio.take(4)
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            featuredAudio.chunked(cols).forEach { rowAudio ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    rowAudio.forEach { track ->
                                        val idx = featuredAudio.indexOf(track).coerceAtLeast(0)
                                        Surface(
                                            onClick = { onPlayFrom(featuredAudio, idx) },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            color = colors.surfaceContainerLow,
                                            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                DesktopArtwork(track.artworkUri, track.title, 48.dp)
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        text = track.title,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                        color = colors.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = track.artist ?: "Unknown Artist",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    repeat(cols - rowAudio.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }

            // Jump Back In (Recent Tracks)
            if (state.history.isNotEmpty()) {
                Text(
                    text = "Jump Back In",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    state.history.take(4).forEach { item ->
                        val media = item.media
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    val recent = state.history.take(4).map { it.media }
                                    onPlayFrom(recent, recent.indexOf(media))
                                },
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                DesktopArtwork(media.artworkUri, media.title, 80.dp)
                                Text(
                                    text = media.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = media.artist ?: "Unknown Artist",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }


            // Offline Personalization Section
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Recommendations",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "Queue suggestions tailored to your library and listening history.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.personalizationEnabled,
                            onCheckedChange = onTogglePersonalization,
                        )
                    }

                    if (state.personalizationEnabled && state.recommendations.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.recommendations.take(3).forEach { rec ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(rec.media.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                        Text(
                                            "${rec.media.artist ?: "Unknown"} · ${rec.explanation}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.primary,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Button(onClick = { onPlay(rec.media) }, shape = RoundedCornerShape(6.dp)) {
                                            Text("Play", style = MaterialTheme.typography.labelSmall)
                                        }
                                        OutlinedButton(
                                            onClick = { onDismissRecommendation(rec.category.name, rec.media.id.value) },
                                            shape = RoundedCornerShape(6.dp),
                                        ) {
                                            Text("Dismiss", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Library Folders Status
            if (state.roots.isNotEmpty()) {
                Text("Configured Media Folders", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                state.roots.forEach { root ->
                    val scan = state.scanStates[root.id] ?: LibraryScanState.Idle
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(root.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                Text(
                                    "${root.mediaCount} indexed files · ${if (root.available) scanLabel(scan) else "Folder unavailable"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (scan is LibraryScanState.Scanning) {
                                    OutlinedButton(onClick = { onCancelScan(root.id) }) { Text("Cancel") }
                                } else {
                                    OutlinedButton(onClick = { onScan(root.id) }) { Text("Rescan") }
                                }
                                OutlinedButton(onClick = { onRemoveRoot(root.id) }) { Text("Remove") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopStatCard(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.3f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.primaryContainer.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = colors.primary, modifier = Modifier.size(18.dp))
            }
            Column {
                Text(text = value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

/**
 * Modern Persistent Playback Bar docked at the bottom of the window.
 * Clean 3-column layout:
 * - Left: Artwork, Title, Artist, Favorite heart toggle
 * - Center: Transport controls (Shuffle, Previous, Play/Pause circle, Next, Repeat), Seekbar with timestamps
 * - Right: Volume slider + mute, Speed pill, Equalizer toggle, Stats toggle, Queue toggle
 */
@Composable
internal fun DesktopPlaybackBarView(
    state: PlaybackState,
    queueState: PlaybackQueueState,
    onTogglePlayback: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit,
    onSeek: (Long) -> Unit,
    onSetVolume: (Float) -> Unit,
    onSetSpeed: (Float) -> Unit,
    maxVolume: Float = 1f,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onToggleEqualizer: () -> Unit,
    showEqualizer: Boolean,
    onToggleDiagnostics: () -> Unit,
    showDiagnostics: Boolean,
    onToggleQueue: () -> Unit,
    queueVisible: Boolean,
    onOpenMedia: () -> Unit,
    onToggleLyrics: (() -> Unit)? = null,
    showLyrics: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val media = state.media
    val isPlaying = state.status == PlaybackStatus.Playing

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surfaceContainer,
        tonalElevation = 4.dp,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f)),
    ) {
        if (media == null) {
            // Idle State: Clean bar with quick CTA
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Ready to play",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.onSurface,
                        )
                        Text(
                            text = "Select a track from your library or open a local file",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                Button(
                    onClick = onOpenMedia,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(36.dp),
                ) {
                    Icon(Icons.Outlined.FolderOpen, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Media", style = MaterialTheme.typography.labelSmall)
                }
            }
        } else {
            // Active Media Playback Bar (3 columns — responsive across narrow & wide desktop windows)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compactDock = maxWidth < 860.dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (compactDock) 12.dp else 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // LEFT: Artwork, Title, Artist, Favorite
                Row(
                    modifier = Modifier.weight(0.28f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DesktopArtwork(media.artworkUri, media.title, 48.dp)
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = media.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = media.artist ?: (if (media.kind == MediaKind.VIDEO) "Video" else "Unknown Artist"),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = { onToggleFavorite(media) },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = if (media.isFavorite) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (media.isFavorite) "Remove from favorites" else "Add to favorites",
                            tint = if (media.isFavorite) colors.primary else colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // CENTER: Transport & Seekbar
                Column(
                    modifier = Modifier.weight(0.40f).padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    // Transport controls
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onToggleShuffle,
                            enabled = queueState.items.size > 1,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (queueState.shuffleEnabled) colors.primary else colors.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        IconButton(
                            onClick = onPrevious,
                            enabled = queueState.items.isNotEmpty(),
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SkipPrevious,
                                contentDescription = "Previous",
                                tint = colors.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        // Glossy Apple Liquid Glass Play/Pause circular orb
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    androidx.compose.ui.graphics.Brush.verticalGradient(
                                        listOf(colors.primary.copy(alpha = 0.96f), colors.primary),
                                    ),
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                .clickable { onTogglePlayback() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .background(
                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                            listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                                        ),
                                    ),
                            )
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = colors.onPrimary,
                                modifier = Modifier.size(21.dp),
                            )
                        }

                        IconButton(
                            onClick = onNext,
                            enabled = queueState.items.isNotEmpty(),
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SkipNext,
                                contentDescription = "Next",
                                tint = colors.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        IconButton(
                            onClick = onCycleRepeat,
                            enabled = queueState.items.isNotEmpty(),
                            modifier = Modifier.size(28.dp),
                        ) {
                            val repeatIcon = if (queueState.repeatMode == QueueRepeatMode.ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat
                            val repeatTint = if (queueState.repeatMode != QueueRepeatMode.OFF) colors.primary else colors.onSurfaceVariant
                            Icon(
                                imageVector = repeatIcon,
                                contentDescription = "Repeat",
                                tint = repeatTint,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    // Seekbar with timestamps (holds local scrub & pending target so engine polls never snap it back)
                    val durationMs = (state.durationMillis ?: 1L).coerceAtLeast(1L)
                    var scrubPos by remember(media.id) { mutableStateOf<Float?>(null) }
                    var pendingSeekMs by remember(media.id) { mutableStateOf<Long?>(null) }
                    androidx.compose.runtime.LaunchedEffect(state.positionMillis, state.isSeeking, pendingSeekMs) {
                        val pending = pendingSeekMs ?: return@LaunchedEffect
                        if (!state.isSeeking && kotlin.math.abs(state.positionMillis - pending) <= 1_000L) {
                            pendingSeekMs = null
                        }
                    }
                    androidx.compose.runtime.LaunchedEffect(pendingSeekMs) {
                        if (pendingSeekMs != null) {
                            kotlinx.coroutines.delay(1_200L)
                            pendingSeekMs = null
                        }
                    }
                    val shownPositionMs = (scrubPos?.toLong() ?: pendingSeekMs ?: state.positionMillis)
                        .coerceIn(0L, durationMs)
                    Row(
                        modifier = Modifier.fillMaxWidth().height(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = formatDuration(shownPositionMs),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontFeatureSettings = "tnum"),
                            color = colors.onSurfaceVariant,
                        )

                        DesktopBarSeekbar(
                            positionMillis = shownPositionMs,
                            durationMillis = durationMs,
                            enabled = state.isSeekable && state.durationMillis != null,
                            onScrubChange = { scrubPos = it.toFloat() },
                            onScrubCommit = { target ->
                                scrubPos = null
                                pendingSeekMs = target
                                onSeek(target)
                            },
                            modifier = Modifier.weight(1f),
                        )

                        if (media.kind == MediaKind.STREAM && state.durationMillis == null) {
                            Surface(
                                color = colors.errorContainer,
                                shape = RoundedCornerShape(4.dp),
                            ) {
                                Text(
                                    text = "LIVE",
                                    color = colors.onErrorContainer,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                )
                            }
                        } else {
                            Text(
                                text = formatDuration(state.durationMillis ?: 0L),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontFeatureSettings = "tnum"),
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }

                // RIGHT: Volume, Speed, EQ, Stats, Queue
                Row(
                    modifier = Modifier.weight(0.32f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                ) {
                    val isMuted = state.volume == 0f
                    IconButton(
                        onClick = { onSetVolume(if (isMuted) 1f else 0f) },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Outlined.VolumeMute else Icons.AutoMirrored.Outlined.VolumeUp,
                            contentDescription = if (isMuted) "Unmute" else "Mute",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    // Sleek slim cinema volume bar matching the desktop player (turns warm amber above 100% boost)
                    val boosted = state.volume > 1f
                    val volumeTint = if (boosted) Color(0xFFF59E0B) else colors.primary
                    DesktopBarVolumeSlider(
                        volume = state.volume,
                        maxVolume = maxVolume,
                        activeColor = volumeTint,
                        trackColor = colors.onSurfaceVariant.copy(alpha = 0.24f),
                        onVolumeChange = onSetVolume,
                        modifier = Modifier.width(if (compactDock) 56.dp else 84.dp)
                            .semantics { stateDescription = "Volume ${(state.volume * 100).roundToInt()} percent" },
                    )
                    if (!compactDock) {
                        Text(
                            text = "${(state.volume * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                            color = if (boosted) Color(0xFFF59E0B) else colors.onSurfaceVariant,
                            modifier = Modifier.width(36.dp),
                            textAlign = TextAlign.End,
                        )
                    }

                    Spacer(Modifier.width(if (compactDock) 4.dp else 8.dp))

                    // Frosted glass Speed pill (highlights cleanly when speed != 1.0x)
                    val speeds = dev.vimivo.playback.PlaybackSpeeds.PRESETS
                    val customSpeed = kotlin.math.abs(state.speed - 1.0f) > 0.01f
                    Surface(
                        onClick = {
                            val nextIdx = (speeds.indexOfFirst { kotlin.math.abs(it - state.speed) < 0.05f } + 1) % speeds.size
                            onSetSpeed(speeds[nextIdx])
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (customSpeed) colors.primaryContainer else colors.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (customSpeed) colors.primary.copy(alpha = 0.65f) else colors.outline.copy(alpha = 0.45f),
                        ),
                        modifier = Modifier.padding(horizontal = 2.dp),
                    ) {
                        Text(
                            text = "${state.speed}×",
                            color = if (customSpeed) colors.primary else colors.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }

                    // Equalizer toggle
                    if (!compactDock) {
                        IconButton(
                            onClick = onToggleEqualizer,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "Equalizer",
                                tint = if (showEqualizer) colors.primary else colors.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        // Stats toggle
                        IconButton(
                            onClick = onToggleDiagnostics,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Assessment,
                                contentDescription = "Diagnostics",
                                tint = if (showDiagnostics) colors.primary else colors.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    // Lyrics button
                    if (onToggleLyrics != null && state.media?.kind == MediaKind.AUDIO) {
                        IconButton(
                            onClick = onToggleLyrics,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MusicNote,
                                contentDescription = if (showLyrics) "Hide lyrics" else "Show lyrics",
                                tint = if (showLyrics) colors.primary else colors.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    // Queue button
                    IconButton(
                        onClick = onToggleQueue,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.QueueMusic,
                            contentDescription = "Queue",
                            tint = if (queueVisible) colors.primary else colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            }
        }
    }
}

/**
 * Universal empty state card for destinations.
 */
@Composable
internal fun DesktopEmptyState(
    destination: DesktopDestination,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth().padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                destination.icon,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
            Text(destination.emptyTitle, style = MaterialTheme.typography.titleMedium)
            Text(
                destination.emptyDetail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatDuration(milliseconds: Long): String {
    val totalSeconds = milliseconds.coerceAtLeast(0) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes >= 60) {
        val hours = minutes / 60
        val remMinutes = minutes % 60
        "%d:%02d:%02d".format(hours, remMinutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

private fun scanLabel(scan: LibraryScanState): String = when (scan) {
    LibraryScanState.Idle -> "Idle"
    is LibraryScanState.Scanning -> "Scanning · ${scan.discovered} discovered"
    is LibraryScanState.Completed -> "Indexed ${scan.result.indexed} files"
    is LibraryScanState.Failed -> "Failed: ${scan.message}"
}


/**
 * Sleek thin interactive Aurora seekbar for the Desktop library playback bar:
 * never clips vertically, shows hover/drag thumb glow, and commits cleanly without snap-back.
 */
@Composable
private fun DesktopBarSeekbar(
    positionMillis: Long,
    durationMillis: Long,
    enabled: Boolean,
    onScrubChange: (Long) -> Unit,
    onScrubCommit: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }
    var widthPx by remember { mutableStateOf(1f) }
    val latestEnabled by rememberUpdatedState(enabled)
    val latestDuration by rememberUpdatedState(durationMillis.coerceAtLeast(1L))
    val latestWidth by rememberUpdatedState(widthPx)
    val latestOnChange by rememberUpdatedState(onScrubChange)
    val latestOnCommit by rememberUpdatedState(onScrubCommit)

    fun millisAt(x: Float): Long {
        val inset = 6f
        val track = (latestWidth - 2f * inset).coerceAtLeast(1f)
        val frac = ((x - inset) / track).coerceIn(0f, 1f)
        return (frac.toDouble() * latestDuration).toLong()
    }

    Canvas(
        modifier = modifier
            .height(24.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .hoverable(interaction)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!latestEnabled) return@awaitEachGesture
                    down.consume()
                    dragging = true
                    var lastTarget = millisAt(down.position.x)
                    latestOnChange(lastTarget)
                    try {
                        var tracking = true
                        while (tracking) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) {
                                tracking = false
                            } else {
                                lastTarget = millisAt(change.position.x)
                                change.consume()
                                if (!change.pressed) {
                                    dragging = false
                                    latestOnCommit(lastTarget)
                                    tracking = false
                                } else {
                                    latestOnChange(lastTarget)
                                }
                            }
                        }
                    } finally {
                        if (dragging) {
                            dragging = false
                            latestOnCommit(lastTarget)
                        }
                    }
                }
            },
    ) {
        val thumbRadius = 6.dp.toPx()
        val trackH = if (hovered || dragging) 5.dp.toPx() else 3.dp.toPx()
        val top = (size.height - trackH) / 2f
        val start = thumbRadius
        val trackW = (size.width - 2f * thumbRadius).coerceAtLeast(1f)
        val radius = CornerRadius(trackH / 2f)
        val fraction = (positionMillis.toFloat() / durationMillis.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
        val playedX = start + trackW * fraction

        drawRoundRect(
            color = colors.onSurface.copy(alpha = 0.16f),
            topLeft = Offset(start, top),
            size = Size(trackW, trackH),
            cornerRadius = radius,
        )
        if (playedX > start) {
            drawRoundRect(
                color = colors.primary,
                topLeft = Offset(start, top),
                size = Size(playedX - start, trackH),
                cornerRadius = radius,
            )
        }
        if (enabled && (hovered || dragging)) {
            drawCircle(colors.primary.copy(alpha = 0.25f), thumbRadius * 1.7f, Offset(playedX, size.height / 2f))
            drawCircle(colors.primary, thumbRadius, Offset(playedX, size.height / 2f))
        }
    }
}

/** Slim cinema-matched volume slider for the desktop library dock (replaces chunky Material3 Slider). */
@Composable
private fun DesktopBarVolumeSlider(
    volume: Float,
    maxVolume: Float,
    activeColor: Color,
    trackColor: Color,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }
    var widthPx by remember { mutableStateOf(1f) }
    val latestMax by rememberUpdatedState(maxVolume.coerceAtLeast(0.1f))
    val latestOnChange by rememberUpdatedState(onVolumeChange)

    fun volumeAt(x: Float): Float {
        val inset = 6f
        val usable = (widthPx - inset * 2f).coerceAtLeast(1f)
        val frac = ((x - inset) / usable).coerceIn(0f, 1f)
        return (frac * latestMax).coerceIn(0f, latestMax)
    }

    Canvas(
        modifier
            .height(22.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Hand)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    dragging = true
                    latestOnChange(volumeAt(down.position.x))
                    try {
                        var tracking = true
                        while (tracking) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) {
                                tracking = false
                            } else {
                                change.consume()
                                latestOnChange(volumeAt(change.position.x))
                                if (!change.pressed) tracking = false
                            }
                        }
                    } finally {
                        dragging = false
                    }
                }
            },
    ) {
        val thumbR = if (hovered || dragging) 5.5.dp.toPx() else 4.5.dp.toPx()
        val trackH = if (hovered || dragging) 4.5.dp.toPx() else 3.5.dp.toPx()
        val start = 6.dp.toPx()
        val trackW = (size.width - start * 2f).coerceAtLeast(1f)
        val top = (size.height - trackH) / 2f
        val radius = CornerRadius(trackH / 2f)
        val frac = (volume / maxVolume.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val filledX = start + trackW * frac

        drawRoundRect(trackColor, Offset(start, top), Size(trackW, trackH), radius)
        if (filledX > start) {
            drawRoundRect(activeColor, Offset(start, top), Size(filledX - start, trackH), radius)
        }
        drawCircle(Color.Black.copy(alpha = 0.25f), thumbR + 1f, Offset(filledX, size.height / 2f + 1f))
        drawCircle(Color.White, thumbR, Offset(filledX, size.height / 2f))
    }
}
