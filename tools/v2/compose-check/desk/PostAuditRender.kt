@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
package demo2027

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.adaptive.*
import com.programmesport.anatomy.*
import com.programmesport.experience.outdoor.*
import com.programmesport.visual.rig3d.Scene3D
import com.programmesport.visual.rig3d.View3D
import java.io.File
import javax.imageio.ImageIO

/**
 * Lots post-audit de Claude sur des données de DÉMONSTRATION (géométrie synthétique, aucune position réelle) :
 * D3 ligne de guidage et hors tracé dans la sortie, D6 reçus (réversible, irréversible), R22 carte des muscles dans
 * la fiche (atlas anatomique réel, rejoué par le peintre de banc). `RENDER_MAIN=demo2027.PostAuditRenderKt`.
 */
private fun line(from: Double, n: Int, z0: Double) = (0 until n).map { k -> GeoPoint(45.0 + (from + k) * 0.001, 6.0, z0 + k * 8) }

private fun pack(): Pack {
    val f = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .map { File(it, "content/src/main/resources/base-fr.json") }.first { it.exists() }
    return Codec.json.decodeFromString(Pack.serializer(), f.readText())
}

/** La carte face / dos d'un exercice, rendue par l'atlas 2027 comme sur Android, peinte par le peintre de banc. */
private fun deskFigure(exerciseId: String, dark: Boolean): ExerciseAnatomyFigure? {
    val a = AnatomyV2.default
    val entry = a.exercises[exerciseId] ?: return null
    val renderer = AnatomyRenderer2027(a.taxonomy, AnatomyAtlas2027.load(a.taxonomy))
    val highlights = a.highlighter.forExercise(entry)
    val theme = if (dark) AnatomyTheme.DARK else AnatomyTheme.LIGHT
    val scenes = listOf(BodyView.ANTERIOR, BodyView.POSTERIOR).map { renderer.render(it, AnatomyLayerMode.MUSCLES, theme, highlights, AnatomyDetail.LIGHT) }
    val flat = scenes.map { Scene3D(exerciseId, View3D(0f, 0f), it.viewBox, it.background, it.ops, emptyMap(), emptyList(), "") }
    return ExerciseAnatomyFigure(scenes.flatMap { it.legend }.distinctBy { it.role }.sortedBy { it.role }) { m ->
        Row(m) { flat.forEach { s -> Canvas(Modifier.weight(1f).fillMaxHeight()) { DeskScenePainter.paint(this, s) } } }
    }
}

fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val dark = args.getOrNull(1) == "dark"
    val a = line(0.0, 14, 1000.0); val b = line(13.0, 14, 1104.0)
    val route = RunningRoute("demo", "Boucle du plateau (démonstration)", a.first(), a + b, 3000.0, null, 2400, mode = RunMode.TRAIL,
        computedAt = 1_790_000_000_000, segments = listOf(a, b), elevationSegments = listOf(a, b), travel = TravelMode.WALK, shape = RouteShape.ORDERED)
    val here = OutdoorLocationState(OutdoorLocationStatus.ACTIVE, OutdoorLocationPermission.PRECISE)
    val reliable = OutdoorInputs(route, tracking = true, location = here, offline = OfflineCoverage.CURRENT,
        progress = OutdoorRouteProgress(progressM = 1100.0, remainingM = 1900.0, progressFraction = 1100 / 3000.0, reason = OutdoorProgressReason.RELIABLE))
    val off = OutdoorInputs(route, tracking = true, location = here, offline = OfflineCoverage.CURRENT,
        progress = OutdoorRouteProgress(distanceToTraceM = 90.0, reason = OutdoorProgressReason.OFF_ROUTE))
    val onRoute = GuidanceLine("À gauche", "120 m", "1,9 km", "≈ 24 min d'après votre allure mesurée", null, null)
    val offRoute = GuidanceLine(null, null, "1,9 km", null, "Arrivée non estimée hors du tracé.",
        OffRouteLine("à 90 m du tracé", "à l'est", "Revenir au départ : 1,1 km par le tracé, recommandé par le guidage."))
    val catalogue = pack()
    val bench = catalogue.exercises.first { it.id == "bench" }
    val figure = deskFigure("bench", dark)
    var mode by mutableStateOf("guided")
    runSkikoComposeUiTest(DeskWindow.size(932f), DeskWindow.density) {
        mainClock.autoAdvance = false
        fun frames(n: Int = 30) = repeat(n) { mainClock.advanceTimeByFrame() }
        fun shot(name: String) {
            frames()
            ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", File(out, "${if (dark) "dark-" else ""}$name.png")); println("capture $name")
        }
        setContent {
            CompositionLocalProvider(LocalContext provides android.content.Context()) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                    Surface(Modifier.fillMaxSize()) {
                        when (mode) {
                            "guided", "off" -> OutdoorOuting2027(OutdoorOuting.scene(if (mode == "off") off else reliable), {}, {},
                                guidance = if (mode == "off") offRoute else onRoute, returnToStart = {}) { m ->
                                Box(m.background(MaterialTheme.colorScheme.surfaceVariant)) }
                            "receipts" -> Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Reçus (D6) — démonstration", style = MaterialTheme.typography.titleLarge)
                                Spacer(Modifier.weight(1f))
                                Receipt2027("Séance déplacée à jeudi", undo = {}, whereFr = "Calendrier · semaine du 12 octobre")
                                Receipt2027("Sauvegarde restaurée", undo = null, whereFr = "Réglages · Sauvegarde", tag = "receipt-final")
                                Button({}, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Action principale") }
                            }
                            "rows" -> Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                // CL-12 : les sous-titres des rendus R10 / R12 assemblés, entiers (aucun « … »).
                                ListRow("·", "Annecy", "commune · Haute-Savoie, France · Même nom ailleurs", icon = SportIcons.Routes) {}
                                ListRow("·", "Annecy", "commune · Nouvelle-Écosse, Canada · Même nom ailleurs", icon = SportIcons.Routes) {}
                                ListRow("·", "Vercors", "Préparation interrompue : l’ancien fond, s’il existe, est conservé · 12 Mo", icon = SportIcons.Archive) {}
                            }
                            else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp)) {
                                ExercisePedagogy2027(bench, catalogue, hasFullGuide = false, anatomy = figure)
                            }
                        }
                    }
                }
            }
        }
        shot("p01-outing-guided")
        mode = "off"; frames(); shot("p02-outing-off-route")
        mode = "receipts"; frames(); shot("p03-receipts")
        mode = "sheet"; frames(); onNodeWithTag("exercise-anatomy").performScrollTo(); frames(); shot("p04-sheet-anatomy")
        mode = "rows"; frames(); shot("p05-list-rows")
    }
}
