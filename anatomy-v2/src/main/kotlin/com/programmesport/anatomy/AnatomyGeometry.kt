package com.programmesport.anatomy

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Géométrie vectorielle neutre de la figure anatomique.
 *
 * Les chemins sont stockés au format « d » de SVG (sous-ensemble M/L/H/V/C/S/Q/T/Z, absolu et
 * relatif) dans un repère commun (`viewBox`). Rien ici ne dépend d'Android ni de Compose : un
 * moteur de rendu parcourt un chemin via [PathSink] (quatre méthodes), ce qui suffit à remplir un
 * `androidx.compose.ui.graphics.Path`, un `android.graphics.Path` ou à écrire du SVG.
 */
interface PathSink {
    fun moveTo(x: Float, y: Float)
    fun lineTo(x: Float, y: Float)
    fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float)
    fun close()
}

/** Commandes absolues, normalisées (H/V/S/Q/T converties en L et C). */
sealed interface PathCommand {
    data class MoveTo(val x: Float, val y: Float) : PathCommand
    data class LineTo(val x: Float, val y: Float) : PathCommand
    data class CubicTo(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val x: Float, val y: Float) : PathCommand
    data object Close : PathCommand
}

data class Point(val x: Float, val y: Float)

data class Bounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
    val center get() = Point((left + right) / 2, (top + bottom) / 2)
    fun contains(p: Point, margin: Float = 0f) = p.x >= left - margin && p.x <= right + margin && p.y >= top - margin && p.y <= bottom + margin
}

class VectorPath private constructor(val commands: List<PathCommand>) {
    /** Contours aplatis (une liste de points par sous-chemin), pour le toucher et les mesures. */
    val polygons: List<List<Point>> by lazy { flatten(commands) }
    val bounds: Bounds by lazy {
        val pts = polygons.flatten()
        require(pts.isNotEmpty()) { "Chemin vide" }
        Bounds(pts.minOf { it.x }, pts.minOf { it.y }, pts.maxOf { it.x }, pts.maxOf { it.y })
    }

    /** Aire (somme des sous-chemins, en valeur absolue). */
    val area: Float by lazy { polygons.sumOf { abs(signedArea(it)).toDouble() }.toFloat() }

    /** Centre de masse du plus grand sous-chemin : point d'ancrage d'un repère ou d'un libellé. */
    val centroid: Point by lazy {
        val poly = polygons.maxBy { abs(signedArea(it)) }
        val a = signedArea(poly)
        if (abs(a) < 1e-3f) return@lazy bounds.center
        var cx = 0.0
        var cy = 0.0
        for (i in poly.indices) {
            val p = poly[i]
            val q = poly[(i + 1) % poly.size]
            val cross = (p.x * q.y - q.x * p.y).toDouble()
            cx += (p.x + q.x) * cross
            cy += (p.y + q.y) * cross
        }
        Point((cx / (6 * a)).toFloat(), (cy / (6 * a)).toFloat())
    }

    fun replay(sink: PathSink) {
        commands.forEach {
            when (it) {
                is PathCommand.MoveTo -> sink.moveTo(it.x, it.y)
                is PathCommand.LineTo -> sink.lineTo(it.x, it.y)
                is PathCommand.CubicTo -> sink.cubicTo(it.x1, it.y1, it.x2, it.y2, it.x, it.y)
                PathCommand.Close -> sink.close()
            }
        }
    }

