package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Outdoor v2 (retour Galaxy 0.47.0) : la carte d'abord. Prouvé sur le banc SYNTHÉTIQUE : à l'arrivée, rien que la carte,
 * une rangée (retour, recherche, couches), « Ma position » et sa précision, le zoom, les crédits et une action ; aucune
 * phrase qui décrit le panneau ; le panneau n'apparaît qu'à la demande ; AUCUNE commande n'en recouvre une autre, de
 * 320 × 640 au paysage, de 100 % à 200 % de texte, carte seule, GPS faible, panneau ouvert ou parcours choisi ; chaque
 * cible fait au moins 48 dp et a un nom ; un zoom qui ne tient plus reste offert en actions TalkBack sur la carte.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w900dp-h1000dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorMap2027JourneyTest {
    @get:Rule val compose = createComposeRule()
    private var last: OutdoorChromeLayout2027? = null
    private val events = mutableListOf<String>()

    private fun show(state: OutdoorDemoState = OutdoorDemoState(), w: Int = 411, h: Int = 891, scale: Float = 1f) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Box(Modifier.size(DpSize(w.dp, h.dp)).testTag("frame")) { OutdoorMap2027DemoScreen(state, { last = it }) { events += it } }
            }
        }
    }

    /** Les commandes posées sur la carte (cliquables, hors carte elle-même et hors panneau) et leurs rectangles. */
    private fun controls(): List<Pair<String, Rect>> = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        .filter { n -> n.config.getOrNull(SemanticsProperties.TestTag) in CHROME }
        .map { it.config[SemanticsProperties.TestTag] to it.boundsInRoot }

    private fun assertNoOverlap(where: String) {
        val c = controls() + listOfNotNull(compose.onAllNodesWithTag("outdoor-attribution").fetchSemanticsNodes().firstOrNull()?.let { "outdoor-attribution" to it.boundsInRoot },
            compose.onAllNodesWithTag("outdoor-gps").fetchSemanticsNodes().firstOrNull()?.let { "outdoor-gps" to it.boundsInRoot },
            compose.onAllNodesWithTag("outdoor-notice").fetchSemanticsNodes().firstOrNull()?.let { "outdoor-notice" to it.boundsInRoot })
        for (i in c.indices) for (j in i + 1 until c.size) {
            val (a, ra) = c[i]; val (b, rb) = c[j]
            if (a == "outdoor-zoom-in" && b == "outdoor-zoom-out" || a == "outdoor-zoom-out" && b == "outdoor-zoom-in") continue
            val inter = ra.intersect(rb)
            assertFalse("$where : « $a » $ra recouvre « $b » $rb", inter.width > 0.5f && inter.height > 0.5f)
        }
        // Rien ne déborde de l'écran.
        val root = compose.onNodeWithTag("frame").fetchSemanticsNode().boundsInRoot
        c.forEach { (t, r) -> assertTrue("$where : « $t » sort de l'écran $r", r.left >= root.left - 0.5f && r.right <= root.right + 0.5f && r.top >= root.top - 0.5f && r.bottom <= root.bottom + 0.5f) }
        // Le panneau ne recouvre aucune commande.
        compose.onAllNodesWithTag("outdoor-sheet").fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.let { sheet ->
            c.filter { it.first !in INSIDE_PANEL }.forEach { (t, r) -> val i = r.intersect(sheet); assertFalse("$where : le panneau recouvre « $t »", i.width > 0.5f && i.height > 0.5f) }
        }
    }

    @Test fun theArrivalIsTheMapWithOneRowAndOneActionAndNoPanel() {
        show(OutdoorDemoState(bearing = 35f))
        compose.onNodeWithTag("synthetic-map").assertExists()
        listOf("outdoor-back", "outdoor-search", "outdoor-layers-button", "outdoor-compass", "outdoor-zoom-in", "outdoor-zoom-out", "outdoor-locate",
            "outdoor-gps", "outdoor-attribution", "outdoor-primary").forEach { compose.onNodeWithTag(it).performScrollTo().assertIsDisplayed() }
        compose.onAllNodesWithTag("outdoor-sheet").assertCountEquals(0)
        // Plus de fonds en puces au-dessus de la carte, de phrase qui décrit le panneau, ni de carte encadrée.
        listOf("Choisis ton horizon", "sont dans ce panneau", "Agrandir", "Plan IGN", "Carte et parcours", "La carte est affichée derrière")
            .forEach { compose.onAllNodesWithText(it, substring = true).assertCountEquals(0) }
        compose.onNodeWithTag("outdoor-back").assertContentDescriptionEquals("Retour vers Entraînement")
        compose.onNodeWithTag("outdoor-gps").assertContentDescriptionContains("± 8 m", substring = true)
        assertNoOverlap("arrivée 411 × 891")
        // Cibles d'au moins 48 dp.
        controls().forEach { (t, r) -> with(compose.density) { assertTrue("$t : ${r.width.toDp()} × ${r.height.toDp()}", r.width.toDp() >= 47.5.dp && r.height.toDp() >= 47.5.dp) } }
    }

    @Test fun aMapPointingNorthShowsNoCompass() {
        show(OutdoorDemoState(bearing = 0f))
        compose.onAllNodesWithTag("outdoor-compass").assertCountEquals(0)
        assertNoOverlap("nord en haut")
    }

    @Test fun aTurnedMapShowsTheCompassWhichResetsNorth() {
        show(OutdoorDemoState(bearing = 120f))
        compose.onNodeWithTag("outdoor-compass").performScrollTo().assertIsDisplayed().assertContentDescriptionContains("120°", substring = true).performClick()
        compose.waitForIdle()
        assertTrue(events.contains("north"))
        compose.onAllNodesWithTag("outdoor-compass").assertCountEquals(0)
    }

    @Test fun thePanelAppearsOnlyWhenAskedAndLeavesTheMapCommandsUncovered() {
        show()
        compose.onNodeWithTag("outdoor-primary").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("outdoor-sheet").assertExists()
        compose.onNodeWithText("Tracer un parcours").assertExists()
        compose.onNodeWithTag("outdoor-modes").assertExists()
        compose.onNodeWithTag("outdoor-start-label").assertTextEquals("Ma position (± 8 m)")
        compose.onAllNodesWithTag("outdoor-primary").assertCountEquals(0)
        assertNoOverlap("panneau à moitié")
        compose.onNodeWithTag("outdoor-panel-close").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithTag("outdoor-sheet").assertCountEquals(0)
        compose.onNodeWithTag("outdoor-primary").performScrollTo().assertIsDisplayed()
    }

    @Test fun aFullPanelWithdrawsTheFloatingCommandsButKeepsTheRow() {
        show(OutdoorDemoState(panel = OutdoorDemoPanel.FULL))
        listOf("outdoor-locate", "outdoor-zoom-in", "outdoor-gps", "outdoor-attribution", "outdoor-primary").forEach { compose.onAllNodesWithTag(it).assertCountEquals(0) }
        compose.onNodeWithTag("outdoor-back").performScrollTo().assertIsDisplayed()
        assertEquals("Panneau déplié", compose.onNodeWithTag("outdoor-sheet").fetchSemanticsNode().config[SemanticsProperties.StateDescription])
    }

    @Test fun searchOpensAboveTheMapAndClosesWithoutAPanel() {
        show()
        compose.onNodeWithTag("outdoor-search").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("outdoor-search-overlay").assertExists()
        compose.onNodeWithTag("outdoor-search-field").performTextInput("col")
        compose.onNodeWithText("Col de l'Arc (démonstration)").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithTag("outdoor-search-overlay").assertCountEquals(0)
        assertTrue(events.contains("pick:a"))
    }

    @Test fun aPoorFixIsSaidPlainlyAndAStaleOneToo() {
        show(OutdoorDemoState(gps = OutdoorGps2027(OutdoorGps2027.Kind.FIX, 120)))
        compose.onNodeWithTag("outdoor-gps").assertContentDescriptionContains("± 120 m · précision faible", substring = true)
        assertEquals("Position ancienne", OutdoorGps2027(OutdoorGps2027.Kind.STALE).chipFr)
        assertEquals("Recherche GPS…", OutdoorGps2027(OutdoorGps2027.Kind.SEARCHING).chipFr)
        assertEquals(null, OutdoorGps2027(OutdoorGps2027.Kind.OFF).chipFr)
        assertEquals("Position trouvée", OutdoorGps2027(OutdoorGps2027.Kind.FIX).chipFr)
    }

    @Test fun zoomThatNoLongerFitsStaysAvailableToTalkBackOnTheMap() {
        show(OutdoorDemoState(bearing = 30f, notice = true, panel = OutdoorDemoPanel.PLAN), w = 800, h = 360, scale = 2f)
        assertNoOverlap("paysage 800 × 360, 200 %, panneau, avis, boussole")
        val actions = compose.onAllNodes(hasAnyDescendant(hasTestTag("synthetic-map")).and(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)))
            .fetchSemanticsNodes().flatMap { it.config[SemanticsActions.CustomActions] }.map { it.label }
        assertTrue("actions de zoom sur la carte : $actions", "Zoomer" in actions && "Dézoomer" in actions)
    }

    /** La matrice : tailles × texte × états. Aucune commande ne recouvre une autre ni ne sort de l'écran. */
    @Test fun noCommandEverCoversAnotherAcrossSizesTextAndStates() {
        // Une règle de composition par test : on parcourt la matrice en recomposant le même contenu.
        var config by androidx.compose.runtime.mutableStateOf(Triple(DpSize(411.dp, 891.dp), 1f, OutdoorDemoState()))
        compose.setContent {
            val d = LocalDensity.current
            val (size, scale, state) = config
            CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    Box(Modifier.size(size).testTag("frame")) { androidx.compose.runtime.key(config) { OutdoorMap2027DemoScreen(state, { last = it }) } }
                }
            }
        }
        val sizes = listOf(320 to 640, 360 to 800, 411 to 891, 600 to 960, 800 to 360, 891 to 411)
        val scales = listOf(1f, 1.3f, 2f)
        val states = listOf(
            OutdoorDemoState(bearing = 40f),
            OutdoorDemoState(gps = OutdoorGps2027(OutdoorGps2027.Kind.FIX, 140), notice = true),
            OutdoorDemoState(panel = OutdoorDemoPanel.PLAN, bearing = 15f),
            OutdoorDemoState(panel = OutdoorDemoPanel.ROUTE_PEEK, gps = OutdoorGps2027(OutdoorGps2027.Kind.SEARCHING)),
        )
        var checked = 0
        for ((w, h) in sizes) for (sc in scales) for (st in states) {
            compose.runOnIdle { config = Triple(DpSize(w.dp, h.dp), sc, st) }
            compose.waitForIdle()
            assertNoOverlap("$w × $h, ${(sc * 100).toInt()} %, $st")
            // Les crédits de la carte restent visibles dès que la carte l'est.
            if (st.panel != OutdoorDemoPanel.FULL) assertFalse("crédits retirés à $w × $h, $sc, $st : ${last?.placed} caché ${last?.hidden}", last?.hidden?.contains("attribution") == true)
            // Carte seule : « Tracer un parcours » et « Ma position » sont toujours là.
            if (st.panel == OutdoorDemoPanel.NONE) listOf("primary", "locate").forEach { k ->
                assertFalse("« $k » retiré à $w × $h, $sc, $st : ${last?.placed} caché ${last?.hidden}", last?.hidden?.contains(k) == true) }
            checked++
        }
        assertEquals(sizes.size * scales.size * states.size, checked)
    }

    @Test fun aSelectedPlaceKeepsItsActionsVisibleInShortLandscapeAtDoubleText() {
        var size by androidx.compose.runtime.mutableStateOf(DpSize(640.dp, 320.dp))
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, 2f)) {
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    Box(Modifier.size(size).testTag("frame")) {
                        OutdoorMap2027(
                            map = { modifier, _ -> Box(modifier.testTag("synthetic-map")) },
                            backLabelFr = "Aujourd’hui", onBack = {}, onSearch = {}, onLayers = {},
                            gps = OutdoorGps2027(OutdoorGps2027.Kind.FIX, 8), onLocate = {},
                            attributionFr = "© OpenStreetMap", onPrimary = {},
                            secondaryFr = "Démarrer une sortie", onSecondary = {},
                            onZoomIn = {}, onZoomOut = {}, onLayout = { last = it },
                            bottomNotice = { OutdoorSearchPlaceNotice2027("Lyon — France", {}, {}, {}) },
                        )
                    }
                }
            }
        }
        for (frame in listOf(DpSize(640.dp, 320.dp), DpSize(891.dp, 411.dp))) {
            compose.runOnIdle { size = frame }
            compose.waitForIdle()
            compose.onNodeWithTag("outdoor-search-place").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("outdoor-search-place-route").performScrollTo().assertIsDisplayed().assertTextEquals("Itinéraire")
            compose.onNodeWithTag("outdoor-search-place-start").performScrollTo().assertIsDisplayed().assertTextEquals("Partir d’ici")
            compose.onNodeWithTag("outdoor-search-place-dismiss").performScrollTo().assertIsDisplayed()
            val measured = requireNotNull(last)
            assertFalse("Fiche retirée à $frame : $measured", "bottom-notice" in measured.hidden)
            val notice = requireNotNull(measured.placed["bottom-notice"])
            val rectangles = measured.placed.entries.toList()
            for (i in rectangles.indices) for (j in i + 1 until rectangles.size) {
                val a = rectangles[i]; val b = rectangles[j]
                assertFalse("$frame : ${a.key} ${a.value} recouvre ${b.key} ${b.value}", a.value.overlaps(b.value))
            }
            assertTrue("Fiche hors cadre à $frame : $notice", notice.top >= 0 && notice.bottom <= frame.height.value)
            measured.placed["primary"]?.let { primary ->
                assertTrue("La fiche doit être au-dessus des actions : $notice / $primary", notice.bottom <= primary.top)
            }
            assertTrue("La caméra doit réserver la fiche : $notice / ${measured.camera}",
                measured.camera.calculateBottomPadding().value >= frame.height.value - notice.top - 1f)
        }
    }

    companion object {
        val INSIDE_PANEL = setOf("outdoor-sheet-handle", "outdoor-panel-close")
        val CHROME = setOf("outdoor-back", "outdoor-search", "outdoor-layers-button", "outdoor-compass", "outdoor-zoom-in", "outdoor-zoom-out",
            "outdoor-locate", "outdoor-primary", "outdoor-sheet-handle", "outdoor-panel-close")
    }
}
