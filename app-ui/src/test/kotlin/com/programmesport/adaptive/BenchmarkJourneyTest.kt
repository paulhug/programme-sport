package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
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
class BenchmarkJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun model(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.waitUntil(15000) {
            compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty() &&
                vm.state.value.emptyExceptTodayEditorial
        }
        return vm
    }

    private fun click(text: String) {
        // Coroutine calculations on Default are not covered by Compose's automatic idling.
        // Wait for the home layout to finish updating before using a screen coordinate.
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Calcul des propositions…").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(text).performScrollTo().performClick()
    }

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
    fun SetupReferenceDetailsAndFirstWarmupArePersistedAndCanBeStoppedWithoutAScore() {
        val vm = model()
        val at = System.currentTimeMillis() - 3L * 86400000
        val step =
            Step(
                "w",
                "pushup",
                Block.MAIN,
                2,
                reps = 6,
                rest = 90,
                rir = 4,
                instruction = "Facile",
                purpose = "Repère",
            )
        val ref =
            Activity(
                "reference",
                "strength",
                at,
                "UTC",
                sources = emptyList(),
                planned = mapOf("pushup" to 2),
                targets = listOf(step),
                sets =
                    (1..2).map { n ->
                        SetResult(
                            "r$n",
                            "w",
                            "pushup",
                            Block.MAIN,
                            n,
                            at,
                            step.load,
                            reps = 6,
                            rir = 4,
                            techniqueOk = true,
                        )
                    },
            )
        compose.repositoryFixture { vm.repo.put("activity", ref.id, Codec.json.encodeToString(ref), ref.at) }
        waitFor(vm) { vm.state.value.activities.size == 1 }
        compose.openProductDestination("tests")
        compose.onNodeWithText("Tests physiques").assertIsDisplayed()
        capture("52-tests-physiques")
        click("Préparer : Pompes · 2 minutes")
        field("Conditions à reproduire", "Profondeur 90°, mêmes mains et pieds")
        compose.onNodeWithText("Répétitions par série préparatoire").assertTextContains("3")
        click("Voir l’exercice en détail")
        compose.onNodeWithTag("return-from-exercise").performClick()
        compose
            .onNodeWithText("Conditions à reproduire")
            .performScrollTo()
            .assertTextContains("Profondeur 90°, mêmes mains et pieds")
        compose.onNodeWithTag("benchmark-ready").performScrollTo().performClick()
        click("Commencer la préparation")
        waitFor(vm) { vm.state.value.liveBenchmark != null }
        assertEquals(3, vm.state.value.liveBenchmark!!.conditions.warmupDose)
        assertNull(vm.state.value.liveBenchmark!!.conditions.bodyWeight)
        field("Secondes réalisées", "240")
        compose.onNodeWithTag("benchmark-warm-easy").performScrollTo().performClick()
        click("Enregistrer cette étape")
        waitFor(vm) { vm.state.value.liveBenchmark?.warmupFacts?.size == 1 }
        compose.activityRule.scenario.recreate()
        waitFor(vm) { vm.state.value.liveBenchmark?.warmupFacts?.size == 1 }
        compose.onNodeWithText("Répétitions réalisées").performScrollTo().assertTextContains("")
        capture("53-preparation-test")
        click("Terminer sans score · conserver la préparation")
        waitFor(vm) { vm.state.value.liveBenchmark == null }
        assertTrue(vm.state.value.tests.isEmpty())
        assertEquals(2, vm.state.value.activities.size)
        assertTrue(
            vm.state.value.activities
                .single { it.id != ref.id }
                .sets
                .all { it.block == Block.WARMUP }
        )
    }

    @Test
    fun ScoreRequiresActualValuesAndAppearsInProgressWithItsExactSplit() {
        val vm = model()
        // The revision guard deliberately refuses a changed journal. Finish Today's
        // real automatic references and leave that entry before capturing revisions;
        // this fixture must not race those writes or retry a rejected business action.
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("les références Today engagées avant la fixture de test physique") {
            compose.onAllNodesWithTag("today-epigraph").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("today-week-title").fetchSemanticsNodes().isNotEmpty()
        }
        compose.openProductDestination("tests")
        val p = vm.pack.tests.first { it.id == "pushup_120" }
        val start = System.currentTimeMillis() - 800000
        fun clock(ms: Long) = BenchmarkClock(start + ms, 10000 + ms, "test-boot")
        val run =
            BenchmarkRun(
                "attempt",
                p,
                BenchmarkConditions("Appuis et profondeur fixes", null, 3),
                start,
                BenchmarkPlanning.warmup(p, 3),
                "ref",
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
                        clock((n + 1) * 65000L),
                        BenchmarkWarmupFact(
                            s.id,
                            start + (n + 1) * 65000L,
                            s.reps,
                            s.seconds,
                            true,
                        ),
                    )
                )
            }
            apply(BenchmarkAction("b", run.id, BenchmarkActionKind.BEGIN, clock(540000)))
            apply(BenchmarkAction("s", run.id, BenchmarkActionKind.STOP, clock(660000)))
        }
        waitFor(vm) { vm.state.value.liveBenchmark?.stage == BenchmarkStage.REVIEW }
        compose.onNodeWithTag("nav-today").performClick()
        click("Confirmer le résultat")
        assertTrue(vm.state.value.tests.isEmpty())
        field("Répétitions valides au total", "25")
        field("Durée réalisée · secondes", "120")
        field("Répétitions à 60 s · si relevées", "30")
        compose.onNodeWithTag("benchmark-respected").performScrollTo().performClick()
        click("Confirmer le résultat")
        assertTrue(vm.state.value.tests.isEmpty())
        field("Répétitions à 60 s · si relevées", "15")
        capture("54-resultat-test")
        click("Confirmer le résultat")
        waitFor(vm) { vm.state.value.tests.size == 1 }
        assertEquals("standardized", vm.state.value.tests.single().context)
        assertEquals(15, vm.state.value.tests.single().reps60)
        assertEquals(1, vm.state.value.activities.size)
        compose.mainClock.advanceTimeBy(5000)
        compose.openProgressAnalysis("Tests et records")
        click("Résultats : Pompes · 2 minutes")
        compose
            .onNodeWithTag("benchmark-result-attempt")
            .performScrollTo()
            .assertTextEquals("25 répétitions")
        capture("55-score-et-comparaison")
        compose
            .onNodeWithText("À 60 secondes : 15 répétitions")
            .performScrollTo()
            .assertIsDisplayed()
        compose
            .onNode(hasText("Corriger ce score", substring = true))
            .performScrollTo()
            .performClick()
        field("Répétitions valides au total", "24")
        click("Confirmer le résultat")
        assertEquals(25.0, vm.state.value.tests.single().value, 0.0)
        field("Motif de la correction", "Une répétition comptée deux fois")
        click("Confirmer le résultat")
        waitFor(vm) { vm.state.value.tests.singleOrNull()?.value == 24.0 }
        compose
            .onNodeWithTag("benchmark-result-attempt")
            .performScrollTo()
            .assertTextEquals("24 répétitions")
        assertEquals(1, vm.state.value.activities.size)
        assertEquals(24, vm.state.value.activities.single().sets.last().reps)
    }
}
