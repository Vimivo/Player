package dev.vimivo.desktop.player.ui

import dev.vimivo.desktop.playback.DesktopPlayerCommand
import dev.vimivo.desktop.playback.DesktopPlayerCommandExecutor
import dev.vimivo.desktop.playback.MpvPlayerEngine
import dev.vimivo.desktop.playback.MpvSubtitleFiles
import dev.vimivo.desktop.player.PlayerIntent
import dev.vimivo.desktop.player.PlayerPanel
import dev.vimivo.desktop.player.PlayerState
import dev.vimivo.playback.PlaybackSpeeds
import dev.vimivo.playback.PlaybackStatus
import dev.vimivo.playback.VideoAspectRatio
import java.awt.Component
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import javax.swing.JCheckBoxMenuItem
import javax.swing.JMenu
import javax.swing.JMenuItem
import javax.swing.JPopupMenu
import javax.swing.JRadioButtonMenuItem
import kotlin.math.abs

/**
 * VLC-inspired native right-click context menu over the video canvas.
 * Works identically across macOS, Windows, and Linux directly over the heavyweight libmpv surface.
 */
@Suppress("LongMethod", "LongParameterList", "CyclomaticComplexMethod")
internal fun showDesktopVideoContextMenu(
    invoker: Component,
    x: Int,
    y: Int,
    state: PlayerState,
    engine: MpvPlayerEngine,
    commands: DesktopPlayerCommandExecutor,
    onIntent: (PlayerIntent) -> Unit,
) {
    val playback = state.playback
    val hasMedia = playback.media != null
    val menu = JPopupMenu()

    fun addItem(label: String, enabled: Boolean = true, action: () -> Unit) {
        menu.add(JMenuItem(label).apply {
            isEnabled = enabled
            addActionListener { action() }
        })
    }

    // Core transport
    addItem(if (playback.status == PlaybackStatus.Playing) "Pause" else "Play", enabled = hasMedia) {
        onIntent(PlayerIntent.TogglePlayback)
    }
    addItem("Stop", enabled = hasMedia) { onIntent(PlayerIntent.Stop) }
    addItem("Previous", enabled = state.queue.items.size > 1) { onIntent(PlayerIntent.Previous) }
    addItem("Next", enabled = state.queue.items.size > 1) { onIntent(PlayerIntent.Next) }
    addItem("Jump to Time…", enabled = hasMedia) { onIntent(PlayerIntent.ToggleJumpToTime) }
    menu.addSeparator()

    // Playback Speed submenu
    val speedMenu = JMenu("Playback Speed").apply { isEnabled = hasMedia }
    PlaybackSpeeds.PRESETS.forEach { preset ->
        speedMenu.add(
            JRadioButtonMenuItem("${preset}×", abs(playback.speed - preset) < SPEED_EPSILON).apply {
                addActionListener { onIntent(PlayerIntent.SetSpeed(preset)) }
            },
        )
    }
    menu.add(speedMenu)

    // Chapters submenu (shown when chapters exist, VLC-style)
    if (playback.chapters.isNotEmpty()) {
        val chaptersMenu = JMenu("Chapters")
        chaptersMenu.add(JMenuItem("Previous Chapter").apply {
            addActionListener { commands.perform("Previous chapter") { engine.previousChapter() } }
        })
        chaptersMenu.add(JMenuItem("Next Chapter").apply {
            addActionListener { commands.perform("Next chapter") { engine.nextChapter() } }
        })
        chaptersMenu.addSeparator()
        val currentIndex = playback.chapters.indexOfLast { it.startPositionMillis <= playback.positionMillis }
        playback.chapters.forEachIndexed { index, chapter ->
            val time = playerClock(chapter.startPositionMillis)
            val title = chapter.title.ifBlank { "Chapter ${index + 1}" }
            chaptersMenu.add(
                JRadioButtonMenuItem("$title  ($time)", index == currentIndex).apply {
                    addActionListener {
                        commands.perform(title) { engine.selectChapter(index) }
                    }
                },
            )
        }
        menu.add(chaptersMenu)
    }

    // Audio submenu
    val audioMenu = JMenu("Audio").apply { isEnabled = hasMedia }
    if (playback.audioTracks.isEmpty()) {
        audioMenu.add(JMenuItem("Default Audio Track").apply { isEnabled = false })
    } else {
        playback.audioTracks.forEach { track ->
            audioMenu.add(
                JRadioButtonMenuItem(track.label, track.isSelected).apply {
                    addActionListener { commands.perform("Audio track") { engine.selectAudioTrack(track.id) } }
                },
            )
        }
    }
    audioMenu.addSeparator()
    audioMenu.add(JCheckBoxMenuItem("Mute", playback.volume <= 0f).apply {
        addActionListener { commands.execute(DesktopPlayerCommand.TOGGLE_MUTE) }
    })
    audioMenu.add(JMenuItem("Audio & Equalizer…").apply {
        addActionListener { onIntent(PlayerIntent.ShowPanel(PlayerPanel.AUDIO)) }
    })
    menu.add(audioMenu)

    // Subtitles submenu
    val subtitleMenu = JMenu("Subtitles").apply { isEnabled = hasMedia }
    val anySubtitleSelected = playback.subtitleTracks.any { it.isSelected }
    subtitleMenu.add(
        JRadioButtonMenuItem("Off", !anySubtitleSelected).apply {
            addActionListener { commands.perform("Subtitles off") { engine.selectSubtitleTrack(null) } }
        },
    )
    playback.subtitleTracks.forEach { track ->
        subtitleMenu.add(
            JRadioButtonMenuItem(track.label, track.isSelected).apply {
                addActionListener { commands.perform("Subtitle track") { engine.selectSubtitleTrack(track.id) } }
            },
        )
    }
    subtitleMenu.addSeparator()
    subtitleMenu.add(JMenuItem("Load Subtitle File…").apply {
        addActionListener {
            chooseExternalSubtitleFile()?.let(MpvSubtitleFiles::forFile)?.let { subtitle ->
                commands.perform("Load subtitle") { engine.addExternalSubtitle(subtitle) }
            }
        }
    })
    subtitleMenu.add(JMenuItem("Subtitle Settings…").apply {
        addActionListener { onIntent(PlayerIntent.ShowPanel(PlayerPanel.SUBTITLES)) }
    })
    menu.add(subtitleMenu)

    // Video submenu
    val videoMenu = JMenu("Video").apply { isEnabled = hasMedia }
    val aspectMenu = JMenu("Aspect Ratio")
    VideoAspectRatio.entries.forEach { ratio ->
        aspectMenu.add(
            JRadioButtonMenuItem(ratio.label, playback.videoAdjustments.aspectRatio == ratio).apply {
                addActionListener {
                    commands.perform("${ratio.label} aspect") {
                        engine.applyVideoAdjustments(playback.videoAdjustments.copy(aspectRatio = ratio))
                    }
                }
            },
        )
    }
    videoMenu.add(aspectMenu)
    videoMenu.add(JMenuItem("Rotate 90°").apply {
        addActionListener { onIntent(PlayerIntent.RotateVideo) }
    })
    videoMenu.add(JCheckBoxMenuItem("Deinterlace", playback.deinterlace).apply {
        addActionListener { commands.execute(DesktopPlayerCommand.TOGGLE_DEINTERLACE) }
    })
    videoMenu.addSeparator()
    videoMenu.add(JMenuItem("Take Snapshot").apply {
        addActionListener { commands.execute(DesktopPlayerCommand.SNAPSHOT) }
    })
    videoMenu.add(JMenuItem("Picture & Effects…").apply {
        addActionListener { onIntent(PlayerIntent.ShowPanel(PlayerPanel.VIDEO)) }
    })
    menu.add(videoMenu)

    menu.addSeparator()
    addItem("A-B Loop", enabled = hasMedia) { commands.execute(DesktopPlayerCommand.AB_LOOP) }
    menu.add(JCheckBoxMenuItem("Playlist / Up Next", state.panel == PlayerPanel.PLAYLIST).apply {
        addActionListener {
            onIntent(PlayerIntent.ShowPanel(if (state.panel == PlayerPanel.PLAYLIST) null else PlayerPanel.PLAYLIST))
        }
    })
    menu.add(JCheckBoxMenuItem("Always on Top", state.alwaysOnTop).apply {
        addActionListener { onIntent(PlayerIntent.ToggleAlwaysOnTop) }
    })
    addItem(if (state.fullscreen) "Exit Full Screen" else "Enter Full Screen") {
        onIntent(PlayerIntent.SetFullscreen(!state.fullscreen))
    }
    menu.addSeparator()
    addItem("Media Information…", enabled = hasMedia) { commands.execute(DesktopPlayerCommand.MEDIA_INFO) }
    menu.add(JCheckBoxMenuItem("Stats for Nerds", state.statsHudVisible).apply {
        addActionListener { onIntent(PlayerIntent.ToggleStatsHud) }
    })

    menu.show(invoker, x, y)
}

internal fun chooseExternalSubtitleFile(): File? {
    val dialog = FileDialog(null as Frame?, "Load Subtitle File", FileDialog.LOAD)
    dialog.isVisible = true
    val file = dialog.file ?: return null
    return File(dialog.directory, file)
}

private const val SPEED_EPSILON = 0.01f
