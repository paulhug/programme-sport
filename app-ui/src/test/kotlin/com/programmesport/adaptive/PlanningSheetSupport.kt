package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*

/**
 * Les formulaires du planning vivent dans un ModalBottomSheet non défilant : performScrollTo() n'y a pas de cible.
 * Une personne (ou TalkBack, via l'action « Développer ») agrandit la feuille ; le test fait de même, par la vraie
 * action sémantique de la feuille, puis exige que les champs soient affichés avant d'agir.
 */
internal fun SemanticsNodeInteractionsProvider.expandPlanningSheet(rule: androidx.compose.ui.test.junit4.ComposeTestRule) {
    val expandable = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.Expand))
    if (expandable.fetchSemanticsNodes().isNotEmpty()) expandable.onFirst().performSemanticsAction(SemanticsActions.Expand)
    rule.waitForIdle()
}
