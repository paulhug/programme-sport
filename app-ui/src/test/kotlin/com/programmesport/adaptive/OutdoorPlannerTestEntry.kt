package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule

/** Enter the real on-demand panel before exercising the existing itinerary contracts. */
internal fun openOutdoorPlannerForTest(rule: ComposeContentTestRule) {
    if(rule.onAllNodes(hasTestTag("outdoor-secondary") and hasText("Tracer un parcours")).fetchSemanticsNodes().isNotEmpty())
        rule.onNodeWithTag("outdoor-secondary").performClick()
    else if (rule.onAllNodesWithTag("outdoor-primary").fetchSemanticsNodes().isNotEmpty())
        rule.onNodeWithTag("outdoor-primary").performClick()
    else rule.onNodeWithTag("outdoor-sheet-handle").performClick()
}
