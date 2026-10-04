package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeTestRule
import com.programmesport.AppDestinations

/** Real Run52 gestures shared by the regression journeys; no direct state navigation. */
internal fun ComposeTestRule.openProductDestination(id:String) {
    when(id) {
        "settings","sync" -> onNodeWithTag("top-$id").performClick()
        "health","training","assistant","progress" -> onNodeWithTag("nav-$id").performClick()
        "profile" -> {
            onNodeWithTag("find-feature").performClick()
            waitUntil(15000) { onAllNodesWithText("Que cherchez-vous ?").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Que cherchez-vous ?").performTextReplacement("profil")
            onAllNodesWithText(AppDestinations.all.first { it.id==id }.title).onLast().performClick()
        }
        else -> {
            val label=mapOf("exercises" to "Bibliothèque d’exercices","programs" to "Programmes", "routes" to "Outdoor",
                "coach" to "Objectifs et trajectoire","tests" to "Tests physiques","body" to "Douleurs et restrictions",
                "running-program" to "Programme de course adaptatif","equipment" to "Matériel et charges","builder" to "Composer une séance").getValue(id)
            onNodeWithTag("nav-training").performClick()
            waitUntil(15000) { onAllNodesWithText("Votre prochaine séance, puis la suite").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText(label).performScrollTo().performClick()
        }
    }
    waitForIdle()
}
