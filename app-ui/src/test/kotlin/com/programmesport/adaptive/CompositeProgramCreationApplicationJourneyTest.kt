package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.programme.ProgramSheet
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** The real Create/P4 source is attached once, without translating its clauses into duplicate Goals. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class CompositeProgramCreationApplicationJourneyTest {
    @get:org.junit.Rule(order = -10) val firstVisitWelcome = FirstVisitWelcomeRule()
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 20_000, predicate)
    private fun click(label: String) = compose.onAllNodesWithText(label).onLast().performScrollTo().performClick()

    @Test fun createCompositeConfirmOnceThenGroupTheSameSourceAfterChildCancelAndRotation() {
        var vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("initial journal") { vm.state.value.loaded && has("nav-training") }
        val now = System.currentTimeMillis()
        compose.repositoryFixture {
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC",
                weeklyMinutes = (1..7).associateWith { 180 })), now)
        }
        if (has("creation-welcome")) {
            compose.onNodeWithTag("creation-welcome-next").performScrollTo().performClick()
            compose.onNodeWithTag("creation-welcome-next").performScrollTo().performClick()
        } else {
            compose.onNodeWithTag("nav-training").performClick()
            ready("one Create entry") { has("training-home-create") }
            compose.onNodeWithTag("training-home-create").performScrollTo().performClick()
        }
        ready("free phrase") { has("ambition-phrase") }
        val phrase = "Je veux faire 140 kg au développé couché et faire 25 tractions."
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(phrase)
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        ready("composite proposal") { vm.ambitionAtelier.presentation.value.path.canRequestAdoption }
        assertTrue(vm.ambitionAtelier.clarifications.value.questions.size <= 3)
        compose.onNodeWithTag("ambition-prepare-adoption").performScrollTo().performClick()
        ready("one explicit P4") { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertTrue(vm.state.value.goals.isEmpty())
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        ready("adopted composite") { vm.state.value.goals.size == 1 && has("ambition-detail") }
        val original = vm.state.value.goals.single()
        assertEquals(phrase, original.name)
        assertTrue(ProgramSheet.read(original, LocalDate.now(ZoneOffset.UTC), vm.pack.exercises, ZoneOffset.UTC).goals.size >= 2)
        val sourceHead = compose.repositoryFixture { vm.repo.currentKinds(setOf("goal")) }.single()
        val sportBefore = compose.repositoryFixture { vm.repo.currentKinds(setOf("activity", "session", "test", "observation", "benchmark")) }
        ready("adoption notice completed") { vm.message.value == null }
        compose.openProductDestination("settings")
        click("Gérer les programmes d'objectifs")
        click("Créer un programme")
        compose.onNodeWithText("Titre du programme").performScrollTo().performTextReplacement("Un cap composite")
        click("Rattacher · $phrase")
        compose.onNodeWithContentDescription("Modifier · $phrase").performScrollTo().performClick()
        compose.onNodeWithText("Réglages de l’ambition dans ce programme").assertExists()
        compose.onNodeWithText("Unité").assertDoesNotExist()
        click("Appliquer au brouillon")
        click("Sport ou compétence libre")
        compose.onNodeWithText("Sport, activité ou compétence").performScrollTo().performTextReplacement("Ajout finalement abandonné")
        compose.onAllNodesWithText("Fermer").onLast().performClick()
        click("Abandonner")
        compose.activityRule.scenario.recreate()
        vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("private creation draft after rotation") { has("program-composer-v2") && vm.state.value.loaded }
        compose.onNodeWithText("Titre du programme").performScrollTo().assertTextContains("Un cap composite")
        compose.onNodeWithText("1. $phrase").performScrollTo().assertExists()
        assertTrue(vm.state.value.goalPrograms.isEmpty())
        assertEquals(original, vm.state.value.goals.single())
        click("Créer le programme et ses objectifs")
        ready("one committed group and current detail") { !vm.busy.value && vm.state.value.goalPrograms.size == 1 && !has("program-composer-v2") }
        val program = vm.state.value.goalPrograms.single()
        val attached = vm.state.value.goals.single()
        assertEquals(listOf(original.id), program.goalOrder)
        assertEquals(original.copy(programId = program.id, modified = attached.modified), attached)
        assertEquals(original.heldPath, attached.heldPath)
        assertEquals(original.ambitionConfiguration, attached.ambitionConfiguration)
        val currentHead = compose.repositoryFixture { vm.repo.currentKinds(setOf("goal")) }.single()
        assertEquals(sourceHead.source, currentHead.source)
        assertEquals(sourceHead.sourceId, currentHead.sourceId)
        assertEquals(sportBefore, compose.repositoryFixture { vm.repo.currentKinds(setOf("activity", "session", "test", "observation", "benchmark")) })
        compose.onNodeWithText("Retour aux programmes").assertExists()
        ready("creation notice completed") { vm.message.value == null }
        click("Retour aux programmes")
        compose.onNodeWithTag("goal-program-${program.id}").performScrollTo().assertExists()
        assertEquals(1, vm.state.value.goals.size)
        assertEquals(1, vm.state.value.goalPrograms.size)
    }
}
