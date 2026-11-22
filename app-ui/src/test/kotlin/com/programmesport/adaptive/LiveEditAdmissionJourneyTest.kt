package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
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
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveEditAdmissionJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun tap(tag: String) {
        compose.awaitOrDump(tag, 30_000) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
    }
    private fun choose(label: String, option: String) {
        tap("choice-$label")
        compose.onNode(hasText(option) and hasClickAction() and hasAnyAncestor(isPopup())).performScrollTo().performClick()
    }
    private fun start(dependent: Boolean = false, loaded: Boolean = false): Session {
        val model = vm()
        val base = model.pack.templates.single { it.id == "foundation" }
        val warm = base.steps.first { it.block == Block.WARMUP }
        val work = if (loaded) Step("SYNTHETIC-admit-bench", "bench", Block.MAIN, 3, reps = 6, rest = 90,
            tempo = "2 / 1 / 2", rir = 4, load = Load(LoadKind.BAR_TOTAL, 40.0, "bar20", 20.0),
            dependsOn = setOf(warm.id), instruction = "Consigne synthétique", purpose = "Revue synthétique")
        else base.steps.single { it.exercise == "wall_pushup" }.copy(sets = 4, rest = 90, dependsOn = setOf(warm.id))
        val future = base.steps.single { it.exercise == "squat" }.copy(id = "SYNTHETIC-admit-squat", dependsOn = setOf(warm.id))
        val other = base.steps.single { it.exercise == "bridge" }.copy(id = "SYNTHETIC-admit-dependent",
            dependsOn = if (dependent) setOf(future.id) else setOf(warm.id))
        val extra = other.copy(id = "SYNTHETIC-admit-independent", sets = 1, dependsOn = setOf(warm.id))
        val plan = base.copy(id = "SYNTHETIC-admission-plan", calibration = loaded,
            steps = listOf(warm, work, future, other) + (if (dependent) listOf(extra) else emptyList()) + base.steps.last { it.block == Block.COOLDOWN })
        val clock = model.activeSession.runtime.clock.now()
        val source = SessionReducer.start("SYNTHETIC-admission-session", plan, clock.wall, clock).copy(
            current = work.id, stage = Stage.WORK, done = setOf(warm.id))
        compose.repositoryFixture {
            model.repo.reset()
            model.pack.equipment.forEach { gear -> model.repo.put("equipment", gear.id,
                Codec.json.encodeToString(if (gear.id == "bar20") gear.copy(confirmed = true, values = listOf(40.0, 60.0)) else gear.copy(confirmed = true)), clock.wall) }
            model.repo.start(source, Decision("SYNTHETIC-admission-start", clock.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(source.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("séance réelle", 30_000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        tap("training-validate")
        compose.awaitOrDump("première série réelle", 30_000) { model.state.value.live?.actual?.size == 1 && !model.busy.value }
        return source
    }
    private fun editor() {
        tap("training-tools"); tap("training-adapt")
        compose.awaitOrDump("éditeur prêt", 30_000) { has("live-session-editor-v2") && !vm().busy.value }
    }
    private fun review() {
        compose.awaitOrDump("proposition préparée", 30_000) { !vm().busy.value && has("live-edit-check") }
        tap("live-edit-check")
        compose.awaitOrDump("revue complète", 30_000) { has("live-edit-final-plan") && has("live-edit-apply") && !vm().busy.value }
    }
    private fun sports() = compose.repositoryFixture { vm().repo.currentKinds(setOf("session", "activity", "decision")) }

    @Test fun partialReplacementReopensOnItsRemainingTargetAndCancelThenConfirmPreserveTheHistoricMeasure() {
        val initial = start()
        val old = initial.plan.steps.single { it.id == initial.current }
        tap("training-rail-${old.id}")
        val oldReplace = compose.onNodeWithTag("training-replace-${old.id}").performScrollTo().capturedClick()
        tap("training-fatigue"); tap("training-adaptation-review"); tap("training-adaptation-apply")
        compose.awaitOrDump("remplacement partiel canonique", 30_000) { vm().state.value.live?.retired?.contains(old.id) == true && !vm().busy.value }
        val adapted = requireNotNull(vm().state.value.live)
        val replacement = adapted.plan.steps.single { it.id == adapted.current }
        val fact = adapted.actual.single()
        val before = sports()
        compose.runOnIdle { oldReplace() }
        // V1.1 rule (decided 15/11): a callback from before the adaptation is refused upstream; nothing opens or writes.
        compose.waitForIdle()
        assertFalse(has("live-edit-target-unavailable"))
        assertEquals(before, sports())
        // The person then adapts the remaining target from its current, freshly rendered button.
        tap("training-rail-${replacement.id}")
        tap("training-replace-${replacement.id}")
        compose.awaitOrDump("éditeur ouvert sur la cible restante", 30_000) { has("live-edit-check") && !vm().busy.value }
        tap("choice-Étape à adapter")
        val historicLabel = "${initial.plan.steps.indexOf(old) + 1}. ${vm().pack.exercises.single { it.id == old.exercise }.fr}"
        compose.onNode(hasText(historicLabel, substring = true) and hasAnyAncestor(isPopup())).assertDoesNotExist()
        val currentLabel = "${adapted.plan.steps.indexOf(replacement) + 1}. ${vm().pack.exercises.single { it.id == replacement.exercise }.fr}"
        compose.onNode(hasText(currentLabel, substring = true) and hasAnyAncestor(isPopup())).performClick()
        review()
        assertEquals(before, sports())
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithText("Abandonner").performClick()
        assertEquals(adapted, vm().state.value.live); assertEquals(before, sports())
        editor(); review(); tap("live-edit-apply")
        compose.awaitOrDump("deuxième adaptation confirmée", 30_000) { vm().state.value.live?.retired?.contains(replacement.id) == true && !vm().busy.value }
        val final = requireNotNull(vm().state.value.live)
        assertEquals(adapted.actual, final.actual); assertEquals(adapted.timer, final.timer)
        assertTrue(old.id in final.retired && replacement.id in final.retired)
        assertEquals(final.plan.steps.size, final.plan.steps.map { it.id }.distinct().size)
        assertEquals(adapted.actual.single().load, final.actual.single().load)
        tap("training-rail-${old.id}"); tap("training-live-correct-${fact.id}")
        compose.onNodeWithTag("training-correction").assertExists()
        tap("training-correct-cancel")
        assertEquals(final.actual, vm().state.value.live!!.actual)
        assertNull(final.finished)
    }

    @Test fun prerequisiteTargetsAndImpossibleArrowsAreAbsentWhileAValidReorderRequiresItsWholePlanReview() {
        start(dependent = true)
        val source = requireNotNull(vm().state.value.live)
        val future = source.plan.steps.single { it.id == "SYNTHETIC-admit-squat" }
        editor(); choose("Modification", "Retirer la suite d’un exercice")
        tap("choice-Étape à adapter")
        val label = "${source.plan.steps.indexOf(future) + 1}. ${vm().pack.exercises.single { it.id == future.exercise }.fr}"
        compose.onNode(hasText(label, substring = true) and hasAnyAncestor(isPopup())).assertDoesNotExist()
        val available = source.plan.steps.single { it.id == source.current }
        val current = "${source.plan.steps.indexOf(available) + 1}. ${vm().pack.exercises.single { it.id == available.exercise }.fr}"
        compose.onNode(hasText(current, substring = true) and hasAnyAncestor(isPopup())).performClick()
        choose("Modification", "Changer l’ordre")
        compose.onNodeWithTag("move-down-${future.id}").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("move-up-SYNTHETIC-admit-dependent").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("move-down-SYNTHETIC-admit-independent").performScrollTo().assertIsNotEnabled()
        val before = sports()
        tap("move-up-SYNTHETIC-admit-independent")
        review()
        assertEquals(before, sports()); assertEquals(source, vm().state.value.live)
        tap("live-edit-apply")
        compose.awaitOrDump("ordre réellement changé", 30_000) { vm().state.value.live?.plan?.steps?.map { it.id } != source.plan.steps.map { it.id } && !vm().busy.value }
        val final = requireNotNull(vm().state.value.live)
        assertEquals(source.plan.steps.toSet(), final.plan.steps.toSet())
        assertEquals(source.actual, final.actual); assertEquals(source.timer, final.timer); assertEquals(source.current, final.current)
        assertTrue(final.plan.steps.indexOfFirst { it.id == future.id } < final.plan.steps.indexOfFirst { it.id == "SYNTHETIC-admit-dependent" })
    }

    @Test fun changingEquipmentRevokesReviewAndKeepsDraftUntilTheUserReselectsTheActualConvention() {
        start(loaded = true)
        val source = requireNotNull(vm().state.value.live)
        editor(); review()
        val oldApply = compose.onNodeWithTag("live-edit-apply").capturedClick()
        compose.repositoryFixture {
            val gear = vm().state.value.equipment.single { it.id == "bar20" }.copy(tare = 25.0)
            vm().repo.put("equipment", gear.id, Codec.json.encodeToString(gear))
        }
        compose.awaitOrDump("matériel actualisé", 30_000) { vm().state.value.equipment.any { it.id == "bar20" && it.tare == 25.0 } && has("live-edit-equipment-changed") }
        compose.onNodeWithTag("live-edit-review-v2").assertDoesNotExist()
        val before = sports()
        compose.runOnIdle { oldApply() }
        compose.awaitOrDump("ancienne revue refusée", 30_000) { !vm().busy.value }
        assertEquals(before, sports()); assertEquals(source, vm().state.value.live)
        tap("live-edit-check")
        compose.awaitOrDump("convention à relire", 30_000) { !vm().busy.value && has("live-edit-equipment-changed") }
        compose.onNodeWithTag("live-edit-apply").assertDoesNotExist()
        val name = vm().state.value.equipment.single { it.id == "bar20" }.name
        choose("Matériel et convention de charge", name)
        choose("Charge disponible", "40 kg au total, barre comprise")
        review(); tap("live-edit-apply")
        compose.awaitOrDump("convention confirmée explicitement", 30_000) { vm().state.value.live?.retired?.contains(source.current) == true && !vm().busy.value }
        val final = requireNotNull(vm().state.value.live)
        val selected = final.plan.steps.single { it.id == final.current }
        assertEquals(LoadKind.BAR_TOTAL, selected.load.kind); assertEquals(25.0, selected.load.tare!!, 0.0)
        assertEquals(40.0, selected.load.kg!!, 0.0)
        assertEquals(source.actual, final.actual); assertEquals(source.timer, final.timer)
        assertEquals(20.0, final.actual.single().load.tare!!, 0.0)
    }
}
