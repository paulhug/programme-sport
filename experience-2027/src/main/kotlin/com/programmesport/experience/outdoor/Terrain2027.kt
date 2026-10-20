package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RunningRoute
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * N6. Relief construit seulement avec des altitudes déjà portées par un parcours ou par une courbe
 * de niveau reçue. Aucune maille vide n'est comblée, aucune altitude GPS n'est lue ici.
 */
enum class AltitudeOrigin { IGN_RGE_ALTI, GPX, ROUTE, CONTOUR }

data class SourcedContour(
    val id: String,
    val altitudeM: Double,
    val vertices: List<GeoPoint>,
    val sourceFr: String,
) {
    override fun toString() = "SourcedContour(id=$id, vertices=${vertices.size})"
}

data class TerrainInput(val id: String, val label: String, val route: RunningRoute?)

enum class TerrainFeatureKind { CLIMB, DESCENT, COL, VALLEY }

data class TerrainFeature(
    val id: String,
    val partId: String,
    val kind: TerrainFeatureKind,
    val fromM: Double,
    val toM: Double,
    val labelFr: String,
)

data class PortionDifficulty(val partId: String, val textFr: String, val sourceFr: String)

data class TerrainVertex(
    val index: Int,
    val partId: String,
    val group: Int,
    val distanceM: Double?,
    val xM: Double,
    val yM: Double,
    val zM: Double,
    val lat: Double,
    val lon: Double,
) {
    override fun toString() = "TerrainVertex(index=$index, part=$partId)"
}

data class TerrainTriangle(val a: Int, val b: Int, val c: Int)

data class TerrainPartModel(
    val id: String,
    val label: String,
    val sourceFr: String,
    val trace: List<List<Int>>,
    val gapCount: Int,
)

data class TerrainModel(
    val parts: List<TerrainPartModel>,
    val vertices: List<TerrainVertex>,
    val triangles: List<TerrainTriangle>,
    val surface: Boolean,
    val explanationFr: String,
    val features: List<TerrainFeature>,
    val difficulties: List<PortionDifficulty>,
    val limited: Boolean,
) {
    override fun toString() = "TerrainModel(vertices=${vertices.size}, triangles=${triangles.size}, surface=$surface)"
}

data class PlanLine(val x: List<Double>, val y: List<Double>, val distanceM: List<Double>)

data class PlanPart(val id: String, val label: String, val lines: List<PlanLine>)

data class TerrainPlan(val parts: List<PlanPart>, val explanationFr: String)

data class TerrainCamera(
    val yawDeg: Double = 32.0,
    val pitchDeg: Double = 58.0,
    val zoom: Double = 1.0,
    val panX: Double = 0.0,
    val panY: Double = 0.0,
) {
    fun rotate(delta: Double) = copy(yawDeg = yawDeg + delta)
    fun tilt(delta: Double) = copy(pitchDeg = (pitchDeg + delta).coerceIn(8.0, 89.0))
    fun zoomBy(factor: Double) = copy(zoom = (zoom * factor).coerceIn(0.35, 8.0))
    fun pan(dx: Double, dy: Double) = copy(panX = (panX + dx).coerceIn(-1.5, 1.5), panY = (panY + dy).coerceIn(-1.5, 1.5))
    fun reset() = TerrainCamera()
}

data class ProjectedPoint(val vertex: Int, val x: Double, val y: Double)

object Terrain2027 {
    const val MAX_VERTICES = 4_000
    const val MAX_TRIANGLES = 2_000
    private const val CELL_MIN_M = 25.0
    private const val CELL_MAX_M = 80.0
    private const val SURFACE_THICKNESS_M = 40.0
    private val buildCalls = java.util.concurrent.atomic.AtomicInteger()
    private val projectionCalls = java.util.concurrent.atomic.AtomicInteger()

    /** Compteurs d'appels pour borner maille et projection. Ils ne changent pas le relief. */
    fun buildCount(): Int = buildCalls.get()
    fun projectionCount(): Int = projectionCalls.get()
    fun resetCallCounts() {
        buildCalls.set(0)
        projectionCalls.set(0)
    }

