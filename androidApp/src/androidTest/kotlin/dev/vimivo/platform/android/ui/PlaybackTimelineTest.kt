package dev.vimivo.platform.android.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import dev.vimivo.platform.android.library.ui.VimivoTimeline
import dev.vimivo.playback.SeekController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class PlaybackTimelineTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun becomesSeekableWhenTheEngineReportsAndHoldsTheTappedPosition() {
        val requests = mutableListOf<Pair<Long, Boolean>>()
        val seek = SeekController({ position, exact -> requests.add(position to exact) })
        composeRule.setContent {
            VimivoTimeline(positionMillis = 0, durationMillis = DURATION, seekController = seek)
        }

        val timeline = composeRule.onNodeWithContentDescription("Playback seekbar")
        timeline.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ProgressBarRangeInfo))
        composeRule.runOnIdle { seek.onEngineReport(0L, DURATION, true, false, 0L) }
        timeline.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        timeline.performTouchInput { click(Offset(width / 2f, height / 2f)) }
        composeRule.runOnIdle {
            val (position, exact) = requests.single()
            assertEquals(DURATION / 2.0, position.toDouble(), 200.0)
            assertEquals(true, exact)
            assertEquals(position, seek.current.pendingMillis)
            seek.onEngineReport(position, DURATION, true, false, 0L)
            assertNull(seek.current.pendingMillis)
        }
    }

    @Test
    fun horizontalDragPreviewsAndCommitsOnceAtRelease() {
        val requests = mutableListOf<Pair<Long, Boolean>>()
        val seek = SeekController({ position, exact -> requests.add(position to exact) })
        composeRule.setContent {
            VimivoTimeline(positionMillis = 0, durationMillis = DURATION, seekController = seek)
        }
        composeRule.runOnIdle { seek.onEngineReport(0L, DURATION, true, false, 0L) }
        composeRule.onNodeWithContentDescription("Playback seekbar").performTouchInput {
            swipe(Offset(width * 0.2f, height / 2f), Offset(width * 0.8f, height / 2f), durationMillis = 400)
        }
        composeRule.runOnIdle {
            val exact = requests.filter { it.second }.single()
            assertEquals(DURATION * 0.8, exact.first.toDouble(), 500.0)
            assertEquals(true, requests.any { !it.second })
            assertNull(seek.current.scrubMillis)
            assertEquals(exact.first, seek.current.pendingMillis)
        }
    }

    private companion object {
        const val DURATION = 20_000L
    }
}
