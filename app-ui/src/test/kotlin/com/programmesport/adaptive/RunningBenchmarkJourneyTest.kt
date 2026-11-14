package com.programmesport.adaptive

import android.graphics.Bitmap
import android.provider.Settings as AndroidSettings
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
class RunningBenchmarkJourneyTest {
    @get:Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose = createAndroidComposeRule<MainActivity>()

    private fun model(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        AndroidSettings.Global.putInt(
            compose.activity.contentResolver,
            AndroidSettings.Global.BOOT_COUNT,
            123,
        )
        compose.repositoryFixture { vm.repo.reset() }
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        waitFor(vm) {
            vm.state.value.emptyExceptTodayEditorial &&
                compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty()
        }
        return vm
    }

    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun field(label: String, value: String) =
        compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)

    private fun waitFor(vm: AppModel, condition: () -> Boolean) =
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            !vm.busy.value && condition()
        }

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

    @Test
    fun RunningPreparationKeepsExactPaceAndOptionalSoundAcrossRecreation() {
        val vm = model()
        val at = System.currentTimeMillis() - 3L * 86400000
        val ref =
            Activity(
                "run-ref",
                "run",
                at,
                "UTC",
                duration = 1800,
                distanceM = 5000.0,
                rpe = 4.0,
                sources = emptyList(),
            )
        compose.repositoryFixture {
            vm.repo.put("activity", ref.id, Codec.json.encodeToString(ref), at)
            vm.repo.put("settings", "settings", Codec.json.encodeToString(Settings(easyPace = 420)))
        }
        waitFor(vm) {
            vm.state.value.settings.easyPace == 420 && vm.state.value.activities.size == 1
        }
        compose.openProductDestination("tests")
        waitFor(vm) {
            compose.onAllNodesWithText("Préparer : Course · 5 km").fetchSemanticsNodes().isNotEmpty()
        }
        click("Préparer : Course · 5 km")
        field("Parcours et conditions à reproduire", "Piste mesurée de 400 m")
        compose
            .onNodeWithText("Allure repère de départ · min/km")
            .performScrollTo()
            .assertTextContains("6")
        compose
            .onNodeWithTag("benchmark-sound")
            .performScrollTo()
            .assertIsNotSelected()
            .performClick()
        compose.onNodeWithText("Essayer le son").performScrollTo().assertIsDisplayed()
        capture("56-course-conditions-son")
        compose.onNodeWithTag("benchmark-measured").performScrollTo().performClick()
        compose.onNodeWithTag("benchmark-flat").performScrollTo().performClick()
        compose.onNodeWithTag("benchmark-ready").performScrollTo().performClick()
        click("Commencer la préparation")
        waitFor(vm) { vm.state.value.liveBenchmark != null }
        val first = vm.state.value.liveBenchmark!!
        assertEquals(360, first.conditions.course!!.targetPace)
        assertTrue(first.conditions.sound)
        field("Secondes réalisées", "300")
        compose.onNodeWithTag("benchmark-warm-easy").performScrollTo().performClick()
        click("Enregistrer cette étape")
        waitFor(vm) { vm.state.value.liveBenchmark?.warmupFacts?.size == 1 }
        compose.activityRule.scenario.recreate()
        waitFor(vm) { vm.state.value.liveBenchmark?.warmupFacts?.size == 1 }
        assertEquals(first.conditions, vm.state.value.liveBenchmark!!.conditions)
        assertEquals(first.warmupClock, vm.state.value.liveBenchmark!!.warmupClock)
        assertNotNull(BenchmarkReducer.elapsed(first.warmupClock!!, vm.benchmarkClock()))
        capture("57-course-preparation")
        click("Terminer sans score · conserver la préparation")
        waitFor(vm) { vm.state.value.liveBenchmark == null }
        assertTrue(vm.state.value.tests.isEmpty())
        assertEquals(2, vm.state.value.activities.size)
    }

    @Test
    fun FiveKmDistanceMustBeEnteredAndCorrectionUpdatesExactlyOneActivity() {
        val vm = model()
        val p = vm.pack.tests.first { it.id == "run_5k" }
        val start = System.currentTimeMillis() - 4000000
        fun clock(ms: Long) = BenchmarkClock(start + ms, 10000 + ms, "test-boot")
        val c = BenchmarkCourse("track", true, true, 360, 420, "Sec", 0.0)
        val run =
            BenchmarkRun(
                "run-attempt",
                p,
                BenchmarkConditions("Piste de 400 m", warmupDose = 1, course = c),
                start,
                RunningBenchmark.warmup(c),
                "run-ref",
                warmupClock = clock(0),
            )
        compose.repositoryFixture {
            vm.repo.startBenchmark(run, vm.repo.current().map { it.id }.toSet())
            suspend fun apply(a: BenchmarkAction) =
                vm.repo.actBenchmark(a, vm.repo.current().map { it.id }.toSet())
            run.warmup.forEachIndexed { n, s ->
                apply(
                    BenchmarkAction(
                        "w$n",
                        run.id,
                        BenchmarkActionKind.WARMUP_DONE,
                        clock((n + 1) * 70000L),
                        BenchmarkWarmupFact(
                            s.id,
                            start + (n + 1) * 70000L,
                            s.reps,
                            s.seconds,
                            true,
                            s.distanceM,
                        ),
                    )
                )
            }
            apply(BenchmarkAction("b", run.id, BenchmarkActionKind.BEGIN, clock(960000)))
            apply(BenchmarkAction("s", run.id, BenchmarkActionKind.STOP, clock(2760000)))
        }
        waitFor(vm) { vm.state.value.liveBenchmark?.stage == BenchmarkStage.REVIEW }
        field("Temps réellement réalisé · secondes", "1800")
        // A typed duration never fills an actual distance automatically.
        assertEquals(
            "",
            compose
                .onNodeWithText("Distance réellement parcourue · mètres")
                .performScrollTo()
                .fetchSemanticsNode()
                .config[SemanticsProperties.EditableText]
                .text,
        )
        field("Distance réellement parcourue · mètres", "4800")
        field("Fréquence cardiaque moyenne relevée · bpm · facultative", "156")
        compose.onNodeWithTag("benchmark-respected").performScrollTo().performClick()
        capture("58-course-score")
        click("Confirmer le résultat")
        waitFor(vm) { vm.state.value.tests.size == 1 }
        assertEquals("free", vm.state.value.tests.single().context)
        assertEquals(4800.0, vm.state.value.activities.single().distanceM!!, 0.0)
        compose.mainClock.advanceTimeBy(5000)
        compose.openProgressAnalysis("Tests et records")
        click("Résultats : Course · 5 km")
        compose
            .onNode(hasText("Corriger ce score", substring = true))
            .performScrollTo()
            .performClick()
        field("Distance réellement parcourue · mètres", "5000")
        field("Motif de la correction", "La distance mesurée était 5000 m, erreur de saisie")
        click("Confirmer le résultat")
        waitFor(vm) { vm.state.value.tests.singleOrNull()?.context == "standardized" }
        assertEquals(1, vm.state.value.activities.size)
        assertEquals(5000.0, vm.state.value.activities.single().distanceM!!, 0.0)
        assertEquals(156, vm.state.value.tests.single().heartRate)
        compose
            .onNodeWithTag("benchmark-result-run-attempt")
            .performScrollTo()
            .assertTextEquals("1800 secondes")
        capture("59-course-resultat")
        val database=(compose.activity.application as TestSportApplication).fixtureJournalDatabase
        compose.repositoryFixture {
            val backup = vm.repo.backup()
            vm.repo.reset()
            restoreOwner.attach(database)
            val receipt=vm.repo.restore(Journal.inspect(Codec.json.encodeToString(backup)))
            assertAuthenticatedRestore(vm.repo,receipt,backup.entries,emptyList())
        }
        waitFor(vm) { vm.state.value.tests.size == 1 }
        assertEquals(5000.0, vm.state.value.tests.single().distanceM!!, 0.0)
        assertEquals(1, vm.state.value.activities.size)
    }
}
