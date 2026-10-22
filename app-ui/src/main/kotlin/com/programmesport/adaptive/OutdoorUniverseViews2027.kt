package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.programmesport.GeoPoint
import com.programmesport.RunningRoute
import com.programmesport.experience.outdoor.Adventure
import com.programmesport.experience.outdoor.AdventureBook2027
import com.programmesport.experience.outdoor.AdventureResult
import com.programmesport.experience.outdoor.AltitudeCorridor2027
import com.programmesport.experience.outdoor.AltitudeGrid
import com.programmesport.experience.outdoor.Expedition
import com.programmesport.experience.outdoor.NoteAnchor
import com.programmesport.experience.outdoor.NoteAnchorKind
import com.programmesport.experience.outdoor.OutdoorUniverseScenes2027
import com.programmesport.experience.outdoor.RoadbookScene
import com.programmesport.experience.outdoor.SourcedContour
import com.programmesport.experience.outdoor.Terrain2027
import com.programmesport.experience.outdoor.TerrainCamera
import com.programmesport.experience.outdoor.TerrainInput
import com.programmesport.experience.outdoor.TimelineLine
import com.programmesport.experience.outdoor.TimelineScene
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ——— Carnet de route ———————————————————————————————————————————————————————————————————————————————

@Composable
internal fun ColumnScope.RoadbookPage(book: RoadbookScene, exp: Expedition) {
    UniverseHeader("Carnet de route · ${OutdoorUniverseScenes2027.daysFr(book.days.size)}", book.titleFr, "ou-roadbook") {
        QuietNote(book.introFr)
    }
    book.days.forEachIndexed { i, d ->
        UniverseCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DayNode(d.status)
                Column(Modifier.weight(1f)) {
                    Text(d.titleFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.semantics { heading() })
                    if (d.headFr.isNotEmpty()) Text(d.headFr.joinToString("  "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(OutdoorIcons2027.role(d.role), null, Modifier.size(22.dp), tint = OutdoorTone.planned)
            }
            Column(Modifier.padding(start = 40.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                d.bodyFr.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }
        if (i < book.days.lastIndex) Box(Modifier.padding(start = 30.dp).width(2.dp).height(10.dp).background(MaterialTheme.colorScheme.outlineVariant))
    }
}

// ——— Relief ————————————————————————————————————————————————————————————————————————————————————————

/** Les teintes d'altitude du maillage : une rampe de terrain, dite par la légende (min et max reçus). */
private data class TerrainRamp(val low: Color, val mid: Color, val high: Color) {
    fun at(t: Float): Color = if (t < .5f) lerp(low, mid, t * 2) else lerp(mid, high, (t - .5f) * 2)
}

@Composable
private fun terrainRamp(): TerrainRamp = if (MaterialTheme.colorScheme.surface.luminance() < .5f)
    TerrainRamp(Color(0xFF3F7A64), Color(0xFF9C8A56), Color(0xFFD9C6AE))
else TerrainRamp(Color(0xFF8DC2A6), Color(0xFFD2BD83), Color(0xFF9B7A60))

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.TerrainPage(
    expedition: Expedition?,
    routes: List<RunningRoute>,
    routesById: Map<String, RunningRoute>,
    storedGrids: Map<String, AltitudeGrid>,
    contours: List<SourcedContour>,
    revision: Int,
    relief: Boolean,
    onRelief: (Boolean) -> Unit,
    camera: TerrainCamera,
    onCamera: (TerrainCamera) -> Unit,
    selectedPart: String?,
    selectedDistance: Double?,
    onSelect: (String?, Double?) -> Unit,
) {
    val inputs = (expedition?.days ?: emptyList()).map { item ->
        TerrainInput(item.id, item.title, item.routeId?.let { routesById[it] })
    }.ifEmpty { listOf(TerrainInput("libre", "Parcours", routes.firstOrNull())) }
    val usable = inputs.mapNotNull { input ->
        val route = input.route ?: return@mapNotNull null
        AltitudeCorridor2027.matching(route, storedGrids[route.id])
    }
    val stale = inputs.count { input ->
        val route = input.route ?: return@count false
        val grid = storedGrids[route.id]
        grid != null && AltitudeCorridor2027.matching(route, grid) == null
    }
    val sourced = usable.flatMap { AltitudeCorridor2027.sourced(it) }
    val holes = usable.sumOf { it.holes }
    val inputKey = inputs.joinToString("|") { input ->
        val route = input.route
        val first = route?.points?.firstOrNull()
        val last = route?.points?.lastOrNull()
        "${input.id}:${input.label}:${route?.id}:${route?.points?.size}:${first?.lat?.toBits()}:${last?.lon?.toBits()}:${route?.distanceM?.toBits()}"
    }
    val gridKey = usable.joinToString("|") { "${it.routeId}:${it.stamp}:${it.samples.size}:${it.known}" }
    val contourKey = contours.joinToString("|") { "${it.id}:${it.vertices.size}:${it.altitudeM}" }
    val model = remember(inputKey, gridKey, contourKey, revision) { Terrain2027.build(inputs, contours, sourced, holes) }
    val plan = remember(inputKey) { Terrain2027.plan(inputs) }
    val projected = remember(model, camera) { Terrain2027.project(model, camera) }
    val legend = remember(model) { OutdoorUniverseScenes2027.legend(model) }
    val canRelief = model.vertices.isNotEmpty()
    val showRelief = relief && canRelief
    UniverseHeader(expedition?.name ?: "Relief", "Relief reçu") {
        Text("Seules les altitudes reçues sont dessinées. Une zone sans altitude reste vide, jamais estimée.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    ChoiceTiles(listOf(false, true), showRelief, { if (it) "Voir en relief" else "Carte 2D" }, { if (it) "ou-show-3d" else "ou-show-2d" },
        { if (it) OutdoorIcons2027.Mountain else OutdoorIcons2027.Trace }, enabled = { !it || canRelief }) { onRelief(it) }
    if (!canRelief) QuietNote("Aucune altitude reçue pour ces journées : le relief reste fermé, le plan reste utilisable.")
    Text(if (showRelief) "Vue en relief" else "Vue en plan", modifier = Modifier.testTag("ou-view-mode"), style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    val motion = rememberForegroundMotion()
    AnimatedContent(showRelief, transitionSpec = { if (motion) fadeIn(tween(220)) togetherWith fadeOut(tween(160)) else androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None },
        label = "terrain-view") { inRelief ->
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (inRelief) ReliefCanvas(model, projected, camera, selectedPart, selectedDistance, onCamera)
            else PlanCanvas(plan, selectedPart, selectedDistance)
        }
    }
    if (showRelief && model.triangles.isNotEmpty()) legend?.let { ReliefLegendBar(it.minM, it.maxM, it.textFr) }
    val distanceLabel = selectedDistance?.let { "${it.roundToInt()} m" } ?: "aucun"
    Text("Repère $distanceLabel", modifier = Modifier.testTag("ou-marker"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (showRelief) CameraPad(camera, onCamera)
    // Les sources, trous et limites : entiers, un geste plus bas ; TalkBack les lit aussi sur la scène elle-même.
    Disclosure("Sources et limites du relief", "ou-terrain-sources", icon = OutdoorIcons2027.Info) {
        Text(model.explanationFr, modifier = Modifier.testTag("ou-terrain-explanation"), style = MaterialTheme.typography.bodyMedium)
    }
    if (stale > 0) QuietNote("$stale grille(s) enregistrée(s) pour un autre tracé. Elles ne sont pas affichées.", Modifier.testTag("ou-altitude-stale"))
    usable.forEach { grid -> QuietNote(grid.summaryFr, Modifier.testTag("ou-altitude-${grid.routeId}")) }
    if (model.features.isNotEmpty() || model.difficulties.isNotEmpty()) UniverseSection("Repères du relief") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            model.features.forEach { feature ->
                val on = selectedPart == feature.partId && selectedDistance == (feature.fromM + feature.toM) / 2
                OutlinedButton({ onSelect(feature.partId, (feature.fromM + feature.toM) / 2) }, Modifier.heightIn(min = 48.dp).testTag("ou-feature-${feature.id}"),
                    border = androidx.compose.foundation.BorderStroke(if (on) 2.dp else 1.dp, if (on) OutdoorTone.planned else MaterialTheme.colorScheme.outlineVariant)) {
                    Text(feature.labelFr)
                }
            }
        }
        model.difficulties.forEach { FactLine(OutdoorIcons2027.Info, it.textFr) }
    }
    expedition?.days?.takeIf { it.isNotEmpty() }?.let { days ->
        UniverseSection("Journées dessinées") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                days.forEachIndexed { i, item ->
                    val on = selectedPart == item.id
                    OutlinedButton({ onSelect(item.id, selectedDistance) }, Modifier.heightIn(min = 48.dp).testTag("ou-part-${item.id}"),
                        border = androidx.compose.foundation.BorderStroke(if (on) 2.dp else 1.dp, if (on) OutdoorTone.planned else MaterialTheme.colorScheme.outlineVariant)) {
                        Text("${i + 1} · ${item.title}")
                    }
                }
            }
        }
    }
}

/** La scène du terrain : un cadre arrondi, un ciel calme ; rien n'est dessiné hors des données reçues. */
@Composable
private fun TerrainStage(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val top = MaterialTheme.colorScheme.surfaceContainerLow
    val bottom = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Brush.verticalGradient(listOf(top, bottom)))
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(28.dp))) { content() }
}

