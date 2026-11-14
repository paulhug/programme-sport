package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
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
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CalibrationJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun model(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.waitUntil(15000) {
            compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty() &&
                vm.state.value.emptyExceptTodayEditorial
        }
        return vm
    }

    private fun open() {
        compose.openProductDestination("training")
        compose.onNodeWithText("Prendre des repères sur un exercice")
            .performScrollTo()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Répétitions par série · 4 à 10").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun capture(name: String, form: Boolean = false) {
        val file = File("build/screenshots/$name.png")
        file.parentFile!!.mkdirs()
        if (form) {
            // PixelCopy in this Robolectric setup captures the activity beneath a Dialog.
            // Draw the actual dialog window instead of accepting a misleading screenshot.
            val bitmap = compose.runOnIdle {
                val view = org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
                Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
                    view.draw(android.graphics.Canvas(it))
                }
            }
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } else {
            file.outputStream().use {
                compose
                    .onAllNodes(isRoot())
                    .onLast()
                    .captureToImage()
                    .asAndroidBitmap()
                    .compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }

    @Test
    fun detailsAndPreviewKeepTheChosenDoseAndStartOnlyOnExplicitValidation() {
        val vm = model()
        open()
        compose
            .onNodeWithText("Répétitions par série · 4 à 10")
            .performScrollTo()
            .performTextReplacement("8")
        compose
            .onNodeWithText("Repos en secondes · 60 à 300")
            .performScrollTo()
            .performTextReplacement("120")
        compose.onNodeWithText("Voir l’exercice en détail").performScrollTo().performClick()
        compose.onNodeWithTag("return-from-exercise").performClick()
        compose.onNodeWithText("Répétitions par série · 4 à 10").assertTextContains("8")
        compose.onNodeWithText("Repos en secondes · 60 à 300").assertTextContains("120")
        compose.onNodeWithTag("calibration-confirm").performScrollTo().performClick()
        capture("24-prise-de-reperes", form = true)
        compose.onNodeWithText("Vérifier la prise de repères").performScrollTo().performClick()
        compose.onNodeWithText("Repères · Pompes au mur").assertExists()
        assertNull(vm.state.value.live)
        assertTrue(vm.state.value.activities.isEmpty())
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithText("Répétitions par série · 4 à 10").assertTextContains("8")
        compose.onNodeWithText("Vérifier la prise de repères").performScrollTo().performClick()
        compose.onNodeWithTag("training-start").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Séance en cours").fetchSemanticsNodes().isNotEmpty()
        }
        val session = vm.state.value.live!!
        val target = session.plan.steps.single { it.block == Block.MAIN }
        assertEquals(8, target.reps)
        assertEquals(120, target.rest)
        assertTrue(session.plan.calibration)
        assertTrue(session.actual.isEmpty())
    }

    @Test
    fun loadedReferenceRequiresExplicitAvailableChargesAndRetainsTotalBarConvention() {
        val vm = model()
        compose.repositoryFixture {
            for (id in listOf("bench", "bar20")) {
                val e =
                    vm.pack.equipment
                        .first { it.id == id }
                        .copy(
                            confirmed = true,
                            values = if (id == "bar20") listOf(20.0, 40.0, 60.0) else emptyList(),
                        )
                vm.repo.put("equipment", id, Codec.json.encodeToString(e))
            }
        }
        compose.waitUntil(10000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.state.value.equipment.size == 2
        }
        open()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Rechercher un mouvement").fetchSemanticsNodes().isNotEmpty()
        }
        compose
            .onNodeWithText("Rechercher un mouvement")
            .performTextReplacement("couché à la barre")
        compose.onNodeWithText("Pompes au mur").performClick()
        compose.onNodeWithText("Développé couché à la barre").performClick()
        compose.onNodeWithTag("calibration-confirm").performScrollTo().performClick()
        compose.onNodeWithText("Vérifier la prise de repères").performScrollTo().performClick()
        compose
            .onNodeWithTag("calibration-error")
            .assertTextContains("Choisis une charge confirmée.")
        compose.onNodeWithTag("choice-Charge de travail choisie").performScrollTo().performClick()
        compose.onNodeWithText("60 kg au total, barre comprise").performClick()
        compose
            .onNodeWithTag("choice-Charge d’échauffement choisie")
            .performScrollTo()
            .performClick()
        compose.onNodeWithText("20 kg au total, barre comprise").performClick()
        compose.onNodeWithText("Modifier les charges disponibles").performScrollTo().performClick()
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithText("60 kg au total, barre comprise").assertExists()
        compose.onNodeWithText("20 kg au total, barre comprise").assertExists()
        compose.onNodeWithTag("calibration-confirm").performScrollTo().performClick()
        compose.onNodeWithText("Vérifier la prise de repères").performScrollTo().performClick()
        compose.onNodeWithText("Repères · Développé couché à la barre").assertExists()
        compose.onNodeWithTag("training-start").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Séance en cours").fetchSemanticsNodes().isNotEmpty()
        }
        val p = vm.state.value.live!!.plan
        assertEquals(60.0, p.steps.single { it.block == Block.MAIN }.load.kg!!, 0.0)
        assertEquals(20.0, p.steps.single { it.id == "reference-warmup" }.load.kg!!, 0.0)
    }

    @Test
    fun journalExplainsMissingMarginAndCorrectionUnlocksOrdinaryNextSession() {
        val vm = model()
        val now = System.currentTimeMillis() - 3600000
        val p =
            CalibrationPlanning(vm.pack)
                .create(
                    "fixture",
                    "wall_pushup",
                    Load(LoadKind.BODYWEIGHT),
                    Load(LoadKind.BODYWEIGHT),
                    vm.pack.equipment,
                    acknowledged = true,
                )
        val target = p.steps.single { it.block == Block.MAIN }
        val actual =
            (1..2).map { n ->
                SetResult(
                    "result-$n",
                    target.id,
                    target.exercise,
                    Block.MAIN,
                    n,
                    now + n * 1000,
                    target.load,
                    reps = 6,
                    rir = if (n == 1) null else 4,
                    techniqueOk = true,
                )
            }
        compose.repositoryFixture {
            vm.repo.start(
                SessionReducer.start("cal", p, now).copy(actual = actual),
                Decision("decision", now, p.id, p.reasons),
            )
            // V1.1 (e637fdcff) : une séance arrêtée (ABORT) reste partielle et ne valide jamais de repère ;
            // ce parcours porte sur la marge (RIR) manquante d'une séance menée à son terme.
            vm.repo.act(
                Action("finish", "cal", ActionKind.FINISH, now + 1200000, now + 1200000, "test")
            )
        }
        compose.openProductDestination("progress")
        compose.awaitOrDump("la nouvelle surface Progrès prête") {
            compose.onAllNodesWithTag("progress-history").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("progress-history").performScrollTo().performClick()
        compose
            .onNodeWithTag("calibration-summary")
            .performScrollTo()
            .assertTextContains("Repère à compléter")
        compose
            .onNodeWithText("RIR réel manquant sur au moins une série.")
            .performScrollTo()
            .assertIsDisplayed()
        capture("25-bilan-reperes")
        compose.repositoryFixture {
            vm.repo.act(
                Action(
                    "edit",
                    "cal",
                    ActionKind.EDIT_RESULT,
                    now + 1800000,
                    now + 1800000,
                    "test",
                    actual.first().copy(rir = 4),
                    actual.first().id,
                )
            )
        }
        compose.waitUntil(10000) {
            compose
                .onAllNodesWithText("Repère exploitable pour préparer la suite")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithText("Préparer la suite de cette séance").performScrollTo().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Commencer cette séance").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("training-start").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Séance en cours").fetchSemanticsNodes().isNotEmpty()
        }
        assertFalse(vm.state.value.live!!.plan.calibration)
        assertEquals(6, vm.state.value.live!!.plan.steps.single { it.block == Block.MAIN }.reps)
        assertEquals(1, vm.state.value.activities.size)
    }
}
