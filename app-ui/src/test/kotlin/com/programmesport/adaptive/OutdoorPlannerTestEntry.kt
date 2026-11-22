package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule

/** Enter the real on-demand panel before exercising the existing itinerary contracts. */
internal fun openOutdoorPlannerForTest(rule: ComposeContentTestRule) {
    if (rule.onAllNodesWithTag("outdoor-sheet").fetchSemanticsNodes().isEmpty()) {
        val plan = hasClickAction() and hasText("Tracer un parcours")
        // The second action waits behind the compact « + » pill.
        if (rule.onAllNodes(plan).fetchSemanticsNodes().isEmpty()) { rule.onNodeWithTag("outdoor-more").performClick(); rule.waitForIdle() }
        rule.onNode(plan).performClick()
    }
    val state = rule.onNodeWithTag("outdoor-sheet").fetchSemanticsNode()
        .config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription]
    if (state == "Panneau réduit") {
        val actions = rule.onNodeWithTag("outdoor-sheet-handle").fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsActions.CustomActions]
        rule.runOnIdle { check(actions.single { it.label == "Agrandir le panneau" }.action()) }
    }
    // Existing journeys exercise the retained advanced form. Never collapse an already-open sheet.
    if (rule.onAllNodesWithText("Préparer un parcours").fetchSemanticsNodes().isEmpty()) {
        rule.onNodeWithContentDescription("Plus d’options d’itinéraire").performClick()
        rule.onNode(hasClickAction() and hasText("Circuit ou aller-retour")).performClick()
    }
}

/**
 * Recette 18/11 : sans sortie en cours, « Tracer un parcours » et « Démarrer une sortie » attendent derrière le bouton
 * rond « outdoor-more ». Le déployer, comme le ferait la personne, avant de toucher l'action principale.
 */
internal fun ComposeContentTestRule.outdoorPrimary(): androidx.compose.ui.test.SemanticsNodeInteraction {
    if (onAllNodesWithTag("outdoor-primary").fetchSemanticsNodes().isEmpty() &&
        onAllNodesWithTag("outdoor-more").fetchSemanticsNodes().isNotEmpty()) {
        onNodeWithTag("outdoor-more").performClick(); waitForIdle()
    }
    return onNodeWithTag("outdoor-primary")
}

/** L'écran Outdoor est arrivé : son action principale, ou le bouton rond qui la contient. */
internal fun ComposeContentTestRule.outdoorEntered(): Boolean =
    onAllNodesWithTag("outdoor-primary").fetchSemanticsNodes().isNotEmpty() ||
        onAllNodesWithTag("outdoor-more").fetchSemanticsNodes().isNotEmpty()
