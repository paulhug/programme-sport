package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeTestRule
import com.programmesport.AppDestinations
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel

/** Identify the actual Today surface across the Work/Claude integration boundary.
 * Callers still check repository readiness and their business assertions separately.
 * The legacy heading is absent from Today 2027; the toolbar alone cannot identify a page.
 */
internal fun ComposeTestRule.todaySurfaceNodes() =
    onAllNodes(hasTestTag("today-2027") or hasText("VOS 7 DERNIERS JOURS"))

/** The 2027 progress scene is computed off Main. Await its real analysis row,
 * rather than the navigation label, then exercise its clickable parent. */
internal fun ComposeTestRule.openProgressAnalysis(title: String) {
    openProductDestination("progress")
    awaitOrDump("l’analyse Progrès $title") {
        onAllNodesWithText(title, useUnmergedTree = true).fetchSemanticsNodes().size == 1
    }
    onNodeWithText(title, useUnmergedTree = true).performScrollTo().performClick()
}

/** Real Run52 gestures shared by the regression journeys; no direct state navigation. */
internal fun ComposeTestRule.openProductDestination(id:String) {
    // Coque 2027 : la séance en cours est immersive (sans navigation) ; on la réduit d'abord, comme une personne.
    if (onAllNodesWithTag("training-minimize").fetchSemanticsNodes().isNotEmpty()) { onNodeWithTag("training-minimize").performClick(); waitForIdle() }
    when(id) {
        "settings","sync" -> {
            onNodeWithTag("top-$id").performClick()
            // The toolbar is already interactive while Room is loading the journal.
            // Compose idle does not await that IO. Wait for the destination itself,
            // not the toolbar label that existed before the click (Run56).
            val marker = if (id == "settings") "Ton application, tes repères, tes données."
                else "Ton historique, relié à ses origines."
            awaitOrDump("la destination $id rendue après le chargement du journal") {
                onAllNodesWithText(marker).fetchSemanticsNodes().isNotEmpty()
            }
        }
        "training","assistant" -> onNodeWithTag("nav-$id").performClick()
        "health" -> {
            onNodeWithTag("nav-health").performClick()
            // P7 : l'espace Corps s'ouvre sur le Corps numérique ; Santé est son sous-onglet.
            awaitOrDump("les sous-onglets du Corps") { onAllNodesWithTag("space-tab-health").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithTag("space-tab-health").performClick()
        }
        "routes" -> onNodeWithTag("nav-map").performClick()
        "progress" -> {
            onNodeWithTag("nav-health").performClick()
            // Coque 2027 : Progrès est un sous-onglet de l'espace Corps.
            awaitOrDump("les sous-onglets du Corps") { onAllNodesWithTag("space-tab-progress").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithTag("space-tab-progress").performClick()
        }
        "goal-projects" -> {
            // Programmes d'objectifs : reached through the finder, like a person, then its own hit.
            onNodeWithTag("find-feature").performClick()
            waitUntil(15000) { onAllNodesWithText("Que cherches-tu ?").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Que cherches-tu ?").performTextReplacement("Programmes d’objectifs")
            awaitOrDump("le résultat canonique $id") {onAllNodesWithTag("global-search-hit-feature-$id").fetchSemanticsNodes().isNotEmpty()}
            onNodeWithTag("global-search-hit-feature-$id").performScrollTo().performClick()
            awaitOrDump("la recherche refermée sur $id") { onAllNodesWithText("Que cherches-tu ?").fetchSemanticsNodes().isEmpty() }
        }
        "profile" -> {
            onNodeWithTag("find-feature").performClick()
            waitUntil(15000) { onAllNodesWithText("Que cherches-tu ?").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Que cherches-tu ?").performTextReplacement("profil")
            // The adopted finder now reads/matches off Main; idle alone does not await it.
            awaitOrDump("le résultat canonique $id") {onAllNodesWithTag("global-search-hit-feature-$id").fetchSemanticsNodes().isNotEmpty()}
            onNodeWithTag("global-search-hit-feature-$id").performScrollTo().performClick()
            // Resolution of the hit is a background read. Wait for the page it opens,
            // otherwise the next gesture races the late selectFeature.
            awaitOrDump("les Paramètres ouverts depuis le profil") { onAllNodesWithText("Ton application, tes repères, tes données.").fetchSemanticsNodes().isNotEmpty() }
        }
        else -> {
            val label=mapOf("exercises" to "Bibliothèque d’exercices","programs" to "Programmes", "routes" to "Outdoor",
                "coach" to "Objectifs et trajectoire","tests" to "Tests physiques","body" to "Douleurs et restrictions",
                "running-program" to "Programme de course adaptatif","equipment" to "Matériel et charges","builder" to "Composer une séance").getValue(id)
            onNodeWithTag("nav-training").performClick()
            awaitOrDump("l’accueil Entraînement") { onAllNodesWithTag("training-next-session").fetchSemanticsNodes().isNotEmpty() }
            // Coque 2027 : Programmes et Exercices sont des sous-onglets de l'espace Entraîner.
            val place = when (id) { "programs" -> "space-tab-programs"; else -> null }
            if (place != null) onNodeWithTag(place).performClick()
            else if (id == "coach") {
                // Android performClick injects a touch at the node's last bounds.
                // The training hero is still publishing Coach.build on Default, so those
                // bounds move under the finger and the touch never opens this row.
                // The accessibility action is the row's own click, independent of position.
                onNodeWithText(label).performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
                awaitOrDump("la vue du Coach ouverte par l’action d’accessibilité", 10_000) {
                    onAllNodesWithTag("choice-Vue du Coach").fetchSemanticsNodes().isNotEmpty()
                }
            } else if (id == "exercises") {
                onNodeWithTag("space-tab-exercises").performSemanticsAction(SemanticsActions.OnClick)
                waitForIdle()
                awaitOrDump("le catalogue d’exercices") {
                    onAllNodesWithText("Rechercher en français ou en anglais").fetchSemanticsNodes().isNotEmpty()
                }
            } else onNodeWithText(label).performScrollTo().performClick()
            if (id == "programs") awaitOrDump("le hub Programmes") {
                // Programmes est un sous-onglet de l'espace Entraîner : pas de bouton « Retour »,
                // la barre d'onglets de l'espace est le repère de présence.
                onAllNodesWithTag("space-tab-programs").fetchSemanticsNodes().isNotEmpty() ||
                    onAllNodesWithTag("programs-reading").fetchSemanticsNodes().isNotEmpty() ||
                    onAllNodesWithTag("programs-unavailable").fetchSemanticsNodes().isNotEmpty()
            }
        }
    }
    waitForIdle()
}

/** Today commits its automatic quote references on entry. An otherwise empty fixture
 * may contain those two metadata kinds; no other business data is permitted. */
internal val com.programmesport.adaptive.Snapshot.emptyExceptTodayEditorial: Boolean
    get() = entries.all { it.kind in setOf("editorial_shown", "editorial_favorite") }

/** Pump a bounded native-Main continuation even when the Compose clock is paused.
 * Do not advance a future callback or wait for the whole UI queue to become empty. */
internal fun pumpDueMainTask() {
    val main = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
    if (main.getNextScheduledTaskTime().toMillis() <= android.os.SystemClock.uptimeMillis()) {
        main.runOneTask()
    }
}

/** Await repository fixtures while pumping the Android looper. Blocking that looper in
 * runBlocking can deadlock behind the runtime's startup read: its IO continuation needs
 * Main to release the same repository mutex. This helper never changes product dispatchers. */
internal fun <T> ComposeTestRule.repositoryFixture(block: suspend () -> T): T {
    val result = kotlinx.coroutines.CompletableDeferred<Result<T>>()
    val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
    try {
        scope.launch { result.complete(runCatching { block() }) }
        waitUntil(20_000) {
            // A fixture needs Main continuations, not a semantics/layout query.
            // Fetching roots invokes Compose's idler and can re-enter an Android
            // measure while startup or a repository snapshot invalidates layout.
            // This also works before setContent; UI assertions remain with callers.
            // Do not drain until the UI queue is empty: a continuing callback
            // producer can keep idle() inside this predicate after IO completes.
            // Run one already-due callback and return to the timeout/frame check.
            // Future callbacks are left at their scheduled time.
            if (!result.isCompleted) pumpDueMainTask()
            result.isCompleted
        }
        // Completion is already known; this await cannot block the Android looper.
        return kotlinx.coroutines.runBlocking { result.await().getOrThrow() }
    } finally { scope.cancel() }
}
