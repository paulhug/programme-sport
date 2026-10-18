package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class FirstPullupProgramJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun model(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.awaitOrDump("journal initial chargé") { vm.state.value.loaded && vm.state.value.emptyExceptTodayEditorial }
        return vm
    }
    private fun openPullup() {
        compose.openProductDestination("programs")
        compose.onNodeWithTag("program-test-pullup_max").performScrollTo().performClick()
        compose.awaitOrDump("protocole de tractions ouvert") {
            compose.onAllNodesWithText("Retour à Programmes").fetchSemanticsNodes().isNotEmpty()
        }
    }
    @Test fun naturalProgramEntryOffersAssessmentAndReturnsWithoutWritingASession() {
        val vm = model()
        openPullup()
        compose.onNodeWithText("D'abord, un repère facile").assertExists()
        compose.onNodeWithText("Conditions à reproduire").assertDoesNotExist()
        compose.onNodeWithTag("benchmark-first-assessment").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithTag("first-pullup-strict").performScrollTo().assertIsNotSelected()
        compose.onNodeWithTag("first-pullup-preview").assertDoesNotExist()
        compose.onNodeWithText("Retour à Programmes").performScrollTo().performClick()
        compose.awaitOrDump("catalogue Programmes conservé") {
            compose.onAllNodesWithTag("program-test-pullup_max").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("program-test-pullup_max").performScrollTo().performClick()
        compose.awaitOrDump("réouverture sans résultat inventé") {
            compose.onAllNodesWithText("D'abord, un repère facile").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(vm.state.value.sessions.isEmpty())
        assertTrue(vm.state.value.activities.isEmpty())
        assertTrue(vm.state.value.tests.isEmpty())
    }
    @Test fun admissibleRecordedReferenceOpensTheActualPreparationForm() {
        val vm = model()
        val at = System.currentTimeMillis() - 60_000
        val plan = FirstAssessment.build(vm.pack, vm.state.value.input(vm.pack).copy(equipment = vm.pack.equipment.map { it.copy(confirmed = true) }), at,
            FirstAssessment.GripWidth(FirstAssessment.GripCategory.WIDER), FirstAssessment.DeclaredTechnique(true)).plan!!
        val step = plan.steps.first { it.block == Block.MAIN }
        val session = SessionReducer.start("synthetic-reference", plan, at).copy(finished = at + 30_000, stage = Stage.COMPLETE,
            actual = (1..2).map { n -> SetResult("r$n", step.id, "pullup", Block.MAIN, n, at + n * 1000,
                step.load, reps = 2, rir = 3, techniqueOk = true, realRest = 120) })
        val activity = SessionReducer.activity(session, "UTC")
        compose.repositoryFixture { vm.repo.put("activity", activity.id, Codec.json.encodeToString(activity), activity.at) }
        compose.awaitOrDump("référence engagée dans le journal") { vm.state.value.activities.any { it.id == activity.id } }
        openPullup()
        compose.onNodeWithText("Conditions à reproduire").performScrollTo().assertExists()
        compose.onNodeWithTag("benchmark-first-assessment").assertDoesNotExist()
        compose.onNodeWithText("Commencer la préparation").performScrollTo().assertIsNotEnabled()
        assertTrue(vm.state.value.tests.isEmpty())
    }
    @Test fun completedAssessmentShowsActualReferenceThenReturnsToItsTestAndPrograms() {
        val vm = model()
        openPullup()
        compose.onNodeWithTag("benchmark-first-assessment").performScrollTo().performClick()
        compose.onNodeWithText("Une barre de traction est disponible ici").performScrollTo().performClick()
        compose.onNodeWithTag("first-pullup-grip-WIDER").performScrollTo().performClick()
        compose.onNodeWithTag("first-pullup-strict").performScrollTo().performClick()
        compose.onNodeWithTag("first-pullup-preview").performScrollTo().performClick()
        compose.onNodeWithTag("training-start").performClick()
        compose.awaitOrDump("séance ordinaire réellement démarrée") {
            vm.state.value.live?.plan?.id == "first-markers-pullup" && !vm.busy.value &&
                compose.onAllNodesWithTag("training-live").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(vm.state.value.activities.isEmpty())
        val id = vm.state.value.live!!.id
        val plan = vm.state.value.live!!.plan
        // Séries synthétiques explicitement déclarées via le vrai runtime ; aucune durée d'attente inventée.
        // GK-107-03 — INSTRUMENTATION (diagnostic) : état et révision avant l'action, commande envoyée, décision du
        // runtime (compteurs command_*), retour onSaved et publication de l'état suivant dans vm.state.
        var sequence = 0
        fun rev(x: Session?) = x?.let { SessionRevision.of(it).take(12) } ?: "-"
        fun log(line: String) = println("GK10703 t=${System.nanoTime() / 1_000_000} $line")
        fun decisions() = vm.activeSession.runtime.diagnostics.snapshot().filterKeys { it.startsWith("command_") }
        fun act(kind: ActionKind, result: SetResult? = null) {
            val n = ++sequence
            // Timing d'origine : aucune lecture du dépôt entre onSaved et l'envoi suivant (elle masquerait la course).
            val ui = vm.state.value.live
            log("#$n AVANT $kind ui.rev=${rev(ui)} ui.stage=${ui?.stage} ui.current=${ui?.current} ui.actual=${ui?.actual?.size} busy=${vm.busy.value}")
            val before = decisions()
            var committed = false
            compose.runOnIdle {
                vm.message.value = null
                log("#$n ENVOI $kind expectedRevision=${rev(vm.state.value.live)} result=${result?.id}")
                vm.action(kind, result, onSaved = { committed = true; log("#$n ONSAVED $kind ui.rev(au rappel)=${rev(vm.state.value.live)} ui.actual=${vm.state.value.live?.actual?.size}") })
            }
            compose.awaitOrDump("engagement de $kind") { (committed || vm.message.value != null) && !vm.busy.value }
            val after = decisions()
            log("#$n DECISION $kind ${after.filter { (k, v) -> before[k] != v }} message=${vm.message.value}")
            log("#$n PUBLICATION ui.rev=${rev(vm.state.value.live)} (sans lecture du dépôt)")
            if (!committed) {
                val head = compose.repositoryFixture { vm.repo.activeSession() }
                log("#$n REFUS durable.rev=${rev(head)} durable.stage=${head?.stage} durable.actual=${head?.actual?.size} ui.rev=${rev(vm.state.value.live)}")
            }
            assertTrue("#$n $kind non engagée : ${after.filter { (k, v) -> before[k] != v }} ${vm.message.value}", committed)
        }
        plan.steps.forEach { step -> repeat(step.sets) { index ->
            val base = com.programmesport.experience.training.SetDraft.seed(step, index + 1, null)
            val draft = if (step.block == Block.MAIN) base.withRir(3).withTechnique(true).withRealRest(120) else base
            act(ActionKind.VALIDATE, draft.build("synthetic-${step.id}-$index", System.currentTimeMillis())!!)
            act(ActionKind.READY)
        } }
        compose.onNodeWithTag("training-finish").performScrollTo().performClick()
        compose.onNodeWithTag("training-finish-confirm").performClick()
        compose.awaitOrDump("bilan de la première évaluation") {
            compose.onAllNodesWithTag("first-pullup-retained").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("first-pullup-repetitions").assertTextEquals("4 répétitions réellement validées")
        assertTrue(vm.state.value.tests.isEmpty())
        assertEquals(id, vm.state.value.activities.single().sources.single().recordId)
        compose.onNodeWithText("Préparer le test de tractions").performScrollTo().performClick()
        compose.awaitOrDump("retour au test initial") {
            compose.onAllNodesWithText("Conditions à reproduire").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Conditions à reproduire").assertTextContains("plus large que les épaules")
        compose.onNodeWithText("Retour à Programmes").performScrollTo().performClick()
        compose.awaitOrDump("retour au catalogue initial") {
            compose.onAllNodesWithTag("program-test-pullup_max").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, vm.state.value.activities.size)
    }
}
