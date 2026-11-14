package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.programmesport.*
import java.io.File
import kotlinx.serialization.encodeToString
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
class UiJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    /** Use the real Run52 hubs and feature search; retain the historical business assertions. */
    private fun openSurface(id: String) {
        compose.openProductDestination(id)
        if (id == "routes") openOutdoorPlannerForTest(compose)
    }

    private fun openSessionPreview() {
        val open = compose.onNodeWithTag("today-open-session")
        // The closest scroll semantics now belong to the horizontal day pager.
        // ScrollTo on its descendant cannot move the outer vertical page; use its
        // real vertical accessibility action, without bypassing the Today entry.
        open.assertExists()
        val page = compose.onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(
            androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange))
        // Target coordinates inside the tall day pager may be clipped. Move the outer
        // vertical accessibility scroll and retain the real visible-button click.
        for (attempt in 0 until 8) {
            if (runCatching { open.assertIsDisplayed() }.isSuccess) break
            val viewportHeight = page.fetchSemanticsNode().boundsInRoot.height
            check(viewportHeight > 0f)
            page.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy) {
                it(0f, viewportHeight / 2f)
            }
            compose.mainClock.advanceTimeBy(500)
            compose.waitForIdle()
        }
        try {
            open.assertIsDisplayed().assertIsEnabled().performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Commencer cette séance").fetchSemanticsNodes().isNotEmpty()
            }
        } catch (t: Throwable) {
            throw AssertionError(compose.onRoot().printToString(), t)
        }
    }

    private fun ready() {
        // Reset the actual screen model: Robolectric may retain an AndroidViewModel factory
        // whose Application differs from ApplicationProvider's next test instance.
        val model = androidx.lifecycle.ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { model.repo.reset() }
        try {
            // These asynchronously loaded references change the hero's vertical position.
            // Await the actual final content before testing its visibility and scroll.
            compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
            compose.waitUntil(15000) {
                compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty() &&
                    model.state.value.loaded &&
                    model.state.value.emptyExceptTodayEditorial &&
                    compose.onAllNodesWithText("Voir la séance complète").fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodesWithTag("today-epigraph").fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodesWithTag("today-week-title").fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: ComposeTimeoutException) {
            throw AssertionError(
                "Test loaded=${model.state.value.loaded}; entries=${model.state.value.entries.size}; message=${model.message.value}; repository entries=" +
                    compose.repositoryFixture { model.repo.backup().entries.size } +
                    "\n" +
                    compose.onRoot().printToString(),
                e,
            )
        }
        compose.waitForIdle()
    }

    private fun screenshot(name: String) {
        val f = File("build/screenshots/$name-api${android.os.Build.VERSION.SDK_INT}.png")
        f.parentFile!!.mkdirs()
        compose
            .onRoot()
            .captureToImage()
            .asAndroidBitmap()
            .compress(Bitmap.CompressFormat.PNG, 100, f.outputStream())
    }

    @Test
    fun emptyJournalDoesNotInventPerformanceAndNavigationWorks() {
        ready()
        compose.onNodeWithText("Voir la séance complète").assertExists()
        screenshot("01-aujourdhui")
        compose.openProductDestination("progress")
        compose.onNodeWithText("Lire le chemin parcouru. Choisir la suite.").assertExists()
        compose.awaitOrDump("Progrès 2027 calculé depuis le journal vide") {
            compose.onAllNodesWithText("Ton histoire commence ici.").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("min renseignées").assertDoesNotExist()
        screenshot("02-progression")
        openSurface("profile")
        compose.onNodeWithText("Ton application, tes repères, tes données.").assertExists()
        screenshot("03-profil")
    }

    @Test
    fun equipmentCanBeFoundAndEditedInItsOwnSectionWithEarlierValuesPreserved() {
        ready()
        val model = androidx.lifecycle.ViewModelProvider(compose.activity)[AppModel::class.java]
        val saved =
            model.pack.equipment
                .first { it.kind == LoadKind.PAIR }
                .copy(confirmed = true, values = listOf(10.0, 12.5, 15.0))
        compose.repositoryFixture {
            model.repo.put("equipment", saved.id, Codec.json.encodeToString(saved))
        }
        openSurface("profile")
        compose.onNodeWithText("Matériel disponible").assertDoesNotExist()
        openSurface("exercises")
        compose.onNodeWithTag("open-equipment").performClick()
        compose.onNodeWithText("Matériel disponible").assertIsDisplayed()
        compose.onNodeWithText("Rechercher un matériel").performTextInput(saved.name)
        compose.waitUntil(10000) {
            compose
                .onAllNodesWithText(saved.name + " · confirmé")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        screenshot("18-materiel")
        compose.onNodeWithText(saved.name + " · confirmé").performScrollTo().performClick()
        val values = compose.onNodeWithText("Masses disponibles par main, séparées par ;")
        values.assertTextContains("10 ; 12,5 ; 15")
        values.performTextReplacement("10 ; 12,5 ; 15 ; 17,5")
        compose.onNodeWithText("Enregistrer").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Enregistrer").fetchSemanticsNodes().isEmpty()
        }
        // The save snackbar overlaps the lower training row on this phone. Let its normal
        // duration finish before sending the actual touch, as in EquipmentRangeJourneyTest.
        compose.mainClock.advanceTimeBy(5000)
        compose.waitUntil(10000) { compose.onAllNodesWithText("Enregistré sur cet appareil").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("nav-today").performClick()
        openSurface("equipment")
        try { compose.onNodeWithText("Rechercher un matériel").assertTextContains(saved.name) }
        catch(t:AssertionError) { throw AssertionError(compose.onRoot().printToString(),t) }
        org.junit.Assert.assertEquals(
            listOf(10.0, 12.5, 15.0, 17.5),
            model.state.value.equipment.single { it.id == saved.id }.values,
        )
    }

    private fun startPreviewedSession() {
        compose.onNodeWithTag("training-start").performScrollTo().assertIsDisplayed().performClick()
        try {
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Séance en cours").fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: ComposeTimeoutException) {
            val model = androidx.lifecycle.ViewModelProvider(compose.activity)[AppModel::class.java]
            throw AssertionError(
                "Start failed: entries=${model.state.value.entries.size}; message=${model.message.value}; live=${model.state.value.live?.id}; " +
                    compose.onAllNodes(isRoot()).fetchSemanticsNodes().joinToString {
                        it.config.toString()
                    } +
                    "; preview error=" +
                    compose
                        .onAllNodesWithTag("plan-start-error")
                        .fetchSemanticsNodes()
                        .joinToString { it.config.toString() },
                e,
            )
        }
    }

    /** Valeur affichée d'un réglage de la série (Entraînement 2027 : réglage − / +, pas de champ libre). */
    private fun draftValue(tag: String) =
        compose.onNodeWithTag("$tag-value", useUnmergedTree = true).fetchSemanticsNode().config[
            androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString("") { it.text }

    // Entraînement 2027 (TRAINING-2027) : l'ancien formulaire vide est remplacé par une série
    // préparée depuis la cible ; la garantie testée reste la même — rien n'est enregistré sans
    // l'appui explicite, et ce qui est enregistré est exactement ce que dit le bouton.
    @Test
    fun fullSessionPreviewThenStartShowsExactlyWhatWillBeRecorded() {
        ready()
        val model = androidx.lifecycle.ViewModelProvider(compose.activity)[AppModel::class.java]
        openSessionPreview()
        startPreviewedSession()
        compose.onNodeWithTag("training-set-card").assertExists()
        val live = model.state.value.live!!
        val step = live.plan.steps.first { it.id == live.current }
        val target = requireNotNull(step.seconds)
        compose.onNodeWithTag("training-validate").assertTextContains(
            "Valider · " + HumanDuration.seconds(target.toLong(), HumanDuration.Precision.SECONDS), substring = true)
        screenshot("04-seance")
        org.junit.Assert.assertTrue(model.state.value.live!!.actual.isEmpty())
    }

    @Test
    fun exerciseDetailReturnsToTheLiveDraftWithoutValidatingIt() {
        ready()
        val model = androidx.lifecycle.ViewModelProvider(compose.activity)[AppModel::class.java]
        openSessionPreview()
        startPreviewedSession()
        val live = model.state.value.live!!
        val target = requireNotNull(live.plan.steps.first { it.id == live.current }.seconds)
        // Non lancé, le minuteur n'affiche pas de temps restant (« — ») ; la durée prévue reste dite dans l'explication.
        compose.onNodeWithTag("training-work-timer-value", useUnmergedTree = true).assertTextEquals("—")
        org.junit.Assert.assertTrue(com.programmesport.experience.training.SessionTimerPresentation.work(null, target, null, false)
            .stateFr.contains(com.programmesport.HumanDuration.seconds(target.toLong(), com.programmesport.HumanDuration.Precision.SECONDS)))
        compose.onNodeWithTag("training-seconds-minus").performScrollTo().performClick()
        val adjusted = draftValue("training-seconds")
        org.junit.Assert.assertNotEquals(HumanDuration.seconds(target.toLong(), HumanDuration.Precision.SECONDS), adjusted)
        compose.onNodeWithTag("training-exercise").performScrollTo().performClick()
        compose.onNodeWithTag("return-from-exercise").assertExists()
        compose.onNodeWithTag("exercise-sketch", useUnmergedTree = true).assertExists()
        screenshot("05-fiche-exercice")
        compose.onNodeWithTag("return-from-exercise").performClick()
        compose.onNodeWithText("Séance en cours").assertExists()
        org.junit.Assert.assertEquals(adjusted, draftValue("training-seconds"))
        org.junit.Assert.assertTrue(model.state.value.live!!.actual.isEmpty())
    }

    @Test
    fun accidentalValidationCanBeUndoneFromTheLiveSession() {
        ready()
        val model = androidx.lifecycle.ViewModelProvider(compose.activity)[AppModel::class.java]
        openSessionPreview()
        startPreviewedSession()
        compose.onNodeWithTag("training-validate").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithTag("training-undo-last").fetchSemanticsNodes().isNotEmpty() &&
                model.state.value.live?.actual?.size == 1
        }
        compose.onNodeWithTag("training-undo-last").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(10000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes(); model.state.value.live?.actual?.isEmpty() == true }
        compose.onNodeWithTag("training-progress").assertTextContains("Séries 0/", substring = true)
        org.junit.Assert.assertEquals(ActionKind.UNDO_LAST.name, model.state.value.live!!.corrections.last().kind)
        screenshot("10-validation-annulee")
    }

    @Test
    fun editingAValidatedSeriesKeepsTheSessionPositionAndTimers() {
        ready()
        val model = androidx.lifecycle.ViewModelProvider(compose.activity)[AppModel::class.java]
        openSessionPreview()
        startPreviewedSession()
        compose.onNodeWithTag("training-validate").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(10000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes(); model.state.value.live?.actual?.size == 1 }
        val before = model.state.value.live!!
        val result = before.actual.single()
        compose.onNodeWithTag("training-rail-${result.step}").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("training-live-correct-${result.id}").performScrollTo().performClick()
        compose.onNodeWithTag("training-correct-seconds-plus").performScrollTo().performClick()
        screenshot("19-correction-serie")
        compose.onNodeWithTag("training-correct-save").performScrollTo().performClick()
        val corrected = requireNotNull(result.seconds) + 5
        // Closing follows the committed transaction; Room's visible Flow can arrive later.
        compose.waitUntil(10000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes(); (model.state.value.live?.actions?.size ?: 0) > before.actions.size }
        val persisted =
            compose.repositoryFixture {
                model.repo.current().first { it.kind == "session" && it.entity == before.id }
            }
        org.junit.Assert.assertEquals(
            corrected,
            Codec.json.decodeFromString<Session>(persisted.payload).actual.single().seconds,
        )
        val after = model.state.value.live!!
        org.junit.Assert.assertEquals(corrected, after.actual.single().seconds)
        org.junit.Assert.assertEquals(before.actual.single().id, after.actual.single().id)
        org.junit.Assert.assertEquals(before.actual.single().at, after.actual.single().at)
        org.junit.Assert.assertNull(after.actual.single().rir)
        org.junit.Assert.assertEquals(before.current, after.current)
        org.junit.Assert.assertEquals(before.stage, after.stage)
        org.junit.Assert.assertEquals(before.timer, after.timer)
        org.junit.Assert.assertEquals(before.workTimer, after.workTimer)
        org.junit.Assert.assertEquals(before.done, after.done)
        org.junit.Assert.assertEquals(ActionKind.EDIT_RESULT.name, after.corrections.last().kind)
    }

    @Test
    fun exerciseProgressUsesComparableWorkAndReturnsFromItsExerciseDetail() {
        ready()
        val model = androidx.lifecycle.ViewModelProvider(compose.activity)[AppModel::class.java]
        val load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0)
        val equipment =
            model.pack.equipment
                .first { it.id == "bar20" }
                .copy(confirmed = true, values = listOf(60.0, 62.5, 65.0))
        val step =
            Step(
                "work",
                "bench",
                Block.MAIN,
                2,
                reps = 10,
                load = load,
                rest = 90,
                tempo = "2/0/1",
                rir = 3,
                instruction = "Test",
                purpose = "Test",
            )
        val now = System.currentTimeMillis()
        compose.repositoryFixture {
            model.repo.put("equipment", equipment.id, Codec.json.encodeToString(equipment))
            for (n in 1..3) {
                val id = "progress-$n"
                val at = now - (7 - n * 2) * 86400000L
                val work =
                    (1..2).map { ordinal ->
                        SetResult(
                            "$id-$ordinal",
                            step.id,
                            step.exercise,
                            Block.MAIN,
                            ordinal,
                            at + ordinal * 1000,
                            load,
                            reps = 10,
                            rir = 3,
                            techniqueOk = true,
                        )
                    }
                val warmup =
                    work
                        .first()
                        .copy(
                            id = "$id-warmup",
                            step = "warmup",
                            block = Block.WARMUP,
                            reps = 100,
                        )
                val activity =
                    Activity(
                        id,
                        "strength",
                        at,
                        "UTC",
                        sources = listOf(Source(Origin.MANUAL, "Données de test", at = at)),
                        sets = work + warmup,
                        targets = listOf(step),
                    )
                model.repo.put("activity", id, Codec.json.encodeToString(activity))
            }
        }
        compose.openProductDestination("progress")
        compose.waitUntil(15000) { compose.onAllNodesWithTag("exercise-progress").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("exercise-progress").performScrollTo().performClick()
        compose.waitUntil(10000) {
            compose
                .onAllNodesWithText("Dernier réalisé · 20 rép.")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithText("Dernier réalisé · 20 rép.").performScrollTo().assertIsDisplayed()
        compose
            .onNodeWithTag("reference-comparable")
            .performScrollTo()
            .assertTextEquals("Médiane : 20 rép.")
        compose.onNodeWithText("3 séances · du", substring = true).assertExists()
        screenshot("20-progres-exercice")
        compose
            .onNodeWithText("Palier envisageable · 62,5 kg au total, barre comprise")
            .performScrollTo()
            .assertIsDisplayed()
        screenshot("21-repere-charge")
        compose.onNodeWithText("Voir l’exercice en détail").performScrollTo()
        val originalPosition =
            compose
                .onNodeWithText("Voir l’exercice en détail")
                .fetchSemanticsNode()
                .boundsInRoot
                .top
        compose.onNodeWithText("Voir l’exercice en détail").performClick()
        compose.onNodeWithText("← Retour aux progrès").assertExists()
        compose.onNodeWithTag("return-from-exercise").performClick()
        compose.onNodeWithText("Progrès par exercice").assertExists()
        org.junit.Assert.assertEquals(
            originalPosition,
            compose
                .onNodeWithText("Voir l’exercice en détail")
                .fetchSemanticsNode()
                .boundsInRoot
                .top,
            2f,
        )
        org.junit.Assert.assertEquals(3, model.state.value.activities.size)
        org.junit.Assert.assertEquals(
            setOf(60.0),
            model.state.value.activities.flatMap { it.sets }.map { it.load.kg }.toSet(),
        )
    }

    @Test
    fun lexiconSearchIgnoresAccentsAndReturnsFromTheLinkedExercise() {
        ready()
        openSurface("exercises")
        compose.onNodeWithTag("open-glossary").performClick()
        val input = compose.onNodeWithText("Rechercher un terme ou une abréviation")
        input.performTextInput("anteversion")
        compose.onNodeWithText("Antéversion du bassin").assertExists()
        input.performTextReplacement("supination")
        compose.onNodeWithText("Supination").assertExists()
        compose
            .onNodeWithText("Voir le geste : Tractions supination")
            .performScrollTo()
            .performClick()
        compose.onNodeWithTag("exercise-sketch", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("exercise-sketch-withdrawn", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("return-from-exercise").performClick()
        compose.onNodeWithText("Lexique des sports").assertExists()
        compose
            .onNodeWithText("Rechercher un terme ou une abréviation")
            .performScrollTo()
            .assertTextContains("supination")
        screenshot("11-lexique")
    }

    @Test
    fun mapMakesAllThreeTravelModesDiscoverable() {
        ready()
        openSurface("routes")
        compose.onNodeWithTag("travel-WALK").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("travel-WALK").assertIsSelected()
        compose.onNodeWithText("Allure prévue (min/km)").performScrollTo().performTextInput("12")
        compose.onNodeWithTag("travel-BIKE").performScrollTo().performClick()
        compose.onNodeWithText("Vitesse prévue (km/h)").performScrollTo().performTextInput("18")
        compose.onNodeWithTag("travel-WALK").performScrollTo().performClick()
        compose.onNodeWithText("Allure prévue (min/km)").performScrollTo().assertTextContains("12")
        compose.onNodeWithTag("travel-BIKE").performScrollTo().performClick()
        compose.onNodeWithText("Vitesse prévue (km/h)").performScrollTo().assertTextContains("18")
        compose.onNodeWithTag("travel-BIKE").performScrollTo()
        screenshot("12-modes-carte")
    }

    @Test
    fun decimalPaceIsExplainedAndLongDistanceLimitFollowsTheActivity() {
        ready()
        openSurface("routes")
        compose.onNodeWithText("Allure prévue (min/km)").performScrollTo().performTextInput("5,5")
        compose.onNodeWithText("5 min 30 s pour parcourir 1 km").assertExists()
        screenshot("13-allure-minutes")
        compose.onNodeWithTag("travel-BIKE").performScrollTo().performClick()
        compose.onNodeWithText("Distance souhaitée (km)").performScrollTo().performTextInput("200")
        compose.onNodeWithText("Distance de la boucle : 0,5 à 200 km.").assertExists()
        compose.onNodeWithText("Vitesse prévue (km/h)").performScrollTo().performTextInput("20")
        screenshot("14-velo-200km")
        compose.onNodeWithTag("travel-RUN").performScrollTo().performClick()
        compose.onNodeWithText("Allure prévue (min/km)").performScrollTo().assertTextContains("5,5")
        compose.onNodeWithText("Distance de la boucle : 0,5 à 50 km.").assertExists()
        compose.onNodeWithText("Allure prévue (min/km)").performTextReplacement("5:30")
        compose.onNodeWithText("5 min 30 s pour parcourir 1 km").assertExists()
    }

    @Test
    fun preferencesSaveDecimalMinutesAndReopenTheSamePace() {
        ready()
        openSurface("profile")
        compose.onNodeWithText("Préférences et disponibilités").performScrollTo().performClick()
        compose
            .onNodeWithText("Allure facile actuelle (min/km)")
            .performScrollTo()
            .performTextInput("6,25")
        compose.onNodeWithText("6 min 15 s pour parcourir 1 km").assertExists()
        compose.onNodeWithText("Enregistrer").performScrollTo().assertIsDisplayed().performClick()
        val model = androidx.lifecycle.ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Préférences").fetchSemanticsNodes().isEmpty() &&
                model.state.value.settings.easyPace == 375
        }
        org.junit.Assert.assertEquals(375, model.state.value.settings.easyPace)
        compose.onNodeWithText("Préférences et disponibilités").performScrollTo().performClick()
        compose.onNodeWithText("Allure facile actuelle (min/km)").assertTextContains("6,25")
    }
    @Test
    fun assistantConversationDoesNotBlockScreenshots() {
        ready()
        compose.onNodeWithTag("nav-assistant").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("assistant-input").fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle {
            val secure = compose.activity.window.attributes.flags and
                android.view.WindowManager.LayoutParams.FLAG_SECURE != 0
            org.junit.Assert.assertFalse(
                "Le fil Assistant ordinaire ne doit pas hériter de la protection des écrans santé",
                secure,
            )
        }
    }

}
