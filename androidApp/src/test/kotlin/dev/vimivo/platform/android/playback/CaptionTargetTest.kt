package dev.vimivo.platform.android.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CaptionTargetTest {
    private val cues = longArrayOf(1000, 3000, 3000, 5000)

    @Test
    fun skipsCurrentAndDuplicateLines() {
        assertEquals(1000L, captionTarget(cues, 3200, 0, false))
        assertEquals(5000L, captionTarget(cues, 3000, 0, true))
    }

    @Test
    fun appliesDelayAndStopsAtEdges() {
        assertEquals(3400L, captionTarget(cues, 3000, 400, true))
        assertEquals(800L, captionTarget(cues, 2800, -200, false))
        assertNull(captionTarget(cues, 0, 0, false))
        assertNull(captionTarget(cues, 5000, 0, true))
        assertNull(captionTarget(longArrayOf(), 0, 0, true))
    }
}
