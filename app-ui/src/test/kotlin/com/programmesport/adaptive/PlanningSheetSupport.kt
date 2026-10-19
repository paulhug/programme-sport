package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*

/**
 * Les formulaires du planning vivent dans un ModalBottomSheet qui s'ouvre partiellement. Une personne (ou TalkBack, via
 * l'action « Développer ») agrandit la feuille ; le test fait de même, par la vraie action sémantique de la feuille,
 * puis fait défiler le formulaire (rendu défilant par l'hôte, D-824-01) et exige que chaque champ soit affiché.
 */
internal fun SemanticsNodeInteractionsProvider.expandPlanningSheet(rule: androidx.compose.ui.test.junit4.ComposeTestRule) {
    val expandable = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.Expand))
    if (expandable.fetchSemanticsNodes().isNotEmpty()) expandable.onFirst().performSemanticsAction(SemanticsActions.Expand)
    rule.waitForIdle()
}