    fun build(
        inputs: List<TerrainInput>,
        contours: List<SourcedContour> = emptyList(),
        sourced: List<SourcedAltitude> = emptyList(),
        sourcedHoles: Int = 0,
    ): TerrainModel {
        buildCalls.incrementAndGet()
        val kept = ArrayList<Sample>()
        val partModels = ArrayList<TerrainPartModel>()
        val features = ArrayList<TerrainFeature>()
        val difficulties = ArrayList<PortionDifficulty>()
        val notes = ArrayList<String>()
        inputs.forEach { input ->
            val route = input.route
            if (route == null) {
                partModels += TerrainPartModel(input.id, input.label, "Parcours introuvable.", emptyList(), 0)
                notes += "${input.label} : parcours introuvable, rien n'est reconstruit."
                return@forEach
            }
            val profile = OutdoorScenes.profile(route)
            val origin = originOf(route)
            difficulties += difficultiesOf(input.id, route)
            if (profile == null) {
                partModels += TerrainPartModel(input.id, input.label, origin.second, emptyList(), 0)
                notes += "${input.label} : aucune altitude sourcée. Le relief 3D n'est pas construit."
                return@forEach
            }
            features += featuresOf(input.id, profile)
            val trace = ArrayList<List<Int>>()
            profile.runs.forEachIndexed { runIndex, run ->
                val samples = decimate(run.samples, MAX_VERTICES / max(1, inputs.size))
                val group = runIndex + 1
                val indexes = ArrayList<Int>()
                samples.forEach { sample ->
                    indexes += kept.size
                    kept += Sample(input.id, group, sample.distanceM, sample.point.lat, sample.point.lon, sample.elevationM)
                }
                if (indexes.isNotEmpty()) trace += indexes
            }
            partModels += TerrainPartModel(input.id, input.label, origin.second, trace, profile.gaps.size)
        }
        val contourNote = absorbContours(kept, contours)
        if (contourNote != null) notes += contourNote
        val sourcedNote = absorbSourced(kept, sourced, sourcedHoles)
        if (sourcedNote != null) notes += sourcedNote
        if (kept.size > MAX_VERTICES) {
            notes += "Fenêtre limitée à $MAX_VERTICES altitudes sourcées pour rester dans la mémoire prévue."
        }
        val used = bounded(kept)
        val origin = used.firstOrNull()
        val vertices = used.mapIndexed { index, sample ->
            val (x, y) = if (origin == null) 0.0 to 0.0 else project(sample.lat, sample.lon, origin.lat, origin.lon)
            TerrainVertex(index, sample.partId, sample.group, sample.distanceM, x, y, sample.z, sample.lat, sample.lon)
        }
        val remapped = remap(partModels, vertices.size)
        val (triangles, surface, holes) = mesh(vertices)
        val drawn = if (triangles.size > MAX_TRIANGLES) triangles.take(MAX_TRIANGLES) else triangles
        val limited = kept.size > MAX_VERTICES || triangles.size > MAX_TRIANGLES
        if (triangles.size > MAX_TRIANGLES) notes += "Affichage limité à $MAX_TRIANGLES faces. Le surplus sourcé n'est pas dessiné."
        if (vertices.isEmpty()) notes += "Zone sans relief exploitable : la vue 2D reste utilisable."
        else if (!surface) notes += "Les altitudes couvrent le tracé ou des lignes trop étroites pour un modèle de zone. Aucune maille vide n'est remplie. Le tracé peut être vu en relief là où une altitude existe."
        else notes += "Maille construite seulement entre altitudes sourcées voisines. $holes mailles intérieures restent vides. Aucune altitude nouvelle n'est calculée."
        notes += "Les altitudes d'un enregistrement GPS ne sont pas utilisées comme relief."
        return TerrainModel(remapped, vertices, drawn, surface, notes.distinct().joinToString(" "), features, difficulties, limited)
    }

