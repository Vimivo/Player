package dev.vimivo.platform.android.playback

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class PcmMeterTest {
    @Test
    fun readsRightChannelWithoutMovingThePlaybackCursor() {
        val pcm = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        pcm.putShort(Short.MIN_VALUE).putShort(0).putShort(-16384).putShort(0)
        pcm.position(2)
        assertEquals(0.5f, measurePeak(pcm, false), 0f)
        assertEquals(2, pcm.position())
    }

    @Test
    fun clampsFloatPeaksAndRejectsInvalidValues() {
        val pcm = ByteBuffer.allocate(12)
        pcm.putFloat(Float.NaN).putFloat(0f).putFloat(-1.4f).flip()
        assertEquals(1f, measurePeak(pcm, true), 0f)
        pcm.limit(8)
        assertEquals(0f, measurePeak(pcm, true), 0f)
    }
}
