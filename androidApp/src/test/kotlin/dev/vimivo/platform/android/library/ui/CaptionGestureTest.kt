package dev.vimivo.platform.android.library.ui

import dev.vimivo.settings.SubtitleAppearance
import org.junit.Assert.assertEquals
import org.junit.Test

class CaptionGestureTest {
    @Test
    fun horizontalSwipesIgnorePinchesAndVerticalDrags() {
        assertEquals(true, isCaptionSwipe(-80f, 4f, 1f, 48f))
        assertEquals(true, isCaptionSwipe(80f, 0f, 1f, 48f))
        assertEquals(false, isCaptionSwipe(80f, 50f, 1f, 48f))
        assertEquals(false, isCaptionSwipe(80f, 0f, 1.2f, 48f))
        assertEquals(false, isCaptionSwipe(20f, 0f, 1f, 48f))
    }

    @Test
    fun pinchAndDragPreserveSubtitleStyle() {
        val before = SubtitleAppearance(textSizeSp = 20f, positionFraction = 0.125f)
        assertEquals(before.copy(textSizeSp = 30f, positionFraction = 0.25f), adjustCaption(before, 1.5f, -0.125f))
    }

    @Test
    fun gestureLimitsMatchTheSettingsSliders() {
        val before = SubtitleAppearance()
        assertEquals(before.copy(textSizeSp = 40f, positionFraction = 0.35f), adjustCaption(before, 5f, -1f))
        assertEquals(before.copy(textSizeSp = 12f, positionFraction = 0.02f), adjustCaption(before, 0.1f, 1f))
    }
}
