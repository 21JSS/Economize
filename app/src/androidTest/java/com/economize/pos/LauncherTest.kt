package com.economize.pos

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class LauncherTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun coldLaunchAndActivityRecreationDisplayTheBusiness() {
        val ready = hasText("Abrir mi negocio") or hasContentDescription("Personalizar")
        fun waitForBusiness() {
            ui.waitUntil(15000) { ui.onAllNodes(ready).fetchSemanticsNodes().isNotEmpty() }
        }
        waitForBusiness()
        ui.activityRule.scenario.recreate()
        waitForBusiness()
    }
}
