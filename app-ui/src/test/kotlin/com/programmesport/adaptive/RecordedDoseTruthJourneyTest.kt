package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.time.ZoneId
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
class RecordedDoseTruthJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun tap(tag: String) {
        compose.awaitOrDump(tag, 30_000) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().performClick()
    }
    private fun start(fractional: Boolean = false, swimming: Boolean = false, actualDurationKnown: Boolean = true): Session {
        val model = vm()
        val clock = model.activeSession.runtime.clock.now()
        val warm = model.pack.templates.single { it.id == "foundation" }.steps.first { it.block == Block.WARMUP }
            .copy(seconds = 10, rest = 0)
        val work = if (swimming) Step("SYNTHETIC-swim", "swim_freestyle", Block.MAIN, 2, seconds = 120, rest = 30,
            instruction = model.pack.exercises.single { it.id == "swim_freestyle" }.technique.execution,
            purpose = "Distance facultative synthétique") else Step("SYNTHETIC-bench", "bench", Block.MAIN, 3, reps = 8, rest = 30,
            load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), tempo = "3 / 1 / 2", rir = 4,
            instruction = model.pack.exercises.single { it.id == "bench" }.technique.execution,
            purpose = "Travail synthétique")
        val plan = Plan("SYNTHETIC-truth-plan", "Séance synthétique de conventions", if (swimming) "swim" else "strength", listOf(warm, work))
        val initial = SessionReducer.start("SYNTHETIC-truth-session", plan, clock.wall, clock)
        val source = if (!fractional) initial else initial.copy(current = work.id, stage = Stage.REST,
            done = setOf(warm.id), timer = Timer(clock.wall, clock.mono, clock.boot, 30), actual = listOf(
                SetResult("SYNTHETIC-existing", work.id, work.exercise, work.block, 1, clock.wall,
                    if (swimming) work.load else work.load.copy(kg = 55.5), reps = if (swimming) null else 7,
                    seconds = if (swimming && actualDurationKnown) 120 else null, distanceM = if (swimming) 75.5 else null, rpe = 7.5)))
        compose.repositoryFixture {
            model.repo.reset()
            model.pack.equipment.forEach { gear ->
                val confirmed = if (gear.id == "bar20") gear.copy(confirmed = true, values = listOf(40.0, 50.0, 55.5, 60.0))
                    else gear.copy(confirmed = true)
                model.repo.put("equipment", gear.id, Codec.json.encodeToString(confirmed), clock.wall)
            }
            model.repo.start(source, Decision("SYNTHETIC-truth-start", clock.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(source.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("séance ouverte", 30_000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        return source
    }

    @Test fun quickEntryBecomesAFactOnlyOnValidationAndItsCorrectionRecomputesAdviceBeforeThePartialRecap() {
        val source = start()
        val model = vm()
        val work = source.plan.steps.last()
        tap("training-validate")
        compose.awaitOrDump("échauffement explicite", 30_000) { model.state.value.live?.actual?.size == 1 && !model.busy.value }
        val warm = model.state.value.live!!.actual.single()
        assertNull(warm.rir)
        assertNull(warm.rpe)
        tap("training-ready")
        tap("training-phrase-open")
        compose.onNodeWithTag("training-phrase-input").performScrollTo().performTextReplacement("7 à 55,5 kg")
        val before = compose.repositoryFixture { model.repo.current() }
        tap("training-phrase-apply")
        assertEquals(before, compose.repositoryFixture { model.repo.current() })
        assertEquals(listOf(warm), model.state.value.live!!.actual)
        tap("training-rir-1")
        tap("training-validate")
        compose.awaitOrDump("charge et RIR réellement déclarés", 30_000) { model.state.value.live?.actual?.size == 2 && !model.busy.value }
        val first = model.state.value.live!!.actual.last()
        assertEquals(7, first.reps)
        assertEquals(55.5, first.load.kg!!, 0.0)
        assertEquals(LoadKind.BAR_TOTAL, first.load.kind)
        assertEquals(20.0, first.load.tare!!, 0.0)
        assertEquals(1, first.rir)
        assertNull(first.rpe)
        assertNull(first.techniqueOk)
        assertNull(first.realRest)
        assertNull(first.seconds)
        assertNull(first.distanceM)
        tap("training-ready")
        compose.awaitOrDump("conseil de série suivante", 30_000) { has("training-next-load-prepare") }
        val inventory = model.pack.equipment.map { gear -> model.state.value.equipment.find { it.id == gear.id } ?: gear }
        assertEquals(50.0, NextSetLoad.propose(first, work, inventory).load!!.kg!!, 0.0)
        assertEquals(listOf(warm, first), model.state.value.live!!.actual) // Le conseil n'est pas une série.
        tap("training-rail-${work.id}")
        tap("training-live-correct-${first.id}")
        tap("training-correct-reps-plus")
        tap("training-correct-rir-4")
        tap("training-correct-save")
        compose.awaitOrDump("correction publiée", 30_000) {
            model.state.value.live?.actual?.lastOrNull()?.rir == 4 && !model.busy.value && !has("training-correction")
        }
        val corrected = model.state.value.live!!.actual.last()
        assertEquals(first.id, corrected.id)
        assertEquals(first.at, corrected.at)
        assertEquals(first.load, corrected.load)
        assertEquals(8, corrected.reps)
        assertNull(corrected.rpe)
        val next = NextSetLoad.propose(corrected, work, inventory)
        assertEquals(corrected.load, next.load) // Pas de hausse depuis cette correction seule.
        compose.onNodeWithTag("training-next-load-prepare").assertDoesNotExist()
        compose.onNodeWithTag("training-rir-4").assertIsNotSelected()
        compose.onNodeWithTag("training-validate").assertTextContains("55,5", substring = true)
        tap("training-finish")
        assertNull(model.state.value.live!!.finished)
        tap("training-finish-confirm")
        compose.awaitOrDump("bilan partiel réel", 30_000) { has("training-recap") && model.state.value.live == null && !model.busy.value }
        val finished = model.state.value.sessions.single { it.id == source.id }
        val activity = model.state.value.activities.single { it.id == source.id }
        assertEquals(ActivityState.PARTIAL, activity.state)
        assertEquals(listOf(warm, corrected), activity.sets)
        assertFalse(ActivityFacts.isCompleted(activity))
        val report = com.programmesport.experience.training.TrainingReports.of(finished, model.pack.exercises.associateBy { it.id },
            com.programmesport.experience.training.DurationView.Unknown("source test"), ZoneId.of("Europe/Paris"))
        assertEquals(444.0, report.totals.loadVolumeKg!!, 0.0)
        assertTrue(report.lines.single { it.stepId == work.id }.sets.single().corrected)
        assertEquals(corrected.load, activity.sets.last().load)
        val realizedKinds = setOf("session", "activity", "test", "decision", "equipment")
        val retained = compose.repositoryFixture { model.repo.backup().entries.filter { it.kind in realizedKinds } }
        compose.waitForIdle() // Le calcul du bilan et de la suggestion n'écrit aucun réalisé supplémentaire.
        assertEquals(retained, compose.repositoryFixture { model.repo.backup().entries.filter { it.kind in realizedKinds } })
    }

    @Test fun aFractionalRecordedRpeRemainsExactWhenOnlyRepetitionsAreCorrected() {
        val source = start(fractional = true)
        val model = vm()
        val original = source.actual.single()
        tap("training-rail-${original.step}")
        tap("training-live-correct-${original.id}")
        compose.onNodeWithTag("training-correct-effort-exact-value").assertTextContains("7,5", substring = true)
        compose.onNodeWithTag("training-correct-rpe-7").assertIsNotSelected()
        compose.onNodeWithTag("training-correct-rpe-8").assertIsNotSelected()
        tap("training-correct-reps-plus")
        tap("training-correct-save")
        compose.awaitOrDump("correction sans conversion du ressenti", 30_000) {
            model.state.value.live?.actual?.singleOrNull()?.reps == 8 && !model.busy.value && !has("training-correction")
        }
        val corrected = model.state.value.live!!.actual.single()
        assertEquals(original.id, corrected.id)
        assertEquals(original.at, corrected.at)
        assertEquals(original.load, corrected.load)
        assertEquals(7.5, corrected.rpe!!, 0.0)
        assertNull(corrected.rir)
        assertEquals(source.timer, model.state.value.live!!.timer)
    }

    @Test fun aMeasuredDistanceCanBeCorrectedOrExplicitlyMadeUnknownWithoutRewritingDurationOrEffort() {
        val source = start(fractional = true, swimming = true)
        val model = vm()
        val original = source.actual.single()
        tap("training-rail-${original.step}")
        tap("training-live-correct-${original.id}")
        compose.onNodeWithTag("training-correct-distance-input").performScrollTo().performTextReplacement("")
        compose.onNodeWithTag("training-correct-save").assertIsNotEnabled()
        assertEquals(original, model.state.value.live!!.actual.single())
        compose.onNodeWithTag("training-correct-distance-input").performTextReplacement("100,25")
        tap("training-correct-save")
        compose.awaitOrDump("distance corrigée dans la source canonique", 30_000) {
            model.state.value.live?.actual?.singleOrNull()?.distanceM == 100.25 && !model.busy.value && !has("training-correction")
        }
        val corrected = model.state.value.live!!.actual.single()
        assertEquals(original.id, corrected.id)
        assertEquals(original.at, corrected.at)
        assertEquals(original.load, corrected.load)
        assertEquals(120, corrected.seconds)
        assertEquals(7.5, corrected.rpe!!, 0.0)
        assertNull(corrected.rir)
        tap("training-live-correct-${original.id}")
        tap("training-correct-distance-remove")
        tap("training-correct-save")
        compose.awaitOrDump("distance facultative explicitement retirée", 30_000) {
            model.state.value.live?.actual?.singleOrNull()?.distanceM == null && !model.busy.value && !has("training-correction")
        }
        val unknown = model.state.value.live!!.actual.single()
        assertNull(unknown.distanceM)
        assertEquals(original.id, unknown.id)
        assertEquals(original.at, unknown.at)
        assertEquals(original.load, unknown.load)
        assertEquals(120, unknown.seconds)
        assertEquals(7.5, unknown.rpe!!, 0.0)
        assertEquals(source.timer, model.state.value.live!!.timer)
        assertEquals(2, model.state.value.live!!.timelineActions.count { it.kind == ActionKind.EDIT_RESULT })
    }

    @Test fun correctingADistanceOnlyResultNeverFillsThePrescribedDuration() {
        val source = start(fractional = true, swimming = true, actualDurationKnown = false)
        val model = vm()
        val original = source.actual.single()
        assertNull(original.seconds)
        assertEquals(120, source.plan.steps.last().seconds)
        tap("training-rail-${original.step}")
        tap("training-live-correct-${original.id}")
        compose.onNodeWithTag("training-correct-distance-remove").assertDoesNotExist() // Seule dose connue de cette série.
        compose.onNodeWithTag("training-correct-distance-input").performScrollTo().performTextReplacement("100,25")
        val competing = original.copy(distanceM = 90.5)
        compose.repositoryFixture {
            assertEquals(SessionCommit.APPLIED, model.repo.commitSession(model.activeSession.runtime.action(source,
                ActionKind.EDIT_RESULT, competing, original.id)))
        }
        compose.awaitOrDump("distance concurrente publiée", 30_000) {
            model.state.value.live?.actual?.singleOrNull()?.distanceM == 90.5 && has("training-correction-conflict")
        }
        compose.onNodeWithTag("training-correct-save").assertIsNotEnabled()
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("brouillon de distance conflictuel restauré", 30_000) { has("training-correction-conflict") }
        compose.onNodeWithTag("training-correct-distance-input").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("100,25")))
        compose.onNodeWithTag("training-correct-save").assertIsNotEnabled()
        tap("training-correction-reload")
        compose.onNodeWithTag("training-correct-distance-input").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("90,5")))
        compose.onNodeWithTag("training-correct-distance-input").performScrollTo().performTextReplacement("100,25")
        tap("training-correct-save")
        compose.awaitOrDump("distance corrigée sans durée inventée", 30_000) {
            model.state.value.live?.actual?.singleOrNull()?.distanceM == 100.25 && !model.busy.value && !has("training-correction")
        }
        val corrected = model.state.value.live!!.actual.single()
        assertEquals(original.id, corrected.id)
        assertEquals(original.at, corrected.at)
        assertEquals(original.load, corrected.load)
        assertNull(corrected.seconds)
        assertNull(corrected.reps)
        assertEquals(7.5, corrected.rpe!!, 0.0)
        assertNull(corrected.rir)
        assertEquals(source.timer, model.state.value.live!!.timer)
        assertEquals(2, model.state.value.live!!.timelineActions.count { it.kind == ActionKind.EDIT_RESULT })
    }
}
