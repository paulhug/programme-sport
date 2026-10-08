package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeTestRule
import com.programmesport.AppDestinations

/** Identify the actual Today surface across the Work/Claude integration boundary.
 * Callers still check repository readiness and their business assertions separately.
 * The legacy heading is absent from Today 2027; the toolbar alone cannot identify a page.
 */
internal fun ComposeTestRule.todaySurfaceNodes() =
    onAllNodes(hasTestTag("today-2027") or hasText("VOS 7 DERNIERS JOURS"))

/** Real Run52 gestures shared by the regression journeys; no direct state navigation. */
internal fun ComposeTestRule.openProductDestination(id:String) {
    when(id) {
        "settings","sync" -> {
            onNodeWithTag("top-$id").performClick()
            // The toolbar is already interactive while Room is loading the journal.
            // Compose idle does not await that IO. Wait for the destination itself,
            // not the toolbar label that existed before the click (Run56).
            val marker = if (id == "settings") "Votre expérience, vos choix, vos données."
                else "Votre historique, relié à ses origines."
            awaitOrDump("la destination $id rendue après le chargement du journal") {
                onAllNodesWithText(marker).fetchSemanticsNodes().isNotEmpty()
            }
        }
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
            waitUntil(15000) { onAllNodesWithTag("training-next-session").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText(label).performScrollTo().performClick()
        }
    }
    waitForIdle()
}
