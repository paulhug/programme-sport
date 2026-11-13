package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeTestRule

/** Follow the visible disclosure before inspecting advanced conditions; no controller shortcut. */
internal fun ComposeTestRule.openAmbitionCreationDetails() {
    if (onAllNodesWithTag("ambition-steps").fetchSemanticsNodes().isNotEmpty()) return
    if (onAllNodesWithTag("ambition-creation-advanced").fetchSemanticsNodes().isEmpty() &&
        onAllNodesWithTag("ambition-creation-details").fetchSemanticsNodes().isNotEmpty())
        onNodeWithTag("ambition-creation-details").performScrollTo().performClick()
    if (onAllNodesWithTag("ambition-creation-advanced").fetchSemanticsNodes().isNotEmpty())
        onNodeWithTag("ambition-creation-advanced").performScrollTo().performClick()
}

internal fun ComposeTestRule.openAmbitionProgramDetails() {
    if (onAllNodesWithTag("space-tabs").fetchSemanticsNodes().isEmpty())
        onNodeWithTag("ambition-detail-toggle-details").performScrollTo().performClick()
}
