package dev.vimivo.desktop.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vimivo.desktop.DesktopArtwork
import dev.vimivo.desktop.playback.DesktopPlayerCommand
import dev.vimivo.desktop.player.PlayerIntent
import dev.vimivo.desktop.player.PlayerState
import dev.vimivo.playback.PlaybackStatus

@Composable
internal fun DesktopMiniPlayerView(
    state: PlayerState,
    onIntent: (PlayerIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val media = state.playback.media
    val playing = state.playback.status == PlaybackStatus.Playing

    Surface(
        modifier = modifier.fillMaxWidth().height(110.dp),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        color = Color(0xF0111826),
        contentColor = Color.White,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            androidx.compose.ui.graphics.Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.06f)),
            ),
        ),
        shadowElevation = 12.dp,
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.06f), Color.Transparent),
                    ),
                )
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            // Seek bar across the top of mini player
            VimivoTimeline(
                playback = state.playback,
                label = "Mini Player Timeline",
                bookmarks = emptyList(),
                onAbChange = {},
                modifier = Modifier.fillMaxWidth().height(16.dp),
            )

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Artwork
                DesktopArtwork(
                    uri = media?.artworkUri,
                    title = media?.title ?: "Vimivo",
                    size = 48.dp,
                )

                Spacer(Modifier.width(12.dp))

                // Title and Artist
                Column(Modifier.weight(1f)) {
                    Text(
                        media?.title ?: "No media playing",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        media?.artist ?: "Vimivo Player",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = Color(0xFFA7B8CE),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(8.dp))

                // Transport Controls
                IconButton(onClick = { onIntent(PlayerIntent.Previous) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Outlined.SkipPrevious, "Previous track", tint = Color.White, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(4.dp))
                Surface(
                    onClick = { onIntent(PlayerIntent.TogglePlayback) },
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = Color(0xFF38BDF8),
                    contentColor = Color(0xFF04131D),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(
                        Modifier.fillMaxSize().background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.30f), Color.Transparent),
                            ),
                        ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            if (playing) "Pause" else "Play",
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = { onIntent(PlayerIntent.Next) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Outlined.SkipNext, "Next track", tint = Color.White, modifier = Modifier.size(19.dp))
                }

                Spacer(Modifier.width(4.dp))

                // Expand back to standard window
                IconButton(
                    onClick = { onIntent(PlayerIntent.ToggleMiniPlayer) },
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(Icons.Outlined.OpenInFull, "Restore full player", tint = Color(0xFFA7B8CE), modifier = Modifier.size(17.dp))
                }

                // Close
                IconButton(
                    onClick = { onIntent(PlayerIntent.ClosePlayer) },
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(Icons.Outlined.Close, "Close player", tint = Color(0xFFA7B8CE), modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
internal fun DesktopPipOverlay(state: PlayerState, onIntent: (PlayerIntent) -> Unit) {
    val playing = state.playback.status == PlaybackStatus.Playing
    Surface(color = Color(0xFF171C24), contentColor = Color.White) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            VimivoTimeline(
                playback = state.playback,
                label = "Picture-in-Picture timeline",
                modifier = Modifier.fillMaxWidth(),
                alwaysShowThumb = true,
            )
            Box(Modifier.fillMaxWidth()) {
                Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                    PlayerIconButton(Icons.Outlined.SkipPrevious, "Previous") { onIntent(PlayerIntent.Previous) }
                    PlayerIconButton(
                        if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        if (playing) "Pause" else "Play",
                        emphasized = true,
                    ) { onIntent(PlayerIntent.TogglePlayback) }
                    PlayerIconButton(Icons.Outlined.SkipNext, "Next") { onIntent(PlayerIntent.Next) }
                }
                PlayerIconButton(
                    Icons.Outlined.OpenInFull,
                    "Exit Picture-in-Picture",
                    modifier = Modifier.align(Alignment.CenterEnd),
                ) { onIntent(PlayerIntent.TogglePipMode) }
            }
        }
    }
}
