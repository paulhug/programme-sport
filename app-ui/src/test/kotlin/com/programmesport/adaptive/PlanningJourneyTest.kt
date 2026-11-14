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
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlanningJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val day = 86400000L

    private fun seed(days: List<Int>): AppModel {
        val model = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { model.repo.reset() }
        compose.waitUntil(15000) {
            compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty()
        }
        val load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0)
        val work =
            Step(
                "bench-work",
                "bench",
                Block.MAIN,
                2,
                reps = 10,
                load = load,
                rest = 90,
                tempo = "2/0/1",
                rir = 3,
                instruction = "Test de parcours",
                purpose = "Test",
            )
        val base = model.pack.templates.first()
        val plan =
            base.copy(
                id = "custom-reference",
                name = "Force test",
                calibration = false,
                engine = Versions.ENGINE,
                steps =
                    base.steps.filter { it.block == Block.WARMUP } +
                        work +
                        base.steps.filter { it.block !in setOf(Block.WARMUP, Block.MAIN) },
            )
        val now = System.currentTimeMillis()
        compose.repositoryFixture {
            for (id in listOf("bar20", "bench")) {
                val item =
                    model.pack.equipment
                        .first { it.id == id }
                        .copy(
                            confirmed = true,
                            values =
                                if (id == "bar20") listOf(57.5, 60.0, 62.5, 65.0) else emptyList(),
                        )
                model.repo.put("equipment", id, Codec.json.encodeToString(item))
            }
            days.forEachIndexed { index, d ->
                val at = now - d * day
                val id = "history-$index"
                val actual =
                    (1..2).map { n ->
                        SetResult(
                            "$id-$n",
                            work.id,
                            work.exercise,
                            work.block,
                            n,
                            at + n * 1000,
                            load,
                            reps = 10,
                            rir = 3,
                            techniqueOk = true,
                        )
                    }
                model.repo.start(
                    SessionReducer.start(id, plan, at).copy(actual = actual),
                    Decision("decision-$index", at, plan.id, emptyList()),
                )
                model.repo.act(
                    Action(
                        "finish-$index",
                        id,
                        // Only a completed session is evidence for a load increase; since the V1.1
                        // progression rule a partial (aborted) session never justifies one.
                        ActionKind.FINISH,
                        at + 1200000,
                        at + 1200000,
                        "test",
                    )
                )
            }
        }
        compose.openProductDestination("progress")
        compose.awaitOrDump("l’historique Progrès calculé") {
            compose.onAllNodesWithTag("progress-history").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("progress-history").performScrollTo().performClick()
        compose.waitUntil(10000) {
            compose
                .onAllNodesWithText("Préparer la suite de cette séance")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        return model
    }

    private fun capture(name: String) {
        val file = File("build/screenshots/$name.png")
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
    fun nextSessionShowsTheLoadChangeAndStartsExactlyThePreviewedPrescription() {
        val model = seed(listOf(4, 1))
        compose
            .onAllNodesWithText("Préparer la suite de cette séance")[0]
            .performScrollTo()
            .performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Suite · Force test").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("training-preview-why-bench-work").performScrollTo()
            .assertTextContains("+2,5 kg", substring = true)
        compose
            .onAllNodesWithText("62,5 kg au total, barre comprise", substring = true).onFirst()
            .performScrollTo()
            .assertIsDisplayed()
        capture("22-prochaine-charge")
        assertNull(model.state.value.live)
        assertEquals(
            setOf(60.0),
            model.state.value.activities.flatMap { it.sets }.map { it.load.kg }.toSet(),
        )
        compose.onNodeWithTag("training-start").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Séance en cours").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(
            62.5,
            model.state.value.live!!.plan.steps.first { it.exercise == "bench" }.load.kg!!,
            0.0,
        )
        assertEquals(2, model.state.value.activities.size)
    }

    @Test
    fun recoveryPreviewDoesNotAdvanceAStageAndKeepsTheRecordedSessionIntact() {
        val model = seed(listOf(10))
        compose.onNodeWithText("Préparer la suite de cette séance").performScrollTo().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Suite · Force test").fetchSemanticsNodes().isNotEmpty()
        }
        // Les mots du moteur (« Reprise · étape 1/3, cible 70 % ») restent sur l'ajustement.
        // L'aperçu dit la cause Experience : étape 1 sur 3, 70 % de la dose d'avant.
        compose.onNodeWithTag("training-preview-why-bench-work").performScrollTo()
            .assertTextContains("Reprise après", substring = true)
            .assertTextContains("étape 1 sur 3", substring = true)
            .assertTextContains("70 % de la dose d'avant", substring = true)
        capture("23-reprise-progressive")
        compose.onNodeWithTag("training-start").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Séance en cours").fetchSemanticsNodes().isNotEmpty()
        }
        val target = model.state.value.live!!.plan.steps.first { it.exercise == "bench" }
        assertEquals(7, target.reps)
        assertEquals(1, target.adjustment!!.phase)
        assertEquals(listOf(10, 10), model.state.value.activities.single().sets.map { it.reps })
        assertTrue(model.state.value.live!!.actual.isEmpty())
    }

    @Test
    fun changedInventoryCannotSilentlyAlterOrStartAnOutdatedPreview() {
        val model = seed(listOf(4, 1))
        compose
            .onAllNodesWithText("Préparer la suite de cette séance")[0]
            .performScrollTo()
            .performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Suite · Force test").fetchSemanticsNodes().isNotEmpty()
        }
        val changed =
            model.state.value.equipment
                .first { it.id == "bar20" }
                .copy(values = listOf(57.5, 60.0, 65.0))
        compose.repositoryFixture { model.repo.put("equipment", changed.id, Codec.json.encodeToString(changed)) }
        // The open preview now rechecks its source as soon as the inventory changes: it shows the
        // stale notice and disables its start button instead of refusing after the tap.
        compose.awaitOrDump("aperçu périmé signalé", 10000) {
            model.state.value.equipment.first { it.id == "bar20" }.values == changed.values &&
                compose.onAllNodesWithTag("training-preview-stale").fetchSemanticsNodes().isNotEmpty()
        }
        compose
            .onNodeWithTag("training-preview-stale")
            .assertTextEquals("Le budget, le matériel, le programme ou le jour de cet aperçu a changé. " +
                "Reviens aux propositions pour relire la séance avant de commencer.")
        compose.onNodeWithTag("training-start").performScrollTo().assertIsDisplayed().assertIsNotEnabled().performClick()
        compose.waitForIdle()
        assertNull(model.state.value.live)
        compose.onNodeWithText("Commencer cette séance").assertExists()
        compose.onNodeWithTag("training-preview-return").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun committedInventoryChangeIsCheckedBeforeTheUiReceivesIt() {
        val model = seed(listOf(4, 1))
        val input = model.state.value.input(model.pack)
        val preview =
            Engine(model.pack, java.time.Clock.systemUTC()).recommend(input).plans.first {
                it.id.startsWith("repeat-")
            }
        assertEquals(62.5, preview.steps.first { it.exercise == "bench" }.load.kg!!, 0.0)
        val changed =
            input.equipment.first { it.id == "bar20" }.copy(values = listOf(57.5, 60.0, 65.0))
        var error: String? = null
        compose.runOnIdle {
            // Commit to Room while the main thread cannot yet receive the updated UI snapshot.
            compose.repositoryFixture {
                model.repo.put("equipment", changed.id, Codec.json.encodeToString(changed))
            }
            assertTrue(62.5 in model.state.value.equipment.first { it.id == "bar20" }.values)
            model.start(preview, onError = { error = it })
        }
        compose.waitUntil(10000) {
            compose.todaySurfaceNodes().fetchSemanticsNodes()
            !model.busy.value
        }
        compose.waitForIdle()
        assertNull("An outdated UI snapshot must never authorize a session", model.state.value.live)
        assertNotNull("The user must be told to review the prescription", error)
        assertEquals("La prescription a changé depuis l’aperçu. Reviens aux propositions pour vérifier la nouvelle séance avant de commencer.",error)
        val stored = compose.repositoryFixture { model.repo.backup() }
        assertEquals(2, Journal.visible(stored.entries).count { it.kind == "session" })
    }
}
