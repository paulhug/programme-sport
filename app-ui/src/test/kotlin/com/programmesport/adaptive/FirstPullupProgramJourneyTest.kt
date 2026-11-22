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
        compose.onNodeWithText("Voir les préparations et objectifs existants").performScrollTo().assertIsDisplayed().performClick()
        // GK-107-04 : attendre que le bouton « Passer le test » existe dans l'arbre fusionné (vrai rendu du catalogue)
        // avant de faire défiler ; sans attente, la ligne n'est parfois encore que dans l'arbre non fusionné.
        compose.awaitOrDump("catalogue Programmes rendu") {
            compose.onAllNodesWithTag("program-catalog-open-pullup_max").fetchSemanticsNodes().isNotEmpty()
        }
        compose.openCatalogEntry("pullup_max")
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
            compose.onAllNodesWithTag("program-catalog-open-pullup_max").fetchSemanticsNodes().isNotEmpty()
        }
        compose.openCatalogEntry("pullup_max")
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
        // GK-107-03 — instrumentation conservée : état et révision avant l'action, commande envoyée, décision du runtime
        // (compteurs command_*), retour onSaved et publication de l'état suivant dans vm.state (lignes « GK10703 »).
        var sequence = 0
        fun rev(x: Session?) = x?.let { SessionRevision.of(it).take(12) } ?: "-"
        fun log(line: String) = println("GK10703 t=${System.nanoTime() / 1_000_000} $line")
        fun decisions() = vm.activeSession.runtime.diagnostics.snapshot().filterKeys { it.startsWith("command_") }
        fun act(kind: ActionKind, result: SetResult? = null) {
            val n = ++sequence
            // Aucune lecture du dépôt avant l'envoi : elle retarderait la commande et masquerait la course.
            val ui = vm.state.value.live
            log("#$n AVANT $kind ui.rev=${rev(ui)} ui.stage=${ui?.stage} ui.current=${ui?.current} ui.actual=${ui?.actual?.size} busy=${vm.busy.value}")
            val before = decisions()
            var committed = false
            compose.runOnIdle {
                vm.message.value = null
                log("#$n ENVOI $kind expectedRevision=${rev(vm.state.value.live)} result=${result?.id}")
                vm.action(kind, result, onSaved = { committed = true; log("#$n ONSAVED $kind") })
            }
            compose.awaitOrDump("engagement de $kind") { (committed || vm.message.value != null) && !vm.busy.value }
            val after = decisions()
            log("#$n DECISION $kind ${after.filter { (k, v) -> before[k] != v }} message=${vm.message.value}")
            assertTrue("#$n $kind non engagée : ${after.filter { (k, v) -> before[k] != v }} ${vm.message.value}", committed)
            // GK-107-03, correction : vm.action() lit vm.state.value.live, publié depuis Room de façon asynchrone, et y
            // attache la révision attendue. onSaved signale l'écriture, pas la publication. Sans attendre, la commande
            // suivante part d'un état périmé et le dépôt la refuse à juste titre (STALE). On attend donc l'événement réel :
            // l'état publié porte la révision durable que le dépôt vient d'engager. Aucun délai fixe.
            val head = requireNotNull(compose.repositoryFixture { vm.repo.activeSession() })
            log("#$n PUBLICATION-ATTENDUE durable.rev=${rev(head)} ui.rev=${rev(vm.state.value.live)}")
            compose.awaitOrDump("publication de l'état engagé après $kind") {
                vm.state.value.live?.let(SessionRevision::of) == SessionRevision.of(head)
            }
            log("#$n PUBLIEE ui.rev=${rev(vm.state.value.live)}")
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
        // GK-107-05 : le champ prérempli porte « Prise : plus large que les épaules. » ; l'assertion compare un fragment.
        compose.onNodeWithText("Conditions à reproduire").assertTextContains("plus large que les épaules", substring = true)
        compose.onNodeWithText("Retour à Programmes").performScrollTo().performClick()
        compose.awaitOrDump("retour au catalogue initial") {
            compose.onAllNodesWithTag("program-catalog-open-pullup_max").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, vm.state.value.activities.size)
    }
    @Test fun aValidateBuiltFromAnUnpublishedStateIsRefusedAndNeverValidatesTwice() {
        val vm = model()
        openPullup()
        compose.onNodeWithTag("benchmark-first-assessment").performScrollTo().performClick()
        compose.onNodeWithText("Une barre de traction est disponible ici").performScrollTo().performClick()
        compose.onNodeWithTag("first-pullup-grip-WIDER").performScrollTo().performClick()
        compose.onNodeWithTag("first-pullup-strict").performScrollTo().performClick()
        compose.onNodeWithTag("first-pullup-preview").performScrollTo().performClick()
        compose.onNodeWithTag("training-start").performClick()
        compose.awaitOrDump("séance ordinaire réellement démarrée") {
            vm.state.value.live?.plan?.id == "first-markers-pullup" && !vm.busy.value
        }
        val runtime = vm.activeSession.runtime
        val before = requireNotNull(compose.repositoryFixture { vm.repo.activeSession() })
        val step = before.plan.steps.first { it.id == before.current }
        fun result(id: String) = com.programmesport.experience.training.SetDraft.seed(step, 1, null).build(id, System.currentTimeMillis())!!
        val first = runtime.action(before, ActionKind.VALIDATE, result("synthetic-first"))
        assertEquals(RuntimeCommandStatus.APPLIED, compose.repositoryFixture { runtime.command(first) })
        // Même geste rejoué (même identité d'action) : REPLAY, aucune seconde série.
        assertEquals(RuntimeCommandStatus.REPLAY, compose.repositoryFixture { runtime.command(first) })
        // Nouveau geste construit sur l'état d'avant la première validation : refusé, jamais une seconde validation.
        val stale = runtime.action(before, ActionKind.VALIDATE, result("synthetic-second"))
        assertEquals(RuntimeCommandStatus.STALE, compose.repositoryFixture { runtime.command(stale) })
        val after = requireNotNull(compose.repositoryFixture { vm.repo.activeSession() })
        assertEquals(listOf("synthetic-first"), after.actual.map { it.id })
        assertTrue(first.action.id in after.actions)
        assertFalse(stale.action.id in after.actions)
        assertTrue(vm.state.value.activities.isEmpty())
    }
}
