package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.experience.actions.ActionPhase
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Reference selection among existing canonical declarations, not the still-pending creation form. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionDeclarationReferenceApplicationJourneyTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()

    @Test fun thePersonChoosesTheSecondCanonicalSourceThenAdoptsAndReopensTheSameReferenceWithoutCopyingItsFields() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis()
        val names = mapOf("source-a" to "SYNTHETIC · vélo puis course", "source-b" to "SYNTHETIC · course puis vélo")
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, coachMaxMinutes = 180,
                timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))), now)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            vm.repo.createGoals(listOf(
                DeclarationReferenceFixtures.goal(vm.pack, "source-a", names.getValue("source-a"), "bike→run", now),
                DeclarationReferenceFixtures.goal(vm.pack, "source-b", names.getValue("source-b"), "run→bike", now)))
        }
        val before = compose.repositoryFixture { vm.repo.currentKinds(setOf("goal", "test", "activity", "session", "observation")) }
        compose.awaitOrDump("product loaded", 20_000) { vm.state.value.loaded && compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() }
        compose.openProductDestination("programs")
        compose.onNodeWithTag("ambition-new").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(DeclarationReferenceFixtures.PHRASE)
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        compose.awaitOrDump("two exact canonical sources, no default", 20_000) {
            !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.clarifications.value.questions.any { it.declarations.size == 2 }
        }
        val q = vm.ambitionAtelier.clarifications.value.questions.single { it.declarations.size == 2 }
        assertNull(q.selected); assertNull(vm.ambitionAtelier.configuration.value)
        assertTrue(vm.ambitionAtelier.presentation.value.path.sessions.isEmpty())
        val source = q.declarations.single { it.reference.id == "source-b" }
        assertNotEquals(q.requirementId, source.reference.sourceRequirementId)
        compose.openAmbitionCreationDetails()
        compose.onNodeWithTag("ambition-step-known").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-declaration-option-${q.requirementId}-source-b-${source.reference.sourceRequirementId}")
            .performScrollTo().performClick()
        compose.awaitOrDump("selected reference gives a fresh named method", 20_000) {
            !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.configuration.value?.choices?.singleOrNull()?.declarationRef == source.reference
        }
        val chosen = vm.ambitionAtelier.configuration.value!!
        assertTrue(chosen.choices.single().conditions.isEmpty()); assertNull(chosen.choices.single().protocolId)
        compose.onNodeWithTag("ambition-declaration-selected-${q.requirementId}").assertExists()
        compose.onNodeWithTag("ambition-declaration-edit-${q.requirementId}").performScrollTo().performClick()
        compose.onNodeWithText("D'accord, on laisse ça inconnu. Rien n'est deviné.").assertDoesNotExist()
        compose.onNodeWithTag("ambition-protocol-unknown-${q.requirementId}").performScrollTo().performClick()
        compose.awaitOrDump("the explicit unknown choice is still editable", 20_000) {
            !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.configuration.value?.choices?.singleOrNull()?.declarationRef == null
        }
        compose.onNodeWithTag("ambition-protocol-question-${q.requirementId}").assertExists()
        compose.onNodeWithTag("ambition-declaration-option-${q.requirementId}-source-b-${source.reference.sourceRequirementId}")
            .performScrollTo().performClick()
        compose.awaitOrDump("same canonical source chosen again explicitly", 20_000) {
            !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.configuration.value?.choices?.singleOrNull()?.declarationRef == source.reference
        }
        compose.onNodeWithText("Terminer le choix").performScrollTo().performClick()
        assertTrue(vm.ambitionAtelier.presentation.value.path.sessions.isNotEmpty())
        assertTrue(vm.ambitionAtelier.presentation.value.path.sessions.all { candidate ->
            candidate.sources.any { it.id == "source-b" && it.revision == source.reference.revision } })
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(setOf("goal", "test", "activity", "session", "observation")) })
        compose.openAmbitionCreationDetails() // steps sit behind the simplified atelier details
        compose.onNodeWithTag("ambition-step-path").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-prepare-adoption").performScrollTo().performClick()
        compose.awaitOrDump("P4 prepared without a new goal", 20_000) { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(setOf("goal", "test", "activity", "session", "observation")) })
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("actual adopted ambition page", 20_000) { vm.ambitionPage.value?.isCurrent == true }
        val goal = vm.ambitionPage.value!!.goal
        assertEquals(chosen, goal.ambitionConfiguration)
        assertNotNull(goal.heldPath)
        val app = ApplicationProvider.getApplicationContext<AmbitionPlacementJourneyApplication>()
        val second = Room.databaseBuilder(app, LocalDatabase::class.java, app.databaseName).build()
        try {
            val read = compose.repositoryFixture { Repository(second).readAmbitionPath(goal.id, vm.pack) }
            assertEquals(goal, read.goal)
            val selection = AmbitionProtocols.selections(read.goal, read.facts).getValue(q.requirementId)
            assertEquals("source-b", selection.conditions["declaration_id"])
            assertEquals(source.reference.sourceRequirementId, selection.conditions["source_requirement_id"])
        } finally { second.close() }
        assertEquals(before.filter { it.kind == "goal" }, compose.repositoryFixture { vm.repo.currentKinds(setOf("goal")) }.filter { it.entity in names.keys })
        assertEquals(emptyList<Entry>(), compose.repositoryFixture { vm.repo.currentKinds(setOf("test", "activity", "session", "observation")) })
    }
}
