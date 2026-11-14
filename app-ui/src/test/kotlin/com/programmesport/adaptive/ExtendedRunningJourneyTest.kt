package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.io.File
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExtendedRunningJourneyTest {
    @get:Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose = createAndroidComposeRule<MainActivity>()

    private fun vm(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        waitFor(vm) {
            vm.state.value.emptyExceptTodayEditorial &&
                compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty()
        }
        return vm
    }

    private fun waitFor(vm: AppModel, condition: () -> Boolean) =
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            !vm.busy.value && condition()
        }

    private fun click(label: String) {
        compose.waitUntil(20000) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(label).performScrollTo().performClick()
    }

    private fun field(label: String, value: String) =
        compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)

    private fun capture(name: String) {
        val f = File("build/screenshots/$name-api${android.os.Build.VERSION.SDK_INT}.png")
        f.parentFile!!.mkdirs()
        f.outputStream().use {
            compose
                .onAllNodes(isRoot())
                .onLast()
                .captureToImage()
                .asAndroidBitmap()
                .compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private suspend fun seed(vm: AppModel, id: String, seconds: Long): BenchmarkRun {
        val p = vm.pack.tests.first { it.id == id }
        val shuttle = p.guided!!.mode == BenchmarkMode.SHUTTLE
        val now = System.currentTimeMillis() - 40000000
        fun clock(ms: Long) = BenchmarkClock(now + ms, 10000 + ms, "test-boot")
        val c = BenchmarkCourse("track", true, true, 360, 420)
        val r =
            BenchmarkRun(
                "attempt",
                p,
                BenchmarkConditions(
                    "Piste mesurée",
                    warmupDose = 1,
                    course = c,
                    sound = shuttle,
                    audioVersion = if (shuttle) ShuttleBenchmark.VERSION else null,
                ),
                now,
                BenchmarkPlanning.warmup(p, 1, c),
                "ref",
                warmupClock = clock(0),
            )
        // This fixture exercises review/save/late-fault restoration, not live audio.
        // Publish only the completed review produced by the canonical reducer. Exposing
        // synthetic RUNNING between repository writes lets ShuttleLifecycle correctly
        // report missing real playback, racing the intended later injected fault.
        var seeded = r
        fun apply(a: BenchmarkAction) { seeded = BenchmarkReducer.apply(seeded, a) }
        r.warmup.forEachIndexed { n, s ->
            apply(
                BenchmarkAction(
                    "w$n",
                    r.id,
                    BenchmarkActionKind.WARMUP_DONE,
                    clock((n + 1) * 60000L),
                    BenchmarkWarmupFact(
                        s.id,
                        now + (n + 1) * 60000L,
                        s.reps,
                        s.seconds,
                        true,
                        s.distanceM,
                    ),
                )
            )
        }
        apply(BenchmarkAction("begin", r.id, BenchmarkActionKind.BEGIN, clock(960000)))
        if (shuttle)
            apply(
                BenchmarkAction("audio", r.id, BenchmarkActionKind.AUDIO_STARTED, clock(960100))
            )
        apply(
            BenchmarkAction("stop", r.id, BenchmarkActionKind.STOP, clock(960000 + seconds * 1000))
        )
        check(seeded.stage == BenchmarkStage.REVIEW && !seeded.interrupted)
        check(!shuttle || seeded.audioClock != null)
        vm.repo.put("benchmark", seeded.id, Codec.json.encodeToString(seeded), seeded.created)
        return Snapshot(vm.repo.current(), true).liveBenchmark!!
    }

    @Test
    fun FortyTwoKmAcceptsClockNotationAndRestoresOneExactActivity() {
        val vm = vm()
        // ActivityScenario must be read on the test thread, before the IO repository worker.
        val database=(compose.activity.application as TestSportApplication).fixtureJournalDatabase
        compose.repositoryFixture { seed(vm, "run_42k", 15330) }
        waitFor(vm) { vm.state.value.liveBenchmark?.stage == BenchmarkStage.REVIEW }
        field("Temps réellement réalisé · secondes", "4:15:30")
        field("Distance réellement parcourue · mètres", "42000")
        compose.onNodeWithTag("benchmark-respected").performScrollTo().performClick().assertIsSelected()
        capture("60-course-42km-saisie")
        click("Confirmer le résultat")
        waitFor(vm) { vm.state.value.tests.size == 1 }
        val t = vm.state.value.tests.single()
        assertEquals("standardized", t.context)
        assertEquals(15330.0, t.seconds!!, 0.0)
        assertEquals(42000.0, t.distanceM!!, 0.0)
        compose.repositoryFixture {
            val backup = Journal.inspect(Codec.json.encodeToString(vm.repo.backup()))
            vm.repo.reset()
            restoreOwner.attach(database)
            val receipt=vm.repo.restore(backup)
            assertEquals(0,receipt.automaticBackup.entryCount)
            restoreOwner.assertPrivateArchive(database,receipt.automaticBackup)
            assertEquals(listOf(receipt.automaticBackup),vm.repo.automaticJournalBackups())
            assertEquals(backup.entries,vm.repo.backup().entries)
        }
        waitFor(vm) { vm.state.value.tests.size == 1 }
        assertEquals(t, vm.state.value.tests.single())
        assertEquals(1, vm.state.value.activities.size)
        assertEquals(42000.0, vm.state.value.activities.single().distanceM!!, 0.0)
    }

    @Test
    fun ShuttleScoreRequiresObservedStageAndShuttleThenKeepsALateAudioFaultAcrossRestore() {
        val vm = vm()
        // ActivityScenario must be read on the test thread, before the IO repository worker.
        val database=(compose.activity.application as TestSportApplication).fixtureJournalDatabase
        val review = compose.repositoryFixture { seed(vm, "leger_20m", 180) }
        waitFor(vm) { vm.state.value.liveBenchmark?.stage == BenchmarkStage.REVIEW }
        assertEquals(
            "",
            compose
                .onNodeWithText("Dernier palier avec une navette réussie")
                .performScrollTo()
                .fetchSemanticsNode()
                .config[SemanticsProperties.EditableText]
                .text,
        )
        field("Dernier palier avec une navette réussie", "2")
        field("Dernière navette réussie dans ce palier", "9")
        field("Durée réalisée · secondes", "170")
        click("Confirmer le résultat")
        compose
            .onNode(hasText("Indique le palier", substring = true))
            .performScrollTo()
            .assertIsDisplayed()
        field("Dernière navette réussie dans ce palier", "8")
        field("Fréquence cardiaque maximale relevée · bpm · facultative", "178")
        compose.onNodeWithTag("benchmark-respected").performScrollTo().performClick().assertIsSelected()
        capture("61-luc-leger-palier-navette")
        click("Confirmer le résultat")
        waitFor(vm) { vm.state.value.tests.size == 1 }
        assertEquals("standardized", vm.state.value.tests.single().context)
        assertEquals(ShuttleScore(2, 8, 15), vm.state.value.tests.single().shuttle)
        val fault =
            BenchmarkAction(
                "late-fault",
                review.id,
                BenchmarkActionKind.AUDIO_FAILED,
                review.effortClock!!.copy(mono = review.effortClock!!.mono + 100000),
                note = "Appel pendant l’effort",
            )
        compose.repositoryFixture {
            // A concurrent, unrelated preference write must not discard this device fact.
            vm.repo.put("settings", "settings", Codec.json.encodeToString(Settings(easyPace = 400)))
            vm.repo.recordBenchmarkAudio(fault)
            val once = vm.repo.backup()
            vm.repo.recordBenchmarkAudio(fault)
            assertEquals(once.entries, vm.repo.backup().entries)
            vm.repo.reset()
            restoreOwner.attach(database)
            val receipt=vm.repo.restore(Journal.inspect(Codec.json.encodeToString(once)))
            assertEquals(0,receipt.automaticBackup.entryCount)
            restoreOwner.assertPrivateArchive(database,receipt.automaticBackup)
            assertEquals(listOf(receipt.automaticBackup),vm.repo.automaticJournalBackups())
            assertEquals(once.entries,vm.repo.backup().entries)
        }
        waitFor(vm) { vm.state.value.tests.singleOrNull()?.context == "free" }
        assertEquals(1, vm.state.value.activities.size)
        assertEquals(300.0, vm.state.value.activities.single().distanceM!!, 0.0)
        assertEquals(178, vm.state.value.tests.single().heartRate)
        assertTrue(vm.state.value.benchmarks.single().interrupted)
    }

    @Test
    fun ShuttlePreparationDemandsAudioConfirmationAndAddsDirectionalWarmup() {
        val vm = vm()
        val now = System.currentTimeMillis() - 3 * 86400000L
        val ref =
            Activity(
                "ref",
                "run",
                now,
                "UTC",
                duration = 1800,
                distanceM = 5000.0,
                rpe = 4.0,
                sources = emptyList(),
            )
        compose.repositoryFixture {
            vm.repo.put("activity", ref.id, Codec.json.encodeToString(ref), now)
            vm.repo.put("settings", "settings", Codec.json.encodeToString(Settings(easyPace = 420)))
        }
        waitFor(vm) { vm.state.value.activities.size == 1 }
        // The recommendation finishes asynchronously and can move the shortcut between frames.
        // Exercise its accessibility click, then require the destination before continuing.
        compose.openProductDestination("tests")
        click("Préparer : Luc Léger · navettes de 20 m")
        field("Parcours et conditions à reproduire", "Deux lignes à 20 m, piste sèche")
        compose.onNodeWithTag("benchmark-measured").performScrollTo().performClick()
        compose.onNodeWithTag("benchmark-flat").performScrollTo().performClick()
        compose.onNodeWithTag("benchmark-ready").performScrollTo().performClick()
        compose.onNodeWithText("Commencer la préparation").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("shuttle-audio-confirmed").performScrollTo().performClick()
        capture("62-luc-leger-audio-conditions")
        click("Commencer la préparation")
        waitFor(vm) { vm.state.value.liveBenchmark != null }
        val run = vm.state.value.liveBenchmark!!
        assertEquals(ShuttleBenchmark.VERSION, run.conditions.audioVersion)
        assertEquals(80.0, run.warmup.last().distanceM!!, 0.0)
        assertEquals(14, run.warmup.size)
    }
}
