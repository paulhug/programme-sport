package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.experience.training.OnDemandWords
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Parcours produit, moteur et journal réels. L'arrêt sans série ne devient pas une réussite. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="fr-rFR-w411dp-h891dp", application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhantomSessionJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun await(tag: String) = compose.awaitOrDump(tag, 20_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun tap(tag: String) { await(tag); compose.onNodeWithTag(tag).performScrollTo().performClick() }
    private fun tapToday(tag: String) {
        await(tag)
        val button = compose.onNodeWithTag(tag)
        val deadline = System.nanoTime() + 20_000_000_000L
        fun remainingMillis(): Long {
            val remaining = (deadline - System.nanoTime()) / 1_000_000L
            check(remaining > 0L) { "Défilement Aujourd’hui non terminé dans les 20 secondes" }
            return remaining
        }
        // Le parent immédiat est le pager horizontal : déplacer explicitement la page
        // verticale, comme UiJourneyTest, puis cliquer réellement sur le bouton visible.
        val page = compose.onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        fun range() = page.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        fun geometry(phase: String) {
            println("PHANTOM_SCROLL phase=$phase tag=$tag offset=${range().value()} max=${range().maxValue()} page=${page.fetchSemanticsNode().boundsInRoot} pager=${compose.onNodeWithTag("today-days").fetchSemanticsNode().boundsInRoot} target=${button.fetchSemanticsNode().boundsInRoot}")
        }
        val offset = range().value()
        if (offset > 0f) {
            page.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -offset) }
            compose.awaitOrDump("Retour au début de la page Aujourd’hui", remainingMillis()) { range().value() == 0f }
        }
        fun fullyVisibleBounds(): Rect? {
            if (!button.isDisplayed()) return null
            val node = button.fetchSemanticsNode()
            val bounds = node.boundsInRoot
            // isDisplayed accepts a clipped sliver. A real resume button must first
            // fit in the current viewport, using its measured size rather than a fixed dp value.
            return bounds.takeIf { node.size.width > 0 && node.size.height > 0 &&
                it.width >= node.size.width - .5f && it.height >= node.size.height - .5f }
        }
        for (movement in 0 until 12) {
            remainingMillis()
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            val visible = fullyVisibleBounds()
            if (visible != null) {
                geometry("candidate-$movement")
                // The scroll range can be consumed before Today has finished its
                // next measure/layout. Confirm the actual target on the next rendered frame.
                compose.mainClock.advanceTimeByFrame()
                compose.waitForIdle()
                if (fullyVisibleBounds() == visible) {
                    remainingMillis()
                    button.assertIsDisplayed().assertIsEnabled().performClick()
                    return
                }
                continue
            }
            geometry("before-$movement")
            val before = range().value()
            if (before >= range().maxValue()) {
                compose.awaitOrDump("Cible visible ou hauteur Aujourd’hui réellement recalculée", remainingMillis()) {
                    fullyVisibleBounds() != null || range().maxValue() > before
                }
                continue
            }
            val height = page.fetchSemanticsNode().boundsInRoot.height
            assertTrue("La page verticale doit avoir une hauteur visible", height > 0f)
            page.performSemanticsAction(SemanticsActions.ScrollBy) { assertTrue(it(0f, height / 2f)) }
            compose.awaitOrDump("Déplacement vertical réellement consommé", remainingMillis()) {
                range().value() > before || fullyVisibleBounds() != null
            }
            geometry("after-$movement")
        }
        geometry("not-settled")
        button.assertIsDisplayed().assertIsEnabled()
        error("La cible Aujourd’hui n’est pas entièrement visible et stabilisée après 12 déplacements.")
    }
    @Test fun todayProposalPreviewStartMinimizeAndAbandonKeepOneHonestJournalIdentity() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.awaitOrDump("Journal vide chargé", 20_000) { vm.state.value.loaded && vm.state.value.sessions.isEmpty() && vm.state.value.activities.isEmpty() }
        tapToday("today-change-session")
        tap("switch-tile-walk")
        tap("switch-tile-WALK:ENDURANCE")
        tap("switch-tile-45")
        await("switch-proposal")
        assertTrue(compose.repositoryFixture { Snapshot(vm.repo.current(), true).sessions.isEmpty() })
        tap("switch-detail")
        await("training-preview")
        assertTrue(compose.repositoryFixture { Snapshot(vm.repo.current(), true).activities.isEmpty() })
        compose.onNodeWithTag("training-start").performClick()
        await("training-live")
        val started = compose.repositoryFixture { Snapshot(vm.repo.current(), true).live!! }
        assertEquals("Marche · endurance", started.plan.name)
        assertTrue(started.actual.isEmpty())
        val walk = started.plan.steps.first { it.exercise == "walk" && it.block == Block.MAIN }
        assertEquals("Marche", OnDemandWords.savedStepTitleFr(walk, "Marche facile"))
        compose.onNodeWithTag("training-minimize").performClick()
        tapToday("today-open-session")
        await("training-live")
        assertEquals(started.id, compose.repositoryFixture { Snapshot(vm.repo.current(), true).live!!.id })
        compose.onNodeWithTag("training-tools").performClick()
        tap("training-finish-tool")
        await("training-finish-confirm")
        compose.onNodeWithTag("training-finish-confirm").assertTextEquals("Arrêter sans rien compter").performClick()
        await("training-recap")
        val after = compose.repositoryFixture { Snapshot(vm.repo.current(), true) }
        assertNull(after.live)
        assertEquals(listOf(started.id), after.sessions.map { it.id })
        assertEquals(started.plan, after.sessions.single().plan)
        assertEquals(Stage.ABORTED, after.sessions.single().stage)
        assertTrue(after.sessions.single().actual.isEmpty())
        assertTrue(after.activities.flatMap { it.sets }.isEmpty())
        compose.onNodeWithTag("training-recap-outcome").assertTextContains("Séance arrêtée avant la première série.", substring=true)
    }
}
