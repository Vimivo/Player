package dev.vimivo.platform.android.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.vimivo.platform.android.library.ui.LibraryActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LibraryActionsTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun optionalAccessDoesNotSqueezeTheFolderButton() {
        val taps = mutableListOf<String>()
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, 1.3f)) {
                Box(Modifier.width(320.dp)) {
                    LibraryActions(true, { taps.add("access") }, { taps.add("files") }, { taps.add("folder") })
                }
            }
        }
        for (label in listOf("Allow access", "Open files", "Add folder")) {
            val action = rule.onNodeWithText(label).assertIsDisplayed()
            val bounds = action.fetchSemanticsNode().boundsInRoot
            assertTrue(label, bounds.width > bounds.height)
            action.performClick()
        }
        rule.runOnIdle { assertEquals(listOf("access", "files", "folder"), taps) }
    }
}
