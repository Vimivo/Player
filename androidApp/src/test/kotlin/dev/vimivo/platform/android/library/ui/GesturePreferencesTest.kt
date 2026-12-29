package dev.vimivo.platform.android.library.ui

import dev.vimivo.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class GesturePreferencesTest {
    private val defaults = AppSettings()

    @Test
    fun doubleTapsCanBeDisabledIndependently() {
        val sides = defaults.copy(doubleTapPlayEnabled = false)
        val center = defaults.copy(doubleTapSeekEnabled = false)
        for (zone in -1..1) {
            assertEquals(zone != 0, doubleTapAllowed(zone, sides))
            assertEquals(zone == 0, doubleTapAllowed(zone, center))
        }
    }

    @Test
    fun swappingSidesKeepsTheDisabledActionDisabled() {
        val swapped = defaults.copy(swapVolumeBrightnessSides = true, gestureBrightnessEnabled = false)
        assertEquals(DragMode.VOLUME, verticalGesture(0.1f, swapped))
        assertEquals(DragMode.NONE, verticalGesture(0.9f, swapped))
        assertEquals(DragMode.SPEED, verticalGesture(0.5f, swapped))
        assertEquals(DragMode.NONE, verticalGesture(0.5f, defaults.copy(gestureSpeedEnabled = false)))
        assertEquals(DragMode.NONE, verticalGesture(0.9f, defaults.copy(gestureVolumeEnabled = false)))
    }
}
