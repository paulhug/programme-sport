package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.experience.copilot.CopilotReadings
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.training.SessionContributionScenes
import com.programmesport.programme.ProgramSheet
import com.programmesport.programme.SessionAmbitionContributions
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
import org.robolectric.util.ReflectionHelpers

/** SDK written only. One real Create/P4/C4/preview/live/Room/recap/Assistant journey, without performance seeding. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class SixAxisGuidedSessionMainJourneyTest {
    @get:org.junit.Rule(order = -10) val firstVisitWelcome = FirstVisitWelcomeRule()
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private val phrase = "Développé couché 140 kg ; 25 tractions (actuellement 6) ; " +
        "100 pompes en 180 s ; améliorer mon grip ; perdre du gras ; améliorer mon cardio."
    private val sportKinds = setOf("session", "activity", "test", "benchmark", "observation", "raw_activity")
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 45000, predicate)
    private fun tap(tag: String) {
        ready(tag) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.assertIsEnabled().performClick()
    }
    private fun input(tag: String, text: String) = compose.onNodeWithTag(tag).performScrollTo().performTextReplacement(text)
    private fun click(tag: String) = compose.onNodeWithTag(tag).performScrollTo().captureApplicationClick()
    private fun sportHeads() = vm().let { model -> compose.repositoryFixture { model.repo.currentKinds(sportKinds) } }
    private fun session(id: String) = vm().state.value.sessions.single { it.id == id }
    private fun contribution(id: String) = vm().let { model -> compose.repositoryFixture { model.repo.sessionAmbitionContributions(id, model.pack) } }
    private fun backToRecap() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        ready("same canonical recap") { has("training-recap") && !vm().busy.value }
    }

    private fun createAndStart(): Pair<Goal, Session> {
        ready("empty application and actual welcome") { vm().state.value.loaded && has("creation-welcome") }
        val model = vm()
        compose.repositoryFixture {
            model.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", coachMaxMinutes = 180,
                weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"),
                localAssistantEnabled = false, assistantHealthAccess = false)))
            model.pack.equipment.forEach { gear ->
                model.repo.put("equipment", gear.id, Codec.json.encodeToString(if (gear.id == "bar20")
                    gear.copy(confirmed = true, values = listOf(20.0, 55.125, 60.0), minKg = null, maxKg = null)
                    else gear.copy(confirmed = true)))
            }
        }
        ready("explicit material fixture loaded") { vm().state.value.equipment.any { it.id == "bar20" && it.confirmed } }
        assertTrue(vm().state.value.sessions.isEmpty()); assertTrue(vm().state.value.activities.isEmpty())
        assertTrue(vm().state.value.tests.isEmpty()); assertTrue(vm().state.value.observations.isEmpty())
        val untouched = sportHeads()
        tap("creation-welcome-next"); tap("creation-welcome-next")
        ready("real creator ready") { has("ambition-phrase") && vm().ambitionAtelier.creationInputReady.value }
        input("ambition-phrase", phrase)
        tap("ambition-confirm-understanding")
        ready("actual six-axis proposal") { !vm().ambitionAtelier.busy.value && vm().ambitionAtelier.presentation.value.path.canRequestAdoption }
        compose.onNodeWithTag("creation-program-axis-count").performScrollTo().assertTextEquals("6 axes · un seul programme proposé")
        tap("ambition-prepare-adoption")
        ready("uncommitted P4") { vm().ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertTrue(vm().state.value.goals.isEmpty()); assertEquals(untouched, sportHeads())
        tap("action-confirm")
        ready("one adopted programme and real measurement choices") { vm().state.value.goals.size == 1 && has("first-program-measure") }
        val goal = vm().state.value.goals.single()
        assertEquals(phrase, goal.name)
        val axes = ProgramSheet.read(goal, LocalDate.now(ZoneOffset.UTC), vm().pack.exercises, ZoneOffset.UTC).goals
        assertEquals(6, axes.size)
        assertEquals(setOf("bench", "pullup", "pushup"), axes.mapNotNull { it.exercise?.takeIf { id -> id in setOf("bench", "pullup", "pushup") } }.toSet())
        assertNull(axes.single { it.exercise == "bench" }.start)
        assertEquals(6.0, axes.single { it.exercise == "pullup" }.start!!, 0.0)
        assertEquals(untouched, sportHeads()) // A declared starting level is not a recorded performance.
        tap("first-program-measure")
        ready("canonical C4 preview") { has("training-preview") && has("training-start") }
        val navigation = ViewModelProvider(compose.activity)[CentralNavigationMemory::class.java]
        val shown = requireNotNull(navigation.previewPlan.value)
        assertTrue("The programme's real first calibration must contain its bench target", shown.steps.any { it.block == Block.MAIN && it.exercise == "bench" })
        assertTrue(shown.calibration)
        assertEquals(untouched, sportHeads())
        val start = click("training-start")
        compose.runOnUiThread { start(); start() }
        ready("one departure admitted by actual Main/VM/Room") { has("training-live") && vm().state.value.live != null && !vm().busy.value }
        val source = requireNotNull(vm().state.value.live)
        assertEquals(shown, source.plan)
        assertTrue(source.actual.isEmpty()); assertNull(source.finished)
        assertEquals(1, vm().state.value.sessions.size)
        assertTrue(vm().state.value.activities.isEmpty())
        assertEquals(listOf(goal), vm().state.value.goals)
        return goal to source
    }

    /** Confirm only actual warmup sets in the displayed programme, never bypass its prerequisites. */
    private fun reachBench(source: Session): Step {
        val bound = source.plan.steps.sumOf { it.sets } + source.plan.steps.size + 1
        repeat(bound) {
            val live = requireNotNull(vm().state.value.live)
            if (live.stage in setOf(Stage.REST, Stage.TRANSITION)) {
                val count = live.actions.size
                tap("training-ready")
                ready("explicit next stage") { vm().state.value.live!!.actions.size > count && !vm().busy.value }
            } else {
                val current = live.plan.steps.single { it.id == live.current }
                if (current.block == Block.MAIN && current.exercise == "bench") return current
                assertEquals("Calibration prerequisites must remain real warmup steps", Block.WARMUP, current.block)
                if (has("training-load-input")) input("training-load-input", "20") // Scripted user declares the confirmed empty bar.
                val before = live.actual.size
                tap("training-validate")
                ready("warmup actually recorded only after gesture") { vm().state.value.live!!.actual.size == before + 1 && !vm().busy.value }
                val actual = vm().state.value.live!!.actual.last()
                assertEquals(current.id, actual.step)
                assertEquals(Block.WARMUP, actual.block)
                assertNull(actual.rpe); assertNull(actual.rir); assertNull(actual.realRest)
            }
        }
        error("The real programme did not reach bench after its bounded warmup steps")
    }

    private fun assertSeparateEvidence(reading: SessionAmbitionContributions.Reading, actual: SetResult) {
        val rows = reading.ambitions.single().rows
        assertEquals(6, rows.size)
        assertEquals(listOf(actual), rows.single { it.goal.exercise == "bench" }.work.map { it.result })
        for (row in rows.filterNot { it.goal.exercise == "bench" }) {
            assertTrue("Another target cannot borrow bench sets: ${row.goal.kind}", row.work.isEmpty())
            assertTrue(row.changes.isEmpty())
            assertNull(row.afterReference)
            assertNull(row.comparableReferenceDelta)
        }
        // The cardio row may expose canonical session presence, never a cardio capacity or validated gain.
        val cardio = rows.single { it.goal.kind == ProgramSheet.Kind.CARDIO }
        cardio.activityWork?.let { assertEquals(reading.activityId, it.source.id); assertEquals("strength", it.sport) }
        val shown = SessionContributionScenes.read(reading).sections.single().rows
        assertTrue(shown.single { it.key.startsWith("GRIP:") }.statusFr.contains("Non mesuré"))
        assertTrue(shown.single { it.key.startsWith("BODY_WEIGHT:") }.statusFr.contains("Non mesuré"))
        assertFalse(shown.single { it.key.startsWith("CARDIO:") }.statusFr.contains("Repère enregistré"))
        assertTrue(rows.all { it.comparableReferenceDelta == null })
    }

    @Test fun sixAxesThroughRealSetsPauseRotationPartialFinishCorrectionContextualNextReviewAndWithdrawal() {
        val (goal, source) = createAndStart()
        val bench = reachBench(source)
        val warmups = vm().state.value.live!!.actual
        assertTrue(warmups.all { it.block == Block.WARMUP })
        tap("training-phrase-open")
        input("training-phrase-input", "5 à 55,125 kg, RPE 7,5")
        compose.onNodeWithTag("training-phrase-preview").assertTextContains("55,125", substring = true).assertTextContains("7,5", substring = true)
        assertEquals(warmups, vm().state.value.live!!.actual)
        tap("training-phrase-apply")
        val oldValidate = click("training-validate")
        tap("training-pause")
        ready("user pause before validation") { vm().state.value.live?.stage == Stage.PAUSED && !vm().busy.value }
        val paused = requireNotNull(vm().state.value.live)
        assertEquals(warmups, paused.actual)
        compose.activityRule.scenario.recreate()
        ready("same paused session after rotation") { has("training-paused") }
        assertEquals(paused, vm().state.value.live)
        tap("training-resume")
        ready("same unvalidated work resumed") { vm().state.value.live?.stage == Stage.WORK && !vm().busy.value }
        compose.onNodeWithTag("training-load-input").performScrollTo().assertTextContains("55,125")
        compose.onNodeWithTag("training-validate").assertTextContains("RPE 7,5", substring = true)
        compose.runOnUiThread { oldValidate() }
        assertEquals(warmups, vm().state.value.live!!.actual)
        tap("training-validate")
        ready("one actual work set") { vm().state.value.live!!.actual.size == warmups.size + 1 && !vm().busy.value }
        val actual = vm().state.value.live!!.actual.last()
        assertEquals(bench.id, actual.step); assertEquals("bench", actual.exercise)
        assertEquals(5, actual.reps); assertEquals(55.125, actual.load.kg!!, 0.0)
        assertEquals(LoadKind.BAR_TOTAL, actual.load.kind); assertEquals(20.0, actual.load.tare!!, 0.0)
        assertEquals(7.5, actual.rpe!!, 0.0)
        assertTrue(bench.rest > 0)
        assertNull(actual.rir); assertNull(actual.seconds); assertNull(actual.realRest); assertNull(actual.distanceM)
        assertEquals(source.plan, vm().state.value.live!!.plan)
        tap("training-finish"); tap("training-finish-confirm")
        ready("same partial session and one activity published") { has("training-recap") && vm().state.value.live == null && !vm().busy.value }
        val finished = session(source.id)
        assertEquals(Stage.ABORTED, finished.stage)
        assertEquals(warmups + actual, finished.actual)
        val activity = vm().state.value.activities.single { it.id == source.id }
        assertEquals(ActivityState.PARTIAL, activity.state)
        assertEquals(finished.actual, activity.sets)
        assertEquals(1, vm().state.value.activities.size)
        assertSeparateEvidence(contribution(source.id), actual)
        val clock = SessionTime.reading(finished, vm().activeSession.runtime.clock.now())
        compose.onNodeWithTag("training-recap-duration").assertTextContains(
            if (clock.exactMillis == null) "Durée inconnue" else "de séance hors pause, repos inclus", substring = true)
        assertTrue(vm().state.value.tests.isEmpty()); assertTrue(vm().state.value.observations.isEmpty())
        val oldAsk = click("training-recap-ask")
        tap("training-correct-${actual.id}")
        input("training-correct-load-input", "50,0625")
        tap("training-correct-rpe-8")
        compose.activityRule.scenario.recreate()
        ready("same unsubmitted correction restored") { has("training-correction") }
        compose.assertTagShowsText("training-correct-load-input", "50,0625")
        assertEquals(actual, session(source.id).actual.last())
        tap("training-correct-save")
        ready("canonical correction once") { !vm().busy.value && session(source.id).actual.last().load.kg == 50.0625 }
        val corrected = actual.copy(load = actual.load.copy(kg = 50.0625), rpe = 8.0)
        assertEquals(warmups + corrected, session(source.id).actual)
        assertEquals(finished.finished, session(source.id).finished)
        val currentModel = vm()
        val reopened = compose.repositoryFixture {
            Snapshot(Repository(ReflectionHelpers.getField<LocalDatabase>(currentModel.repo, "db")).current(), true)
        }
        assertEquals(session(source.id), reopened.sessions.single { it.id == source.id })
        assertEquals(warmups + corrected, reopened.activities.single { it.id == source.id }.sets)
        assertEquals(1, reopened.activities.count { it.id == source.id })
        assertSeparateEvidence(contribution(source.id), corrected)
        val exactSetSelection = requireNotNull(CopilotReadings.selection(SelfNode.SetRecord(source.id, actual.id), reading = "set-load"))
        val world = assistantWorld(vm().state.value, vm().pack, System.currentTimeMillis())
        val evidence = requireNotNull(requireNotNull(world.objectReader).read(exactSetSelection, world))
        val performedFact = evidence.facts.single { it.startsWith("Réalisé —") }
        assertTrue(performedFact, performedFact.contains("50,0625")) // Requires paired actor1 SessionEvidence precision fix.
        assertTrue(performedFact, performedFact.contains("barre comprise"))
        assertTrue(performedFact, performedFact.contains("RPE 8/10 déclaré"))
        assertTrue(performedFact, performedFact.contains("repos réel inconnu"))
        assertTrue(evidence.entities.contains(SelfNode.SetRecord(source.id, actual.id).key))
        compose.runOnUiThread { oldAsk() }
        assertFalse(has("assistant-input"))
        val beforeAsk = sportHeads()
        tap("training-recap-explain-set-${actual.id}")
        ready("actual Assistant context") { has("assistant-selected-context") }
        val turns = vm().assistantTurns.value
        tap("assistant-send")
        ready("source-bound question recorded") { vm().assistantPending.value == null && vm().assistantTurns.value > turns }
        val turn = vm().let { model -> compose.repositoryFixture { model.repo.conversation(model.assistantConversation.value).last() } }
        assertEquals(CopilotReadings.selection(SelfNode.SetRecord(source.id, actual.id), reading = "set-load"), turn.selectedContext)
        backToRecap()
        assertEquals(beforeAsk, sportHeads())
        tap("session-comparison-ask-${bench.id}")
        tap("assistant-send"); tap("assistant-action-review")
        ready("real next-session review, no automatic departure") { has("assistant-next-session-sheet") }
        val nextTurn = vm().let { model -> compose.repositoryFixture { model.repo.conversation(model.assistantConversation.value).last() } }
        assertEquals(AssistantContextSelection("session", source.id, reading = "exercise:bench"), nextTurn.selectedContext)
        compose.onNodeWithTag("assistant-next-session-start").assertDoesNotExist()
        assertEquals(beforeAsk, sportHeads())
        compose.onNodeWithText("Garder pour plus tard", substring = false).performScrollTo().performClick()
        backToRecap()
        assertEquals(beforeAsk, sportHeads())
        assertEquals(listOf(goal), vm().state.value.goals)
        val oldSource = click("training-recap-explain-set-${actual.id}")
        val correctedSession = session(source.id)
        tap("training-recap-delete")
        compose.onNodeWithText("Supprimer", substring = false).performClick()
        ready("explicit withdrawal, no resume or other session") { vm().state.value.sessions.none { it.id == source.id } && !vm().busy.value }
        val afterDelete = sportHeads()
        compose.runOnUiThread { oldAsk(); oldSource() }
        assertFalse(has("assistant-input"))
        assertEquals(afterDelete, sportHeads())
        assertNull(vm().state.value.live)
        assertTrue(vm().state.value.activities.none { it.id == source.id })
        val removed = contribution(source.id)
        assertNull(removed.afterActivity)
        assertTrue(removed.ambitions.single().rows.all { it.work.isEmpty() && it.comparableReferenceDelta == null })
        assertTrue(SessionContributionScenes.read(removed).outcomeFr.contains("retirée"))
        val absentWorld = assistantWorld(vm().state.value, vm().pack, System.currentTimeMillis())
        assertNull(requireNotNull(absentWorld.objectReader).read(exactSetSelection, absentWorld))
        // Withdrawal is a tombstone, not erasure or a new measure: the exact corrected source stays in journal history.
        val history = vm().let { model -> compose.repositoryFixture { model.repo.backup().entries } }
        assertTrue(history.any { it.kind == "session" && it.entity == source.id && !it.deleted &&
            Codec.json.decodeFromString<Session>(it.payload) == correctedSession })
        assertEquals(listOf(goal), vm().state.value.goals)
        assertTrue(vm().state.value.tests.isEmpty()); assertTrue(vm().state.value.observations.isEmpty())
    }
}
