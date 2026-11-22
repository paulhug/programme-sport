package com.programmesport.adaptive

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.programmesport.GeoPoint
import com.programmesport.osmdata.LocalFacts
import com.programmesport.osmdata.LocalPathFacts
import com.programmesport.osmdata.LocalPlaceFacts
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Fiche d'un lieu et d'un chemin touchés : horaires, ouvert / fermé, accès, frais, surface, difficulté, depuis la base locale. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class MapPoiFactsTest {
    @get:Rule val compose = createComposeRule()
    private val friday10 = ZonedDateTime.of(2026, 11, 20, 10, 0, 0, 0, ZoneId.of("Europe/Paris"))
    private val poi = MapPoi("Café du col", "Café", MapPoi.Kind.PITCH, null, GeoPoint(44.5, 6.5))

    @Test fun anOpenPlaceSaysOpenNowWithItsAccessFeeAndSurface() {
        val lines = MapPoiReading.placeFactsFr(LocalPlaceFacts("Café du col", "CAFE", "Mo-Su 08:00-19:00", "customers", "yes", "paving_stones", null), friday10)
        assertEquals(listOf("Horaires : Mo-Su 08:00-19:00 · ouvert maintenant", "Accès : réservé aux clients", "Payant", "Surface : pavés (revêtu)"), lines)
    }

    @Test fun aClosedPlaceSaysClosedAndUnreadableHoursSayNothingMore() {
        assertTrue(MapPoiReading.placeFactsFr(LocalPlaceFacts("X", "CAFE", "Mo-Su 12:00-19:00", null, "no", null, null), friday10)
            .let { it[0] == "Horaires : Mo-Su 12:00-19:00 · fermé en ce moment" && it[1] == "Gratuit" })
        val odd = MapPoiReading.placeFactsFr(LocalPlaceFacts("X", "CAFE", "sur rendez-vous", null, null, null, null), friday10)
        assertEquals(listOf("Horaires : sur rendez-vous"), odd)
        assertTrue("rien de connu, rien d'affiché", MapPoiReading.placeFactsFr(LocalPlaceFacts("X", "CAFE", null, null, null, null, null)).isEmpty())
    }

    @Test fun aPathShowsItsSurfaceDifficultyAndLighting() {
        val lines = MapPoiReading.pathFactsFr(LocalPathFacts("path", "gravel", "mountain_hiking", "no", "Sentier des crêtes"))
        assertEquals("Sentier · Sentier des crêtes", lines[0])
        assertEquals("Surface : gravier (non revêtu)", lines[1])
        assertTrue(lines[2], lines[2].startsWith("Difficulté : Randonnée en montagne (T2)"))
        assertEquals("Non éclairé", lines[3])
        assertEquals(listOf("Surface : asphalte (revêtu)"), MapPoiReading.pathFactsFr(LocalPathFacts("residential", "asphalt", null, null, null)))
    }

    @Test fun theSheetShowsTheFactsOnlyWhenTheLocalBaseKnowsThePlace() {
        var facts by androidx.compose.runtime.mutableStateOf<LocalFacts?>(null)
        compose.setContent { androidx.compose.material3.MaterialTheme { OutdoorPoiNotice2027(poi, {}, facts) } }
        compose.onNodeWithTag("outdoor-poi-facts").assertDoesNotExist()
        facts = LocalFacts(LocalPlaceFacts("Café du col", "CAFE", "24/7", "yes", "no", null, null), null)
        compose.waitForIdle()
        compose.onNodeWithTag("outdoor-poi-facts").assertIsDisplayed()
    }

    @Test fun thePathSheetIsShownWithItsTitleAndFacts() {
        compose.setContent { androidx.compose.material3.MaterialTheme { OutdoorPathNotice2027(LocalPathFacts("track", "dirt", "hiking", null, null), {}) } }
        compose.onNodeWithTag("outdoor-path-title").assertIsDisplayed()
        compose.onNodeWithTag("outdoor-path-facts").assertIsDisplayed()
    }
}
