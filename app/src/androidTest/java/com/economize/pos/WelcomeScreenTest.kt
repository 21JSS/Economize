package com.economize.pos

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import com.economize.pos.ui.WelcomeScreen
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class WelcomeScreenTest {
    @get:Rule val ui = createComposeRule()

    @Test fun welcomeShowsTheNameThenFinishes() {
        var finished = false
        ui.mainClock.autoAdvance = false
        ui.setContent { WelcomeScreen { finished = true } }
        ui.mainClock.advanceTimeBy(350)
        ui.onNodeWithContentDescription("Economize").assertExists()
        ui.runOnIdle { assertFalse(finished) }
        ui.mainClock.advanceTimeBy(1000)
        ui.runOnIdle { assertTrue(finished) }
    }
}
