package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.HealthAutoStatus
import com.programmesport.experience.health.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Synchronisation lisible (WC-G46-SYNC-01) et brief Santé (WC-G46-HEALTH-01) : faits SYNTHÉTIQUES,
 * horloge fixée. Prouvé : l'étape « ta confirmation » est dite et mène à l'aperçu ; les trois
 * arrêts s'ouvrent un à un avec ce qu'ils changent et gardent ; effacer n'a pas de bouton ici ; le
 * brief est daté et son ouverture est transmise.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthSync2027JourneyTest {
    @get:Rule val compose = createComposeRule()
    private val zone = ZoneId.of("Europe/Paris")
    private fun at(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()
    private val cats = listOf(SyncCategory("Pas quotidiens", true, true), SyncCategory("Sommeil quotidien", true, true))
    private fun facts(status: HealthAutoStatus, pending: Int = 0, enabled: Boolean = true, confirmedAt: Long? = null) = SyncFacts(SyncAvailability.AVAILABLE, cats, enabled, status,
        true, true, true, at("2026-10-10T23:04:00"), at("2026-10-10T23:04:00"), pending, false, false, at("2026-10-11T15:00:00"), null, at("2026-10-11T10:00:00"), zone, confirmedAt)
    private val actions = mutableListOf<SyncAction>()
    private val stops = mutableListOf<StopKind>()
    private fun show(scene: SyncScene) = compose.setContent {
        MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
            Column(Modifier.verticalScroll(rememberScrollState())) { HealthSyncOverview2027(scene, { actions += it }, { stops += it }) }
        }
    }

    @Test fun waitingItemsLeadToTheirPreviewAndTheThreeStopsAreDistinct() {
        val scene = HealthSync.scene(facts(HealthAutoStatus.NEEDS_REVIEW, pending = 12))
        org.junit.Assert.assertEquals("12 éléments attendent ta confirmation.", scene.headlineFr)
        show(scene)
        compose.onNodeWithTag("health-sync-glance-title", useUnmergedTree = true).assertTextEquals(scene.glance.result?.cardLines?.first() ?: scene.glance.titleFr)
        compose.openSyncReadDetails()
        compose.onNodeWithTag("health-sync-step-confirm").assertContentDescriptionContains("Ta confirmation, à toi", substring = true)
        compose.onNodeWithTag("health-sync-glance").performScrollTo().performClick()
        assertEquals(listOf(SyncAction.REVIEW), actions)
        compose.onAllNodesWithTag("health-sync-consequences").assertCountEquals(0)
        compose.onNodeWithTag("health-sync-stop-open").performScrollTo().performClick()
        compose.onNodeWithTag("health-sync-stop-disconnect").performScrollTo().performClick()
        compose.onNodeWithText("abandonné : il n’était pas encore dans ton journal").performScrollTo().assertExists()
        compose.onNodeWithTag("health-sync-stop-action").performScrollTo().performClick()
        assertEquals(listOf(StopKind.DISCONNECT), stops)
        // Effacer : ce qui change et ce qui reste, et où cela se fait — aucun bouton ici.
        compose.onNodeWithTag("health-sync-stop-erase").performScrollTo().performClick()
        compose.onAllNodesWithTag("health-sync-stop-action").assertCountEquals(0)
        compose.onAllNodesWithText("Réglages", substring = true).onLast().performScrollTo().assertExists()
    }

    @Test fun nothingToPauseWhenAlreadyPaused() {
        val scene = HealthSync.scene(facts(HealthAutoStatus.READY, enabled = false))
        org.junit.Assert.assertEquals("Lectures automatiques en pause : rien n’est relu sans toi.", scene.headlineFr)
        show(scene)
        compose.onNodeWithTag("health-sync-glance-title", useUnmergedTree = true).assertTextEquals("En pause")
        compose.onNodeWithTag("health-sync-stop-open").performScrollTo().performClick()
        compose.onNodeWithTag("health-sync-stop-pause").performScrollTo().performClick()
        compose.onNodeWithTag("health-sync-stop-action").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("health-sync-glance").performScrollTo().performClick()
        assertEquals(listOf(SyncAction.RESUME), actions)
        assertTrue(stops.isEmpty())
    }

    @Test fun aReadWithoutARecordedConfirmationIsNotAnnouncedAsDone() {
        show(HealthSync.scene(facts(HealthAutoStatus.READY)))
        compose.openSyncReadDetails()
        val unknown = compose.onNodeWithTag("health-sync-step-journal").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue(unknown.contains("Journal, non indiqué"))
        assertTrue(unknown.contains("n’a confirmé aucun import"))
        assertFalse(unknown.contains("fait"))
    }

    @Test fun aRecordedConfirmationIsAnnouncedAsDoneWithoutClaimingTheReadImportedIt() {
        show(HealthSync.scene(facts(HealthAutoStatus.READY, confirmedAt = at("2026-10-05T09:12:00"))))
        compose.openSyncReadDetails()
        val recorded = compose.onNodeWithTag("health-sync-step-journal").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue(recorded.contains("Journal, fait"))
        assertTrue(recorded.contains("Confirmation enregistrée lundi 5 octobre à 09:12"))
        assertTrue(recorded.contains("n’en ajoute pas"))
    }

    @Test fun theBriefIsDatedAndItsOpeningIsPassedOn() {
        val brief = HealthBriefScene(BriefMoment.MORNING, "Ce matin", "samedi 11 octobre, 09:30",
            listOf(BriefLine("Cette nuit : 7 h 10 min de sommeil.", HealthFamily.SLEEP)),
            BriefSuggestion("Ta nuit sort de tes habitudes récentes.", "Voir tes nuits", BriefOpening.SLEEP), "D’après : nuit.", HealthBrief.BOUNDARY_FR)
        var opened: BriefOpening? = null
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) { HealthBrief2027(brief) { opened = it } }
        }
        compose.onNodeWithTag("health-brief-date").assertTextEquals("samedi 11 octobre, 09:30")
        compose.onNodeWithTag("health-brief-open").performClick()
        assertEquals(BriefOpening.SLEEP, opened)
        compose.onNodeWithText("Comment c’est calculé").performClick()
        compose.onNodeWithText(HealthBrief.BOUNDARY_FR).assertExists()
    }
}
