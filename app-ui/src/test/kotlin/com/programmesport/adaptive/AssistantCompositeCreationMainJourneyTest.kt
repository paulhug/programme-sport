package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.programme.ProgramSheet
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual Main→chat→creator→P4. No preset, backend, native inference, Health SDK or network. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssistantCompositeCreationMainJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val phrase = "Je veux un nouveau programme unique : développé couché 140 kg (actuellement 60 kg) ; " +
        "passer de 6 à 25 tractions ; 100 pompes en 180 s ; améliorer mon grip ; perdre du gras ; améliorer mon cardio. " +
        "Je souhaite relire tous ces axes ensemble puis choisir les mesures qui manquent dans une préparation progressive aux conditions explicites."
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, block: () -> Boolean) = compose.awaitOrDump(label, 30000, block)
    private fun tap(tag: String) {
        ready(tag) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }; node.performClick()
    }
    @Test fun sixRawAxesReachOneActualCreatorAndOnlyTheFreshCorrectedP4CanAdoptThem() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(localAssistantEnabled = false, assistantHealthAccess = false)))
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true))) }
        }
        compose.runOnIdle { vm.cloudPreferences.enabled = false; vm.cloudPreferences.forced = "ENGINE" }
        ready("loaded app") { vm.state.value.loaded && has("nav-assistant") }
        compose.openProductDestination("assistant")
        ready("real assistant") { has("assistant-input") }
        compose.onNodeWithTag("assistant-input").performTextReplacement(phrase)
        tap("assistant-send")
        tap("assistant-action-review")
        ready("actual creator or explicit existing-draft choice") { has("ambition-phrase") || has("assistant-creation-transfer") }
        if (has("assistant-creation-transfer")) tap("assistant-creation-use-phrase")
        ready("complete raw phrase transferred") { vm.ambitionAtelier.presentation.value.phrase == phrase && has("ambition-phrase") }
        compose.onNodeWithTag("ambition-phrase").assertTextContains(phrase)
        assertTrue(vm.state.value.goals.isEmpty()); assertTrue(vm.state.value.sessions.isEmpty()); assertTrue(vm.state.value.activities.isEmpty())
        tap("ambition-confirm-understanding")
        ready("six-axis current path") { vm.ambitionAtelier.presentation.value.path.canRequestAdoption && !vm.ambitionAtelier.busy.value }
        compose.openAmbitionCreationDetails()
        if (compose.onAllNodesWithTag("ambition-step-path").fetchSemanticsNodes().isNotEmpty()) tap("ambition-step-path")
        tap("ambition-prepare-adoption")
        ready("first exact P4") { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertTrue(vm.state.value.goals.isEmpty())
        val oldConfirm = compose.onNodeWithTag("action-confirm").captureApplicationClick()
        // The real editor invalidates that review. A queued old button cannot adopt the old phrase.
        val corrected = phrase.replace("140 kg", "150 kg")
        compose.openAmbitionCreationDetails() // steps sit behind the simplified atelier details
        tap("ambition-step-understood")
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(corrected)
        compose.runOnIdle { oldConfirm() }
        compose.waitForIdle()
        assertNull(vm.ambitionAtelier.action.value)
        assertTrue(vm.state.value.goals.isEmpty())
        tap("ambition-confirm-understanding")
        ready("corrected path relaid from canonical facts") { vm.ambitionAtelier.presentation.value.path.canRequestAdoption && !vm.ambitionAtelier.busy.value }
        compose.openAmbitionCreationDetails()
        if (compose.onAllNodesWithTag("ambition-step-path").fetchSemanticsNodes().isNotEmpty()) tap("ambition-step-path")
        tap("ambition-prepare-adoption")
        ready("fresh corrected P4") { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertTrue(vm.state.value.goals.isEmpty())
        tap("action-confirm")
        ready("one canonical ambition") { vm.state.value.goals.size == 1 }
        val goal = vm.state.value.goals.single()
        assertEquals(corrected, goal.name); assertNotNull(goal.heldPath)
        val sheet = ProgramSheet.parse(goal.name, java.time.LocalDate.now(), vm.pack.exercises)
        assertEquals(6, sheet.goals.size)
        assertEquals(60.0, sheet.goals.single { it.exercise == "bench" }.start!!, 0.0)
        assertEquals(listOf(150.0), sheet.goals.single { it.exercise == "bench" }.targets)
        assertEquals(6.0, sheet.goals.single { it.exercise == "pullup" }.start!!, 0.0)
        assertEquals(listOf(25.0), sheet.goals.single { it.exercise == "pullup" }.targets)
        assertEquals(180, sheet.goals.single { it.exercise == "pushup" }.windowSeconds)
        assertTrue(vm.state.value.activities.isEmpty()); assertTrue(vm.state.value.sessions.isEmpty())
        assertTrue(compose.repositoryFixture { vm.repo.conversation(vm.assistantConversation.value) }.none { it.confirmed })
    }

    @Test fun keepingAnExistingDraftThenReopeningRequiresTheNewChoiceAndRejectsTheOldCallback() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(localAssistantEnabled = false, assistantHealthAccess = false)))
        }
        compose.runOnIdle { vm.cloudPreferences.enabled = false; vm.cloudPreferences.forced = "ENGINE" }
        ready("loaded app") { vm.state.value.loaded && has("nav-assistant") }
        compose.openProductDestination("programs")
        tap("ambition-new")
        ready("existing draft editor") { has("ambition-phrase") && vm.ambitionAtelier.creationInputReady.value }
        val previous = "Je veux courir 10 km et choisir progressivement mon allure."
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(previous)
        tap("ambition-close")
        compose.openProductDestination("assistant")
        ready("assistant") { has("assistant-input") }
        compose.onNodeWithTag("assistant-input").performTextReplacement(phrase)
        tap("assistant-send"); tap("assistant-action-review")
        ready("explicit replacement choice") { has("assistant-creation-transfer") }
        assertEquals(previous, vm.ambitionAtelier.presentation.value.phrase)
        val oldReplace = compose.onNodeWithTag("assistant-creation-use-phrase").captureApplicationClick()
        tap("assistant-creation-keep-draft")
        assertEquals(previous, vm.ambitionAtelier.presentation.value.phrase)
        tap("ambition-close")
        compose.openProductDestination("assistant")
        tap("assistant-action-review")
        ready("fresh replacement choice") { has("assistant-creation-transfer") }
        compose.runOnIdle { oldReplace() }
        compose.waitForIdle()
        assertEquals(previous, vm.ambitionAtelier.presentation.value.phrase)
        compose.onNodeWithTag("assistant-creation-transfer").assertExists()
        tap("assistant-creation-use-phrase")
        ready("full new raw phrase") { vm.ambitionAtelier.presentation.value.phrase == phrase && !has("assistant-creation-transfer") }
        assertTrue(vm.state.value.goals.isEmpty()); assertTrue(vm.state.value.activities.isEmpty()); assertTrue(vm.state.value.sessions.isEmpty())
    }
}