    fun plan(inputs: List<TerrainInput>): TerrainPlan {
        val all = inputs.mapNotNull { input -> input.route?.let { input to it } }
        val first = all.firstOrNull()?.second?.points?.firstOrNull()
        if (first == null) return TerrainPlan(emptyList(), "Aucun tracé à montrer en plan.")
        val parts = all.map { (input, route) ->
            val lines = RouteMath.segments(route).mapNotNull { segment ->
                val kept = decimatePoints(segment, 1_500)
                if (kept.size < 2) null
                else {
                    var distance = 0.0
                    val x = ArrayList<Double>()
                    val y = ArrayList<Double>()
                    val along = ArrayList<Double>()
                    kept.forEachIndexed { index, point ->
                        if (index > 0) distance += RouteMath.distance(kept[index - 1], point)
                        val local = project(point.lat, point.lon, first.lat, first.lon)
                        x += local.first
                        y += local.second
                        along += distance
                    }
                    PlanLine(x, y, along)
                }
            }
            PlanPart(input.id, input.label, lines)
        }
        return TerrainPlan(parts, "Vue 2D des points reçus, sous-échantillonnés sans créer de point. Les coupures de tracé restent ouvertes.")
    }

    fun nearest(model: TerrainModel, partId: String, distanceM: Double): Int? =
        model.vertices.filter { it.partId == partId && it.distanceM != null }.minByOrNull { abs(it.distanceM!! - distanceM) }?.index

    fun project(model: TerrainModel, camera: TerrainCamera): List<ProjectedPoint> {
        projectionCalls.incrementAndGet()
        if (model.vertices.isEmpty()) return emptyList()
        val yaw = Math.toRadians(camera.yawDeg)
        val pitch = Math.toRadians(camera.pitchDeg)
        val cx = model.vertices.sumOf { it.xM } / model.vertices.size
        val cy = model.vertices.sumOf { it.yM } / model.vertices.size
        val cz = model.vertices.sumOf { it.zM } / model.vertices.size
        val span = model.vertices.maxOf { max(abs(it.xM - cx), abs(it.yM - cy)) }.coerceAtLeast(1.0)
        return model.vertices.map { vertex ->
            val x0 = (vertex.xM - cx) / span
            val y0 = (vertex.yM - cy) / span
            val z0 = (vertex.zM - cz) / span.coerceAtLeast(30.0)
            val xz = x0 * cos(yaw) - y0 * sin(yaw)
            val yz = x0 * sin(yaw) + y0 * cos(yaw)
            val y2 = yz * cos(pitch) - z0 * sin(pitch)
            val z2 = yz * sin(pitch) + z0 * cos(pitch)
            val depth = (2.6 - z2).coerceAtLeast(0.35)
            ProjectedPoint(vertex.index, xz / depth * camera.zoom + camera.panX, -y2 / depth * camera.zoom + camera.panY)
        }
    }

    internal fun decimate(samples: List<ProfileSample>, max: Int): List<ProfileSample> {
        if (samples.size <= max || max < 2) return samples
        val must = linkedSetOf(0, samples.lastIndex)
        for (i in 1 until samples.lastIndex) {
            val z = samples[i].elevationM
            val prev = samples[i - 1].elevationM
            val next = samples[i + 1].elevationM
            val extremum = (z >= prev && z >= next) || (z <= prev && z <= next)
            if (extremum && abs(z - prev) >= 5 && abs(z - next) >= 5) must += i
        }
        val chosen = if (must.size <= max) must.toMutableSet() else {
            val ranked = must.filter { it != 0 && it != samples.lastIndex }.sortedByDescending { index ->
                val z = samples[index].elevationM
                abs(z - samples[index - 1].elevationM) + abs(z - samples[index + 1].elevationM)
            }
            (listOf(0, samples.lastIndex) + ranked.take(max - 2)).toMutableSet()
        }
        var step = 1
        while (samples.size / step > max) step++
        var index = 0
        while (index < samples.size && chosen.size < max) {
            chosen += index
            index += step
        }
        return chosen.sorted().map { samples[it] }
    }

    private fun absorbContours(kept: MutableList<Sample>, contours: List<SourcedContour>): String? {
        val usable = contours.filter { it.altitudeM.isFinite() && it.altitudeM in -500.0..9000.0 && it.vertices.size > 1 }
        if (contours.isNotEmpty() && usable.isEmpty()) return "Courbes reçues sans altitude exploitable : elles ne fabriquent pas de relief."
        if (usable.isEmpty()) return null
        usable.forEach { contour ->
            val points = decimatePoints(contour.vertices, 400)
            points.forEach { point ->
                if (!point.valid()) return@forEach
                kept += Sample(contour.id, -1, null, point.lat, point.lon, contour.altitudeM)
            }
        }
        return "Courbes de niveau déjà présentes : altitude de chaque courbe, sans interpolation entre elles quand une maille est vide. ${usable.first().sourceFr}"
    }

