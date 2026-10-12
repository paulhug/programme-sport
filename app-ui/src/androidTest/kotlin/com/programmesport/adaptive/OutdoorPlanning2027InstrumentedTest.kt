package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.experience.outdoor.OutdoorPlanning
import com.programmesport.experience.outdoor.PlaceHit
import com.programmesport.experience.outdoor.PlanningPhase
import com.programmesport.experience.outdoor.RouteStageInput
import com.programmesport.experience.outdoor.StageKind
import com.programmesport.experience.outdoor.ZoneInput
import com.programmesport.experience.outdoor.ZoneState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Mêmes faits que le parcours Robolectric, exécutés sur un appareil ou un émulateur. */
@RunWith(AndroidJUnit4::class)
class OutdoorPlanning2027InstrumentedTest {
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
        page { PlaceSearch2027(OutdoorPlanning.places("Lyon", PlanningPhase.FAILED, emptyList(), null), {}, { retries++ }) }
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
        page { OfflineZones2027(OutdoorPlanning.zones(PlanningPhase.READY, listOf(ZoneInput("z", "Vercors", ZoneState.ABSENT, 0))), {}, {}) }
        compose.onNodeWithText("Pas de fond pour cette zone", substring = true).assertExists()
        compose.onNodeWithText("0 o", substring = true).assertDoesNotExist()
        compose.onNodeWithText("0 Mo", substring = true).assertDoesNotExist()
    }
}
