package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.programmesport.experience.outdoor.OfflineZonesScene
import com.programmesport.experience.outdoor.OutdoorPlanning
import com.programmesport.experience.outdoor.PlaceHit
import com.programmesport.experience.outdoor.PlanningPhase
import com.programmesport.experience.outdoor.RouteStageInput
import com.programmesport.experience.outdoor.StageKind
import com.programmesport.experience.outdoor.ZoneInput
import com.programmesport.experience.outdoor.ZoneState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Parcours Robolectric des écrans R10 à R12. Pas un téléphone, pas un test instrumenté. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", fontScale = 2f, application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorPlanning2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private fun page(content: @androidx.compose.runtime.Composable () -> Unit) = compose.setContent {
        MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
            Column(Modifier.verticalScroll(rememberScrollState())) { content() }
        }
    }

    @Test fun homonymsStayUnchosenUntilThePersonTaps() {
        var chosen = ""
        val scene = OutdoorPlanning.places("Annecy", PlanningPhase.READY, listOf(
            PlaceHit("a", "Annecy", "Haute-Savoie, France", "commune"),
            PlaceHit("b", "Annecy", "Nouvelle-Écosse, Canada", "commune"),
        ), null)
        page { PlaceSearch2027(scene, { chosen = it }, {}) }
        compose.onNodeWithText("Plusieurs lieux portent ce nom").assertExists()
        compose.onNodeWithText("Haute-Savoie", substring = true).assertExists()
        compose.onNodeWithText("Nouvelle-Écosse", substring = true).assertExists()
        compose.onNodeWithText("Choisi").assertDoesNotExist()
        compose.onNodeWithTag("outdoor-place-b").performClick()
        assertEquals("b", chosen)
    }

    @Test fun aFailedSearchOffersARealRetry() {
        var retries = 0
        val scene = OutdoorPlanning.places("Lyon", PlanningPhase.FAILED, emptyList(), null)
        page { PlaceSearch2027(scene, {}, { retries++ }) }
        compose.onNodeWithTag("outdoor-places-unavailable-retry").performClick()
        assertEquals(1, retries)
    }

    @Test fun anUnknownDistanceIsNotReplacedAndTheFirstPartCannotMoveUp() {
        val scene = OutdoorPlanning.route(listOf(
            RouteStageInput("1", "Vers le lac", StageKind.LINK, 1, 4_200.0),
            RouteStageInput("2", "Tour", StageKind.LOOP, 2, null),
        ))
        page { LongRoutes2027(scene, {}, {}) }
        compose.onNodeWithText("Distance totale inconnue", substring = true).assertExists()
        compose.onNodeWithText("distance inconnue", substring = true).assertExists()
        compose.onNodeWithTag("outdoor-stage-up-1").assertIsNotEnabled()
        compose.onNodeWithTag("outdoor-stage-down-2").assertIsNotEnabled()
        compose.onNodeWithTag("outdoor-stage-down-1").assertIsEnabled()
    }

    @Test fun anAbsentZoneDoesNotShowAZeroSize() {
        val scene = OutdoorPlanning.zones(PlanningPhase.READY, listOf(ZoneInput("z", "Vercors", ZoneState.ABSENT, 0)))
        page { OfflineZones2027(scene, {}, {}) }
        compose.onNodeWithText("Pas de fond pour cette zone", substring = true).assertExists()
        compose.onNodeWithText("0 o", substring = true).assertDoesNotExist()
        compose.onNodeWithText("0 Mo", substring = true).assertDoesNotExist()
    }

    @Test fun onePlaceIsNamedAndNotChosenForThePerson() {
        page { PlaceSearch2027(OutdoorPlanning.places("Lyon", PlanningPhase.READY, listOf(PlaceHit("lyon", "Lyon", "Rhône", "commune")), null), {}, {}) }
        compose.onNodeWithTag("outdoor-places-title").assertExists()
        compose.onNodeWithTag("outdoor-place-lyon").assertExists()
        compose.onNodeWithText("Choisi").assertDoesNotExist()
        compose.onNodeWithTag("outdoor-places-unavailable-retry").assertDoesNotExist()
    }

    @Test fun aReadingSearchShowsTheWaitAndNoRetry() {
        page { PlaceSearch2027(OutdoorPlanning.places("Gap", PlanningPhase.READING, emptyList(), null), {}, {}) }
        compose.onNodeWithText("Recherche en cours").assertExists()
        compose.onNodeWithText("Recherche de «\u00A0Gap\u00A0».", substring = true).assertExists()
        compose.onNodeWithTag("outdoor-places-reading").assertExists()
        compose.onNodeWithTag("outdoor-places-unavailable-retry").assertDoesNotExist()
    }

    @Test fun anEmptyRouteDoesNotInventADistance() {
        page { LongRoutes2027(OutdoorPlanning.route(emptyList()), {}, {}) }
        compose.onNodeWithText("Itinéraire à composer").assertExists()
        compose.onNodeWithText("Aucune distance", substring = true).assertExists()
        compose.onNodeWithTag("outdoor-long-route-total").assertDoesNotExist()
    }

    @Test fun aSinglePartUsesTheSingularAndCannotMove() {
        page { LongRoutes2027(OutdoorPlanning.route(listOf(RouteStageInput("1", "Liaison", StageKind.LINK, 1, 1_500.0))), {}, {}) }
        compose.onNodeWithText("Itinéraire en 1 partie").assertExists()
        compose.onNodeWithTag("outdoor-long-route-total").assertExists()
        compose.onNodeWithText("1,5 km").assertExists()
        compose.onNodeWithTag("outdoor-stage-up-1").assertIsNotEnabled()
        compose.onNodeWithTag("outdoor-stage-down-1").assertIsNotEnabled()
    }

    @Test fun aBadDistanceBlocksTheTotalAndTheEndsCannotPassEachOther() {
        page { LongRoutes2027(OutdoorPlanning.route(listOf(
            RouteStageInput("1", "Montée", StageKind.LINK, 1, Double.NaN),
            RouteStageInput("2", "Descente", StageKind.LINK, 1, -20.0),
        )), {}, {}) }
        compose.onNodeWithTag("outdoor-long-route-total").assertDoesNotExist()
        compose.onNodeWithTag("outdoor-stage-up-1").assertIsNotEnabled()
        compose.onNodeWithTag("outdoor-stage-down-1").assertIsEnabled()
        compose.onNodeWithTag("outdoor-stage-down-2").assertIsNotEnabled()
        assertFalse(OutdoorPlanning.route(listOf(RouteStageInput("1", "Montée", StageKind.LINK, 1, Double.NaN))).lines.single().subtitleFr.contains("NaN"))
    }

    @Test fun descendreIsNotTallerThanMonterAtLargeText() {
        page { LongRoutes2027(OutdoorPlanning.route(listOf(
            RouteStageInput("1", "Vers le lac", StageKind.LINK, 1, 4_200.0),
            RouteStageInput("2", "Retour", StageKind.LINK, 1, 4_200.0),
        )), {}, {}) }
        val up = compose.onAllNodesWithText("Monter")[0].fetchSemanticsNode().boundsInRoot.height
        val down = compose.onAllNodesWithText("Descendre")[0].fetchSemanticsNode().boundsInRoot.height
        assertTrue("Descendre est coupé : $down px contre Monter $up px", down <= up * 1.25f)
    }

    @Test fun reviewFramesLight() {
        shoot("r10-r11-clair.png", false)
    }

    @Test fun reviewFramesDark() {
        shoot("r10-r11-sombre.png", true)
    }

    private fun shoot(name: String, dark: Boolean) {
        val places = OutdoorPlanning.places("Annecy", PlanningPhase.READING, listOf(
            PlaceHit("a", "Annecy", "Haute-Savoie, France", "commune"),
        ), null)
        val route = OutdoorPlanning.route(listOf(
            RouteStageInput("1", "Vers le lac", StageKind.LINK, 1, 4_200.0),
            RouteStageInput("2", "Retour", StageKind.LINK, 1, 3_000.0),
        ))
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    PlaceSearch2027(places, {}, {})
                    LongRoutes2027(route, {}, {})
                }
            }
        }
        java.io.File("build/screenshots/outdoor-renders").mkdirs()
        java.io.File("build/screenshots/outdoor-renders", name).outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
