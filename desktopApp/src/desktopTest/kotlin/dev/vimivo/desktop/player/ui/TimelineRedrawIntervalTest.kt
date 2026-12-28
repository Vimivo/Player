package dev.vimivo.desktop.player.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TimelineRedrawIntervalTest {
    @Test
    fun releaseNeverStartsAPreviewAndDragThresholdScalesWithDisplay() {
        assertEquals(false, startsTimelineDrag(false, 100f, 1f))
        assertEquals(false, startsTimelineDrag(true, 5f, 2f))
        assertEquals(true, startsTimelineDrag(true, -6f, 2f))
        assertEquals(true, startsTimelineDrag(true, 3f, 1f))
    }

    @Test
    fun limitsPassiveAudioRedrawsWithoutSlowingPointerInteraction() {
        assertEquals(125L, timelineRedrawInterval(30_000L, 800f, 1f, minimumMillis = PASSIVE_AUDIO_REDRAW_MILLIS))
        assertEquals(100L, timelineRedrawInterval(30_000L, 800f, 1f, minimumMillis = PASSIVE_VIDEO_REDRAW_MILLIS))
        assertEquals(38L, timelineRedrawInterval(30_000L, 800f, 1f))
    }

    @Test
    fun redrawsAsThePlayheadMovesAcrossTheTrack() {
        assertEquals(100L, timelineRedrawInterval(40_000L, 400f, 1f))
        assertEquals(50L, timelineRedrawInterval(40_000L, 400f, 2f))
    }

    @Test
    fun boundsTheRateAndSkipsUnmeasuredOrLiveTimelines() {
        assertEquals(34L, timelineRedrawInterval(1_000L, 400f, 1f))
        assertEquals(250L, timelineRedrawInterval(10_000_000L, 400f, 1f))
        assertNull(timelineRedrawInterval(null, 400f, 1f))
        assertNull(timelineRedrawInterval(40_000L, 1f, 1f))
    }
}
