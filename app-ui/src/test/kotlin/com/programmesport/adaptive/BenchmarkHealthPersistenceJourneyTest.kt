package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

class BenchmarkHealthPersistenceApplication : TestSportApplication() {
    val databaseName = "synthetic-hc-exact.db"
    lateinit var journal: LocalDatabase
        private set
    val health = PersistenceBenchmarkGateway()
    override fun createDatabase(): LocalDatabase =
        Room.databaseBuilder(this, LocalDatabase::class.java, databaseName).build().also { journal = it }
    override fun createBenchmarkHealthGateway(): BenchmarkHealthGateway = health
}

/** Script only the provider boundary. Confirmation, reducer, repository and file-backed Room are real. */
class PersistenceBenchmarkGateway : BenchmarkHealthGateway {
    @Volatile var reading = BenchmarkHealthReading(BenchmarkHealthState.ACCESS_REQUIRED, "SYNTHETIC access absent")
    val reads = AtomicInteger(0)
    override suspend fun read(run: BenchmarkRun): BenchmarkHealthReading {
        reads.incrementAndGet()
        return if (run.result != null) BenchmarkHealthMeasures.assess(run, emptyList(), emptyList()) else reading
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = BenchmarkHealthPersistenceApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class BenchmarkHealthPersistenceJourneyTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val restoreOwner = RestoreBackupOwnerRule()

    @Ignore("D-51 bis, V2")
    @Test fun explicitlyConfirmedFractionalHealthDistanceSurvivesRealJournalCloseAndReopen() {
        val app = ApplicationProvider.getApplicationContext<BenchmarkHealthPersistenceApplication>()
        val repo = app.repo
        fun <T> io(block: suspend () -> T): T = runBlocking(Dispatchers.IO) { block() }
        var models: ViewModelStore? = null
        var originalClosed = false
        try {
        restoreOwner.attach(app.journal) // Real authenticated archive owner, software fixture key only.
        val epoch = System.currentTimeMillis() - 1_800_000L
        fun clock(offset: Long) = BenchmarkClock(epoch + offset, 10_000L + offset, "SYNTHETIC-boot")
        val review = io {
            val protocol = ContentPack.load().tests.single { it.id == "cooper_720" }
            val course = BenchmarkCourse("track", true, true, 360, 420)
            val initial = BenchmarkRun("SYNTHETIC-hc-exact", protocol,
                BenchmarkConditions("SYNTHETIC piste", warmupDose = 1, course = course), epoch,
                BenchmarkPlanning.warmup(protocol, 1, course), "reference", warmupClock = clock(0))
            repo.startBenchmark(initial, repo.current().map { it.id }.toSet())
            suspend fun act(action: BenchmarkAction) = repo.actBenchmark(action, repo.current().map { it.id }.toSet())
            initial.warmup.forEachIndexed { index, step ->
                val at = (index + 1) * 70_000L
                act(BenchmarkAction("warmup-$index", initial.id, BenchmarkActionKind.WARMUP_DONE, clock(at),
                    BenchmarkWarmupFact(step.id, epoch + at, step.reps, step.seconds, true, step.distanceM)))
            }
            act(BenchmarkAction("begin", initial.id, BenchmarkActionKind.BEGIN, clock(960_000)))
            act(BenchmarkAction("stop", initial.id, BenchmarkActionKind.STOP, clock(1_680_000)))
            Snapshot(repo.current(), true).benchmarks.single()
        }
        val exact = 2640.123456
        val source = "com.synthetic.samsung"
        val window = requireNotNull(BenchmarkHealthMeasures.window(review))
        val proposed = BenchmarkHealthMeasures.assess(review,
            listOf(BenchmarkHealthSession("SYNTHETIC-session", source, window.from, window.until, true)),
            listOf(BenchmarkHealthDistance("SYNTHETIC-distance", source, window.from, window.until, exact)))
        assertEquals(BenchmarkHealthState.PROPOSED, proposed.state)
        assertEquals(source, proposed.proposal!!.source)
        assertEquals(window, proposed.proposal!!.window)
        val before = io { repo.backup().entries }
        val vm = AppModel(app)
        models = ViewModelStore().also { it.put("synthetic-hc", vm) }
        val visible = mutableStateOf(true)
            compose.setContent {
                val health by vm.benchmarkHealth.collectAsState()
                val busy by vm.busy.collectAsState()
                MaterialTheme { Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (visible.value) BenchmarkScoreForm(review, busy, health = health,
                        validateHealth = { proposal, save -> vm.confirmBenchmarkHealth(review.id, proposal, save) }) {
                            value, seconds, reps60, rpe, respected, note, _, distance, heartRate ->
                        vm.benchmarkAction(review.id, BenchmarkActionKind.SAVE, value = value, seconds = seconds,
                            reps60 = reps60, rpe = rpe, respected = respected, note = note,
                            distanceM = distance, heartRate = heartRate)
                    }
                } }
            }
            compose.awaitOrDump("real journal loaded") { vm.state.value.loaded }
            app.health.reading = proposed
            compose.runOnIdle { vm.refreshBenchmarkHealth(review.id) }
            compose.awaitOrDump("same-source proposal displayed") { vm.benchmarkHealth.value == proposed }
            compose.onNodeWithText("Source : $source").performScrollTo().assertExists()
            assertEquals(before, io { repo.backup().entries })
            compose.onNodeWithText("Utiliser ces mesures").performScrollTo().performClick()
            compose.onNodeWithText("Distance réellement parcourue · mètres").performScrollTo().assertTextContains("2640,123456")
            assertEquals(before, io { repo.backup().entries }) // P4 prefill alone never saves.
            compose.onNodeWithTag("benchmark-respected").performScrollTo().performClick()
            app.health.reading = BenchmarkHealthReading(BenchmarkHealthState.ACCESS_REQUIRED, "SYNTHETIC revoked before confirmation")
            compose.onNodeWithText("Confirmer le résultat").performScrollTo().performClick()
            compose.awaitOrDump("fresh permission refusal") {
                vm.benchmarkHealth.value?.state == BenchmarkHealthState.ACCESS_REQUIRED &&
                    vm.message.value?.startsWith("Les mesures ou leur autorisation ont changé.") == true
            }
            assertEquals(before, io { repo.backup().entries })
            assertTrue(io { Snapshot(repo.current(), true).tests.isEmpty() })
            app.health.reading = proposed
            compose.runOnIdle { vm.refreshBenchmarkHealth(review.id) }
            compose.awaitOrDump("same exact proposal restored without a write") { vm.benchmarkHealth.value == proposed }
            compose.onNodeWithText("Utiliser ces mesures").performScrollTo().performClick()
            assertEquals(before, io { repo.backup().entries })
            compose.onNodeWithText("Confirmer le résultat").performScrollTo().performClick()
            compose.awaitOrDump("actual AppModel SAVE and canonical result") {
                !vm.busy.value && vm.state.value.tests.any { it.attempt == review.id }
            }
            val committed = io { Snapshot(repo.current(), true) }
            val result = committed.tests.single()
            assertEquals(exact, result.value, 0.0)
            assertEquals(720.0, result.seconds!!, 0.0)
            assertEquals(review.id, result.attempt)
            assertEquals(result, committed.benchmarks.single().result)
            assertEquals(1, committed.activities.size)
            assertEquals(1, io { repo.current().count { it.kind == "benchmark" } })
            assertEquals(1, io { repo.current().count { it.kind == "test" } })
            val savedHistory = io { repo.backup().entries }
            assertEquals(before, savedHistory.take(before.size))
            assertEquals(before.size + 3, savedHistory.size) // benchmark, activity, test in one transaction.
            assertTrue(app.health.reads.get() >= 4) // Lookup, denied confirmation, refreshed lookup, accepted confirmation.
            compose.runOnIdle { visible.value = false }
            compose.waitForIdle()
            compose.runOnIdle { models?.clear() }
            io { app.journal.close() }
            originalClosed = true
            val reopened = Room.databaseBuilder(app, LocalDatabase::class.java, app.databaseName).build()
            try {
                restoreOwner.attach(reopened)
                val reread = Repository(reopened)
                val after = io { Snapshot(reread.current(), true) }
                assertEquals(savedHistory, io { reread.backup().entries })
                assertEquals(result, after.tests.single())
                assertEquals(exact, after.tests.single().value, 0.0)
                assertEquals(result, after.benchmarks.single().result)
                assertEquals(committed.activities, after.activities)
            } finally { io { reopened.close() } }
        } finally {
            try { models?.clear() } finally {
                try { if (!originalClosed) io { app.journal.close() } }
                finally { app.deleteDatabase(app.databaseName) }
            }
        }
    }
}
