package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.experience.training.SessionContributionScenes
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Main/Room: a real hang benchmark remains its own source after an unrelated bench session. Requires the paired Main source-opening patch. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SessionContributionOriginMainJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String) = compose.awaitOrDump(tag, 60_000) { has(tag) }
    private fun tap(tag: String) {
        await(tag)
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
    }

    @Test fun sixTargetsKeepTheirActualOriginsAndTheExistingHangTestOpensWithoutCreditingBenchAsGrip() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val clock = vm.activeSession.runtime.clock.now()
        val goal = Goal("ambition-123e4567-e89b-12d3-a456-426614174020",
            "Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; 25 tractions ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio",
            null, "free", null, "", 1.0, null, GoalStatus.ACTIVE, clock.wall-10000, clock.wall-10000)
        val protocol = vm.pack.tests.single { it.id == "hang_max" }
        val measuredAt = clock.wall-60000
        val createdAt = measuredAt-600000
        fun benchmarkClock(wall: Long) = BenchmarkClock(wall, 10000 + wall-createdAt, "SYNTHETIC-hang-boot")
        val conditions = BenchmarkConditions("pronation", warmupDose = 1)
        val run = BenchmarkRun("SYNTHETIC-hang-reference", protocol, conditions, createdAt,
            BenchmarkPlanning.warmup(protocol, conditions.warmupDose, conditions.course), "SYNTHETIC-recorded-preparation",
            warmupClock = benchmarkClock(createdAt))
        val step = Step("SYNTHETIC-bench", "bench", Block.MAIN, 1, reps = 5, rest = 0,
            load = Load(LoadKind.PAIR, 20.0, "dumbbells"), instruction = "", purpose = "")
        val plan = Plan("SYNTHETIC-bench-plan", "Bilan développé couché", "strength", listOf(step))
        val session = SessionReducer.start("SYNTHETIC-bench-source", plan, clock.wall, clock)
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.saveGoal(null, goal)
            vm.repo.startBenchmark(run, vm.repo.current().map { it.id }.toSet())
            suspend fun act(action: BenchmarkAction) = vm.repo.actBenchmark(action, vm.repo.current().map { it.id }.toSet())
            var elapsed = 0L
            run.warmup.forEachIndexed { index, warm ->
                elapsed += (warm.seconds?.toLong() ?: warm.reps?.let { it * 3L } ?: 20L) * 1000
                check(elapsed < 600000) { "Le protocole exige un nouveau créneau de préparation dans cette fixture." }
                val at = createdAt+elapsed
                act(BenchmarkAction("warm-$index", run.id, BenchmarkActionKind.WARMUP_DONE, benchmarkClock(at),
                    BenchmarkWarmupFact(warm.id, at, warm.reps, warm.seconds, true, warm.distanceM)))
            }
            act(BenchmarkAction("begin", run.id, BenchmarkActionKind.BEGIN, benchmarkClock(measuredAt)))
            act(BenchmarkAction("stop", run.id, BenchmarkActionKind.STOP, benchmarkClock(measuredAt+22125)))
            act(BenchmarkAction("save", run.id, BenchmarkActionKind.SAVE, benchmarkClock(measuredAt+23000),
                value = 22.125, seconds = 22.125, respected = true))
            vm.repo.start(session, Decision("SYNTHETIC-start", clock.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { vm.activeSession.startFromVisibleUi(session.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("séance ouverte", 30000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        tap("training-rir-4")
        tap("training-validate")
        compose.awaitOrDump("série réellement validée", 30000) { vm.state.value.live?.actual?.size == 1 && !vm.busy.value }
        tap("training-finish")
        tap("training-finish-confirm")
        await("training-recap")
        await("session-ambition-GRIP:dead_hang")
        val reading = compose.repositoryFixture { vm.repo.sessionAmbitionContributions(session.id, vm.pack) }
        val rows = SessionContributionScenes.read(reading).sections.single().rows
        assertEquals(6, rows.size)
        val gripIndex = rows.indexOfFirst { it.key == "GRIP:dead_hang" }
        val grip = rows[gripIndex]
        assertTrue(grip.afterFr.contains("autre source"))
        assertTrue(grip.afterFr.contains("22,125 s"))
        assertEquals("Non mesuré dans cette séance.", grip.statusFr)
        assertEquals(run.id, grip.sources.single().source.id)
        compose.onAllNodesWithText("Faits et sources")[gripIndex].performScrollTo().performClick()
        val before = compose.repositoryFixture { vm.repo.backup().entries }
        compose.onNodeWithText("Ouvrir la source enregistrée").performScrollTo().performClick()
        await("ask-sheet")
        // L'en-tête « ask-header » fusionne ses descendants (heading) : le titre se lit dans l'arbre non fusionné.
        await("ask-header")
        compose.onNodeWithTag("ask-title", useUnmergedTree = true).assertTextEquals("Suspension · préhension")
        assertFalse(vm.message.value?.contains("historique, corrigée ou supprimée") == true)
        assertEquals(22.125, vm.state.value.tests.single { it.id == run.id }.value, 0.0)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        await("training-recap")
        assertEquals(before, compose.repositoryFixture { vm.repo.backup().entries })
        val saved = vm.state.value.sessions.single { it.id == session.id }
        assertEquals(listOf(step.id), saved.actual.map { it.step })
        assertEquals(1, saved.actual.size)
        assertEquals(LoadKind.PAIR, saved.actual.single().load.kind)
        assertEquals(20.0, saved.actual.single().load.kg!!, 0.0)
    }
}
