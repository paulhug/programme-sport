package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import java.io.File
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
class PerformanceReviewJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val load = Load(LoadKind.MACHINE, 52.5, "pulley")
    private val now = System.currentTimeMillis()
    private val work =
        Step(
            "work",
            "lat_pulldown",
            Block.MAIN,
            2,
            reps = 8,
            load = load,
            rest = 90,
            tempo = "2/0/1",
            rir = 3,
            instruction = "Test",
            purpose = "Test",
        )
    private val activities =
        listOf(60 to 15, 6 to 8, 4 to 9, 2 to 10).mapIndexed { i, (days, reps) ->
            val at = now - days * 86400000L
            Activity(
                "a$i",
                "strength",
                at,
                "UTC",
                planned = mapOf(work.exercise to 2),
                targets = listOf(work),
                sources = listOf(Source(Origin.MANUAL, "test", at = at)),
                sets =
                    (1..2).map { n ->
                        SetResult(
                            "a$i-$n",
                            work.id,
                            work.exercise,
                            Block.MAIN,
                            n,
                            at + n,
                            load,
                            reps = reps,
                            rir = 3,
                            techniqueOk = true,
                        )
                    },
            )
        }

    private fun capture(name: String) {
        val file = File("build/screenshots/$name-api${android.os.Build.VERSION.SDK_INT}.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use {
            compose
                .onRoot()
                .captureToImage()
                .asAndroidBitmap()
                .compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun datedRawHistoricalAndRecentValuesRemainDistinctOnScreen() {
        val review =
            PerformanceReview.build(
                activities,
                work.exercise,
                ExerciseLoad(load, false),
                PerformanceMetric.REPS,
                now,
            )
        compose.setContent {
            MaterialTheme {
                Surface {
                    Page("Progression · données de test") {
                        PerformanceReferences(
                            review,
                            PerformanceMetric.REPS,
                            ExerciseLoad(load, false),
                            activities,
                            ContentPack.load(),
                        )
                    }
                }
            }
        }
        compose.onNodeWithTag("reference-latest", useUnmergedTree = true).assertTextContains("20 rép.", substring = true)
        compose
            .onNodeWithTag("reference-historical", useUnmergedTree = true)
            .assertTextContains("30 rép.", substring = true)
        compose.onNodeWithTag("reference-recent", useUnmergedTree = true).assertTextContains("20 rép.", substring = true)
        capture("49-reperes-dates")
        compose
            .onNodeWithTag("reference-comparable")
            .performScrollTo()
            .assertTextEquals("Médiane : 18 rép.")
        capture("50-comparaison-recente")
        compose
            .onNodeWithText("Capacité maximale actuelle : non établie par ces seules données.")
            .performScrollTo()
            .assertIsDisplayed()
        // A historical record opens the source session, not the latest session or an estimate.
        compose.onNodeWithTag("record-reference-historical").performScrollTo().performClick()
        compose.onNodeWithTag("activity-record-details").assertExists()
        compose.onNodeWithTag("activity-record-set-a0-1").performScrollTo()
            .assert(hasAnyDescendant(hasText("15 rép.")))
        compose.onNodeWithTag("activity-record-set-a0-2").performScrollTo()
            .assert(hasAnyDescendant(hasText("15 rép.")))
        compose.onNodeWithTag("activity-record-fact-0").performScrollTo()
            .assert(hasAnyDescendant(hasText("Non renseignée")))
        compose.onNodeWithText("test").performScrollTo().assertExists()
        compose.onNodeWithText("Référence locale : a0").assertDoesNotExist()
        compose.onNodeWithTag("activity-record-diagnostic").performScrollTo().performClick()
        compose.onNodeWithText("Référence locale : a0").performScrollTo().assertExists()
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithTag("reference-comparable").performScrollTo()
            .assertTextEquals("Médiane : 18 rép.")
    }

    @Test
    fun qualityTabCanOpenTheCorrespondingExerciseAnalysis() {
        val pack = ContentPack.load()
        val entries = activities.map { a ->
            Entry(
                "event-${a.id}",
                a.id,
                "activity",
                a.at,
                a.at,
                "UTC",
                Codec.json.encodeToString(Activity.serializer(), a),
            )
        }
        val state = Snapshot(entries, true)
        compose.setContent {
            MaterialTheme { Surface { ProgressScreen(state, pack, {}, {}, {}, {}, {}) } }
        }
        compose.awaitOrDump("le domaine Qualités calculé hors Main") {
            compose.onAllNodesWithTag("quality-progress", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("quality-progress", useUnmergedTree = true).performScrollTo().performClick()
        val q = pack.qualities.first { it.id == "pull" }
        compose.onNodeWithTag("choice-Qualité suivie").performScrollTo().performClick()
        compose
            .onNode(hasText(q.name) and hasClickAction() and !hasTestTag("choice-Qualité suivie"))
            .performScrollTo()
            .performClick()
        compose.onNodeWithTag("quality-coverage").assertExists()
        compose.onNodeWithTag("quality-fatigue").assertExists()
        capture("51-suivi-qualite")
        val name = pack.exercises.first { it.id == work.exercise }.fr
        compose.onNodeWithText("Suivre $name").performScrollTo().performClick()
        compose.onNodeWithText("Progrès par exercice").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("choice-Exercice suivi").assertTextEquals(name)
        compose.onNodeWithTag("progress-back").performClick()
        compose.awaitOrDump("le domaine Qualités calculé hors Main") {
            compose.onAllNodesWithTag("quality-progress", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("quality-progress", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithTag("choice-Qualité suivie").assertTextEquals(q.name)
    }

    @Test
    fun runningAndRuckFactsHaveADedicatedProgressScreenWithoutInventedValues() {
        val endurance =
            listOf(
                Activity(
                    "run-old",
                    "run",
                    now - 60 * 86400000L,
                    "UTC",
                    duration = 1_300,
                    distanceM = 5_000.0,
                    sources = listOf(Source(Origin.MANUAL, "test", at = now)),
                ),
                Activity(
                    "run-a",
                    "run",
                    now - 6 * 86400000L,
                    "UTC",
                    duration = 1_520,
                    distanceM = 5_000.0,
                    sources = listOf(Source(Origin.MANUAL, "test", at = now)),
                ),
                Activity(
                    "run-b",
                    "run",
                    now - 4 * 86400000L,
                    "UTC",
                    duration = 1_500,
                    distanceM = 5_050.0,
                    sources = listOf(Source(Origin.MANUAL, "test", at = now)),
                ),
                Activity(
                    "run-c",
                    "run",
                    now - 2 * 86400000L,
                    "UTC",
                    duration = 1_410,
                    distanceM = 4_900.0,
                    rpe = 8.0,
                    sources = listOf(Source(Origin.MANUAL, "test", at = now)),
                ),
                Activity(
                    "ruck",
                    "ruck",
                    now - 86400000L,
                    "UTC",
                    duration = 4_000,
                    distanceM = 10_000.0,
                    carriedKg = 20.0,
                    sources = listOf(Source(Origin.MANUAL, "test", at = now)),
                ),
            )
        val entries =
            endurance.map { activity ->
                Entry(
                    "event-${activity.id}",
                    activity.id,
                    "activity",
                    activity.at,
                    activity.at,
                    "UTC",
                    Codec.json.encodeToString(Activity.serializer(), activity),
                )
            }
        val state = Snapshot(entries, true)
        compose.setContent {
            MaterialTheme {
                Surface { ProgressScreen(state, ContentPack.load(), {}, {}, {}, {}, {}) }
            }
        }

        // The Course control appears only after Progress2027Host finishes on Dispatchers.Default.
        // Clicking during « Lecture du journal… » finds no node when that pool is busy.
        compose.awaitOrDump("la comparaison Course") {
            compose.onAllNodesWithTag("endurance-progress").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("progress-reading").assertDoesNotExist()
        compose.onNodeWithTag("progress-unavailable").assertDoesNotExist()
        compose.onNodeWithTag("endurance-progress").performClick()
        compose.onNodeWithTag("endurance-latest").assertTextContains("4,9 km", substring = true)
        compose
            .onNodeWithTag("endurance-comparison")
            .performScrollTo()
            .assertTextContains("4:20/km", substring = true)
        compose.onNodeWithText("RPE déclaré : 8 / 10").performScrollTo().assertIsDisplayed()
        capture("52-progression-course-ruck")
        compose.onNodeWithTag("choice-Discipline d’endurance").performScrollTo().performClick()
        compose.onNode(hasText("Marche chargée") and hasClickAction()).performClick()
        compose.onNodeWithTag("endurance-latest").performScrollTo()
            .assertTextContains("20 kg portés", substring = true)
        compose.onNodeWithTag("endurance-comparison").performScrollTo()
            .assertTextContains("6:40/km", substring = true)
        capture("53-progression-ruck")
    }

    @Test
    fun incompleteLatestRuckKeepsItsDistanceButCannotInventAnAllureOrLoad() {
        val activity = Activity("incomplete-ruck", "ruck", now - 86400000L, "UTC",
            distanceM = 12_000.0, sources = listOf(Source(Origin.MANUAL, "test", at = now)))
        val state = Snapshot(listOf(Entry("event", activity.id, "activity", activity.at,
            activity.at, "UTC", Codec.json.encodeToString(Activity.serializer(), activity))), true)
        compose.setContent {
            MaterialTheme { Surface { EnduranceProgressScreen(state, {}) } }
        }
        compose.onNodeWithTag("choice-Discipline d’endurance").performClick()
        compose.onNode(hasText("Marche chargée") and hasClickAction()).performClick()
        compose.onNodeWithTag("endurance-latest").performScrollTo().assertTextEquals("12 km")
        compose.onNodeWithTag("endurance-comparison").performScrollTo()
            .assertTextEquals("Comparaison indisponible")
        compose.onNodeWithText("Plus longue distance de tout l’historique : 12 km", substring = true)
            .performScrollTo().assertIsDisplayed()
    }

    @Test(timeout = 20_000)
    fun waitForIdleReturnsWhileADelayedCalculationIsStillReading() {
        val entered = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        compose.setContent {
            MaterialTheme {
                val result = computed(Unit) {
                    entered.countDown()
                    check(release.await(8, java.util.concurrent.TimeUnit.SECONDS))
                    "pret"
                }
                when {
                    result.value == null && result.error == null -> Reading2027("Lecture du journal et des tests…", tag = "progress-reading")
                    result.error != null -> Unavailable2027(result.error!!, {}, tag = "progress-unavailable")
                    else -> Text(result.value!!, modifier = Modifier.testTag("progress-ready"))
                }
            }
        }
        compose.waitForIdle()
        assertEquals(0L, entered.count)
        compose.onNodeWithTag("progress-reading").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("progress-ready").assertDoesNotExist()
        compose.onNodeWithTag("endurance-progress").assertDoesNotExist()
        release.countDown()
        compose.awaitOrDump("calcul retardé terminé") {
            compose.onAllNodesWithTag("progress-ready").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("progress-ready").assertTextEquals("pret")
        compose.onNodeWithTag("progress-reading").assertDoesNotExist()
        compose.onNodeWithTag("progress-unavailable").assertDoesNotExist()
    }

    @Test
    fun aFailedCalculationStaysUnavailableAndDoesNotShowCourse() {
        compose.setContent {
            MaterialTheme {
                val result = computed<String>(Unit) { error("synthetique") }
                when {
                    result.value == null && result.error == null -> Reading2027("Lecture du journal et des tests…", tag = "progress-reading")
                    result.error != null -> Unavailable2027(result.error!!, {}, tag = "progress-unavailable")
                    else -> Text(result.value!!, modifier = Modifier.testTag("endurance-progress"))
                }
            }
        }
        compose.awaitOrDump("calcul indisponible") {
            compose.onAllNodesWithTag("progress-unavailable").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("endurance-progress").assertDoesNotExist()
        compose.onNodeWithTag("progress-reading").assertDoesNotExist()
    }

    @Test
    fun readyProgressWithoutARunGroupHasNoCourseControl() {
        compose.setContent {
            MaterialTheme {
                Surface { ProgressScreen(Snapshot(emptyList(), true), ContentPack.load(), {}, {}, {}, {}, {}) }
            }
        }
        compose.awaitOrDump("accueil Progrès sans Course") {
            compose.onAllNodesWithTag("progress-reading").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithTag("progress-history").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("endurance-progress").assertDoesNotExist()
        compose.onNodeWithTag("progress-unavailable").assertDoesNotExist()
        compose.onNodeWithTag("progress-reading").assertDoesNotExist()
    }
}