    private fun absorbSourced(kept: MutableList<Sample>, sourced: List<SourcedAltitude>, holes: Int): String? {
        val usable = sourced.filter { it.zM.isFinite() && it.zM in -500.0..9000.0 && GeoPoint(it.lat, it.lon).valid() }
        if (sourced.isEmpty() && holes <= 0) return null
        usable.forEach { sample ->
            kept += Sample("grille", -1, null, sample.lat, sample.lon, sample.zM)
        }
        val holeText = if (holes > 0) "$holes altitudes manquantes restent des zones inconnues, sans interpolation." else "Aucun trou signalé dans cette grille."
        val names = usable.map { it.sourceFr }.distinct()
        val attribution = if (names.size <= 1) names.firstOrNull().orEmpty() else "Sources distinctes par point, non mélangées."
        return "Grille d'altitudes sourcées : ${usable.size} points retenus. $holeText $attribution"
    }

    private fun bounded(kept: List<Sample>): List<Sample> {
        if (kept.size <= MAX_VERTICES) return kept
        val grid = kept.filter { it.partId == "grille" }
        val other = kept.filter { it.partId != "grille" }
        val keptGrid = if (grid.size > MAX_VERTICES) grid.take(MAX_VERTICES) else grid
        val room = (MAX_VERTICES - keptGrid.size).coerceAtLeast(0)
        return other.take(room) + keptGrid
    }

    private fun mesh(vertices: List<TerrainVertex>): Triple<List<TerrainTriangle>, Boolean, Int> {
        if (vertices.size < 4) return Triple(emptyList(), false, 0)
        val corridor = vertices.filter { it.partId == "grille" }
        val spacing = if (corridor.size >= 4) gridSpacing(corridor) else medianSpacing(vertices.filter { it.group > 0 }.ifEmpty { vertices })
        if (spacing > 200) return Triple(emptyList(), false, 0)
        val cell = spacing.coerceIn(CELL_MIN_M, CELL_MAX_M)
        val buckets = linkedMapOf<Pair<Int, Int>, TerrainVertex>()
        vertices.forEach { vertex ->
            val key = kotlin.math.floor(vertex.xM / cell).toInt() to kotlin.math.floor(vertex.yM / cell).toInt()
            if (key !in buckets) buckets[key] = vertex
        }
        val quads = ArrayList<TerrainTriangle>()
        buckets.keys.forEach { (i, j) ->
            val a = buckets[i to j] ?: return@forEach
            val b = buckets[i + 1 to j] ?: return@forEach
            val c = buckets[i to j + 1] ?: return@forEach
            val d = buckets[i + 1 to j + 1] ?: return@forEach
            if (link(a, b, cell) && link(a, c, cell) && link(b, d, cell) && link(c, d, cell) && allowed(a, b, c) && allowed(b, c, d)) {
                if (area(a, b, c) > 1.0) quads += TerrainTriangle(a.index, b.index, c.index)
                if (area(b, d, c) > 1.0) quads += TerrainTriangle(b.index, d.index, c.index)
            }
        }
        val thickness = thickness(buckets.values.toList())
        val minX = buckets.keys.minOf { it.first }
        val maxX = buckets.keys.maxOf { it.first }
        val minY = buckets.keys.minOf { it.second }
        val maxY = buckets.keys.maxOf { it.second }
        var holes = 0
        if (maxX > minX && maxY > minY && (maxX - minX) * (maxY - minY) < 20_000) {
            for (x in minX..maxX) for (y in minY..maxY) if (x to y !in buckets) holes++
        }
        val surface = quads.size >= 4 && thickness >= SURFACE_THICKNESS_M
        return Triple(if (surface) quads else emptyList(), surface, holes)
    }

    private fun allowed(a: TerrainVertex, b: TerrainVertex, c: TerrainVertex): Boolean {
        val groups = listOf(a, b, c).map { it.group }.filter { it > 0 }.distinct()
        return groups.size <= 1
    }

