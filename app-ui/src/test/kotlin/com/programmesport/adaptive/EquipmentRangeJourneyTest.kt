package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [34, 35, 36],
    qualifiers = "fr-rFR-w411dp-h891dp",
    application = TestSportApplication::class,
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EquipmentRangeJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun field(label: String, value: String) =
        compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)

    private fun choose(label: String, option: String) {
        compose.onNodeWithTag("choice-$label").performScrollTo().performClick()
        compose
            .onNode(hasText(option) and hasClickAction() and !hasSetTextAction())
            .performScrollTo()
            .performClick()
    }

    @Test
    fun EditMachineBoundsThenChooseExactWorkAndWarmupLoads() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        runBlocking { vm.repo.reset() }
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("À votre rythme").fetchSemanticsNodes().isNotEmpty()
        }
        val exercise = vm.pack.exercises.first { it.id == "lat_pulldown" }
        val machine =
            vm.pack.equipment
                .first { it.id in exercise.equipment && it.kind == LoadKind.MACHINE }
                .copy(confirmed = true, values = listOf(10.0, 70.0))
        runBlocking { vm.repo.put("equipment", machine.id, Codec.json.encodeToString(machine)) }
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.state.value.equipment.any { it.id == machine.id && it.confirmed }
        }
        // The bottom bar holds five destinations since the mobile navigation rework; Exercices
        // is still tab 2, reached through the "Plus" sheet.
        compose.onNodeWithTag("nav-more").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("more-Exercices").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("more-Exercices").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("open-equipment").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("open-equipment").performClick()
        click(machine.name + " · confirmé")
        compose.onNodeWithText("Charge minimale affichée (kg)").assertTextContains("10")
        field("Charge minimale affichée (kg)", "10")
        field("Charge maximale affichée (kg)", "70")
        val picture =
            File("build/screenshots/43-machine-range-api${android.os.Build.VERSION.SDK_INT}.png")
        picture.parentFile!!.mkdirs()
        val bitmap = compose.runOnIdle {
            val view = org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
                view.draw(android.graphics.Canvas(it))
            }
        }
        picture.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        click("Enregistrer")
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            !vm.busy.value &&
                vm.state.value.equipment.firstOrNull { it.id == machine.id }?.hasRange == true
        }
        // Let the save snackbar finish before tapping the control it may cover.
        compose.mainClock.advanceTimeBy(5000)
        compose.waitForIdle()
        compose.onNodeWithTag("nav-today").performClick()
        click("Prendre des repères sur un exercice")
        compose.waitUntil(10000) {
            compose
                .onAllNodesWithTag("choice-Exercice à évaluer")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        field("Rechercher un mouvement", exercise.fr)
        choose("Exercice à évaluer", exercise.fr)
        field("Charge de travail choisie", "52,5")
        field("Charge d’échauffement choisie", "20,5")
        compose.onNodeWithTag("calibration-confirm").performScrollTo().performClick()
        click("Vérifier la prise de repères")
        compose.onNodeWithText("Repères · ${exercise.fr}").assertExists()
        click("Commencer cette séance")
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            !vm.busy.value && vm.state.value.live != null
        }
        val session = vm.state.value.live!!
        assertEquals(52.5, session.plan.steps.single { it.block == Block.MAIN }.load.kg!!, 0.0)
        assertEquals(20.5, session.plan.steps.single { it.id == "reference-warmup" }.load.kg!!, 0.0)
        assertTrue(session.actual.isEmpty())
    }
}
