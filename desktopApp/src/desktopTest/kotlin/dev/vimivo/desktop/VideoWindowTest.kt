package dev.vimivo.desktop

import java.awt.Dimension
import java.awt.Rectangle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VideoWindowTest {
    @Test
    fun fitsThePictureAndControlsInTheActiveMonitorsWorkArea() {
        val area = Rectangle(-1440, 30, 1440, 840)
        val chrome = Dimension(0, 120)
        assertEquals(Rectangle(-1200, 120, 960, 660), fittedVideoBounds(area, Dimension(960, 540), chrome))
        assertEquals(Rectangle(-1360, 30, 1280, 840), fittedVideoBounds(area, Dimension(7680, 4320), chrome))
        assertTrue(area.contains(fittedVideoBounds(area, Dimension(1080, 1920), chrome)))
        val small = Rectangle(20, 20, 430, 300)
        assertEquals(small, fittedVideoBounds(small, Dimension(320, 180), chrome))
    }
}
