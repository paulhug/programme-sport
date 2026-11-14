package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.experience.training.SessionContributionScenes
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SDK written only. Actual editor suggestion/P4 -> Room/reducer -> historical source -> partial recap. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class PartialReplacementSourcesMainJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val app get() = androidx.test.core.app.ApplicationProvider.getApplicationContext<TestSportApplication>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String) = compose.awaitOrDump(tag, 45000) { has(tag) }
    private fun tap(tag: String) {
        await(tag)
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.assertIsEnabled().performClick()
    }
    private fun click(tag: String): () -> Boolean {
        val raw = requireNotNull(compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        return { try { raw() } catch (_: IllegalStateException) { false } }
    }
    private fun entries() = compose.repositoryFixture { app.repo.backup().entries }
    private fun choose(label: String, value: String) {
        tap("choice-$label")
        compose.onNode(hasText(value) and hasClickAction() and hasAnyAncestor(isPopup())).performScrollTo().performClick()
    }
    private val pack = ContentPack.load()
    private fun prepareReplacement() {
        tap("training-tools"); tap("training-adapt")
        await("live-session-editor-v2")
        val targetName = pack.exercises.single { it.id == "wall_pushup" }.fr
        compose.onNode(hasText("Chercher un mouvement") and hasSetTextAction()).performScrollTo().performTextReplacement(targetName)
        choose("Nouveau mouvement", targetName)
        val model = vm()
        compose.awaitOrDump("vraies valeurs de LiveSuggestions reçues", 45000) {
            !model.busy.value && compose.onAllNodes(hasText("Séries à effectuer") and hasSetTextAction()).fetchSemanticsNodes()
                .singleOrNull()?.config?.get(SemanticsProperties.EditableText)?.text?.isNotBlank() == true
        }
        tap("live-edit-check")
        await("live-edit-final-plan")
        compose.awaitOrDump("revue applicable", 45000) { !model.busy.value && has("live-edit-apply") }
    }

    @Test fun partialBarWorkStaysItsOwnSourceWhenOnlyTheFutureDoseChangesToABodyweightMovement() {
        val model = vm()
        val clock = model.activeSession.runtime.clock.now()
        val base = model.pack.templates.single { it.id == "foundation" }
        val warm = base.steps.first { it.block == Block.WARMUP }.copy(rest = 0)
        val old = Step("SYNTHETIC-partial-bench", "bench", Block.MAIN, 3, reps = 6, rest = 90,
            load = Load(LoadKind.BAR_TOTAL, 55.125, "bar20", 20.125), dependsOn = setOf(warm.id),
            instruction = "", purpose = "")
        val future = base.steps.single { it.exercise == "bridge" }.copy(id = "SYNTHETIC-unperformed-bridge", dependsOn = setOf(warm.id))
        val plan = base.copy(id = "SYNTHETIC-partial-replacement-plan", calibration = true, steps = listOf(warm, old, future))
        val started = SessionReducer.start("SYNTHETIC-partial-replacement-session", plan, clock.wall, clock)
        val phrase = "Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; 25 tractions ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio"
        val goal = Goal("ambition-123e4567-e89b-12d3-a456-426614174020", phrase, null, "free", null, "", 1.0, null,
            GoalStatus.ACTIVE, clock.wall - 10000, clock.wall - 10000,
            ambitionConfiguration = AmbitionProtocols.configure(phrase, model.pack, emptyList()))
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.saveGoal(null, goal)
            model.pack.equipment.forEach { gear -> model.repo.put("equipment", gear.id, Codec.json.encodeToString(
                if (gear.id == "bar20") gear.copy(confirmed = true, tare = 20.125, values = listOf(20.125, 55.125))
                else gear.copy(confirmed = true)), clock.wall) }
            model.repo.start(started, Decision("SYNTHETIC-partial-replacement-start", clock.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(started.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("guidage disponible", 30000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        tap("training-validate")
        compose.awaitOrDump("échauffement réellement déclaré") { model.state.value.live?.actual?.size == 1 && !model.busy.value }
        tap("training-ready")
        tap("training-effort-mode-rpe"); tap("training-rpe-7")
        tap("training-validate")
        compose.awaitOrDump("première série de travail réellement déclarée") { model.state.value.live?.actual?.size == 2 && !model.busy.value }
        val before = model.state.value.live!!
        val fact = before.actual.last()
        assertEquals(old.id, fact.step); assertEquals(old.load, fact.load)
        val beforeReview = entries()
        prepareReplacement()
        assertEquals(beforeReview, entries())
        assertEquals(before, model.state.value.live)
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithText("Abandonner").performClick()
        assertEquals(beforeReview, entries())
        prepareReplacement()
        val oldApply = click("live-edit-apply")
        tap("live-edit-apply")
        compose.awaitOrDump("remplacement partiel confirmé") { model.state.value.live?.retired?.contains(old.id) == true && !model.busy.value }
        val changed = model.state.value.live!!
        val replacement = changed.plan.steps.single { it.id == changed.current }
        assertEquals("wall_pushup", replacement.exercise)
        assertEquals(LoadKind.BODYWEIGHT, replacement.load.kind)
        assertTrue(replacement.sets in 1..2)
        assertEquals(before.actual, changed.actual)
        assertEquals(before.timer, changed.timer)
        assertEquals(1, changed.timelineActions.count { it.kind == ActionKind.EDIT_PLAN })
        compose.onNodeWithTag("training-undo-last").assertDoesNotExist()
        // This source action was previously unreachable: LastSet disappeared when undo became forbidden.
        tap("training-last-set-source")
        tap("training-live-correct-${fact.id}")
        compose.onNodeWithTag("training-correct-load-input").performScrollTo().assertTextContains("55,125")
        tap("training-correct-rpe-8")
        tap("training-correct-save")
        compose.awaitOrDump("correction de la vraie ancienne source") { !model.busy.value && model.state.value.live?.actual?.lastOrNull()?.rpe == 8.0 }
        val corrected = model.state.value.live!!
        assertEquals(fact.copy(rpe = 8.0), corrected.actual.last())
        assertEquals(changed.plan, corrected.plan); assertEquals(before.timer, corrected.timer)
        val afterCorrection = entries()
        compose.runOnUiThread { oldApply() }
        compose.waitForIdle()
        assertEquals(afterCorrection, entries())
        tap("training-ready")
        compose.awaitOrDump("nouveau mouvement prêt") { model.state.value.live?.stage == Stage.WORK && !model.busy.value }
        compose.onNodeWithTag("training-load-input").assertDoesNotExist()
        tap("training-effort-mode-rpe"); tap("training-rpe-8")
        tap("training-validate")
        compose.awaitOrDump("nouvelle série distincte réellement déclarée") { model.state.value.live?.actual?.size == 3 && !model.busy.value }
        val newFact = model.state.value.live!!.actual.last()
        assertEquals(replacement.id, newFact.step); assertEquals(replacement.exercise, newFact.exercise)
        assertEquals(1, newFact.ordinal); assertEquals(Load(LoadKind.BODYWEIGHT), newFact.load)
        assertEquals(fact.copy(rpe = 8.0), model.state.value.live!!.actual[1])
        tap("training-finish"); tap("training-finish-confirm")
        await("training-recap")
        val finished = compose.repositoryFixture { Snapshot(app.repo.current(), true).sessions.single { it.id == started.id } }
        assertEquals(corrected.actual + newFact, finished.actual)
        assertEquals(Stage.ABORTED, finished.stage)
        assertTrue(finished.actual.none { it.step == future.id })
        compose.onNodeWithTag("training-recap-line-${old.id}").performScrollTo().assertExists()
        compose.onNodeWithTag("training-recap-line-${replacement.id}").performScrollTo().assertExists()
        val scene = compose.repositoryFixture { SessionContributionScenes.read(app.repo.sessionAmbitionContributions(started.id, pack)) }
        assertEquals(6, scene.sections.single().rows.size)
        assertTrue(scene.sections.single().rows.none { it.afterFr.startsWith("Après, repère de cette source") })
        assertEquals(fact.load, finished.actual.single { it.id == fact.id }.load)
        assertNull(newFact.load.kg); assertNull(newFact.load.tare)
    }
}
