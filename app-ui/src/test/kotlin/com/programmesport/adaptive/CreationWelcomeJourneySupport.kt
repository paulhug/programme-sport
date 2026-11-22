package com.programmesport.adaptive

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo

/** Follow the actual optional welcome before testing an unrelated destination. No preference bypass. */
fun ComposeTestRule.awaitTodayAfterOptionalWelcome(timeoutMillis: Long = 20_000) {
    awaitOrDump("Jour ou accueil de première visite", timeoutMillis) {
        todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty() ||
            onAllNodesWithTag("creation-welcome-later").fetchSemanticsNodes().isNotEmpty()
    }
    if (onAllNodesWithTag("creation-welcome-later").fetchSemanticsNodes().isNotEmpty())
        onNodeWithTag("creation-welcome-later").performScrollTo().performClick()
    awaitOrDump("Jour après choix de première visite", timeoutMillis) {
        todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty()
    }
}
