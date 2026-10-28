package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.visual.rig3d.Scene3D
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * La 3D d'un guide (EXERCISE-VISUALS-2027 §12, P1) : fermée par défaut ; vues nommées ; une lecture
 * choisie montre son articulation dans la vue qui la lit ; la faute se voit ; un glissé horizontal
 * tourne autour de la figure, un glissé vertical ne la touche pas. Peintre neutre : la peinture
 * native relève de Work (Galaxy), ici on prouve l'interaction.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Movement3D2027JourneyTest {
    // Run90: v1 resumed recomposition on DefaultDispatcher after async preparation.
    // v2 queues it on the Android owner, as MovementPreparationPlatformTest already does.
    // Keep every interaction, reduced-motion assertion and off-main preparation intact.
    @get:Rule val compose = createComposeRule()
    private val painted = mutableListOf<Scene3D>()
    private val painter = Scene3DPainter { _, scene -> painted += scene }

    private fun show(id: String, reduced: Boolean) = compose.setContent {
        MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
            Column(Modifier.verticalScroll(rememberScrollState())) { Movement3DEntry2027(id, reduced, painter) }
        }
    }

    @Test fun closedByDefaultThenViewsReadingsAndFault() {
        show("bench", reduced = true)
        compose.onAllNodesWithTag("m3d").assertCountEquals(0)
        assertTrue("rien n'est peint tant que la 3D est fermée", painted.isEmpty())
        compose.onNodeWithTag("m3d-toggle").performClick()
        compose.onNodeWithTag("m3d-view-label").assertTextEquals("Trois-quarts")
        compose.onNodeWithTag("m3d-view-top").performScrollTo().performClick()
        compose.onNodeWithTag("m3d-view-label").assertTextEquals("Dessus")
        compose.onNodeWithTag("m3d-view-top").assertIsSelected()
        compose.onNodeWithTag("m3d-view-profile").assertIsNotSelected()
        // Une lecture choisie : son articulation, dans la vue qui la lit (l'écartement des coudes se lit de dessus).
        compose.onNodeWithTag("m3d-view-front").performScrollTo().performClick()
        compose.onNodeWithTag("m3d-reading-flare").performScrollTo().performClick()
        compose.onNodeWithTag("m3d-view-label").assertTextEquals("Dessus")
        compose.onNodeWithTag("m3d-reading-flare").assertIsSelected()
        // L'étiquette dit la lecture choisie (jamais « N° de flexion » pour un écartement).
        compose.onNodeWithTag("m3d-canvas").performScrollTo().captureToImage()
        assertTrue(painted.last().labels.toString(), painted.last().labels.single().text.endsWith("° · écartement des coudes"))
        compose.onNodeWithTag("m3d-reading-elbow").performScrollTo().performClick()
        compose.onNodeWithTag("m3d-view-label").assertTextEquals("Trois-quarts")
        // Robolectric ne dessine pas forcément une image parce que la sémantique est au repos (Work, 937a4c9).
        compose.onNodeWithTag("m3d-canvas").performScrollTo().captureToImage()
        assertTrue(painted.last().labels.single().text.endsWith("° de flexion"))
        // Phases nommées.
        compose.onNodeWithTag("m3d-phase-0").performScrollTo().performClick()
        compose.onNodeWithText("Phase : Départ").assertExists()
        compose.onAllNodesWithTag("m3d-reading-flare").assertCountEquals(0)
        // La faute que seul le volume montre.
        compose.onNodeWithTag("m3d-phase-2").performScrollTo().performClick()
        compose.onNodeWithTag("m3d-fault-elbows_flared").performScrollTo().performClick()
        compose.onNodeWithTag("m3d-canvas").assertContentDescriptionContains("Posture fautive : coudes ouverts en T", substring = true)
        compose.onNodeWithTag("m3d-canvas").assertContentDescriptionContains("En transparence, la posture du guide au même moment.", substring = true)
        // La faute expliquée : la correction du guide, la vue où elle se lit, l'écart mesuré sur le gréement.
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("m3d-fault-card").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("m3d-fault-fix", useUnmergedTree = true).assertTextEquals("Rapprocher un peu les coudes du buste, entre 45 et 70°, et viser le bas des pectoraux.")
        compose.onNodeWithTag("m3d-fault-measure", useUnmergedTree = true).assertTextContains("67° selon le guide, 90° avec la faute", substring = true)
        compose.onNodeWithTag("m3d-view-label").assertTextEquals("Dessus")
        compose.onNodeWithTag("m3d-reading-flare").assertIsSelected()
        compose.onNodeWithTag("m3d-boundary").performScrollTo().assertExists()
    }

    @Test fun horizontalDragOrbitsAndVerticalDragIsLeftToThePage() {
        show("back_squat", reduced = false)
        compose.onNodeWithTag("m3d-toggle").performClick()
        compose.onNodeWithTag("m3d-canvas").performScrollTo()
        compose.onNodeWithTag("m3d-view-label").assertTextEquals("Trois-quarts")
        compose.onNodeWithTag("m3d-canvas").performTouchInput { swipe(Offset(centerX, centerY), Offset(centerX, centerY + 300f), 300) }
        compose.waitForIdle()
        compose.onNodeWithTag("m3d-view-label").assertTextEquals("Trois-quarts")
        // Les deux extrémités dans la fenêtre Android de 360/411 dp (correction de Work, 94bc84e).
        compose.onNodeWithTag("m3d-canvas").performTouchInput { swipe(percentOffset(.85f, .5f), percentOffset(.15f, .5f), 400) }
        compose.waitForIdle()
        val label = compose.onNodeWithTag("m3d-view-label").fetchSemanticsNode().config[SemanticsProperties.Text].joinToString()
        assertTrue(label, label.startsWith("Vue libre") || label == "Face" || label == "Profil")
        assertTrue(label != "Trois-quarts")
        // Une répétition au tempo du guide : l'étape et la respiration se lisent, la pause rend la main.
        compose.onNodeWithTag("m3d-play").performScrollTo()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("m3d-play").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
        repeat(90) { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle() }
        compose.onNodeWithTag("m3d-play").assertTextContains("Pause", substring = true)
        val playing = compose.onNodeWithTag("m3d-phase-label").fetchSemanticsNode().config[SemanticsProperties.Text].joinToString()
        assertTrue(playing, !playing.startsWith("Phase :"))
        compose.onNodeWithTag("m3d-play").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
        compose.mainClock.advanceTimeBy(100)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithTag("m3d-phase-label").assertTextContains("Phase :", substring = true)
    }

    @Test fun aReadingFollowsTheWholeRepetitionAndTheFaultSitsBesideIt() {
        show("bench", reduced = true)
        compose.onNodeWithTag("m3d-toggle").performClick()
        compose.onNodeWithTag("m3d-reading-elbow").performScrollTo().performClick()
        // Calculée hors du fil principal : on attend la courbe, sans horloge truquée.
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("m3d-course").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("m3d-course-range").assertTextContains("de « Départ » à « Contact »", substring = true)
        val curve = compose.onNodeWithTag("m3d-course-canvas")
        curve.assertContentDescriptionContains("Flexion du coude au fil du mouvement : entre ", substring = true)
        // Toucher le début de la courbe ramène la figure au départ ; glisser jusqu'au bout l'amène au contact.
        curve.performScrollTo().performTouchInput { click(Offset(2f, centerY)) }
        compose.onNodeWithTag("m3d-phase-label").assertTextEquals("Phase : Départ")
        curve.performTouchInput { swipe(Offset(left + 4f, centerY), Offset(right - 1f, centerY), 300) }
        compose.onNodeWithTag("m3d-phase-label").assertTextEquals("Phase : Contact")
        // La faute, en pointillés à côté du juste, dite en mots.
        // Montrer la faute choisit d'elle-même la lecture qui la dit (l'écartement), avec sa courbe fautive.
        compose.onNodeWithTag("m3d-fault-elbows_flared").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Avec la faute : 90° tout du long", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("m3d-reading-flare").assertIsSelected()
        compose.onNodeWithTag("m3d-course-canvas").assertContentDescriptionContains("(coudes ouverts en T).", substring = true)
        compose.onNodeWithTag("m3d-course-canvas").assertContentDescriptionContains("ne se lit qu'à partir de", substring = true)
        // Dit à l'écran aussi, pas seulement à TalkBack.
        compose.onNodeWithTag("m3d-course-gap").assertTextEquals("Ne se lit qu'à partir de « Descente ».")
        // Désélectionner la lecture retire sa courbe.
        compose.onNodeWithTag("m3d-reading-flare").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("m3d-course").fetchSemanticsNodes().isEmpty() }
    }

    @Test fun aProfileFaultIsExplainedAtItsMomentAndABoundCrossedIsSaid() {
        show("bench", reduced = true)
        compose.onNodeWithTag("m3d-toggle").performClick()
        compose.onNodeWithTag("m3d-fault-hips_off_bench").performScrollTo().assertTextContains("Fesses qui décollent").performClick()
        compose.awaitOrDump("carte de faute 3D après calcul hors du fil principal", 5_000) { compose.onAllNodesWithTag("m3d-fault-card").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("m3d-view-label").assertTextEquals("Profil")
        compose.onNodeWithTag("m3d-phase-label").assertTextEquals("Phase : Descente")
        compose.onNodeWithTag("m3d-fault-measure", useUnmergedTree = true).assertTextContains("bassin : 8 cm plus haut que selon le guide", substring = true)
        compose.onNodeWithTag("m3d-fault-beyond", useUnmergedTree = true).assertTextContains("angle tronc–cuisse -31° (borne -25°)", substring = true)
        compose.onAllNodesWithTag("m3d-fault-back").assertCountEquals(0)
        // Ailleurs dans la répétition, la carte propose de revenir au moment de la faute.
        compose.onNodeWithTag("m3d-phase-0").performScrollTo().performClick()
        compose.onNodeWithTag("m3d-fault-back").performScrollTo().performClick()
        compose.onNodeWithTag("m3d-phase-label").assertTextEquals("Phase : Descente")
        // Retirer la faute retire sa carte.
        compose.onNodeWithTag("m3d-fault-hips_off_bench").performScrollTo().performClick()
        compose.onAllNodesWithTag("m3d-fault-card").assertCountEquals(0)
    }

    @Test fun musclesShowOnTheirSideAndTheGuideSaysTheirRole() {
        show("pullup", reduced = true)
        compose.onNodeWithTag("m3d-toggle").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("m3d-muscles").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("m3d-canvas").performScrollTo().captureToImage()
        assertTrue("des zones musculaires peintes", painted.last().muscles.isNotEmpty())
        // Choisir le grand dorsal : la figure se tourne vers le côté où il se voit, le guide dit son rôle.
        val lats = com.programmesport.visual.rig3d.Muscles3D.of(com.programmesport.visual.rig3d.PullUp3D).single { it.structure == "muscle:latissimus_dorsi" }
        compose.onNodeWithTag("m3d-muscle-latissimus_dorsi").performScrollTo().performClick()
        compose.onNodeWithTag("m3d-muscle-latissimus_dorsi").assertIsSelected()
        compose.onNodeWithTag("m3d-muscle-guide", useUnmergedTree = true).assertTextEquals(lats.guideFr!!)
        compose.onNodeWithTag("m3d-view-label").assertTextEquals(lats.bestView.labelFr)
        compose.onNodeWithTag("m3d-canvas").performScrollTo().captureToImage()
        assertTrue(painted.last().muscles.any { it.structure == "muscle:latissimus_dorsi" })
        // La couche se cache ; pendant une faute elle se retire et l'écran le dit.
        compose.onNodeWithTag("m3d-muscles-toggle").performScrollTo().performClick()
        compose.onNodeWithTag("m3d-canvas").performScrollTo().captureToImage()
        assertTrue(painted.last().muscles.isEmpty())
        compose.onNodeWithTag("m3d-muscles-toggle").performScrollTo().performClick()
        compose.onNodeWithTag("m3d-fault-kipping").performScrollTo().performClick()
        compose.onNodeWithText("Masqués pendant une faute", substring = true).assertExists()
        compose.onNodeWithTag("m3d-canvas").performScrollTo().captureToImage()
        assertTrue(painted.last().muscles.isEmpty())
    }

    @Test fun aSlowPreparationNeverStarvesTheOrbitNorShowsAnotherFigure() {
        // Peintre préparé lent (40 ms, plus qu'une image) : la préparation suit la dernière scène sans être annulée.
        val drawn = java.util.concurrent.CopyOnWriteArrayList<Scene3D>()
        val slow = object : PreparedScene3DPainter {
            override fun paint(scope: androidx.compose.ui.graphics.drawscope.DrawScope, scene: Scene3D) {}
            @androidx.compose.runtime.Composable
            override fun rememberFor(scene: Scene3D): Scene3DPainter? {
                val ready = rememberPreparedScene(scene) { Thread.sleep(40); it } ?: return null
                return androidx.compose.runtime.remember(ready) { Scene3DPainter { _, _ -> drawn += ready.value } }
            }
        }
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Column(Modifier.verticalScroll(rememberScrollState())) { Movement3DEntry2027("back_squat", false, slow) }
            }
        }
        compose.onNodeWithTag("m3d-toggle").performClick()
        compose.onNodeWithTag("m3d-canvas").performScrollTo()
        // Robolectric ne dessine pas forcément une image parce que la sémantique est au repos : on la demande (Work, 937a4c9).
        fun paintedViews(expected: Int) = compose.waitUntil(5_000) {
            compose.onNodeWithTag("m3d-canvas").captureToImage()
            drawn.map { it.view }.distinct().size >= expected
        }
        paintedViews(1)
        // Trois états réellement préparés puis peints ; la durée virtuelle du geste n'est pas un temps GPU ni des images/s.
        repeat(2) { i ->
            compose.onNodeWithTag("m3d-canvas").performTouchInput { swipe(percentOffset(.85f, .5f), percentOffset(.55f, .5f), 400) }
            paintedViews(i + 2)
        }
        val label = compose.onNodeWithTag("m3d-view-label").fetchSemanticsNode().config[SemanticsProperties.Text].joinToString()
        assertTrue(label, label != "Trois-quarts")
        assertTrue("jamais une autre figure", drawn.all { it.exerciseId == "back_squat" })
    }

    @Test fun reducedMotionOffersNoPlaybackButEveryPhase() {
        show("deadlift", reduced = true)
        compose.onNodeWithTag("m3d-toggle").performClick()
        compose.onNodeWithTag("m3d-play").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("m3d-phase-1").performScrollTo().performClick()
        compose.onNodeWithTag("m3d-phase-label").assertTextEquals("Phase : Passage des genoux")
    }

    @Test fun talkBackReachesEveryViewWithoutGestures() {
        show("pushup", reduced = true)
        compose.onNodeWithTag("m3d-toggle").performClick()
        val canvas = compose.onNodeWithTag("m3d-canvas")
        canvas.assertContentDescriptionContains("Pompe en 3D", substring = true)
        val actions = canvas.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.CustomActions]
        assertEquals(listOf("Vue suivante", "Phase suivante", "Phase précédente"), actions.map { it.label })
        fun act(label: String) { compose.runOnIdle { actions.first { it.label == label }.action() }; compose.waitForIdle() }
        act("Vue suivante")
        compose.onNodeWithTag("m3d-view-label").assertTextEquals("Face")
        act("Phase précédente")
        compose.onNodeWithText("Phase : Descente").assertExists()
    }
}
