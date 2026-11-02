package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.AmbitionUnderstanding
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SYNTHETIC goals in the real journal, real host/C3/navigation. No performed sporting outcome is invented. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", fontScale = 2f, application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BodyAmbitionHostJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun model() = ViewModelProvider(compose.activity)[AppModel::class.java]
    private fun exists(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String) = compose.awaitOrDump(tag, 30_000) { exists(tag) }
    private fun click(tag: String) {
        await(tag)
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }
    private fun journey() {
        val vm = model()
        val now = System.currentTimeMillis()
        fun goal(n: Int, phrase: String) = Goal("ambition-00000000-0000-0000-0000-${n.toString().padStart(12, '0')}",
            phrase, null, "ambition", null, "", 1.0, null, GoalStatus.ACTIVE, now - 10000 + n, now,
            ambitionConfiguration = AmbitionProtocols.configure(phrase, vm.pack, emptyList()))
        val hang = goal(1, "Je veux tenir un dead hang de 60 secondes en pronation.")
        val run = goal(2, "Je veux courir 5 km en 25 minutes.")
        compose.repositoryFixture { vm.repo.reset(); vm.repo.createGoals(listOf(hang, run)) }
        compose.awaitOrDump("two canonical goals", 20_000) { model().state.value.goals.size == 2 }
        compose.onNodeWithTag("nav-health").performClick()
        click("body-layer-DEMANDS")
        await("body-ambition-filter-${hang.id}")
        click("body-ambition-filter-${run.id}")
        val aerobic = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(run.name)), vm.pack)
            .single { it.selection.capacityId == "energy.aerobic_base" }
        compose.onNode(hasText("Non localisée : aucune correspondance anatomique autorisée.") and
            hasAnyAncestor(hasTestTag("body-ambition-proof-${run.id}-${aerobic.id}"))).performScrollTo().assertIsDisplayed()
        click("body-ambition-filter-${hang.id}")
        click("body-ambition-region-region:wrist_hand")
        await("region-sheet")
        compose.onNodeWithTag("body-region-ambitions").performScrollTo().assertExists()
        compose.onAllNodesWithText("Voir cette ambition").onLast().performScrollTo().performClick()
        await("ambition-detail")
        compose.onNodeWithTag("ambition-detail-title").assertTextContains(hang.name)
        compose.activity.onBackPressedDispatcher.onBackPressed()
        await("region-sheet")
        compose.activity.onBackPressedDispatcher.onBackPressed()
        await("body-ambition-filter-${hang.id}")
        compose.onNodeWithTag("body-ambition-filter-${hang.id}").assertIsSelected()
        assertFalse(exists("body-ambition-open-${run.id}"))
        compose.repositoryFixture {
            assertTrue(vm.repo.currentKinds(setOf("test", "activity", "session", "benchmark")).isEmpty())
            assertEquals(2, vm.repo.currentKinds(setOf("goal")).size)
        }
    }
    @Test fun canonicalRequirementsOpenTheirAmbitionAndReturnToTheSameRegionAt200Percent() = journey()
    @Test @Config(qualifiers = "fr-rFR-w360dp-h800dp-night")
    fun canonicalRequirementsKeepTheSameReturnInDarkAt200Percent() = journey()
}
