package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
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
        compose.onNodeWithTag("m3d-canvas").performScrollTo().captureToImage()
        assertTrue(painted.last().labels.isEmpty() || painted.last().labels.single().text.endsWith("° de flexion"))
        compose.onNodeWithTag("m3d-reading-elbow").performScrollTo().performClick()
        compose.onNodeWithTag("m3d-view-label").assertTextEquals("Trois-quarts")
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
        // Both endpoints must be inside the 360/411 dp Android viewport.
        compose.onNodeWithTag("m3d-canvas").performTouchInput { swipe(percentOffset(.85f,.5f), percentOffset(.15f,.5f), 400) }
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
