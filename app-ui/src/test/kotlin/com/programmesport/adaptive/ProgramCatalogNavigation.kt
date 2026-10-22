package com.programmesport.adaptive

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo

/**
 * P1-5 : le catalogue de Programmes montre une ligne par test ; ses actions (« Passer le test », « Viser un objectif »)
 * sont dans sa fiche dépliée. Ouvre la fiche si elle est fermée, sans la refermer si elle l'est déjà.
 */
internal fun ComposeTestRule.openCatalogEntry(protocolId: String) {
    waitUntil(20_000) { onAllNodesWithTag("program-catalog-open-$protocolId").fetchSemanticsNodes().isNotEmpty() }
    if (onAllNodesWithTag("program-test-$protocolId").fetchSemanticsNodes().isEmpty())
        onNodeWithTag("program-catalog-open-$protocolId").performScrollTo().performClick()
    waitUntil(20_000) { onAllNodesWithTag("program-test-$protocolId").fetchSemanticsNodes().isNotEmpty() }
}
