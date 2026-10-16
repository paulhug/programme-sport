package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

/*
 * Banc de l'écran Outdoor v2 (L-CL-22) : carte SYNTHÉTIQUE (aucune tuile, aucune position réelle) et parcours de
 * DÉMONSTRATION. Sert aux parcours Robolectric, au banc et aux captures de revue ; jamais au produit.
 */
enum class OutdoorDemoPanel { NONE, PLAN, ROUTE, ROUTE_PEEK, FULL }

data class OutdoorDemoState(
    val panel: OutdoorDemoPanel = OutdoorDemoPanel.NONE,
    val gps: OutdoorGps2027 = OutdoorGps2027(OutdoorGps2027.Kind.FIX, 8),
    val bearing: Float = 0f,
    val notice: Boolean = false,
    val zoom: Boolean = true,
    val searching: Boolean = false,
)

@Composable
internal fun OutdoorMap2027DemoScreen(initial: OutdoorDemoState, onLayout: (OutdoorChromeLayout2027) -> Unit = {}, onEvent: (String) -> Unit = {}) {
    var s by remember { mutableStateOf(initial) }
    var sheet by remember { mutableStateOf(when (initial.panel) { OutdoorDemoPanel.ROUTE_PEEK -> OutdoorSheet.PEEK; OutdoorDemoPanel.FULL -> OutdoorSheet.FULL; else -> OutdoorSheet.HALF }) }
    var mode by remember { mutableStateOf<RouteMode2027?>(RouteMode2027.LOOP) }
    var travel by remember { mutableStateOf("RUN") }
    var query by remember { mutableStateOf("") }
    val panel = when (s.panel) {
        OutdoorDemoPanel.NONE -> null
        OutdoorDemoPanel.PLAN -> OutdoorPanel2027(sheet, { sheet = it }, header = {
            OutdoorPanelTitle2027("Tracer un parcours", { s = s.copy(panel = OutdoorDemoPanel.NONE); onEvent("close") })
        }, body = {
            OutdoorPlanBody2027(mode, { mode = it }, listOf(TravelChoice2027("RUN", "Course"), TravelChoice2027("WALK", "Marche"), TravelChoice2027("BIKE", "Vélo")),
                travel, { travel = it }, StartChoice2027("Ma position (± 8 m)", {}, {}), onImportGpx = {}, onSaved = {}, savedCountFr = "3 parcours")
        }, actions = { OutdoorRouteActions2027(null, {}, "Calculer le parcours") { onEvent("compute") } })
        OutdoorDemoPanel.ROUTE, OutdoorDemoPanel.ROUTE_PEEK, OutdoorDemoPanel.FULL -> OutdoorPanel2027(sheet, { sheet = it }, header = {
            RouteSummary2027("Traversée (démonstration)", OutdoorShellDemo.stats, onOpen = { sheet = OutdoorSheet.FULL },
                onClose = { s = s.copy(panel = OutdoorDemoPanel.NONE); onEvent("close") }, subtitleFr = "Marche · aller simple")
        }, body = {
            RouteProfile2027(OutdoorShellDemo.profile, null, height = androidx.compose.ui.unit.Dp(150f)) {}
        }, actions = { OutdoorRouteActions2027("Télécharger", {}, "Commencer") { onEvent("start") } })
    }
    Box(Modifier.fillMaxSize()) {
        OutdoorMap2027(
            map = { m, p -> SyntheticMap(m, p, s.panel != OutdoorDemoPanel.NONE && s.panel != OutdoorDemoPanel.PLAN) },
            backLabelFr = "Entraînement", onBack = { onEvent("back") },
            onSearch = { s = s.copy(searching = true); onEvent("search") },
            onLayers = { onEvent("layers") },
            gps = s.gps, onLocate = { onEvent("locate") },
            attributionFr = "© IGN · Géoplateforme · © contributeurs OpenStreetMap",
            bearing = s.bearing, onResetNorth = { s = s.copy(bearing = 0f); onEvent("north") },
            onZoomIn = if (s.zoom) ({ onEvent("zoom-in") }) else null, onZoomOut = if (s.zoom) ({ onEvent("zoom-out") }) else null,
            onPrimary = { s = s.copy(panel = OutdoorDemoPanel.PLAN); sheet = OutdoorSheet.HALF; onEvent("primary") },
            notice = if (s.notice) ({ OutdoorNotice2027("Fonds en ligne suspendus", "Pourquoi ?", {}, { s = s.copy(notice = false) }) }) else null,
            panel = panel, onLayout = onLayout,
        )
        if (s.searching) OutdoorSearchOverlay2027(query, { query = it },
            if (query.isBlank()) emptyList() else listOf(PlaceResult2027("a", "Col de l'Arc (démonstration)", "Vercors", "12 km"),
                PlaceResult2027("b", "Lac de démonstration", "Isère", "28 km")),
            onPick = { s = s.copy(searching = false); onEvent("pick:${it.id}") }, onClose = { s = s.copy(searching = false); onEvent("search-close") },
            statusFr = if (query.isBlank()) "Tapez un lieu, une commune ou un sommet." else null)
    }
}
