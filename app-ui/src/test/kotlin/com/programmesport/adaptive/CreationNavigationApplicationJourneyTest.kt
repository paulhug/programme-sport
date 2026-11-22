package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.programmesport.experience.discovery.FirstUse
import com.programmesport.Session
import com.programmesport.Stage
import com.programmesport.Codec
import com.programmesport.Observation
import com.programmesport.Source
import com.programmesport.Origin
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c6.AmbitionAdoption
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Real navigation, disk journal and explicit user gestures. No local-model availability is assumed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class CreationNavigationApplicationJourneyTest {
    @get:org.junit.Rule(order = -10) val firstVisitWelcome = FirstVisitWelcomeRule()
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private val sportingKinds = setOf("goal", "activity", "test", "session", "benchmark", "observation", "pain", "route")
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 20_000, predicate)

    @Test fun emptyJournalReallyShowsTwoWelcomeScreensThenThePhraseAndNeverCreatesAnAmbitionOnPreview() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("welcome on the loaded empty journal") { vm.state.value.loaded && has("creation-welcome") }
        val before = compose.repositoryFixture { vm.repo.currentKinds(sportingKinds) }
        compose.onNodeWithTag("creation-welcome-next").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-phrase").assertDoesNotExist()
        compose.onNodeWithTag("creation-welcome-next").performScrollTo().performClick()
        ready("actual ambition editor after the two welcome screens") { has("ambition-phrase") }
        val memory = PreferencesFirstUseMemory(ApplicationProvider.getApplicationContext())
        assertTrue(FirstUse.TODAY_CALIBRATION.id in memory.closed())
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement("Je veux faire 20 tractions")
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        ready("the real program preview without adoption") {
            !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.presentation.value.understanding.confirmed && has("ambition-path-summary")
        }
        assertNull(vm.ambitionAtelier.action.value)
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(sportingKinds) })
        compose.onNodeWithTag("action-card-done").assertDoesNotExist()
        compose.pressSystemBack()
        ready("Back returns to the phrase rather than closing creation") { has("ambition-phrase") }
        compose.assertTagShowsText("ambition-phrase", "Je veux faire 20 tractions")
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(sportingKinds) })
    }

    @Test fun createGoesDirectlyToThePhraseAndManualCompositionRemainsAnExplicitAdvancedGesture() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("loaded shell") { vm.state.value.loaded && has("nav-training") }
        compose.onNodeWithTag("nav-training").performClick()
        ready("training creation entry") { has("training-home-create") }
        compose.onNodeWithTag("training-home-create").performScrollTo().performClick()
        ready("create opens the phrase directly") { has("ambition-phrase") }
        compose.onNodeWithTag("training-home-create-choices").assertDoesNotExist()
        compose.onNodeWithTag("ambition-close").performScrollTo().performClick()
        ready("training after closing the creation draft") { has("training-home-advanced") && !has("ambition-atelier") }
        compose.onNodeWithTag("training-home-advanced").performScrollTo().performClick()
        compose.onNodeWithText("Composer une séance à la main").performScrollTo().performClick()
        ready("real manual session editor") { has("studio") }
        compose.onNodeWithTag("studio-close").performClick()
        assertTrue(vm.state.value.goals.isEmpty())
        assertTrue(vm.state.value.sessions.isEmpty())
    }

    @Test fun contextualQuestionsReturnToTheirRealScreenAndReplaceThePreviousDraftWithoutSending() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("loaded shell") { vm.state.value.loaded && has("nav-training") }
        val before = compose.repositoryFixture { vm.repo.currentKinds(sportingKinds) }
        compose.onNodeWithTag("nav-training").performClick()
        ready("contextual training entry") { has("ask-assistant-context") }
        compose.onNodeWithTag("ask-assistant-context").performClick()
        ready("assistant with training return and new question") {
            has("assistant-origin-back") && vm.assistantDraft.contains("ma prochaine séance")
        }
        compose.onNodeWithTag("assistant-origin-back").performClick()
        ready("actual training restored") { has("training-home-create") && !has("assistant-input") }
        compose.openProductDestination("settings")
        compose.onNodeWithTag("settings-backup").performScrollTo().performClick()
        ready("real unified backup screen") { has("unified-backup-create") && has("ask-assistant-context") }
        compose.onNodeWithTag("ask-assistant-context").performClick()
        ready("backup question replaces the previous training draft") {
            has("assistant-origin-back") && vm.assistantDraft == AssistantScreenQuestions.backup.prompt
        }
        compose.onNodeWithTag("assistant-origin-back").performClick()
        ready("exact backup screen restored") { has("unified-backup-create") && !has("assistant-input") }
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(sportingKinds) })
        assertNull(vm.assistantPending.value)
        assertTrue(compose.repositoryFixture { vm.repo.currentKinds(setOf("assistant_turn")) }.isEmpty())
    }

    @Test fun assistantOpeningActionsReachTheRealHealthAndBackupDestinationsWithoutChangingSportingFacts() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("loaded shell") { vm.state.value.loaded && has("nav-assistant") }
        vm.cloudPreferences.enabled = false
        vm.cloudPreferences.forced = "ENGINE"
        val before = compose.repositoryFixture { vm.repo.currentKinds(sportingKinds) }
        val routes = listOf(
            Triple("Ouvre Santé", "Ouvrir Santé", "health-2027"),
            Triple("Ouvre la sauvegarde", "Ouvrir la sauvegarde manuelle", "unified-backup-create"),
        )
        routes.forEach { (prompt, label, destination) ->
            compose.openProductDestination("assistant")
            ready("assistant composer for $destination") { has("assistant-input") }
            compose.onNodeWithTag("assistant-input").performTextReplacement(prompt)
            val turns = vm.assistantTurns.value
            compose.onNodeWithTag("assistant-send").performClick()
            ready("deterministic opening action for $destination") {
                vm.assistantPending.value == null && vm.assistantTurns.value > turns && has("assistant-thread")
            }
            compose.onNodeWithTag("assistant-thread").performScrollToNode(hasText(label))
            compose.onNodeWithText(label).performClick()
            ready("real destination $destination") { has(destination) && !has("assistant-input") }
            assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(sportingKinds) })
        }
    }

    @Test fun threeSkippedQuestionsStaySkippedAfterClosingAndActivityRecreation() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("loaded shell") { vm.state.value.loaded && has("nav-training") }
        compose.onNodeWithTag("nav-training").performClick()
        ready("creation entry") { has("training-home-create") }
        compose.onNodeWithTag("training-home-create").performScrollTo().performClick()
        ready("phrase editor") { has("ambition-phrase") }
        val phrase = "Je veux faire 20 tractions, courir 10 km en 45 minutes et perdre 5 kg"
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(phrase)
        repeat(3) { compose.onNodeWithText("Passer cette question").performScrollTo().performClick() }
        compose.onNodeWithTag("ambition-questions").assertDoesNotExist()
        compose.onNodeWithTag("ambition-close").performScrollTo().performClick()
        ready("creation closed") { !has("ambition-atelier") }
        compose.onNodeWithTag("training-home-create").performScrollTo().performClick()
        ready("same phrase resumed") { has("ambition-phrase") }
        compose.onNodeWithTag("ambition-phrase").assertTextContains(phrase)
        compose.onNodeWithTag("ambition-questions").assertDoesNotExist()
        compose.activityRule.scenario.recreate()
        ready("same creation after Activity recreation") { has("ambition-phrase") }
        compose.onNodeWithTag("ambition-phrase").assertTextContains(phrase)
        compose.onNodeWithTag("ambition-questions").assertDoesNotExist()
        assertTrue(vm.state.value.goals.isEmpty())
    }

    @Test fun aNewLiveSessionDoesNotHijackTheAssistantAndReturnReopensTheExactFinishedSourceAfterRotation() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("loaded shell") { vm.state.value.loaded && has("nav-training") }
        val now = System.currentTimeMillis()
        val plan = vm.pack.templates.first { it.id == "foundation" }.copy(id = "synthetic-old-plan", name = "SYNTHÉTIQUE · ancienne séance")
        val old = Session("synthetic-old-session", plan, now, plan.steps.first().id, stage = Stage.WORK)
        compose.repositoryFixture { vm.repo.put("session", old.id, Codec.json.encodeToString(old), now) }
        ready("real original live session") { vm.state.value.live?.id == old.id && has("training-ask") }
        compose.onNodeWithTag("training-ask").performScrollTo().performClick()
        ready("question about the original session") { has("assistant-origin-back") && has("assistant-input") }
        compose.activityRule.scenario.recreate()
        ready("contextual return retained after rotation") { has("assistant-origin-back") }
        val newPlan = plan.copy(id = "synthetic-new-plan", name = "SYNTHÉTIQUE · nouvelle séance")
        val next = Session("synthetic-new-session", newPlan, now + 2_000, newPlan.steps.first().id, stage = Stage.WORK)
        compose.repositoryFixture {
            vm.repo.put("session", old.id, Codec.json.encodeToString(old.copy(finished = now + 1_000)), now + 1_000)
            vm.repo.put("session", next.id, Codec.json.encodeToString(next), now + 2_000)
        }
        ready("new canonical session without interrupting the question") { vm.state.value.live?.id == next.id && has("assistant-input") }
        compose.onNodeWithTag("training-live").assertDoesNotExist()
        compose.onNodeWithTag("assistant-origin-back").performClick()
        ready("the exact source now opens its completed recap") { has("training-recap") }
        compose.onAllNodes(hasText("SYNTHÉTIQUE · ancienne séance", substring = true) and hasAnyAncestor(hasTestTag("training-recap"))).onFirst().assertExists()
        compose.onNodeWithTag("training-live").assertDoesNotExist()
        assertEquals(next.id, vm.state.value.live?.id)
    }

    @Test fun replacingDataWithTheSameObservationIdCannotResurrectItsOldMountedEditAfterRotation() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("loaded shell") { vm.state.value.loaded && has("nav-training") }
        val now = System.currentTimeMillis()
        val old = Observation("synthetic-weight-source", "weight", 80.0, "kg", now - 1_000, "UTC",
            Source(Origin.MANUAL, "SYNTHETIC balance", at = now - 1_000))
        val goal = compose.repositoryFixture {
            vm.repo.put("observation", old.id, Codec.json.encodeToString(old), old.at)
            val project = CheminProjector.project(AmbitionUnderstanding.understand("Je veux perdre 5 kg"), vm.repo.ambitionFacts(vm.pack))
            AmbitionAdoption.goal(project, 0, now).also { vm.repo.createGoals(listOf(it)) }
        }
        fun openSource() {
            compose.openProductDestination("programs")
            compose.onNodeWithTag("ambition-goal-${goal.id}").performScrollTo().performClick()
            ready("current weight source in the real ambition") { has("ambition-progress-open-source") }
            compose.onNodeWithTag("ambition-progress-open-source").performScrollTo().performClick()
            ready("exact observation editor") { compose.onAllNodesWithText("Corriger la mesure").fetchSemanticsNodes().isNotEmpty() }
        }
        ready("canonical ambition loaded") { vm.state.value.goals.any { it.id == goal.id } }
        openSource()
        compose.onNodeWithText("Valeur en kg").performScrollTo().performTextReplacement("81")
        compose.activityRule.scenario.recreate()
        ready("same unsaved edit retained in RAM after rotation") { compose.onAllNodesWithText("Corriger la mesure").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Valeur en kg").assertTextContains("81")
        val replacement = old.copy(value = 70.0)
        compose.repositoryFixture { vm.repo.put("observation", old.id, Codec.json.encodeToString(replacement), old.at) }
        ready("replacement canonical payload with the exact same entity id") { vm.state.value.observations.single { it.id == old.id }.value == 70.0 }
        // Existing host invalidation signal, as used by restore/reset. No backup implementation is exercised here.
        compose.runOnIdle { vm.dataEpoch.value++ }
        ready("old generation form is discarded") { compose.onAllNodesWithText("Corriger la mesure").fetchSemanticsNodes().isEmpty() }
        openSource()
        compose.onNodeWithText("Valeur en kg").assertTextContains("70")
        compose.onNodeWithText("81", substring = false).assertDoesNotExist()
        assertEquals(70.0, compose.repositoryFixture {
            Codec.json.decodeFromString<Observation>(vm.repo.currentKinds(setOf("observation")).single { it.entity == old.id }.payload).value
        }, 0.0)
    }
}
