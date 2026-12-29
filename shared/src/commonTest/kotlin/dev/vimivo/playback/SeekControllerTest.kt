package dev.vimivo.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SeekControllerTest {
    private val seeks = mutableListOf<Pair<Long, Boolean>>()
    private val controller = SeekController({ position, exact -> seeks += position to exact }).apply {
        onEngineReport(0, DURATION, isSeekable = true, isSeeking = false, nowMillis = 0)
    }

    @Test
    fun aClickIssuesExactlyOneExactSeekAndHoldsTheTarget() {
        controller.seekTo(25_000, nowMillis = 10)
        assertEquals(listOf(25_000L to true), seeks)
        assertEquals(25_000L, controller.current.overrideMillis)
    }

    @Test
    fun reportsFromBeforeTheSeekLandedNeverPullTheThumbBack() {
        controller.seekTo(90_000, nowMillis = 0)
        // The poll sampled the old position, or the engine is still seeking near the old one.
        assertFalse(controller.onEngineReport(3_000, DURATION, true, isSeeking = false, nowMillis = 100))
        assertFalse(controller.onEngineReport(3_200, DURATION, true, isSeeking = true, nowMillis = 200))
        assertFalse(controller.onEngineReport(90_000, DURATION, true, isSeeking = true, nowMillis = 300))
        assertEquals(90_000L, controller.current.overrideMillis)

        assertTrue(controller.onEngineReport(90_010, DURATION, true, isSeeking = false, nowMillis = 400))
        assertNull(controller.current.overrideMillis)
    }

    @Test
    fun aClampedSeekStopsHoldingAfterTheTimeout() {
        controller.seekTo(DURATION, nowMillis = 0)
        assertFalse(controller.onEngineReport(95_000, DURATION, true, false, nowMillis = 1_000))
        val timeout = SeekController.CONFIRM_TIMEOUT_MILLIS
        assertTrue(controller.onEngineReport(95_000, DURATION, true, false, nowMillis = timeout))
    }

    @Test
    fun movesUpdateOnlyTheThumbAndReleaseSeeksOnceAtItsOwnCoordinate() {
        controller.beginScrub(20_000)
        for (step in 1..50) controller.moveScrub(20_000L + step * 1_000)
        assertTrue(seeks.isEmpty())
        assertEquals(70_000L, controller.current.scrubMillis)
        controller.finishScrub(71_000, 600)
        controller.finishScrub(72_000, 601)
        assertEquals(listOf(71_000L to true), seeks)
        assertEquals(71_000L, controller.current.pendingMillis)
        assertNull(controller.current.scrubMillis)
    }

    @Test
    fun rapidClicksEndAtTheLastTarget() {
        listOf(10_000L, 50_000L, 90_000L, 30_000L, 60_000L).forEachIndexed { i, t -> controller.seekTo(t, i * 20L) }
        assertEquals(5, seeks.size)
        assertTrue(seeks.all { it.second })
        assertFalse(controller.onEngineReport(30_000, DURATION, true, false, nowMillis = 150))
        assertTrue(controller.onEngineReport(60_000, DURATION, true, false, nowMillis = 200))
    }

    @Test
    fun relativeSeeksStartFromThePendingTarget() {
        repeat(5) { controller.seekBy(5_000, shownMillis = 1_000, nowMillis = it.toLong()) }
        assertEquals(26_000L, seeks.last().first)
        controller.seekBy(-60_000, shownMillis = 1_000, nowMillis = 10)
        assertEquals(0L, seeks.last().first)
    }

    @Test
    fun unknownDurationOrUnseekableSourcesIgnoreSeeks() {
        controller.onEngineReport(0, null, true, false, 0)
        controller.seekTo(1_000, 0)
        controller.onEngineReport(0, DURATION, isSeekable = false, isSeeking = false, nowMillis = 0)
        controller.beginScrub(1_000)
        assertTrue(seeks.isEmpty())
        assertFalse(controller.canSeek)
    }

    @Test
    fun anImmediateEngineConfirmationClearsTheTarget() {
        lateinit var synchronouslyReporting: SeekController
        synchronouslyReporting = SeekController({ position, _ ->
            synchronouslyReporting.onEngineReport(position, DURATION, true, false, 1)
        })
        synchronouslyReporting.onEngineReport(0, DURATION, true, false, 0)
        synchronouslyReporting.seekTo(12_000, nowMillis = 0)
        assertNull(synchronouslyReporting.current.pendingMillis)
        assertEquals(1L, synchronouslyReporting.current.seeksIssued)
    }

    @Test
    fun resetAndUnseekableReportsClearOldInputState() {
        assertTrue(controller.current.canSeek)
        controller.beginScrub(4_000)
        controller.onEngineReport(0, null, false, false, 1)
        assertFalse(controller.current.canSeek)
        assertNull(controller.current.overrideMillis)
        controller.cancelScrub()
        assertTrue(seeks.isEmpty())

        controller.onEngineReport(0, DURATION, true, false, 3)
        controller.reset()
        controller.seekTo(10_000, 4)
        assertFalse(controller.current.canSeek)
        assertTrue(seeks.isEmpty())
    }

    @Test
    fun cancelOrChangeOfMediaNeverCommitsTheDrag() {
        controller.beginScrub(40_000)
        controller.cancelScrub()
        assertNull(controller.current.overrideMillis)
        controller.beginScrub(50_000)
        controller.reset()
        controller.onEngineReport(0, DURATION, true, false, 10)
        controller.moveScrub(30_000)
        controller.finishScrub(30_000, 50)
        assertTrue(seeks.isEmpty())
    }

    @Test
    fun mapsAgainstTheTrackBoundsNotTheHitArea() {
        // A 400 px track inset 8 px (thumb radius) in a 416 px touch target.
        assertEquals(0.25f, TimelineGeometry.fractionAt(108f, 8f, 400f))
        assertEquals(25_000L, TimelineGeometry.millisAt(108f, 8f, 400f, DURATION))
        assertEquals(0f, TimelineGeometry.fractionAt(2f, 8f, 400f))
        assertEquals(1f, TimelineGeometry.fractionAt(415f, 8f, 400f))
        assertEquals(0.75f, TimelineGeometry.fractionAt(108f, 8f, 400f, rightToLeft = true))
        assertEquals(108f, TimelineGeometry.xAt(25_000.0, 8f, 400f, DURATION))
    }

    @Test
    fun snapRestartsTheClockAtTheConfirmedPosition() {
        val clock = PlaybackClock()
        clock.report(10_000, nowNanos = 0, running = true, speed = 1f, durationMillis = DURATION)
        clock.report(10_800, nowNanos = 0, running = true, speed = 1f, durationMillis = DURATION, snap = true)
        assertEquals(10_800.0, clock.positionAt(0))
    }

    @Test
    fun seekSettlesQuicklyWhenEngineCompletesSeekingAtKeyframeOffset() {
        controller.seekTo(80_000, nowMillis = 0)
        // Engine transitions seeking = true, then finishes at a nearby GOP frame 1.2s away.
        assertFalse(controller.onEngineReport(10_000, DURATION, true, isSeeking = true, nowMillis = 80))
        assertTrue(controller.onEngineReport(78_800, DURATION, true, isSeeking = false, nowMillis = 300))
        assertNull(controller.current.overrideMillis)
    }

    @Test
    fun olderCompletionCannotConfirmAReversedSeek() {
        controller.seekTo(50_000, 400)
        controller.seekTo(5_000, 420)
        assertFalse(controller.onEngineReport(0, DURATION, true, true, 430))
        assertFalse(controller.onEngineReport(50_000, DURATION, true, false, 920))
        assertEquals(5_000L, controller.current.pendingMillis)
        assertTrue(controller.onEngineReport(5_020, DURATION, true, false, 950))
    }

    @Test
    fun stuckSeekingFlagCannotHoldTheThumbForever() {
        controller.seekTo(40_000, 0)
        assertTrue(controller.onEngineReport(5_000, DURATION, true, true, SeekController.CONFIRM_TIMEOUT_MILLIS))
        assertNull(controller.current.pendingMillis)
    }

    @Test
    fun nearbyPreviousClickIsNotAConfirmation() {
        for (gap in listOf(500L, 750L, 751L, 1_200L, 1_500L)) {
            controller.seekTo(20_000 + gap, 10)
            controller.seekTo(20_000, 50)
            assertFalse(controller.onEngineReport(20_000 + gap, DURATION, true, false, 100))
            controller.onEngineReport(0, DURATION, true, true, 150)
            assertFalse(controller.onEngineReport(20_000 + gap, DURATION, true, false, 400))
            assertTrue(controller.onEngineReport(20_020, DURATION, true, false, 410))
        }
    }

    @Test
    fun silentPausedEngineReleasesOnlyTheExpiredRequest() {
        controller.seekTo(1_000, 0)
        val old = controller.current.seeksIssued
        controller.seekTo(2_000, 50)
        controller.expirePending(old, 3_100)
        assertEquals(2_000L, controller.current.pendingMillis)
        controller.expirePending(controller.current.seeksIssued, 3_100)
        assertNull(controller.current.pendingMillis)
    }

    @Test
    fun clockLabelsStayTheSameWidthAcrossMinuteAndHourChanges() {
        assertEquals("0:03", TimelineGeometry.clockLabel(3_000, 30_000))
        assertEquals("09:59", TimelineGeometry.clockLabel(599_000, 600_000))
        assertEquals("0:59:59", TimelineGeometry.clockLabel(3_599_000, 3_600_000))
        assertEquals("01:00:00", TimelineGeometry.clockLabel(3_600_000, 36_000_000))
    }

    private companion object {
        const val DURATION = 100_000L
    }
}
