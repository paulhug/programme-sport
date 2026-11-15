package com.programmesport.adaptive

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.performScrollTo as composePerformScrollTo
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performClick as composePerformClick

/**
 * Same-package overload, preferred over the star-imported Compose one: scroll to the node when it lives in a
 * scrollable container. A node outside any scroll (a fixed action bar, a dialog footer) is already where it
 * is; only that exact Compose refusal is absorbed. Every other failure (no node, several nodes) still throws,
 * and the assertions/clicks that follow still verify the node.
 */
internal fun SemanticsNodeInteraction.performScrollTo(): SemanticsNodeInteraction = scrollToIfScrollable()

/** Lenient scroll used inside this file, where the explicit Compose imports would otherwise shadow it. */
private fun SemanticsNodeInteraction.scrollToIfScrollable(): SemanticsNodeInteraction = try {
    composePerformScrollTo()
} catch (error: AssertionError) {
    if (error.message?.contains("no parent layout with a Scroll SemanticsAction") == true) this else throw error
}

/** [text] is shown by the tagged node itself or by one of its descendants (a tag on a non-merging container). */
internal fun androidx.compose.ui.test.junit4.ComposeTestRule.assertTagShowsText(tag: String, text: String, substring: Boolean = true) {
    onAllNodes(androidx.compose.ui.test.hasText(text, substring = substring) and
        (androidx.compose.ui.test.hasTestTag(tag) or androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag(tag))),
        useUnmergedTree = true).onFirst().assertExists()
}

/** Opens « Sources et diagnostic », which lives under « Réglages avancés » of the sync page. */
internal fun androidx.compose.ui.test.junit4.ComposeTestRule.openSyncDiagnostics() {
    if (onAllNodes(androidx.compose.ui.test.hasTestTag("sync-diagnostics")).fetchSemanticsNodes().isEmpty())
        onNode(androidx.compose.ui.test.hasTestTag("health-sync-advanced")).scrollToIfScrollable().clickOrScrollThenClick()
    onNode(androidx.compose.ui.test.hasTestTag("sync-diagnostics")).scrollToIfScrollable().clickOrScrollThenClick()
}

/** The sources overview (state, cards, imports, diagnostics) lives under « Réglages avancés » of the sync page. */
internal fun androidx.compose.ui.test.junit4.ComposeTestRule.openSyncAdvanced() {
    if (onAllNodes(androidx.compose.ui.test.hasTestTag("sources-state")).fetchSemanticsNodes().isEmpty() &&
        onAllNodes(androidx.compose.ui.test.hasTestTag("health-sync-advanced")).fetchSemanticsNodes().isNotEmpty())
        onNode(androidx.compose.ui.test.hasTestTag("health-sync-advanced")).scrollToIfScrollable().clickOrScrollThenClick()
}

/**
 * Same-package overload of the star-imported Compose click: a touch outside the window (an action below the fold)
 * is retried once after scrolling the node into view. It is still a real injected touch, never a semantic shortcut.
 */
internal fun SemanticsNodeInteraction.performClick(): SemanticsNodeInteraction = clickOrScrollThenClick()

private fun SemanticsNodeInteraction.clickOrScrollThenClick(): SemanticsNodeInteraction = try {
    composePerformClick()
} catch (error: AssertionError) {
    if (error.message?.contains("Failed to inject touch input") != true) throw error
    scrollToIfScrollable(); composePerformClick()
}

/** Read steps sit under « Réglages avancés » then « Détail des lectures » of the sync scene. */
internal fun androidx.compose.ui.test.junit4.ComposeTestRule.openSyncReadDetails() {
    if (onAllNodes(androidx.compose.ui.test.hasTestTag("health-sync-steps")).fetchSemanticsNodes().isNotEmpty()) return
    if (onAllNodes(androidx.compose.ui.test.hasTestTag("health-sync-details")).fetchSemanticsNodes().isEmpty())
        onNode(androidx.compose.ui.test.hasTestTag("health-sync-advanced")).scrollToIfScrollable().clickOrScrollThenClick()
    onNode(androidx.compose.ui.test.hasTestTag("health-sync-details")).scrollToIfScrollable().clickOrScrollThenClick()
}

/** La création compacte présente directement le programme proposé ; l'onglet « Chemin » n'existe qu'en atelier détaillé. */
internal fun androidx.compose.ui.test.junit4.ComposeTestRule.openAmbitionPathIfPresent() {
    if (onAllNodes(androidx.compose.ui.test.hasTestTag("ambition-step-path")).fetchSemanticsNodes().isNotEmpty())
        onNode(androidx.compose.ui.test.hasTestTag("ambition-step-path")).scrollToIfScrollable().clickOrScrollThenClick()
}

/** An equipment card that the list marks as confirmed (checkbox + « Confirmé » state), by its displayed name. */
internal fun confirmedEquipment(name: String) =
    androidx.compose.ui.test.hasText(equipmentDisplayName(name), substring = true) and
        androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription, "Confirmé")

/**
 * System Back as Android delivers it: to the top-most window (a dialog sheet when one is open),
 * not to the activity's own dispatcher, which a dialog window never sees.
 */
internal fun androidx.compose.ui.test.junit4.ComposeTestRule.pressSystemBack() {
    runOnIdle {
        val global = org.robolectric.util.ReflectionHelpers.callStaticMethod<Any>(Class.forName("android.view.WindowManagerGlobal"), "getInstance")
        val names = org.robolectric.util.ReflectionHelpers.callInstanceMethod<Array<String>>(global, "getViewRootNames")
        // The newest window that owns a Back dispatcher is the top-most one (a sheet, else the activity).
        for (name in names.reversed()) {
            val root = org.robolectric.util.ReflectionHelpers.callInstanceMethod<android.view.View>(global, "getRootView",
                org.robolectric.util.ReflectionHelpers.ClassParameter.from(String::class.java, name))
            // A ComponentDialog routes system Back to its own dispatcher, the one its BackHandler observes.
            var view: android.view.View? = root
            var owner: androidx.activity.OnBackPressedDispatcherOwner? = null
            while (view != null && owner == null) {
                owner = view.getTag(androidx.activity.R.id.view_tree_on_back_pressed_dispatcher_owner) as? androidx.activity.OnBackPressedDispatcherOwner
                view = (view as? android.view.ViewGroup)?.takeIf { it.childCount > 0 }?.getChildAt(0)
            }
            if (owner != null) { owner.onBackPressedDispatcher.onBackPressed(); break }
        }
    }
    waitForIdle()
}