    private fun link(a: TerrainVertex, b: TerrainVertex, cell: Double): Boolean {
        val dx = a.xM - b.xM
        val dy = a.yM - b.yM
        return dx * dx + dy * dy <= cell * cell * 9
    }

    private fun area(a: TerrainVertex, b: TerrainVertex, c: TerrainVertex): Double {
        val abx = b.xM - a.xM
        val aby = b.yM - a.yM
        val acx = c.xM - a.xM
        val acy = c.yM - a.yM
        return abs(abx * acy - aby * acx) / 2
    }

    private fun thickness(points: List<TerrainVertex>): Double {
        if (points.size < 3) return 0.0
        val sample = if (points.size > 240) points.filterIndexed { index, _ -> index % (points.size / 240) == 0 } else points
        var farA = sample.first()
        var farB = sample.last()
        var best = 0.0
        sample.forEach { a ->
            sample.forEach { b ->
                val dx = a.xM - b.xM
                val dy = a.yM - b.yM
                val d = dx * dx + dy * dy
                if (d > best) {
                    best = d
                    farA = a
                    farB = b
                }
            }
        }
        val dx = farB.xM - farA.xM
        val dy = farB.yM - farA.yM
        val len = kotlin.math.sqrt(best).coerceAtLeast(1.0)
        val crosses = points.map { point ->
            abs((point.xM - farA.xM) * dy - (point.yM - farA.yM) * dx) / len
        }.sorted()
        return crosses[(crosses.size * 9) / 10]
    }

    private fun gridSpacing(points: List<TerrainVertex>): Double {
        val sample = if (points.size > 180) points.filterIndexed { index, _ -> index % (points.size / 180 + 1) == 0 } else points
        val nearest = sample.map { point ->
            sample.minOf { other ->
                if (other.index == point.index) Double.POSITIVE_INFINITY
                else {
                    val dx = point.xM - other.xM
                    val dy = point.yM - other.yM
                    kotlin.math.sqrt(dx * dx + dy * dy)
                }
            }
        }.filter { it.isFinite() && it > 1.0 }.sorted()
        if (nearest.isEmpty()) return 40.0
        return nearest[nearest.size / 2]
    }

    private fun medianSpacing(vertices: List<TerrainVertex>): Double {
        val byGroup = vertices.filter { it.distanceM != null }.groupBy { it.partId to it.group }
        val gaps = byGroup.values.flatMap { run ->
            run.sortedBy { it.distanceM }.zipWithNext { a, b ->
                val dx = a.xM - b.xM
                val dy = a.yM - b.yM
                kotlin.math.sqrt(dx * dx + dy * dy)
            }
        }.filter { it > 1 }.sorted()
        if (gaps.isEmpty()) return 40.0
        return gaps[gaps.size / 2]
    }

    private fun featuresOf(partId: String, profile: RouteProfileScene): List<TerrainFeature> {
        val relief = OutdoorRelief.scene(profile)
        val listed = ArrayList<TerrainFeature>()
        relief.climbs.forEach { climb ->
            listed += TerrainFeature("climb-$partId-${climb.fromM.roundToInt()}", partId, TerrainFeatureKind.CLIMB, climb.fromM, climb.toM, "Montée ${climb.labelFr}")
        }
        relief.descents.forEach { descent ->
            listed += TerrainFeature("descent-$partId-${descent.fromM.roundToInt()}", partId, TerrainFeatureKind.DESCENT, descent.fromM, descent.toM, "Descente ${descent.labelFr}")
        }
        profile.runs.forEach { run -> listed += basins(partId, run.samples) }
        return listed
    }

