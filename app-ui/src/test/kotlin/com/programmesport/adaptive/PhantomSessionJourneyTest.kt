package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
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
    @Test fun todayProposalPreviewStartMinimizeAndAbandonKeepOneHonestJournalIdentity() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.awaitOrDump("Journal vide chargé", 20_000) { vm.state.value.loaded && vm.state.value.sessions.isEmpty() && vm.state.value.activities.isEmpty() }
        await("today-change-session")
        // L'action accessible isole le raccord de navigation du geste physique dans le pager.
        // La praticabilité du tap matériel reste une recette ART/Galaxy distincte.
        compose.onNodeWithTag("today-change-session").performScrollTo().assertIsDisplayed().assertIsEnabled()
            .performSemanticsAction(SemanticsActions.OnClick) { assertTrue(it()) }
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
        tap("today-open-session")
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