@Composable
private fun ReliefCanvas(
    model: com.programmesport.experience.outdoor.TerrainModel,
    projected: List<com.programmesport.experience.outdoor.ProjectedPoint>,
    camera: TerrainCamera,
    selectedPart: String?,
    selectedDistance: Double?,
    onCamera: (TerrainCamera) -> Unit,
) {
    val ramp = terrainRamp()
    val trace = OutdoorTone.planned
    val halo = MaterialTheme.colorScheme.surface
    val marker = MaterialTheme.colorScheme.primary
    val edge = MaterialTheme.colorScheme.surface.copy(alpha = .28f)
    // Ordre de peinture et teinte de chaque face, calculés une fois par caméra, jamais à chaque frame.
    val faces = remember(model, projected) {
        val zs = model.vertices.map { it.zM }
        val zMin = zs.minOrNull() ?: 0.0
        val zSpan = ((zs.maxOrNull() ?: zMin) - zMin).takeIf { it > 1.0 } ?: 1.0
        model.triangles.map { t ->
            val depth = (projected[t.a].y + projected[t.b].y + projected[t.c].y) / 3.0
            val h = ((model.vertices[t.a].zM + model.vertices[t.b].zM + model.vertices[t.c].zM) / 3.0 - zMin) / zSpan
            Triple(t, depth, h.toFloat().coerceIn(0f, 1f))
        }.sortedBy { it.second }
    }
    // Cadrage : le maillage remplit la scène. L'échelle est prise une fois par modèle sur la vue de base (projection sans
    // zoom ni déplacement) ; ensuite seuls zoom et déplacement de la caméra changent la taille, comme les boutons le disent.
    val fit = remember(model) {
        val base = projected.map { Offset(((it.x - camera.panX) / camera.zoom).toFloat(), ((it.y - camera.panY) / camera.zoom).toFloat()) }
        if (base.isEmpty()) Triple(0f, 0f, 1f) else {
            val cx = (base.minOf { it.x } + base.maxOf { it.x }) / 2f
            val cy = (base.minOf { it.y } + base.maxOf { it.y }) / 2f
            val r = base.maxOf { kotlin.math.hypot((it.x - cx).toDouble(), (it.y - cy).toDouble()) }.toFloat().coerceAtLeast(1e-4f)
            Triple(cx, cy, r)
        }
    }
    TerrainStage {
        Canvas(Modifier.fillMaxWidth().height(320.dp).testTag("ou-terrain-canvas").semantics { contentDescription = model.explanationFr }.pointerInput(camera) {
            detectTransformGestures { _, pan, zoom, _ ->
                onCamera(camera.pan(pan.x / 500.0, pan.y / 500.0).zoomBy(zoom.toDouble()))
            }
        }) {
            val scale = minOf(size.width, size.height) * .44f / fit.third
            fun px(index: Int): Offset {
                val point = projected[index]
                val qx = ((point.x - camera.panX) / camera.zoom).toFloat() - fit.first
                val qy = ((point.y - camera.panY) / camera.zoom).toFloat() - fit.second
                return Offset(size.width / 2 + (qx * camera.zoom.toFloat() + camera.panX.toFloat()) * scale,
                    size.height / 2 + (qy * camera.zoom.toFloat() + camera.panY.toFloat()) * scale)
            }
            faces.forEach { (triangle, _, h) ->
                val path = Path().apply {
                    val a = px(triangle.a); val b = px(triangle.b); val c = px(triangle.c)
                    moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close()
                }
                drawPath(path, ramp.at(h).copy(alpha = .92f))
                drawPath(path, edge, style = Stroke(1f))
            }
            model.parts.forEach { part ->
                val faded = selectedPart != null && part.id != selectedPart
                part.trace.forEach { line ->
                    val path = Path()
                    line.forEachIndexed { index, vertex ->
                        val point = px(vertex)
                        if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
                    }
                    drawPath(path, halo.copy(alpha = .85f), style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawPath(path, trace.copy(alpha = if (faded) .45f else 1f), style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            val at = selectedPart?.let { part -> selectedDistance?.let { Terrain2027.nearest(model, part, it) } }
            at?.let { drawCircle(halo, 13f, px(it)); drawCircle(marker, 9f, px(it)) }
        }
    }
}

@Composable
private fun ReliefLegendBar(minM: Int, maxM: Int, textFr: String) {
    val ramp = terrainRamp()
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag("ou-relief-legend"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(Brush.horizontalGradient(listOf(ramp.low, ramp.mid, ramp.high))))
        Row(Modifier.fillMaxWidth()) {
            Text(OutdoorUniverseScenes2027.metres(minM), style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.weight(1f))
            Text(OutdoorUniverseScenes2027.metres(maxM), style = MaterialTheme.typography.labelMedium)
        }
        QuietNote(textFr)
    }
}

/**
 * Les commandes de la vue : un bouton nommé par mouvement (le geste n'est qu'un raccourci), regroupés par nature, chaque
 * groupe dit sa valeur. Les groupes passent à la ligne en grand texte.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CameraPad(camera: TerrainCamera, onCamera: (TerrainCamera) -> Unit) {
    val yawLabel = "Orientation ${camera.yawDeg.roundToInt()} degrés"
    val pitchLabel = "Inclinaison ${camera.pitchDeg.roundToInt()} degrés"
    val zoomLabel = "Zoom ${(camera.zoom * 100).roundToInt()} pour cent"
    val panLabel = "Déplacement horizontal ${(camera.panX * 100).roundToInt()}"
    @Composable fun Group(title: String, value: String, valueTag: String, buttons: @Composable () -> Unit) {
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Column(Modifier.padding(12.dp).widthIn(min = 128.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(value, modifier = Modifier.testTag(valueTag).semantics { contentDescription = value }, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { buttons() }
            }
        }
    }
    Text("Commandes de la vue", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.semantics { heading() })
    QuietNote("Pincer pour zoomer et glisser pour déplacer ; chaque mouvement a aussi son bouton.")
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Group("Rotation", yawLabel, "ou-yaw") {
            UniverseIconButton(OutdoorIcons2027.RotateLeft, "Tourner à gauche", "ou-yaw-left") { onCamera(camera.rotate(-15.0)) }
            UniverseIconButton(OutdoorIcons2027.RotateRight, "Tourner à droite", "ou-yaw-right") { onCamera(camera.rotate(15.0)) }
        }
        Group("Inclinaison", pitchLabel, "ou-pitch") {
            UniverseIconButton(OutdoorIcons2027.TiltRaise, "Relever", "ou-tilt-down") { onCamera(camera.tilt(-8.0)) }
            UniverseIconButton(OutdoorIcons2027.TiltLower, "Incliner", "ou-tilt-up") { onCamera(camera.tilt(8.0)) }
        }
        Group("Zoom", zoomLabel, "ou-zoom") {
            UniverseIconButton(OutdoorIcons2027.Minus, "Éloigner", "ou-zoom-out") { onCamera(camera.zoomBy(0.8)) }
            UniverseIconButton(OutdoorIcons2027.Plus, "Zoomer", "ou-zoom-in") { onCamera(camera.zoomBy(1.25)) }
        }
        Group("Déplacement", panLabel, "ou-pan-x") {
            Box(Modifier.rotate(-90f)) { UniverseIconButton(OutdoorIcons2027.ArrowUp, "Déplacer à gauche", "ou-pan-left") { onCamera(camera.pan(-0.2, 0.0)) } }
            UniverseIconButton(OutdoorIcons2027.ArrowUp, "Déplacer vers le haut", "ou-pan-up") { onCamera(camera.pan(0.0, -0.2)) }
            Box(Modifier.rotate(180f)) { UniverseIconButton(OutdoorIcons2027.ArrowUp, "Déplacer vers le bas", "ou-pan-down") { onCamera(camera.pan(0.0, 0.2)) } }
            Box(Modifier.rotate(90f)) { UniverseIconButton(OutdoorIcons2027.ArrowUp, "Déplacer à droite", "ou-pan-right") { onCamera(camera.pan(0.2, 0.0)) } }
        }
    }
    TextButton({ onCamera(camera.reset()) }, Modifier.heightIn(min = 48.dp).testTag("ou-recenter").semantics { contentDescription = "Recentrer" }) {
        Icon(OutdoorIcons2027.Recenter, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Recentrer")
    }
}

@Composable
private fun PlanCanvas(
    plan: com.programmesport.experience.outdoor.TerrainPlan,
    selectedPart: String?,
    selectedDistance: Double?,
) {
    val color = OutdoorTone.planned
    val halo = MaterialTheme.colorScheme.surface
    val marker = MaterialTheme.colorScheme.primary
    TerrainStage {
        Canvas(Modifier.fillMaxWidth().height(280.dp).testTag("ou-plan-canvas").semantics { contentDescription = plan.explanationFr }) {
            val points = plan.parts.flatMap { it.lines.flatMap { line -> line.x.zip(line.y) } }
            if (points.isEmpty()) return@Canvas
            val minX = points.minOf { it.first }; val maxX = points.maxOf { it.first }
            val minY = points.minOf { it.second }; val maxY = points.maxOf { it.second }
            val span = maxOf(maxX - minX, maxY - minY).coerceAtLeast(1.0)
            val side = minOf(size.width, size.height) * 0.86f
            val ox = (size.width - side) / 2f
            val oy = (size.height - side) / 2f
            fun px(x: Double, y: Double) = Offset((((x - minX) / span) * side + ox).toFloat(), (((maxY - y) / span) * side + oy).toFloat())
            plan.parts.forEach { part ->
                val faded = selectedPart != null && part.id != selectedPart
                part.lines.forEach { line ->
                    val path = Path()
                    line.x.indices.forEach { index ->
                        val point = px(line.x[index], line.y[index])
                        if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
                    }
                    drawPath(path, color.copy(alpha = if (faded) .4f else 1f), style = Stroke(if (faded) 4f else 6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    if (line.x.isNotEmpty()) {
                        drawCircle(color, 7f, px(line.x.first(), line.y.first()))
                        drawCircle(halo, 7f, px(line.x.last(), line.y.last())); drawCircle(color, 7f, px(line.x.last(), line.y.last()), style = Stroke(3f))
                    }
                }
            }
            val target = selectedDistance
            val at = if (target == null) null else plan.parts.firstOrNull { it.id == selectedPart }?.lines
                ?.flatMap { line -> line.distanceM.zip(line.x.zip(line.y)) }
                ?.minByOrNull { kotlin.math.abs(it.first - target) }
            at?.let { drawCircle(halo, 13f, px(it.second.first, it.second.second)); drawCircle(marker, 9f, px(it.second.first, it.second.second)) }
        }
    }
    TraceLegend(listOf("Parcours prévu" to color))
    QuietNote(plan.explanationFr)
}

// ——— Carnet d'aventures —————————————————————————————————————————————————————————————————————————————

@Composable
internal fun ColumnScope.JournalPage(scene: TimelineScene, zone: ZoneId, onOpen: (String) -> Unit) {
    UniverseHeader("Carnet", "Carnet d'aventures", "ou-journal-title") {
        Text(OutdoorUniverseScenes2027.livedFr(scene.lived.size), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (scene.lived.isEmpty()) UniverseCard {
        Icon(OutdoorIcons2027.Book, null, Modifier.size(32.dp), tint = OutdoorTone.lived)
        Text("Aucune sortie vécue dans le journal Outdoor.", modifier = Modifier.testTag("ou-journal-empty"), style = MaterialTheme.typography.titleSmall)
        QuietNote("Une sortie enregistrée avec l'Outdoor apparaît ici avec sa trace. Vous pourrez y ajouter des notes et des photos privées.")
    }
    OutdoorUniverseScenes2027.months(scene.lived, zone).forEach { month ->
        UniverseSection(month.titleFr, OutdoorUniverseScenes2027.countFr(month.lines.size, "sortie", "sorties", "")) {
            month.lines.forEach { LivedCard(it, zone, onOpen) }
        }
    }
    if (scene.plannedFr.isNotEmpty()) UniverseSection("Prévu, pas encore vécu") {
        scene.plannedFr.forEach { text ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).border(1.dp, OutdoorTone.planned.copy(alpha = .6f), RoundedCornerShape(18.dp)).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(OutdoorIcons2027.Calendar, null, Modifier.size(20.dp), tint = OutdoorTone.planned)
                Text(text, modifier = Modifier.testTag("ou-planned"), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LivedCard(line: TimelineLine, zone: ZoneId, onOpen: (String) -> Unit) {
    val at = line.atMillis?.let { Instant.ofEpochMilli(it).atZone(zone) }
    UniverseCard(Modifier.testTag("ou-lived-${line.key}"), onClick = { onOpen(line.key) }, onClickLabel = "Ouvrir la sortie") {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.width(52.dp).clip(RoundedCornerShape(14.dp)).background(OutdoorTone.lived.copy(alpha = .14f)).padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                if (at != null) {
                    Text(at.dayOfMonth.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(DateTimeFormatter.ofPattern("MMM", Locale.FRANCE).format(at), style = MaterialTheme.typography.labelSmall)
                } else Text("?", style = MaterialTheme.typography.titleLarge)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(line.titleFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(line.detailFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (line.tracePresent) UniversePill("Trace", OutdoorTone.lived, icon = OutdoorIcons2027.Trace)
                    else UniversePill("Sans trace", MaterialTheme.colorScheme.outline, icon = OutdoorIcons2027.Trace)
                    UniversePill(OutdoorUniverseScenes2027.countFr(line.noteCount, "note", "notes", "0 note"), MaterialTheme.colorScheme.onSurfaceVariant, icon = OutdoorIcons2027.Note)
                    UniversePill(OutdoorUniverseScenes2027.countFr(line.photoCount, "photo", "photos", "0 photo"), MaterialTheme.colorScheme.onSurfaceVariant, icon = OutdoorIcons2027.Photo)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.AdventurePage(
    line: TimelineLine,
    adventure: Adventure?,
    zone: ZoneId,
    loadTraceLines: (String) -> List<List<GeoPoint>>,
    onShowTrace: (String) -> Unit,
    loadPhoto: (String) -> ByteArray?,
    onDeletePhoto: (Adventure, String) -> Unit,
    onSaveAdventure: (Adventure, () -> Unit) -> Unit,
    onError: (String) -> Unit,
    base: (forPhoto: Boolean) -> Adventure?,
    onPickPhoto: (String) -> Unit,
) {
    val traceId = line.traceId
    var geometry by remember(line.key) { mutableStateOf<List<List<GeoPoint>>?>(null) }
    var loaded by remember(line.key) { mutableStateOf(false) }
    LaunchedEffect(line.key, line.tracePresent, traceId) {
        geometry = if (!line.tracePresent || traceId == null) null
        else withContext(Dispatchers.IO) { runCatching { loadTraceLines(traceId) }.getOrDefault(emptyList()) }
        loaded = true
    }
    val view = AdventureBook2027.view(line, geometry)
    UniverseHeader(OutdoorUniverseScenes2027.dateFr(line.atMillis, zone) ?: "Date inconnue", line.titleFr, "ou-adventure-title") {
        Text(if (line.tracePresent && loaded && view.geometry == null) "Trace référencée, sans segment affichable. Le parcours prévu ne la remplace pas." else view.messageFr,
            modifier = Modifier.testTag("ou-adventure-message"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    UniverseSection("Trace vécue") {
        when {
            !line.tracePresent -> QuietNote("Pas de trace enregistrée pour cette sortie. Aucun tracé n'est dessiné à sa place.")
            !loaded -> Reading2027("Lecture de la trace enregistrée…", tag = "ou-trace-reading")
            else -> view.geometry?.let { lines -> PlanOfTrace(lines) }
        }
        if (line.tracePresent && traceId != null) {
            FilledTonalButton({ onShowTrace(traceId) }, Modifier.heightIn(min = 48.dp).testTag("ou-show-trace")) { Text("Voir la trace enregistrée sur la carte") }
            QuietNote("La carte déjà utilisée pour les sorties affiche cette trace. Un parcours prévu ouvert à côté n'est pas mis à sa place.")
        }
    }
    var draft by remember(line.key) { mutableStateOf("") }
    var editingNote by remember(line.key) { mutableStateOf<String?>(null) }
    var anchorKind by remember(line.key) { mutableStateOf(NoteAnchorKind.ADVENTURE) }
    var anchorLabel by remember(line.key) { mutableStateOf("") }
    val notes = adventure?.notes.orEmpty()
    UniverseSection("Notes", OutdoorUniverseScenes2027.countFr(notes.size, "note", "notes", "Aucune")) {
        if (notes.isEmpty()) QuietNote("Pas encore de note. Elles restent personnelles et chiffrées sur l'appareil.")
        notes.forEach { note ->
            val anchor = when (note.anchor.kind) {
                NoteAnchorKind.ADVENTURE -> "Note personnelle, sur l'aventure."
                NoteAnchorKind.STAGE -> "Note personnelle, sur l'étape ${note.anchor.label.ifBlank { note.anchor.stageId ?: "" }}."
                NoteAnchorKind.PLACE -> "Note personnelle, sur le lieu ${note.anchor.label}. Ce n'est pas une information cartographique."
            }
            UniverseCard {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(anchor, modifier = Modifier.testTag("ou-note-anchor-${note.id}"), style = MaterialTheme.typography.labelMedium, color = OutdoorTone.lived)
                        Text(note.text, modifier = Modifier.testTag("ou-note-${note.id}"), style = MaterialTheme.typography.bodyLarge)
                    }
                    IconButton({ draft = note.text; editingNote = note.id }, Modifier.size(48.dp).testTag("ou-edit-note-${note.id}").semantics { contentDescription = "Corriger cette note" }) {
                        Icon(SportIcons.Edit, null)
                    }
                    IconButton({ adventure?.let { onSaveAdventure(AdventureBook2027.deleteNote(it, note.id)) {} } },
                        Modifier.size(48.dp).testTag("ou-delete-note-${note.id}").semantics { contentDescription = "Supprimer la note" }) {
                        Icon(SportIcons.Delete, null)
                    }
                }
            }
        }
    }
    UniverseSection("Photos", adventure?.photos?.size?.let { OutdoorUniverseScenes2027.countFr(it, "photo", "photos", "Aucune") }) {
        if (adventure != null && adventure.photos.isNotEmpty()) PhotoGallery(adventure.photos, loadPhoto) { id -> onDeletePhoto(adventure, id) }
        else QuietNote("Pas encore de photo. Une photo choisie est recopiée en privé, sans sa position.")
    }
    UniverseCard(emphasis = true) {
        Text(if (editingNote == null) "Ajouter au carnet" else "Corriger la note", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(draft, { draft = it }, Modifier.fillMaxWidth().heightIn(min = 96.dp).testTag("ou-note-draft"), label = { Text("Note personnelle") })
        if (editingNote == null) {
            Text("Elle porte sur", style = MaterialTheme.typography.labelLarge)
            ChoiceTiles(NoteAnchorKind.entries, anchorKind, { when (it) {
                NoteAnchorKind.ADVENTURE -> "Aventure"
                NoteAnchorKind.STAGE -> "Étape"
                NoteAnchorKind.PLACE -> "Lieu"
            } }, { "ou-anchor-${it.name}" }) { anchorKind = it }
            if (anchorKind != NoteAnchorKind.ADVENTURE) {
                OutlinedTextField(anchorLabel, { anchorLabel = it }, Modifier.fillMaxWidth().testTag("ou-anchor-label"), label = { Text("Nom de l'étape ou du lieu, sans position devinée") }, singleLine = true)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({
                val start = adventure ?: base(false)
                if (start == null) onError("Aucune sortie Outdoor à annoter.")
                else {
                    val editing = editingNote
                    val result = if (editing == null) AdventureBook2027.addNote(start, draft, NoteAnchor(anchorKind, label = anchorLabel), System.currentTimeMillis())
                    else AdventureBook2027.editNote(start, editing, draft, System.currentTimeMillis())
                    when (result) {
                        is AdventureResult.Ok -> onSaveAdventure(result.adventure) { draft = ""; editingNote = null }
                        is AdventureResult.Rejected -> onError(result.messageFr)
                    }
                }
            }, Modifier.heightIn(min = 48.dp).testTag("ou-add-note")) { Text(if (editingNote == null) "Ajouter la note" else "Enregistrer la correction") }
            if (editingNote != null) TextButton({ editingNote = null; draft = "" }, Modifier.heightIn(min = 48.dp)) { Text("Annuler la correction") }
            OutlinedButton({
                val start = adventure ?: base(true)
                if (start == null) onError("Aucune sortie Outdoor pour une photo.") else onPickPhoto(start.id)
            }, Modifier.heightIn(min = 48.dp).testTag("ou-add-photo")) {
                Icon(OutdoorIcons2027.Photo, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Ajouter une photo")
            }
        }
    }
}

@Composable
private fun PlanOfTrace(lines: List<List<GeoPoint>>) {
    val color = OutdoorTone.lived
    val halo = MaterialTheme.colorScheme.surface
    Text("Trace enregistrée", modifier = Modifier.testTag("ou-trace-drawn"), style = MaterialTheme.typography.labelLarge)
    TerrainStage {
        Canvas(Modifier.fillMaxWidth().height(220.dp).testTag("ou-lived-canvas").semantics { contentDescription = "Trace enregistrée, ${lines.sumOf { it.size }} points" }) {
            val points = lines.flatten()
            if (points.size < 2) return@Canvas
            val shifted = lines.map { com.programmesport.experience.outdoor.GeoSpan2027.unwrapped(it) }
            val minLat = points.minOf { it.lat }; val maxLat = points.maxOf { it.lat }
            val minLon = shifted.minOf { it.min() }; val maxLon = shifted.maxOf { it.max() }
            val span = maxOf(maxLat - minLat, maxLon - minLon).coerceAtLeast(0.0001)
            val side = minOf(size.width, size.height) * 0.86f
            val ox = (size.width - side) / 2f
            val oy = (size.height - side) / 2f
            fun px(lat: Double, lon: Double) = Offset((((lon - minLon) / span) * side + ox).toFloat(), (((maxLat - lat) / span) * side + oy).toFloat())
            lines.forEachIndexed { lineIndex, line ->
                val path = Path()
                val lons = shifted[lineIndex]
                line.forEachIndexed { index, point ->
                    val at = px(point.lat, lons[index])
                    if (index == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
                }
                drawPath(path, color, style = Stroke(6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                if (line.isNotEmpty()) {
                    drawCircle(color, 8f, px(line.first().lat, lons.first()))
                    drawCircle(halo, 8f, px(line.last().lat, lons.last())); drawCircle(color, 8f, px(line.last().lat, lons.last()), style = Stroke(3f))
                }
            }
        }
    }
    TraceLegend(listOf("Trace vécue · début plein, fin creuse" to color))
    QuietNote("${lines.sumOf { it.size }} points reçus de la trace. Le parcours prévu ne la remplace pas. Aucune altitude GPS n'est utilisée comme relief.", Modifier.testTag("ou-lived-trace"))
    if (lines.size > 1) QuietNote("${lines.size} tronçons reçus. Ils ne sont pas reliés entre eux.", Modifier.testTag("ou-trace-parts"))
}

/** Les photos du carnet : une grille de miniatures (côté 160), une photo en grand (côté 800), douze par page. */
@Composable
private fun PhotoGallery(
    photos: List<com.programmesport.experience.outdoor.AdventurePhoto>,
    load: (String) -> ByteArray?,
    onDelete: (String) -> Unit,
) {
    var open by remember { mutableStateOf<String?>(null) }
    var page by remember(photos.size) { mutableIntStateOf(0) }
    val pageSize = 12
    val pages = (photos.size + pageSize - 1) / pageSize
    val shownPage = page.coerceIn(0, (pages - 1).coerceAtLeast(0))
    QuietNote("${photos.size} photo(s) du carnet. Miniatures réduites, une photo en grand à la fois.", Modifier.testTag("ou-photo-count"))
    photos.drop(shownPage * pageSize).take(pageSize).chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { photo ->
                var thumb by remember(photo.id) { mutableStateOf<Result<Bitmap?>?>(null) }
                LaunchedEffect(photo.id) {
                    thumb = withContext(Dispatchers.IO) { runCatching { load(photo.id)?.let { OutdoorPhotoIntake.thumbnail(it, 160) } } }
                }
                val label = photo.caption.ifBlank { "Photo du carnet" }
                Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(onClickLabel = "Voir en grand") { open = photo.id }.semantics { contentDescription = label }.testTag("ou-photo-thumb-${photo.id}"),
                    contentAlignment = Alignment.Center) {
                    val image = thumb?.getOrNull()
                    when {
                        image != null -> Image(image.asImageBitmap(), null, Modifier.aspectRatio(1f), contentScale = ContentScale.Crop)
                        thumb == null -> Icon(OutdoorIcons2027.Photo, null, tint = MaterialTheme.colorScheme.outline)
                        else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(OutdoorIcons2027.Photo, null, tint = MaterialTheme.colorScheme.outline)
                            Text("Illisible", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    if (pages > 1) ActionPair(start = {
        OutlinedButton({ page = (shownPage - 1).coerceAtLeast(0) }, Modifier.heightIn(min = 48.dp).testTag("ou-photo-prev"), enabled = shownPage > 0) { Text("Photos précédentes") }
    }, end = {
        OutlinedButton({ page = (shownPage + 1).coerceAtMost(pages - 1) }, Modifier.heightIn(min = 48.dp).testTag("ou-photo-next"), enabled = shownPage < pages - 1) { Text("Photos suivantes") }
    })
    val shown = open
    if (shown != null) {
        var large by remember(shown) { mutableStateOf<Bitmap?>(null) }
        var confirm by remember(shown) { mutableStateOf(false) }
        LaunchedEffect(shown) {
            large = withContext(Dispatchers.IO) { load(shown)?.let { OutdoorPhotoIntake.thumbnail(it, 800) } }
        }
        Dialog(onDismissRequest = { open = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(28.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    large?.let { Image(it.asImageBitmap(), "Photo en grand", Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).testTag("ou-photo-full"), contentScale = ContentScale.Fit) }
                        ?: Text("Cette photo n'a pas pu être affichée.")
                    if (confirm) Text("La photo est retirée du carnet et de l'appareil. La trace et l'activité restent.", style = MaterialTheme.typography.bodyMedium)
                    ActionPair(start = {
                        if (!confirm) TextButton({ confirm = true }, Modifier.heightIn(min = 48.dp).testTag("ou-delete-photo-$shown")) { Text("Supprimer la photo") }
                        else Button({ onDelete(shown); open = null }, Modifier.heightIn(min = 48.dp).testTag("ou-delete-photo-confirm"),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Confirmer la suppression") }
                    }, end = {
                        FilledTonalButton({ open = null }, Modifier.heightIn(min = 48.dp).testTag("ou-photo-close")) { Text("Fermer") }
                    })
                }
            }
        }
    }
}
