package com.programmesport.adaptive

import androidx.compose.ui.test.*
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
        // Même contrat que TodayResponsiveRecipeTest : le parent immédiat est le pager
        // horizontal. C'est la page verticale extérieure qui doit rendre le bouton visible.
        val page = compose.onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        val offset = page.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        if (offset > 0f) {
            page.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -offset) }
            compose.waitForIdle()
        }
        for (gesture in 0 until 12) {
            if (button.isDisplayed()) break
            page.performTouchInput { swipeUp(startY = height * .85f, endY = height * .2f) }
        }
        button.assertIsDisplayed().assertIsEnabled().performClick()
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
        compose.onNodeWithTag("training-recap-outcome").assertTextContains("Séance abandonnée", substring=true)
    }
}