    /** Règle pair-impair : un point dans un trou n'est pas dedans. */
    fun contains(p: Point): Boolean {
        if (!bounds.contains(p)) return false
        var inside = false
        for (poly in polygons) {
            var j = poly.size - 1
            for (i in poly.indices) {
                val a = poly[i]
                val b = poly[j]
                if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x) inside = !inside
                j = i
            }
        }
        return inside
    }

    /** Distance du point au contour (0 si dedans). */
    fun distanceTo(p: Point): Float {
        if (contains(p)) return 0f
        var best = Float.MAX_VALUE
        for (poly in polygons) for (i in poly.indices) best = min(best, segmentDistance(p, poly[i], poly[(i + 1) % poly.size]))
        return best
    }

    companion object {
        private const val CURVE_STEPS = 10

        fun parse(d: String): VectorPath = VectorPath(SvgPathParser(d).parse())

        fun of(commands: List<PathCommand>) = VectorPath(commands)

        private fun flatten(commands: List<PathCommand>): List<List<Point>> {
            val result = mutableListOf<List<Point>>()
            var current = mutableListOf<Point>()
            var last = Point(0f, 0f)
            for (c in commands) when (c) {
                is PathCommand.MoveTo -> {
                    if (current.size > 2) result += current
                    current = mutableListOf(Point(c.x, c.y)); last = Point(c.x, c.y)
                }
                is PathCommand.LineTo -> { last = Point(c.x, c.y); current += last }
                is PathCommand.CubicTo -> {
                    for (k in 1..CURVE_STEPS) {
                        val t = k.toFloat() / CURVE_STEPS
                        val u = 1 - t
                        current += Point(
                            u * u * u * last.x + 3 * u * u * t * c.x1 + 3 * u * t * t * c.x2 + t * t * t * c.x,
                            u * u * u * last.y + 3 * u * u * t * c.y1 + 3 * u * t * t * c.y2 + t * t * t * c.y,
                        )
                    }
                    last = Point(c.x, c.y)
                }
                PathCommand.Close -> {
                    if (current.size > 2) result += current
                    last = current.firstOrNull() ?: last
                    current = mutableListOf()
                }
            }
            if (current.size > 2) result += current
            return result
        }

        internal fun signedArea(poly: List<Point>): Float {
            var s = 0.0
            for (i in poly.indices) {
                val p = poly[i]
                val q = poly[(i + 1) % poly.size]
                s += (p.x * q.y - q.x * p.y).toDouble()
            }
            return (s / 2).toFloat()
        }

        private fun segmentDistance(p: Point, a: Point, b: Point): Float {
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len2 = dx * dx + dy * dy
            val t = if (len2 == 0f) 0f else (((p.x - a.x) * dx + (p.y - a.y) * dy) / len2).coerceIn(0f, 1f)
            return hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy))
        }
    }
}

/** Lecteur strict du sous-ensemble SVG utile. Une commande inconnue (arc A, etc.) est refusée. */
internal class SvgPathParser(private val d: String) {
    private var i = 0

    fun parse(): List<PathCommand> {
        val out = mutableListOf<PathCommand>()
        var cx = 0f; var cy = 0f; var sx = 0f; var sy = 0f
        var lastC2: Point? = null; var lastQ: Point? = null
        var cmd = ' '
        while (true) {
            skip()
            if (i >= d.length) break
            if (d[i].isLetter()) cmd = d[i++] else require(cmd != ' ') { "Chemin SVG : nombre sans commande" }
            val rel = cmd.isLowerCase()
            fun nx() = num() + if (rel) cx else 0f
            fun ny() = num() + if (rel) cy else 0f
            when (cmd.uppercaseChar()) {
                'M' -> {
                    cx = nx(); cy = ny(); sx = cx; sy = cy
                    out += PathCommand.MoveTo(cx, cy)
                    cmd = if (rel) 'l' else 'L'; lastC2 = null; lastQ = null
                }
                'L' -> { cx = nx(); cy = ny(); out += PathCommand.LineTo(cx, cy); lastC2 = null; lastQ = null }
                'H' -> { cx = num() + if (rel) cx else 0f; out += PathCommand.LineTo(cx, cy); lastC2 = null; lastQ = null }
                'V' -> { cy = num() + if (rel) cy else 0f; out += PathCommand.LineTo(cx, cy); lastC2 = null; lastQ = null }
                'C' -> {
                    val x1 = nx(); val y1 = ny(); val x2 = nx(); val y2 = ny(); val x = nx(); val y = ny()
                    out += PathCommand.CubicTo(x1, y1, x2, y2, x, y); lastC2 = Point(x2, y2); lastQ = null; cx = x; cy = y
                }
                'S' -> {
                    val r = lastC2?.let { Point(2 * cx - it.x, 2 * cy - it.y) } ?: Point(cx, cy)
                    val x2 = nx(); val y2 = ny(); val x = nx(); val y = ny()
                    out += PathCommand.CubicTo(r.x, r.y, x2, y2, x, y); lastC2 = Point(x2, y2); lastQ = null; cx = x; cy = y
                }
                'Q' -> {
                    val qx = nx(); val qy = ny(); val x = nx(); val y = ny()
                    out += quad(cx, cy, qx, qy, x, y); lastQ = Point(qx, qy); lastC2 = null; cx = x; cy = y
                }
                'T' -> {
                    val q = lastQ?.let { Point(2 * cx - it.x, 2 * cy - it.y) } ?: Point(cx, cy)
                    val x = nx(); val y = ny()
                    out += quad(cx, cy, q.x, q.y, x, y); lastQ = q; lastC2 = null; cx = x; cy = y
                }
                'Z' -> { out += PathCommand.Close; cx = sx; cy = sy; lastC2 = null; lastQ = null }
                else -> throw IllegalArgumentException("Commande SVG non prise en charge : $cmd")
            }
        }
        require(out.firstOrNull() is PathCommand.MoveTo) { "Un chemin commence par M" }
        return out
    }

