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
@Config(
    sdk = [34, 35, 36],
    qualifiers = "fr-rFR-w411dp-h891dp",
    application = TestSportApplication::class,
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveEditJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun seed(): Pair<AppModel, Session> {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("today-2027").fetchSemanticsNodes().isNotEmpty()
        }
        val plan = vm.pack.templates.first()
        val first = plan.steps.first { it.block == Block.MAIN }
        val session =
            SessionReducer.start("live-edit", plan, System.currentTimeMillis())
                .copy(
                    current = first.id,
                    stage = Stage.WORK,
                    done = plan.steps.filter { it.block == Block.WARMUP }.map { it.id }.toSet(),
                )
        compose.repositoryFixture {
            val bench = vm.pack.equipment.first { it.id == "bench" }.copy(confirmed = true)
            vm.repo.put("equipment", bench.id, Codec.json.encodeToString(bench))
            vm.repo.start(session, Decision("edit-test", session.started, plan.id, emptyList()))
        }
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("training-live").fetchSemanticsNodes().isNotEmpty()
        }
        return vm to session
    }

    private fun adapt() {
        compose.onNodeWithTag("training-tools-entry").performScrollTo().performClick()
        compose.awaitOrDump("outils de séance") { compose.onAllNodesWithTag("training-tools-sheet").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("training-adapt").performScrollTo().assertIsEnabled().performClick()
    }

    private fun click(text: String) {
        val node = compose.onNodeWithText(text)
        if (text in setOf("Mettre en pause", "Reprendre", "Vérifier l’adaptation", "Appliquer à la suite de la séance", "Revenir aux choix"))
            node.performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
        else node.performScrollTo().assertIsEnabled().performClick()
    }

    private fun field(label: String, value: String) =
        compose.onNode(hasText(label) and hasSetTextAction()).performScrollTo().performTextReplacement(value)

    private fun choose(label: String, option: String) {
        compose.onNodeWithTag("choice-$label").performScrollTo().performClick()
        compose.onNode(hasText(option) and hasClickAction() and hasAnyAncestor(isPopup())).performScrollTo().performClick()
    }

    @Test
    fun pauseSurvivesLeavingAndActivityRecreationWithoutInventingResults() {
        val (vm, original) = seed()
        click("Mettre en pause")
        compose.awaitOrDump("la séance réellement enregistrée en pause") {
            !vm.busy.value && vm.state.value.live?.stage == Stage.PAUSED &&
                compose.onAllNodesWithText("Séance en pause").fetchSemanticsNodes().isNotEmpty()
        }
        val paused = compose.repositoryFixture { Snapshot(vm.repo.current(), true).live!! }
        assertEquals(original.id, paused.id)
        assertEquals(original.current, paused.current)
        assertEquals(original.done, paused.done)
        assertEquals(original.actual, paused.actual)

        compose.openProductDestination("progress")
        compose.awaitOrDump("Progrès ouvert après avoir quitté la séance") {
            compose.onAllNodesWithText("Lire le chemin parcouru. Choisir la suite.").fetchSemanticsNodes().isNotEmpty()
        }
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("Progrès restauré après recréation de l’activité") {
            compose.onAllNodesWithText("Lire le chemin parcouru. Choisir la suite.").fetchSemanticsNodes().isNotEmpty()
        }
        val restored = ViewModelProvider(compose.activity)[AppModel::class.java]
        assertEquals(paused, compose.repositoryFixture { Snapshot(restored.repo.current(), true).live })
        compose.onNodeWithTag("nav-today").performClick()
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("Aujourd’hui et barre de reprise") {
            compose.onAllNodesWithTag("today-2027").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("live-session-bar").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("live-session-bar").performClick()
        compose.awaitOrDump("la même séance en pause retrouvée depuis la barre") {
            compose.onAllNodesWithText("Séance en pause").fetchSemanticsNodes().isNotEmpty()
        }
        click("Reprendre")
        compose.awaitOrDump("la reprise explicitement enregistrée") {
            !restored.busy.value && restored.state.value.live?.stage == Stage.WORK
        }
        val resumed = compose.repositoryFixture { Snapshot(restored.repo.current(), true).live!! }
        assertEquals(original.id, resumed.id)
        assertEquals(original.current, resumed.current)
        assertEquals(original.done, resumed.done)
        assertEquals(original.actual, resumed.actual)
        assertNull(resumed.finished)
        compose.onNodeWithTag("training-tools-entry").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun replacementRequiresReviewAndSupportsUndoWithoutFabricatingResults() {
        val (vm, original) = seed()
        adapt()
        field("Chercher un mouvement", "squat")
        choose("Nouveau mouvement", vm.pack.exercises.first { it.id == "squat" }.fr)
        field("Séries à effectuer", "1")
        field("Répétitions", "8")
        field("Durée en secondes", "40")
        field("Repos en secondes", "90")
        field("Retour contrôlé · secondes", "2")
        compose.onNodeWithTag("tempo-phase-1").performScrollTo().performClick()
        field("Pause après le retour · secondes", "1")
        compose.onNodeWithTag("tempo-phase-2").performScrollTo().performClick()
        field("Effort · secondes", "2")
        field("RIR cible · facultatif", "4")
        choose("Matériel et convention de charge", "Poids du corps")
        click("Vérifier l’adaptation")
        compose.waitUntil(15000) {
            compose
                .onAllNodesWithText("Appliquer à la suite de la séance")
                .fetchSemanticsNodes()
                .isNotEmpty() && !vm.busy.value
        }
        assertEquals(original, compose.repositoryFixture { Snapshot(vm.repo.current(), true).live })
        capture("40-live-edit-review")
        click("Appliquer à la suite de la séance")
        compose.awaitOrDump("adaptation réellement engagée") {!vm.busy.value && vm.state.value.live?.plan != original.plan}
        // Claude groups secondary operations in the tools sheet; undo still uses the real runtime.
        compose.onNodeWithTag("training-tools-entry").performScrollTo().performClick()
        compose.waitUntil(15000) {
            compose
                .onAllNodesWithText("Annuler la dernière adaptation")
                .fetchSemanticsNodes()
                .isNotEmpty() && !vm.busy.value
        }
        val changed = compose.repositoryFixture { Snapshot(vm.repo.current(), true).live!! }
        assertTrue(changed.actual.isEmpty())
        val adapted=changed.plan.steps.first { it.id == changed.current }
        assertEquals("squat", adapted.exercise)
        assertEquals(8, adapted.reps)
        assertEquals(40, adapted.seconds)
        assertEquals(listOf("2", "1", "2"), TempoInput.parts(adapted.tempo)?.take(3))
        assertTrue(original.current in changed.retired)
        click("Annuler la dernière adaptation")
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            !vm.busy.value && vm.state.value.live?.plan == original.plan
        }
        assertEquals(
            original.actual,
            compose.repositoryFixture { Snapshot(vm.repo.current(), true).live!!.actual },
        )
    }

    @Test
    fun reorderIsExplicitAndCancellingPreservesTheUnvalidatedDraft() {
        val (vm, original) = seed()
        // Entraînement 2027 : brouillon de série réglé par − / + (plus de champ libre) ; il doit survivre à l'adaptation abandonnée.
        fun reps() = compose.onNodeWithTag("training-reps-value", useUnmergedTree = true).fetchSemanticsNode().config[
            androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString("") { it.text }
        repeat(2) { compose.onNodeWithTag("training-reps-plus").performScrollTo().performClick() }
        val draft = reps()
        adapt()
        choose("Modification", "Changer l’ordre")
        val first = original.current!!
        compose.onNodeWithTag("move-down-$first").performScrollTo().performClick()
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithText("Abandonner l’adaptation ?").assertExists()
        assertEquals(original, compose.repositoryFixture { Snapshot(vm.repo.current(), true).live })
        compose.onNodeWithText("Abandonner").performClick()
        assertEquals(draft, reps())
        assertEquals(original, compose.repositoryFixture { Snapshot(vm.repo.current(), true).live })
        adapt()
        choose("Modification", "Changer l’ordre")
        compose.onNodeWithTag("move-down-$first").performScrollTo().performClick()
        click("Vérifier l’adaptation")
        compose.waitUntil(15000) {
            compose
                .onAllNodesWithText("Appliquer à la suite de la séance")
                .fetchSemanticsNodes()
                .isNotEmpty() && !vm.busy.value
        }
        click("Appliquer à la suite de la séance")
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            !vm.busy.value && vm.state.value.live?.let { it.current != first } == true
        }
        val changed = compose.repositoryFixture { Snapshot(vm.repo.current(), true).live!! }
        assertEquals(original.plan.steps.toSet(), changed.plan.steps.toSet())
        assertTrue(changed.actual.isEmpty())
        capture("41-live-edit-guidance")
    }

    @Test
    fun ChosenPreparationIsReviewedThenGuidedBeforeTheNewExercise() {
        val (vm, original) = seed()
        adapt()
        field("Chercher un mouvement", "incline")
        choose("Nouveau mouvement", vm.pack.exercises.first { it.id == "incline_pushup" }.fr)
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            !vm.busy.value &&
                compose.onAllNodesWithTag("live-specific-warmup").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("live-specific-warmup").performScrollTo().performClick()
        click("Vérifier l’adaptation")
        compose.waitUntil(15000) {
            compose
                .onAllNodesWithText("Appliquer à la suite de la séance")
                .fetchSemanticsNodes()
                .isNotEmpty() && !vm.busy.value
        }
        capture("44-specific-warmup-review")
        assertEquals(original, compose.repositoryFixture { Snapshot(vm.repo.current(), true).live })
        click("Appliquer à la suite de la séance")
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            !vm.busy.value && vm.state.value.live?.plan?.steps?.any { it.prepares != null } == true
        }
        val live = vm.state.value.live!!
        val warm = live.plan.steps.first { it.id == live.current }
        assertEquals(Block.WARMUP, warm.block)
        assertEquals(4, warm.reps)
        val work = live.plan.steps.first { it.id == warm.prepares }
        assertTrue(warm.id in work.dependsOn)
        assertEquals(original.actual, live.actual)
        val backup = compose.repositoryFixture { vm.repo.backup() }
        assertTrue(Journal.validate(backup.entries).isEmpty())
        val restored = Journal.inspect(Codec.json.encodeToString(backup))
        assertEquals(live, Snapshot(Journal.visible(restored.entries), true).live)
    }

    @Test
    fun proposedDoseCanBeEditedAndKeepsItsOriginalRationale() {
        val (vm, original) = seed()
        adapt()
        field("Chercher un mouvement", "incline")
        choose("Nouveau mouvement", vm.pack.exercises.first { it.id == "incline_pushup" }.fr)
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            !vm.busy.value &&
                compose
                    .onAllNodesWithText(
                        "Les champs reprennent ce point de départ et restent modifiables. La vérification utilise tes valeurs finales."
                    )
                    .fetchSemanticsNodes()
                    .isNotEmpty()
        }
        compose.onNode(hasText("Répétitions") and hasSetTextAction()).assertTextContains("6")
        compose.onNodeWithText("RIR cible · facultatif").assertTextContains("4")
        field("Répétitions", "8")
        click("Comment lire ce tempo ?")
        compose
            .onNodeWithText(TempoInput.example("incline_pushup"))
            .performScrollTo()
            .assertIsDisplayed()
        capture("42-live-suggestions-review-tempo")
        click("Vérifier l’adaptation")
        compose.waitUntil(15000) {
            compose
                .onAllNodesWithText("Appliquer à la suite de la séance")
                .fetchSemanticsNodes()
                .isNotEmpty() && !vm.busy.value
        }
        assertEquals(original, compose.repositoryFixture { Snapshot(vm.repo.current(), true).live })
        click("Appliquer à la suite de la séance")
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            !vm.busy.value &&
                vm.state.value.live?.plan?.steps?.any { it.suggestion != null } == true
        }
        val live = compose.repositoryFixture { Snapshot(vm.repo.current(), true).live!! }
        val step = live.plan.steps.first { it.id == live.current }
        assertEquals(8, step.reps)
        assertEquals(6, step.suggestion!!.proposed.reps)
        assertEquals("calibration-protocol", step.suggestion!!.basis)
        assertEquals(original.actual, live.actual)
    }

    private fun capture(name: String) {
        val file = File("build/screenshots/$name-api${android.os.Build.VERSION.SDK_INT}.png")
        file.parentFile.mkdirs()
        val bitmap =
            if (name.contains("review"))
                compose.runOnIdle {
                    val view =
                        org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
                    Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
                        view.draw(android.graphics.Canvas(it))
                    }
                }
            else compose.onRoot().captureToImage().asAndroidBitmap()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
