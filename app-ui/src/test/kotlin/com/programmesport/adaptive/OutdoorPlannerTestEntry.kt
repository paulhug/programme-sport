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
