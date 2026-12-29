package dev.vimivo.platform.android.library.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeedSwipeTest {
    @Test
    fun verticalMotionChangesRateInSteps() {
        assertEquals(1.5f, swipeSpeed(1f, -0.25f, 1f))
        assertEquals(0.75f, swipeSpeed(1.25f, 0.25f, 1f))
        assertEquals(1.25f, swipeSpeed(1.25f, 0.01f, 1f))
    }

    @Test
    fun swipeCannotExceedSliderLimits() {
        assertEquals(4f, swipeSpeed(3f, -1f, 2f))
        assertEquals(0.25f, swipeSpeed(1f, 1f, 2f))
    }
}
