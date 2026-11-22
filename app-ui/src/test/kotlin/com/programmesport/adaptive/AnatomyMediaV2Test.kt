package com.programmesport.adaptive

import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.BodyLocation
import com.programmesport.ContentPack
import java.io.File
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real native Canvas renders, with synthetic selections only; no patient or motion-capture data. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AnatomyMediaV2Test {
    @get:Rule val compose = createComposeRule()
    private var originalMotion: String? = null

    @Before fun useLargeTextAndReducedMotion() {
        RuntimeEnvironment.setFontScale(1.3f)
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        originalMotion = Settings.Global.getString(resolver, Settings.Global.ANIMATOR_DURATION_SCALE)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @After fun restoreSystemPreferences() {
        RuntimeEnvironment.setFontScale(1f)
        Settings.Global.putString(RuntimeEnvironment.getApplication().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE, originalMotion)
    }

    private fun capture(name: String, tag: String? = null) {
        val file = File("build/screenshots/v2-anatomy-$name-360-font130-SYNTHETIC.png")
        file.parentFile!!.mkdirs()
        val node = if (tag == null) compose.onRoot() else compose.onNodeWithTag(tag)
        file.outputStream().use { output ->
            node.captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, output)
        }
    }

    @Test fun frontAndBackSelectionPreserveCanonicalSidesAndTargetsWithLargeText() {
        var zone by mutableStateOf("")
        var side by mutableStateOf("")
        var bodyView by mutableStateOf<String?>(null)
        var dark by mutableStateOf(false)
        var chosen: BodyLocation.Spot? = null
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                CompositionLocalProvider(LocalSportHaptics provides false) {
                    Surface {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                            BodyMap(zone, side, bodyView, formFields = false) {
                                chosen = it; zone = it.zone; side = it.side; bodyView = it.view
                            }
                        }
                    }
                }
            }
        }
        compose.onNodeWithTag("body-layer-detailed").performScrollTo().performClick()
        val frontLeft = compose.onNodeWithTag("body-front-adducteurs-gauche")
        val frontRight = compose.onNodeWithTag("body-front-adducteurs-droit")
        frontLeft.performScrollTo()
        frontLeft.assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
        assertTrue("Front view shows the user's left on screen right",
            frontLeft.fetchSemanticsNode().boundsInRoot.center.x > frontRight.fetchSemanticsNode().boundsInRoot.center.x)
        frontLeft.performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithTag("body-selection").assertTextEquals("Sélection : Intérieur de cuisse / adducteurs · Gauche")
        assertEquals(BodyLocation.spots("front").single { it.zone == "adducteurs" && it.side == "gauche" }, chosen)
        compose.onNodeWithTag("body-map").performScrollTo().assertIsDisplayed()
        capture("body-front-adducteurs-light", "body-map")
        capture("body-front-context-light")
        compose.runOnIdle { dark = true }
        capture("body-front-adducteurs-dark", "body-map")
        compose.onNodeWithTag("body-view-back").performScrollTo().performClick()
        val backLeft = compose.onNodeWithTag("body-back-ischios-gauche")
        val backRight = compose.onNodeWithTag("body-back-ischios-droit")
        backRight.performScrollTo()
        backRight.assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
        assertTrue("Back view shows the user's right on screen right",
            backRight.fetchSemanticsNode().boundsInRoot.center.x > backLeft.fetchSemanticsNode().boundsInRoot.center.x)
        backRight.performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithTag("body-selection").assertTextEquals("Sélection : Arrière de cuisse / ischio-jambiers · Droit")
        assertEquals(BodyLocation.spots("back").single { it.zone == "ischios" && it.side == "droit" }, chosen)
        compose.onNodeWithTag("body-map").performScrollTo().assertIsDisplayed()
        capture("body-back-ischios-dark", "body-map")
        compose.runOnIdle { dark = false }
        capture("body-back-ischios-light", "body-map")
    }

    @Test fun representativeAuthoredPhasesRenderAndRemainManuallyNavigableWhenMotionIsReduced() {
        var exerciseId by mutableStateOf("squat")
        var dark by mutableStateOf(false)
        val pack = ContentPack.load()
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                CompositionLocalProvider(LocalSportHaptics provides false) {
                    Surface {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(pack.exercises.single { it.id == exerciseId }.fr, style = MaterialTheme.typography.titleLarge)
                            key(exerciseId) { SketchCard(ExerciseSketches.getValue(exerciseId), exerciseId, pack.exercises.single { it.id == exerciseId }.fr, exerciseType = pack.exercises.single { it.id == exerciseId }.type) }
                        }
                    }
                }
            }
        }
        // The reviewed register owns admission. Withdrawn variants retain text, never an inherited picture.
        val representatives = listOf("pullup", "chinup", "leg_press", "handstand",
            "squat", "run", "reverse_lunge", "front_plank", "cossack")
        for (id in representatives) {
            compose.runOnIdle { exerciseId = id }
            val sketch = ExerciseSketches.getValue(id)
            val authored = if (ExerciseIllustration2027.kind(id) == IllustrationKind.AUTHORED)
                com.programmesport.visual.IllustrationReview2027.authored(id)?.spec
            else null
            val phaseCount = authored?.let { it.sequence?.size ?: it.frames.size } ?: sketch.sequence.size
            val authoredLabels = authored?.let {
                com.programmesport.visual.MovementRhythm2027.labelsFr(
                    com.programmesport.visual.MovementRhythm2027.of(id, pack.exercises.single { exercise -> exercise.id == id }.type),
                    phaseCount,
                )
            }
            for (index in 0..1) {
                compose.waitUntil(15_000) {
                    compose.onAllNodesWithTag("sketch-phase-$index").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithTag("sketch-phase-$index").performScrollTo().performClick().assertIsSelected()
                compose.onNodeWithTag("sketch-caption")
                    .assertTextContains(authoredLabels?.get(index) ?: sketch.sequence[index].text, substring = true)
                if (ExerciseIllustration2027.kind(id) in setOf(IllustrationKind.AUTHORED, IllustrationKind.LEGACY)) {
                    compose.onNodeWithTag("exercise-sketch").performScrollTo().assertIsDisplayed()
                    capture("exercise-$id-phase-${index + 1}-light", "exercise-sketch")
                } else {
                    compose.onNodeWithTag("exercise-sketch").assertDoesNotExist()
                    compose.onNodeWithText(ExerciseIllustration2027.unavailableReason(id)).performScrollTo().assertExists()
                }
            }
            compose.runOnIdle { dark = true }
            if (ExerciseIllustration2027.kind(id) in setOf(IllustrationKind.AUTHORED, IllustrationKind.LEGACY))
                capture("exercise-$id-phase-2-dark", "exercise-sketch")
            else compose.onNodeWithTag("exercise-sketch").assertDoesNotExist()
            compose.runOnIdle { dark = false }
        }
        compose.onNodeWithText("Animer les positions").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Animations réduites : choisis chaque position à ton rythme.").assertExists()
        compose.onNodeWithTag("sketch-caption").performScrollTo()
        capture("exercise-workshop-large-text")
        compose.onNodeWithText("Agrandir le croquis").performScrollTo().performClick()
        compose.onNodeWithText("Mouvement en grand").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Revenir à la fiche").performScrollTo().performClick()
        compose.onNodeWithTag("sketch-phase-1").assertIsSelected()
    }
}
