package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.outdoor.*
import com.programmesport.experience.outdoor.OfflineCoverage // explicite : :outdoor-follow apporte aussi com.programmesport.OfflineCoverage (laboratoire)
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Outdoor 2027 : parcours de DÉMONSTRATION (géométrie synthétique, aucune position réelle).
 * Prouvé : faits vrais (dénivelé « au moins » quand le relief manque), tronçon manquant dit et
 * proposé à la révision, paquet hors ligne périmé dit, suivi qui donne sa raison, profil dont le
 * point se choisit au toucher, par boutons visibles ou par action TalkBack, lecture annoncée.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorRoute2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private fun line(from: Double, n: Int, z0: Double?, dz: Double) = (0 until n).map { k -> GeoPoint(45.0 + (from + k) * 0.001, 6.0, z0?.let { it + k * dz }) }
    private val a = line(0.0, 12, 1000.0, 10.0); private val b = line(11.0, 10, null, 0.0); private val c = line(20.0, 12, 1150.0, -5.0)
    private val route = RunningRoute("demo", "Tour du lac (démonstration)", a.first(), a + b + c, 3300.0, null, 3900, mode = RunMode.TRAIL,
        computedAt = 1_790_000_000_000, segments = listOf(a, b, c), elevationSegments = listOf(a, emptyList(), c), travel = TravelMode.WALK, shape = RouteShape.ORDERED)
    private val legs = listOf(RouteSegmentResult(0, "Départ", "Refuge", RouteSegmentStatus.READY, route = route),
        RouteSegmentResult(1, "Refuge", "Col", RouteSegmentStatus.FAILED, error = "Aucun chemin trouvé"))
    private var selectedLeg = -1
    private var revisits = 0

    private fun show(inputs: OutdoorInputs) = compose.setContent {
        var cursor by remember { mutableStateOf<ProfileSample?>(null) }
        MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutdoorRoute2027(OutdoorScenes.route(inputs), cursor, { cursor = it }, { selectedLeg = it }, { revisits++ }, onSave = {}, onExport = {})
            }
        }
    }
    /** Un texte affiché sous le nœud [tag] (les lignes d'état ne fusionnent pas leurs enfants). */
    private fun assertUnder(tag: String, text: String) = assertTrue("« $text » sous $tag",
        compose.onAllNodes(hasAnyAncestor(hasTestTag(tag)) and hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    private fun text(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()

    @Test fun theRouteSaysWhatItIsAndWhatIsMissing() {
        show(OutdoorInputs(route, legs, offline = OfflineCoverage.OUTDATED))
        compose.onNodeWithText("au moins", substring = true).assertExists()
        compose.onNodeWithTag("outdoor-status-partial").assertExists()
        assertUnder("outdoor-status-offline", "périmé")
        compose.onNodeWithText("Relief indisponible · tronçon 2").performScrollTo().assertExists()
        compose.onNodeWithText("Revoir les étapes").performScrollTo().performClick()
        assertEquals(1, revisits)
        compose.onNodeWithText("Voir").performScrollTo().performClick()
        assertEquals(0, selectedLeg)
        compose.onNodeWithText("Exporter le tracé GPX").performScrollTo().assertExists()
    }

    @Test fun theProfilePointIsChosenByTouchVisibleButtonsOrTalkBack() {
        show(OutdoorInputs(route, legs))
        assertTrue(text("outdoor-profile-reading").startsWith("Touche ou glisse"))
        compose.onNodeWithTag("outdoor-profile-next").performScrollTo().performClick()
        assertTrue(text("outdoor-profile-reading"), text("outdoor-profile-reading").startsWith("0 m · 1000 m"))
        compose.onNodeWithTag("outdoor-profile-previous").assertIsNotEnabled()
        compose.onNodeWithTag("outdoor-profile-next").performClick()
        assertTrue(text("outdoor-profile-reading").endsWith("tronçon 1"))
        val profile = compose.onNodeWithTag("outdoor-profile")
        val next = profile.fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == "Point suivant" }
        compose.runOnIdle { next.action() }
        assertTrue(text("outdoor-profile-reading"), text("outdoor-profile-reading").contains("1020 m"))
    }

    /** Toucher et glisser, sur le profil seul (sur le banc desktop, l'injection dans une colonne défilée se décale). */
    @Test fun touchingOrDraggingTheProfileReadsTheExactPoint() {
        val p = OutdoorScenes.profile(route)!!
        var picked: ProfileSample? = null
        compose.setContent {
            var cursor by remember { mutableStateOf<ProfileSample?>(null) }
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                RouteProfile2027(p, cursor) { cursor = it; picked = it }
            }
        }
        compose.onNodeWithTag("outdoor-profile").performTouchInput { click(androidx.compose.ui.geometry.Offset(width - 2f, height / 3f)) }
        assertEquals("le bord droit lit le dernier point", p.samples.last(), picked)
        compose.onNodeWithTag("outdoor-profile").performTouchInput { swipeLeft(startX = width - 2f, endX = width * .3f) }
        assertEquals("glisser vers la gauche ramène au premier tronçon", 0, picked!!.leg)
    }

    private var stops = 0
    private fun outing(inputs: OutdoorInputs) = compose.setContent {
        MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
            OutdoorOuting2027(OutdoorOuting.scene(inputs), onStop = { stops++ }, onShowRoute = {}) { m ->
                androidx.compose.foundation.layout.Box(m.testTag("demo-map"))
            }
        }
    }

    @Test fun theOutingShowsWhatIsLeftAndWhereIAmOnlyWhenReliable() {
        outing(OutdoorInputs(route, legs, tracking = true, location = OutdoorLocationState(OutdoorLocationStatus.ACTIVE, OutdoorLocationPermission.PRECISE),
            progress = OutdoorRouteProgress(progressM = 400.0, remainingM = 2900.0, progressFraction = 400 / 3300.0, reason = OutdoorProgressReason.RELIABLE)))
        compose.onNodeWithTag("demo-map").assertExists()
        compose.onNodeWithTag("outing-headline").assertTextEquals("Reste 2,9 km")
        val range = compose.onNodeWithTag("outing-progress").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(400 / 3300f, range.current, 1e-4f)
        assertTrue(text("outing-ahead").startsWith("Prochain kilomètre"))
        compose.onNodeWithTag("outdoor-status-offline").assertExists()
        compose.onNodeWithTag("outing-stop").performScrollTo().performClick()
        assertEquals(1, stops)
    }

    @Test fun anUncertainOutingSaysWhyAndShowsNoProgress() {
        outing(OutdoorInputs(route, tracking = true, location = OutdoorLocationState(OutdoorLocationStatus.ACTIVE, OutdoorLocationPermission.PRECISE),
            progress = OutdoorRouteProgress(distanceToTraceM = 340.0, reason = OutdoorProgressReason.OFF_ROUTE)))
        compose.onNodeWithTag("outing-headline").assertTextEquals("Hors du tracé, à environ 340 m.")
        compose.onNodeWithTag("outing-detail").assertTextEquals("Aucun recalcul automatique.")
        compose.onAllNodesWithTag("outing-progress").assertCountEquals(0)
        compose.onAllNodesWithTag("outing-ahead").assertCountEquals(0)
    }

    /**
     * Recette 0.46 (Outdoor) : la praticabilité se lit et se touche. Un passage, une montée, une ligne
     * « Avant de partir » mènent au même point du profil (donc de la carte) ; ce que l'application ne
     * sait pas faire est confié à l'hôte, jamais simulé.
     */
    @Test fun passagesClimbsAndPreparationLeadToTheSamePoint() {
        val length = route.segments.sumOf { s -> s.zipWithNext { x, y -> RouteMath.distance(x, y) }.sum() }
        val r = route.copy(terrain = listOf(RouteTerrain("Chemin", length * .2), RouteTerrain("Chemin", length * .1, ford = "yes"), RouteTerrain("Sentier", length * .7)))
        val profile = OutdoorScenes.profile(r)!!
        val relief = OutdoorRelief.scene(profile)
        val confidence = OutdoorConfidence.scene(r, profile.totalM)!!
        val inputs = OutdoorInputs(r)
        val prep = OutdoorPreparation.scene(PrepInputs(inputs, profile, relief, confidence, java.time.Instant.parse("2026-10-11T10:00:00Z")))!!
        val asked = mutableListOf<PrepAction>()
        compose.setContent {
            var cursor by remember { mutableStateOf<ProfileSample?>(null) }
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutdoorRoute2027(OutdoorScenes.route(inputs, profile), cursor, { cursor = it }, {}, {}, onSave = {}, onExport = {},
                        confidence = confidence, relief = relief, preparation = prep, onPrepare = { asked += it.action })
                }
            }
        }
        compose.onNodeWithTag("outdoor-confidence-headline").performScrollTo().assertTextEquals("1 passage difficile ou atypique à connaître avant de partir.")
        compose.onNodeWithTag("outdoor-passage-0").performScrollTo().performClick()
        assertTrue(text("outdoor-profile-reading"), text("outdoor-profile-reading").endsWith("difficile ou atypique"))
        // Une montée : la portion s'agrandit, sa lecture s'affiche ; « Tout le parcours » revient.
        compose.onNodeWithTag("outdoor-climb-0").performScrollTo().performClick()
        compose.onNodeWithTag("outdoor-climb-reading").assertExists()
        compose.onNodeWithTag("outdoor-profile-all").performScrollTo().performClick()
        compose.onAllNodesWithTag("outdoor-profile-all").assertCountEquals(0)
        // « Avant de partir » : montrer un point reste sur place ; télécharger la carte est demandé à l'hôte.
        compose.onNodeWithTag("outdoor-prep-action-passages").performScrollTo().performClick()
        assertTrue(asked.isEmpty())
        assertTrue(text("outdoor-profile-reading").endsWith("difficile ou atypique"))
        compose.onNodeWithTag("outdoor-prep-action-offline").performScrollTo().performClick()
        assertEquals(listOf(PrepAction.DOWNLOAD_OFFLINE), asked)
        assertUnder("outdoor-prep-conditions", "ne les consulte pas")
        compose.onNodeWithTag("outdoor-confidence-disclaimer").performScrollTo().assertExists()
    }

    @Test fun trackingGivesProgressOnlyWhenReliable() {
        show(OutdoorInputs(route, tracking = true, location = OutdoorLocationState(OutdoorLocationStatus.ACTIVE, OutdoorLocationPermission.APPROXIMATE),
            progress = OutdoorRouteProgress(distanceToTraceM = 120.0, reason = OutdoorProgressReason.APPROXIMATE)))
        assertUnder("outdoor-live", "Position approximative")
        compose.onAllNodesWithText("Fait ", substring = true).assertCountEquals(0)
    }
    @Test fun theOutingControlsAndPositionReasonRemainAccessibleAtFontScaleTwo() {
        compose.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, 2f)) {
                MaterialTheme(colorScheme=sportColors(true), typography=SportTypography, shapes=SportShapes) {
                    OutdoorOuting2027(OutdoorOuting.scene(OutdoorInputs(route, tracking=true,
                        location=OutdoorLocationState(OutdoorLocationStatus.ACTIVE, OutdoorLocationPermission.APPROXIMATE),
                        progress=OutdoorRouteProgress(reason=OutdoorProgressReason.APPROXIMATE))), {}, {}) { m ->
                        androidx.compose.foundation.layout.Box(m)
                    }
                }
            }
        }
        compose.onNodeWithTag("outing-headline").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithTag("outing-progress").assertCountEquals(0)
        listOf("outing-stop", "outing-route").forEach { tag ->
            val node=compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
            val bounds=node.getUnclippedBoundsInRoot()
            assertTrue(bounds.bottom.value-bounds.top.value >= 48f)
        }
    }

    @Test fun aMissingLocalPackageIsSaid() {
        show(OutdoorInputs(route, offline = OfflineCoverage.NONE))
        assertUnder("outdoor-status-offline", "Pas de paquet hors ligne")
    }

    @Test fun aReadyLocalPackageIsNotADownload() {
        show(OutdoorInputs(route, offline = OfflineCoverage.CURRENT))
        assertUnder("outdoor-status-offline", "Disponible hors ligne pour ce tracé.")
    }

    @Test fun anInterruptedLocalDownloadKeepsTheOldPackage() {
        show(OutdoorInputs(route, offline = OfflineCoverage.FAILED))
        assertUnder("outdoor-status-offline", "ancien paquet")
    }

    @Test fun withoutACalculatedRouteNothingIsDrawn() {
        show(OutdoorInputs(null))
        compose.onNodeWithText("Choisis ton horizon.").assertExists()
        compose.onNodeWithText("0 km").assertDoesNotExist()
        compose.onNodeWithTag("outdoor-profile").assertDoesNotExist()
    }

    @Test fun anImportedFileIsNotRecalculatedWhileTheCalculationRuns() {
        show(OutdoorInputs(route.copy(imported = true), computing = true, stale = true))
        assertUnder("outdoor-status-imported", "GPX")
        assertUnder("outdoor-status-computing", "en cours")
        compose.onNodeWithTag("outdoor-status-stale").assertDoesNotExist()
    }

}