    private fun basins(partId: String, samples: List<ProfileSample>): List<TerrainFeature> {
        if (samples.size < 5) return emptyList()
        val out = ArrayList<TerrainFeature>()
        for (i in 1 until samples.lastIndex) {
            val z = samples[i].elevationM
            if (z > samples[i - 1].elevationM || z > samples[i + 1].elevationM) continue
            val left = shoulder(samples, i, -1)
            val right = shoulder(samples, i, 1)
            if (left < 20 || right < 20) continue
            var from = i
            var to = i
            while (from > 0 && samples[from - 1].elevationM <= z + 12) from--
            while (to < samples.lastIndex && samples[to + 1].elevationM <= z + 12) to++
            val length = samples[to].distanceM - samples[from].distanceM
            if (length >= 300 && left >= 30 && right >= 30) {
                out += TerrainFeature(
                    "valley-$partId-${samples[i].distanceM.roundToInt()}",
                    partId,
                    TerrainFeatureKind.VALLEY,
                    samples[from].distanceM,
                    samples[to].distanceM,
                    "Vallée lue sur le profil reçu, autour de ${samples[i].distanceM.roundToInt()} m, bas à ${z.roundToInt()} m.",
                )
            } else if (length < 300) {
                out += TerrainFeature(
                    "col-$partId-${samples[i].distanceM.roundToInt()}",
                    partId,
                    TerrainFeatureKind.COL,
                    samples[i].distanceM,
                    samples[i].distanceM,
                    "Col ou point bas entre deux reliefs reçus, à ${samples[i].distanceM.roundToInt()} m, ${z.roundToInt()} m.",
                )
            }
        }
        return out.distinctBy { it.id }
    }

    private fun shoulder(samples: List<ProfileSample>, from: Int, step: Int): Double {
        val base = samples[from].elevationM
        var peak = base
        var k = from
        while (k + step in samples.indices) {
            k += step
            if (samples[k].elevationM > peak) peak = samples[k].elevationM
            else if (peak - samples[k].elevationM >= 12 && peak - base >= 20) break
        }
        return peak - base
    }

    private fun difficultiesOf(partId: String, route: RunningRoute): List<PortionDifficulty> {
        val lines = route.terrain.mapNotNull { item ->
            val bits = listOfNotNull(
                item.nature.takeIf { it.isNotBlank() },
                item.surface?.let { "surface $it" },
                item.access?.let { "accès indiqué : $it" },
                item.hikingGrade?.let { "cotation $it" },
                item.ford?.let { "gué $it" },
                item.barrier?.let { "obstacle $it" },
            )
            if (bits.isEmpty()) null else PortionDifficulty(partId, bits.joinToString(", ") + ", ${item.distanceM.roundToInt()} m.", "Attributs reçus avec le parcours")
        }
        return lines.ifEmpty {
            listOf(PortionDifficulty(partId, "Aucune difficulté chiffrée reçue pour cette portion.", "Parcours"))
        }
    }

    private fun originOf(route: RunningRoute): Pair<AltitudeOrigin, String> {
        val ign = route.notes.any { it.contains("relief IGN") }
        return when {
            ign -> AltitudeOrigin.IGN_RGE_ALTI to "IGN RGE ALTI, échantillons le long du parcours, pas une grille de zone."
            route.imported -> AltitudeOrigin.GPX to "Altitudes écrites dans le fichier GPX, là où elles existent."
            route.elevationProfile.isNotEmpty() || route.elevationSegments.any { it.isNotEmpty() } ->
                AltitudeOrigin.ROUTE to "Altitudes portées par le parcours reçu."
            else -> AltitudeOrigin.ROUTE to "Pas d'altitude sourcée sur ce parcours."
        }
    }

    private fun remap(parts: List<TerrainPartModel>, count: Int): List<TerrainPartModel> =
        parts.map { part ->
            part.copy(trace = part.trace.map { line -> line.filter { it < count } }.filter { it.size > 1 })
        }

    private fun decimatePoints(points: List<GeoPoint>, max: Int): List<GeoPoint> {
        if (points.size <= max) return points
        val step = (points.size / max).coerceAtLeast(1)
        val kept = points.filterIndexed { index, _ -> index % step == 0 || index == points.lastIndex }
        return if (kept.size <= max) kept else kept.take(max - 1) + points.last()
    }

    private fun project(lat: Double, lon: Double, originLat: Double, originLon: Double): Pair<Double, Double> {
        val x = Math.toRadians(lon - originLon) * cos(Math.toRadians(originLat)) * RouteMath.EARTH_M
        val y = Math.toRadians(lat - originLat) * RouteMath.EARTH_M
        return x to y
    }

    private data class Sample(
        val partId: String,
        val group: Int,
        val distanceM: Double?,
        val lat: Double,
        val lon: Double,
        val z: Double,
    )
}
