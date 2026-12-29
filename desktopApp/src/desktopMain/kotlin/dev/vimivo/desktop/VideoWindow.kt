package dev.vimivo.desktop

import dev.vimivo.playback.TrackInfo
import java.awt.Dimension
import java.awt.Rectangle
import java.awt.Toolkit
import java.awt.Window
import kotlin.math.roundToInt

internal val videoMinimum get() = Dimension(520, 320)

internal fun Window.workArea(): Rectangle {
    val screen = graphicsConfiguration
    val inset = Toolkit.getDefaultToolkit().getScreenInsets(screen)
    return Rectangle(screen.bounds).apply {
        x += inset.left
        y += inset.top
        width = (width - inset.left - inset.right).coerceAtLeast(1)
        height = (height - inset.top - inset.bottom).coerceAtLeast(1)
    }
}

internal fun fittedVideoBounds(area: Rectangle, source: Dimension, chrome: Dimension): Rectangle {
    val maxWidth = (area.width - chrome.width).coerceAtLeast(1)
    val maxHeight = (area.height - chrome.height).coerceAtLeast(1)
    val scale = minOf(1.0, maxWidth.toDouble() / source.width, maxHeight.toDouble() / source.height)
    val width = ((source.width * scale).roundToInt() + chrome.width).coerceAtLeast(videoMinimum.width).coerceAtMost(area.width)
    val height = ((source.height * scale).roundToInt() + chrome.height).coerceAtLeast(videoMinimum.height).coerceAtMost(area.height)
    return Rectangle(area.x + (area.width - width) / 2, area.y + (area.height - height) / 2, width, height)
}

internal fun Window.fitVideo(track: TrackInfo, canvas: java.awt.Canvas) {
    val width = track.width?.takeIf { it > 0 } ?: return
    val height = track.height?.takeIf { it > 0 } ?: return
    val scale = graphicsConfiguration.defaultTransform
    val source = Dimension((width / scale.scaleX).roundToInt().coerceAtLeast(1), (height / scale.scaleY).roundToInt().coerceAtLeast(1))
    val menu = (this as? javax.swing.JFrame)?.jMenuBar?.height ?: 0
    val title = insets.top + insets.bottom + menu
    val dock = (this.height - canvas.height - title).takeIf { it in 0..150 } ?: 87
    val chrome = Dimension(insets.left + insets.right, title + dock)
    bounds = fittedVideoBounds(workArea(), source, chrome)
}
