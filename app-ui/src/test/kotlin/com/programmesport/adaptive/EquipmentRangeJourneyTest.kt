package com.programmesport.adaptive

import android.graphics.Bitmap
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
@Config(
    sdk = [34, 35, 36],
    qualifiers = "fr-rFR-w411dp-h891dp",
    application = TestSportApplication::class,
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EquipmentRangeJourneyTest {
    @get:org.junit.Rule(order = -10) val firstVisitWelcome = FirstVisitWelcomeRule()
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    // Record the real target and every window without changing the gesture or its budget.
    // These files contain only this synthetic fixture; they are not delivery artefacts.
    private fun calibrationDiagnostics(stage: String) {
        try {
            val output = File("build/reports/v2-run53/equipment-range-api${android.os.Build.VERSION.SDK_INT}-$stage.txt")
            output.parentFile!!.mkdirs()
            val target = runCatching {
                compose.onNodeWithText("Prendre des repères sur un exercice")
                    .fetchSemanticsNode().let {
                        "id=${it.id}; boundsInRoot=${it.boundsInRoot}; boundsInWindow=${it.boundsInWindow}"
                    }
            }.getOrElse { "Target unavailable: ${it.javaClass.simpleName}" }
            val roots = compose.onAllNodes(isRoot(), useUnmergedTree = true)
            val rootCount = roots.fetchSemanticsNodes().size
            val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
            output.writeText(buildString {
                appendLine("stage=$stage; wallNano=${System.nanoTime()}; composeClockMs=${compose.mainClock.currentTime}")
                appendLine("target=$target")
                appendLine("roots=$rootCount; latestDialogShowing=${org.robolectric.shadows.ShadowDialog.getLatestDialog()?.isShowing}")
                appendLine("loaded=${vm.state.value.loaded}; busy=${vm.busy.value}; entries=${vm.state.value.entries.size}; message=${vm.message.value}")
                appendLine("calibrationChoiceCount=${compose.onAllNodesWithTag("choice-Exercice à évaluer").fetchSemanticsNodes().size}")
                repeat(rootCount) { index ->
                    appendLine("--- window root $index ---")
                    appendLine(roots[index].printToString())
                }
            })
            if (stage == "timeout") {
                // CI skips delivery on a red gate. Keep the pre/post tap coordinates
                // visible in its log, then the failure tree, without dumping every tree.
                for (previous in listOf("after-scroll-before-tap", "after-tap")) {
                    val snapshot = File(output.parentFile,
                        "equipment-range-api${android.os.Build.VERSION.SDK_INT}-$previous.txt")
                    if (snapshot.isFile) println(snapshot.readLines().take(5).joinToString("\n"))
                }
                println(output.readText())
            }
        } catch (error: Exception) {
            // Diagnostics must never replace the original click/timeout failure.
            println("Calibration diagnostic unavailable ($stage): ${error.javaClass.simpleName}")
        }
    }

    private fun click(text: String) {
        val node = compose.onNodeWithText(text)
        if (text in setOf("Enregistrer", "Commencer cette séance")) { runCatching { node.performScrollTo() }; node.performScrollTo().assertIsDisplayed().performClick() }  // form actions share the form scroll (Forms.kt)
        else if (text == "Prendre des repères sur un exercice") {
            node.performScrollTo().assertIsDisplayed().assertIsEnabled()
            calibrationDiagnostics("after-scroll-before-tap")
            node.performClick()
            calibrationDiagnostics("after-tap")
        }
        else node.performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
    }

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
        compose.repositoryFixture { vm.repo.reset() }
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("le journal vide chargé et son accueil", 15000) {
            vm.state.value.loaded && (compose.onAllNodesWithTag("creation-welcome").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithTag("today-2027").fetchSemanticsNodes().isNotEmpty())
        }
        if (compose.onAllNodesWithTag("creation-welcome").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("creation-welcome-later").performScrollTo().performClick()
        }
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("Jour après le choix de découvrir plus tard", 15000) {
            compose.onAllNodesWithTag("today-2027").fetchSemanticsNodes().isNotEmpty()
        }
        val exercise = vm.pack.exercises.first { it.id == "lat_pulldown" }
        val machine =
            vm.pack.equipment
                .first { it.id in exercise.equipment && it.kind == LoadKind.MACHINE }
                .copy(confirmed = true, values = listOf(10.0, 70.0))
        compose.repositoryFixture { vm.repo.put("equipment", machine.id, Codec.json.encodeToString(machine)) }
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.state.value.equipment.any { it.id == machine.id && it.confirmed }
        }
        // Open the real Training → exercise library → equipment path.
        compose.openProductDestination("exercises")
        compose.waitUntil(15000) { compose.onAllNodesWithTag("open-equipment").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("open-equipment").performClick()
        click("Tirage vertical · machine")
        choose("Saisie des charges", "Minimum et maximum")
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
        compose.onNodeWithTag("equipment-verify").performScrollTo().assertIsOff().performClick()
        click("Enregistrer")
        compose.awaitOrDump("les bornes enregistrées et le formulaire matériel fermé", 15000) {
            !vm.busy.value &&
                vm.state.value.equipment.firstOrNull { it.id == machine.id }?.hasRange == true &&
                compose.onAllNodesWithText("Enregistrer").fetchSemanticsNodes().isEmpty()
        }
        // A virtual delay can run before collectAsState/LaunchedEffect has shown the save
        // snackbar. Only its real completion clears vm.message. Synchronize the semantics
        // on every turn so a late UI emission cannot leave a message over the lower row.
        compose.awaitOrDump("le message d’enregistrement fermé avant le clic de calibration", 10000) {
            vm.message.value == null &&
                compose.onAllNodesWithText("Enregistré sur cet appareil").fetchSemanticsNodes().isEmpty()
        }
        val savedMachine = vm.state.value.equipment.single { it.id == machine.id }
        assertEquals(10.0, savedMachine.minKg!!, 0.0)
        assertEquals(70.0, savedMachine.maxKg!!, 0.0)
        val savedEntries = vm.state.value.entries.toList()
        compose.openProductDestination("training")
        // Coach completes off the Compose dispatcher. Its rendered proposal expands the
        // content above calibration; scroll only after that real layout transition.
        compose.awaitOrDump("la proposition d’entraînement rendue avant le clic de calibration", 10000) {
            compose.onAllNodesWithTag("training-home-next").fetchSemanticsNodes().isNotEmpty()
        }
        click("Prendre des repères sur un exercice")
        try {
            compose.awaitOrDump("le choix de l’exercice dans le formulaire de calibration", 10000) {
                compose
                    .onAllNodesWithTag("choice-Exercice à évaluer")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
        } catch (error: AssertionError) {
            calibrationDiagnostics("timeout")
            throw error
        }
        field("Rechercher un mouvement", exercise.fr)
        choose("Exercice à évaluer", exercise.fr)
        field("Charge de travail choisie", "52,5")
        field("Charge d’échauffement choisie", "20,5")
        compose.onNodeWithTag("calibration-confirm").performScrollTo().performClick()
        click("Vérifier la prise de repères")
        compose.onNodeWithText("Repères · ${exercise.fr}").assertExists()
        assertEquals(savedEntries, vm.state.value.entries)
        assertNull(vm.state.value.live)
        assertTrue(vm.state.value.activities.isEmpty())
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
