package dev.vimivo.platform.android.playback

import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow

/** The playback thread publishes one scalar, never a buffer. No work when Now Playing is hidden. */
internal class PcmMeter {
    private val readers = AtomicInteger()
    @Volatile private var peak = 0f
    @Volatile private var timestamp = 0L

    val levels = flow {
        readers.incrementAndGet()
        try {
            while (true) {
                val age = System.nanoTime() - timestamp
                emit(if (age in 0..STALE_NANOS) peak else 0f)
                delay(INTERVAL_MS)
            }
        } finally {
            readers.decrementAndGet()
        }
    }

    fun sample(buffer: ByteBuffer, float: Boolean) {
        if (readers.get() == 0) return
        peak = measurePeak(buffer, float)
        timestamp = System.nanoTime()
    }

    private companion object {
        const val INTERVAL_MS = 80L
        const val STALE_NANOS = 300_000_000L
    }
}

private const val PCM_SCALE = 32_768f
private const val MAX_PAIRS = 128

/** Sample adjacent pairs so a stereo source with a silent left channel still registers. */
internal fun measurePeak(buffer: ByteBuffer, float: Boolean): Float {
    val bytes = if (float) Float.SIZE_BYTES else Short.SIZE_BYTES
    val count = buffer.remaining() / bytes
    val stride = ((count + MAX_PAIRS - 1) / MAX_PAIRS).coerceAtLeast(2)
    var peak = 0f
    for (i in 0 until count step stride) {
        for (index in i until minOf(count, i + 2)) {
            val offset = buffer.position() + index * bytes
            val sample = if (float) buffer.getFloat(offset) else buffer.getShort(offset) / PCM_SCALE
            if (sample.isFinite()) peak = maxOf(peak, abs(sample))
        }
    }
    return peak.coerceAtMost(1f)
}