    private fun quad(x0: Float, y0: Float, qx: Float, qy: Float, x: Float, y: Float) =
        PathCommand.CubicTo(x0 + 2f / 3 * (qx - x0), y0 + 2f / 3 * (qy - y0), x + 2f / 3 * (qx - x), y + 2f / 3 * (qy - y), x, y)

    private fun skip() {
        while (i < d.length && (d[i].isWhitespace() || d[i] == ',')) i++
    }

    private fun num(): Float {
        skip()
        val start = i
        if (i < d.length && (d[i] == '-' || d[i] == '+')) i++
        // Grammaire SVG : un nombre n'a qu'un point décimal ; « .3.2 » se lit 0.3 puis 0.2.
        var dot = false
        while (i < d.length && (d[i].isDigit() || (d[i] == '.' && !dot))) { if (d[i] == '.') dot = true; i++ }
        if (i < d.length && (d[i] == 'e' || d[i] == 'E')) {
            i++
            if (i < d.length && (d[i] == '-' || d[i] == '+')) i++
            while (i < d.length && d[i].isDigit()) i++
        }
        require(i > start) { "Chemin SVG : nombre attendu à la position $start" }
        return d.substring(start, i).toFloat()
    }
}

/** Une forme dessinée : une structure, un côté, une couche de dessin. */
data class AnatomyShape(
    val id: String,
    val view: BodyView,
    val site: BodySite,
    /** 0 zones, 1 muscles, 2 muscles superposés, 3 tendons et repères fins. Dessin et toucher : couche haute d'abord. */
    val layer: Int,
    val path: VectorPath,
)

data class BodyFigure(
    val view: BodyView,
    val viewBox: Bounds,
    val silhouette: VectorPath,
    /** Règle de remplissage de la silhouette (« evenodd » : un éventuel trou entre deux membres reste vide). */
    val silhouetteFillRule: String,
    /** Dans l'ordre de dessin (couche, puis grandes formes d'abord). */
    val shapes: List<AnatomyShape>,
    /** Lignes décoratives non interactives (clavicules, ligne blanche, rotule…). */
    val details: List<VectorPath>,
) {
    fun shapesOf(structure: StructureId): List<AnatomyShape> = shapes.filter { it.site.structure == structure }
}

class AnatomyGeometry(val version: String, val provenance: String, val figures: Map<BodyView, BodyFigure>) {
    operator fun get(view: BodyView): BodyFigure = figures.getValue(view)

    @Serializable
    private data class Wire(val schema: Int, val version: String, val provenance: String, val viewBox: List<Float>, val views: Map<String, View>)

    @Serializable
    private data class View(val silhouette: String, val silhouetteFillRule: String = "nonzero", val shapes: List<Shape>, val details: List<String> = emptyList())

    @Serializable
    private data class Shape(val structure: String, val side: String, val layer: Int, val d: String)

