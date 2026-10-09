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
    private fun openSurface(id: String) { compose.openProductDestination(id) }

    private fun openSessionPreview() {
        val open = compose.onNodeWithTag("today-open-session")
        // The closest scroll semantics now belong to the horizontal day pager.
        // ScrollTo on its descendant cannot move the outer vertical page; use its
        // real vertical accessibility action, without bypassing the Today entry.
        open.assertExists()
        for (attempt in 0 until 16) {
            if (open.isDisplayed()) break
            compose.onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange))
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy) { it(0f, 120f) }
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
            compose.waitUntil(15000) {
                compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty() &&
                    model.state.value.loaded &&
                    model.state.value.emptyExceptTodayEditorial &&
                    compose.onAllNodesWithText("Voir la séance complète").fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: ComposeTimeoutException) {
            throw AssertionError(
                "Test loaded=${model.state.value.loaded}; entries=${model.state.value.entries.size}; message=${model.message.value}; repository entries=" +
                    kotlinx.coroutines.runBlocking { model.repo.backup().entries.size } +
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
        compose.onNodeWithText("Progrès", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Lire le chemin parcouru. Choisir la suite.").assertExists()
        compose.onNodeWithText("Votre histoire commence ici.").assertExists()
        compose.onNodeWithText("min renseignées").assertDoesNotExist()
        screenshot("02-progression")
        openSurface("profile")
        compose.onNodeWithText("Votre profil").assertExists()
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
        kotlinx.coroutines.runBlocking {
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
        compose.onNodeWithText("Enregistrer").assertIsDisplayed().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Enregistrer").fetchSemanticsNodes().isEmpty()
        }
        // The save snackbar overlaps the lower training row on this phone. Let its normal
        // duration finish before sending the actual touch, as in EquipmentRangeJourneyTest.
        compose.mainClock.advanceTimeBy(5000)
        compose.waitUntil(10000) { compose.onAllNodesWithText("Enregistré sur cet appareil").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Aujourd’hui", useUnmergedTree = true).performClick()
        openSurface("equipment")
        try { compose.onNodeWithText("Rechercher un matériel").assertTextContains(saved.name) }
        catch(t:AssertionError) { throw AssertionError(compose.onRoot().printToString(),t) }
        org.junit.Assert.assertEquals(
            listOf(10.0, 12.5, 15.0, 17.5),
            model.state.value.equipment.single { it.id == saved.id }.values,
        )
    }

    @Test
    fun fullSessionPreviewThenStartShowsAnExplicitActualForm() {
        ready()
        openSessionPreview()
        compose.onNodeWithText("Commencer cette séance").performScrollTo().performClick()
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
        compose.onNodeWithText("Durée effectuée en secondes").assertExists()
        screenshot("04-seance")
        compose.onNodeWithText("Valider le réalisé").performScrollTo().performClick()
        compose
            .onNodeWithText(
                "Vérifiez le réalisé et les valeurs facultatives. Aucun champ vide n’est remplacé par une estimation."
            )
            .assertExists()
    }

    @Test
    fun exerciseDetailReturnsToTheLiveDraftWithoutValidatingIt() {
        ready()
        openSessionPreview()
        compose.onNodeWithText("Commencer cette séance").performScrollTo().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Séance en cours").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Marche facile").assert(hasClickAction().not())
        compose.onNodeWithTag("countdown-seconds").assertTextEquals("240 s")
        compose.onNodeWithTag("countdown-minutes").assertTextEquals("4 min")
        compose
            .onNodeWithText("Durée effectuée en secondes")
            .performScrollTo()
            .performTextInput("123")
        val tag = compose.onAllNodesWithText("Voir l’exercice en détail")[0]
        tag.performScrollTo()
        val originalPosition = tag.fetchSemanticsNode().boundsInRoot.top
        tag.performClick()
        compose.onNodeWithTag("return-from-exercise").assertExists()
        compose.onNodeWithTag("exercise-sketch").assertExists()
        screenshot("05-fiche-exercice")
        compose.onNodeWithTag("return-from-exercise").performClick()
        compose.onNodeWithText("Séance en cours").assertExists()
        org.junit.Assert.assertEquals(
            originalPosition,
            compose
                .onAllNodesWithText("Voir l’exercice en détail")[0]
                .fetchSemanticsNode()
                .boundsInRoot
                .top,
            2f,
        )
        compose
            .onNodeWithText("Durée effectuée en secondes")
            .performScrollTo()
            .assertTextContains("123")
        compose.onNode(hasText("0 séries ou étapes enregistrées", substring = true)).assertExists()
    }

    @Test
    fun exerciseDetailsReturnToThePreviewAndTheExerciseNameIsNotALink() {
        ready()
        openSessionPreview()
        compose.onAllNodesWithText("Voir l’exercice en détail")[1].performScrollTo().performClick()
        compose.onNodeWithText("← Retour à l’aperçu").assertExists()
        compose.onNodeWithText("Mobilité de cheville").assertExists()
        compose.onNodeWithText("2 · Geste").performClick()
        screenshot("06-cheville")
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Commencer cette séance").assertExists()
    }

    @Test
    fun routePlannerRequiresAChosenDepartureAndKeepsTheDistanceOnReturn() {
        ready()
        openSurface("routes")
        compose
            .onNodeWithText("Choisissez votre départ ; aucune adresse n’est présumée.")
            .assertExists()
        compose.onNodeWithText("Distance souhaitée (km)").performScrollTo().performTextInput("15")
        screenshot("07-preparation-course")
        compose.onNodeWithText("Proposer des boucles").performScrollTo().performClick()
        compose.onNodeWithText("Choisissez le départ avant le calcul").assertExists()
        compose.onNodeWithTag("return-from-routes").performClick()
        openSurface("routes")
        compose.onNodeWithText("Distance souhaitée (km)").performScrollTo().assertTextContains("15")
        compose.onNodeWithText("Afficher la carte en ligne").assertExists()
    }

    @Test
    fun dedicatedMapTabShowsIgnLayersAndGpxWithoutOpeningASession() {
        ready()
        openSurface("routes")
        compose.onNodeWithText("Carte et parcours").assertExists()
        compose.onNodeWithText("Importer un fichier GPX").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Plan IGN").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("route-map").performScrollTo().assertIsDisplayed()
        screenshot("09-onglet-carte")
        compose.onNodeWithText("Courbes de niveau").performScrollTo().performClick()
        compose.onNodeWithText("Photos IGN").performScrollTo().performClick()
        compose.onNodeWithText("Aujourd’hui", useUnmergedTree = true).performClick()
        // La navigation vers « Aujourd'hui » se compose sur plusieurs images : vérifier le texte
        // dans la même image que le clic a échoué une fois au gate 152 (le nœud n'était encore
        // présent que dans l'arbre non fusionné). On attend l'écran, puis on vérifie.
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Voir la séance complète").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Voir la séance complète").assertExists()
    }

    @Test
    fun accidentalValidationCanBeUndoneFromTheLiveSession() {
        ready()
        openSessionPreview()
        compose.onNodeWithText("Commencer cette séance").performScrollTo().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Séance en cours").fetchSemanticsNodes().isNotEmpty()
        }
        compose
            .onNodeWithText("Durée effectuée en secondes")
            .performScrollTo()
            .performTextInput("123")
        compose.onNodeWithText("Valider le réalisé").performScrollTo().performClick()
        compose.waitUntil(10000) {
            compose
                .onAllNodes(hasText("1 séries ou étapes enregistrées", substring = true))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithText("Validation par erreur ?").performScrollTo().performClick()
        compose.onNodeWithText("Annuler la dernière validation").performScrollTo().performClick()
        compose.onNodeWithText("Annuler cette validation").performClick()
        compose.waitUntil(10000) {
            compose
                .onAllNodes(hasText("0 séries ou étapes enregistrées", substring = true))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose
            .onNode(hasText("0 séries ou étapes enregistrées", substring = true))
            .performScrollTo()
            .assertIsDisplayed()
        screenshot("10-validation-annulee")
    }

    @Test
    fun editingAValidatedSeriesKeepsTheSessionPositionAndTimers() {
        ready()
        val model = androidx.lifecycle.ViewModelProvider(compose.activity)[AppModel::class.java]
        openSessionPreview()
        compose.onNodeWithText("Commencer cette séance").performScrollTo().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Séance en cours").fetchSemanticsNodes().isNotEmpty()
        }
        compose
            .onNodeWithText("Durée effectuée en secondes")
            .performScrollTo()
            .performTextInput("123")
        compose.onNodeWithText("Valider le réalisé").performScrollTo().performClick()
        compose.waitUntil(10000) {
            compose
                .onAllNodes(hasText("1 séries ou étapes enregistrées", substring = true))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        val before = model.state.value.live!!
        compose.onNodeWithText("Validation par erreur ?").performScrollTo().performClick()
        compose.onNodeWithText("Modifier une série enregistrée").performScrollTo().performClick()
        compose.onNodeWithText("Modifier cette série").performScrollTo().performClick()
        compose.onNodeWithText("Corriger la série 1").assertExists()
        compose
            .onNodeWithText("Durée effectuée en secondes")
            .performScrollTo()
            .assertTextContains("123")
            .performTextReplacement("150")
        screenshot("19-correction-serie")
        compose.onNodeWithText("Enregistrer la correction").performScrollTo().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Enregistrer la correction").fetchSemanticsNodes().isEmpty()
        }
        // Closing follows the committed transaction; Room's visible Flow can arrive later.
        val persisted =
            kotlinx.coroutines.runBlocking {
                model.repo.current().first { it.kind == "session" && it.entity == before.id }
            }
        org.junit.Assert.assertEquals(
            150,
            Codec.json.decodeFromString<Session>(persisted.payload).actual.single().seconds,
        )
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Séance en cours").fetchSemanticsNodes()
            (model.state.value.live?.actions?.size ?: 0) > before.actions.size
        }
        val after = model.state.value.live!!
        org.junit.Assert.assertEquals(150, after.actual.single().seconds)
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
        kotlinx.coroutines.runBlocking {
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
        compose.onNodeWithText("Progrès", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("exercise-progress").performClick()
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
        compose.onNodeWithTag("exercise-sketch").assertExists()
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
        compose.onNodeWithText("Enregistrer").assertIsDisplayed().performClick()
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
