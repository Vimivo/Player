package dev.vimivo.desktop.player.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerWheelTest {
    @Test
    fun respectsDirectionAndPartialWheelNotches() {
        assertEquals(0.05f, wheelAdjustment(-1.0, 0.05f))
        assertEquals(-0.0125f, wheelAdjustment(0.25, 0.05f))
        assertEquals(0f, wheelAdjustment(0.0, 0.05f))
        assertEquals(0f, wheelAdjustment(Double.NaN, 0.05f))
        assertEquals(0.15f, wheelAdjustment(-100.0, 0.05f))
    }
}