    companion object {
        const val RESOURCE = "/anatomy/figure-v2.json"
        private val json = Json { ignoreUnknownKeys = false }

        fun load(taxonomy: AnatomyTaxonomy): AnatomyGeometry {
            val text = checkNotNull(AnatomyGeometry::class.java.getResourceAsStream(RESOURCE)) { "Ressource $RESOURCE absente" }
                .bufferedReader().use { it.readText() }
            return parse(text, taxonomy)
        }

        fun parse(text: String, taxonomy: AnatomyTaxonomy): AnatomyGeometry {
            val wire = json.decodeFromString(Wire.serializer(), text)
            require(wire.schema == 1) { "Schéma de géométrie inconnu : ${wire.schema}" }
            require(wire.viewBox.size == 4)
            val box = Bounds(wire.viewBox[0], wire.viewBox[1], wire.viewBox[0] + wire.viewBox[2], wire.viewBox[1] + wire.viewBox[3])
            val figures = wire.views.map { (code, v) ->
                val view = requireNotNull(BodyView.fromCode(code)) { "Vue inconnue : $code" }
                val counters = mutableMapOf<String, Int>()
                val shapes = v.shapes.map { s ->
                    val id = requireNotNull(taxonomy.resolveStored(s.structure)) { "Structure inconnue dans la géométrie : ${s.structure}" }
                    val side = requireNotNull(BodySide.fromCode(s.side)) { "Côté inconnu : ${s.side}" }
                    val site = BodySite(id, side)
                    AnatomySites.requireCompatible(taxonomy, site)
                    val base = "${view.code}:${site.encode()}"
                    val n = counters.merge(base, 1, Int::plus)!!
                    AnatomyShape(if (n == 1) base else "$base#$n", view, site, s.layer, VectorPath.parse(s.d))
                }
                view to BodyFigure(view, box, VectorPath.parse(v.silhouette), v.silhouetteFillRule, shapes, v.details.map(VectorPath::parse))
            }.toMap()
            require(figures.keys == BodyView.entries.toSet()) { "Les vues face et dos sont obligatoires" }
            return AnatomyGeometry(wire.version, wire.provenance, figures)
        }
    }
}

/** Granularité de sélection, du plus large au plus fin. */
enum class Granularity { REGION_BROAD, REGION_FINE, STRUCTURE }

data class AnatomyHit(val site: BodySite, val shape: AnatomyShape, val distance: Float)

/**
 * Toucher → site. Les formes de couche haute gagnent (un tendon dessiné sur un muscle), puis la
 * plus petite à couche égale. Hors de toute forme, la plus proche dans la tolérance ; au-delà,
 * rien : un toucher dans le vide ne choisit jamais une zone « par défaut ».
 */
class AnatomyHitTester(private val taxonomy: AnatomyTaxonomy, private val figure: BodyFigure) {
    private val byPriority = figure.shapes.sortedWith(compareByDescending<AnatomyShape> { it.layer }.thenBy { it.path.area })

    fun hit(x: Float, y: Float, granularity: Granularity, tolerance: Float = 0f): AnatomyHit? {
        val p = Point(x, y)
        val direct = byPriority.firstOrNull { it.path.contains(p) }
        val chosen = direct?.let { AnatomyHit(it.site, it, 0f) } ?: if (tolerance <= 0f) null else
            byPriority.filter { it.path.bounds.contains(p, tolerance) }
                .map { AnatomyHit(it.site, it, it.path.distanceTo(p)) }
                .filter { it.distance <= tolerance }
                .minWithOrNull(compareBy<AnatomyHit> { it.distance }.thenByDescending { it.shape.layer })
        return chosen?.let { it.copy(site = project(it.site, granularity)) }
    }

    /** Ramène un site à la granularité voulue, en gardant le côté (une région médiane garde `MIDLINE`). */
    fun project(site: BodySite, granularity: Granularity): BodySite {
        val target = when (granularity) {
            Granularity.STRUCTURE -> site.structure
            Granularity.REGION_FINE -> taxonomy.fineRegionOf(site.structure)
            Granularity.REGION_BROAD -> taxonomy.broadRegionOf(site.structure)
        }
        return AnatomySites.withLaterality(taxonomy, target, site.side)
    }
}
