package com.programmesport.export

import com.programmesport.GeoPoint
import com.programmesport.RouteShape
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.map.RenderSimplifier
import com.programmesport.map.RouteIndex
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Export d'un itinéraire Programme Sport vers des formats ouverts (contrat docs/contracts/ROUTE-EXPORT-V2.md).
 *
 * Invariants (Run50 / Run51) :
 * - chaque tronçon reste un tronçon : jamais de liaison fictive entre deux segments ;
 * - l'altitude n'est écrite que là où elle existe ; le relief échantillonné à part
 *   (`elevationSegments`) n'est pas interpolé sur la géométrie ;
 * - un itinéraire PRÉVU n'a pas d'horodatage de point : aucune date de réalisation n'est inventée ;
 *   la seule date écrite est celle de l'export, fournie par l'appelant (le moteur ne lit pas l'horloge) ;
 * - tout ce qui modifie la géométrie (simplification pour une montre) est annoncé, avec l'écart mesuré.
 */
enum class ExportFormat(val extension: String, val mimeType: String, val labelFr: String) {
    /** Trace GPX 1.1 (`trk` / `trkseg`) : le format le plus lu par les montres et applications. */
    GPX_TRACK("gpx", "application/gpx+xml", "GPX (trace)"),
    /** Itinéraire GPX 1.1 (`rte`), un par tronçon : certains appareils guident mieux sur un `rte`. */
    GPX_ROUTE("gpx", "application/gpx+xml", "GPX (itinéraire)"),
    /** GeoJSON RFC 7946 : pour les applications cartographiques et les SIG. */
    GEOJSON("geojson", "application/geo+json", "GeoJSON"),
}

data class ExportOptions(
    val format: ExportFormat = ExportFormat.GPX_TRACK,
    /** Instant de l'export (métadonnée du fichier), fourni par l'appelant ; `null` : aucune date écrite. */
    val exportedAtMillis: Long? = null,
    val includeWaypoints: Boolean = true,
    /** Plafond de points par tronçon (montres) ; `null` : géométrie complète. Le dépassement simplifie ET le dit. */
    val maxPointsPerLeg: Int? = null,
    val creator: String = "Programme Sport",
) {
    init { require(maxPointsPerLeg == null || maxPointsPerLeg >= 2) }
}

data class ExportStats(
    val legs: Int,
    val pointsIn: Int,
    val pointsOut: Int,
    val waypoints: Int,
    val pointsWithElevation: Int,
    /** Écart maximal mesuré entre la géométrie simplifiée et l'originale (m), si simplifiée. */
    val simplificationMaxErrorM: Double?,
)

class ExportResult(
    val format: ExportFormat,
    val bytes: ByteArray,
    val fileName: String,
    val stats: ExportStats,
    /** Ce que la personne doit savoir avant d'envoyer le fichier (français, phrases complètes). */
    val noticesFr: List<String>,
) {
    val mimeType: String get() = format.mimeType
    val text: String get() = bytes.decodeToString()
}

/** Un format d'export. Pur, déterministe, sans réseau ni horloge. */
interface RouteExporter {
    val format: ExportFormat
    fun export(route: RunningRoute, options: ExportOptions): ExportResult
}

object RouteExport {
    private val exporters: Map<ExportFormat, RouteExporter> = listOf(GpxExporter(ExportFormat.GPX_TRACK), GpxExporter(ExportFormat.GPX_ROUTE), GeoJsonExporter)
        .associateBy { it.format }

    fun export(route: RunningRoute, options: ExportOptions = ExportOptions()): ExportResult = exporters.getValue(options.format).export(route, options)

    /** Tronçons tels que Work les définit (`RouteMath.segments`). */
    fun legs(route: RunningRoute): List<List<GeoPoint>> = route.segments.ifEmpty { listOf(route.points) }

    /** Géométrie éventuellement simplifiée pour un appareil, tronçon par tronçon (extrémités conservées). */
    internal fun prepared(route: RunningRoute, options: ExportOptions): Pair<List<List<GeoPoint>>, Double?> {
        val legs = legs(route)
        val cap = options.maxPointsPerLeg ?: return legs to null
        if (legs.all { it.size <= cap }) return legs to null
        var worst = 0.0
        val out = legs.map { leg ->
            if (leg.size <= cap) return@map leg
            var tolerance = 1.0
            var simplified = RenderSimplifier.simplify(leg, tolerance)
            while (simplified.size > cap && tolerance < 5_000) { tolerance *= 1.5; simplified = RenderSimplifier.simplify(leg, tolerance) }
            worst = maxOf(worst, maxDeviation(leg, simplified))
            simplified
        }
        return out to worst
    }

    /** Écart maximal (m) des points originaux à la géométrie simplifiée. */
    fun maxDeviation(original: List<GeoPoint>, simplified: List<GeoPoint>): Double {
        if (simplified.size < 2) return 0.0
        val stub = RunningRoute("s", "s", simplified.first(), simplified, 1.0, null, null, mode = com.programmesport.RunMode.EASY, computedAt = 0)
        val index = RouteIndex(stub)
        return original.maxOf { index.nearest(it)?.offsetM ?: 0.0 }
    }

    fun notices(route: RunningRoute, options: ExportOptions, stats: ExportStats): List<String> = buildList {
        add("Itinéraire prévu, non réalisé : le fichier ne contient aucune date de passage.")
        if (stats.legs > 1) add("${stats.legs} tronçons séparés, sans raccord ajouté entre eux.")
        if (stats.pointsWithElevation == 0) add("Sans altitude : le relief n'était pas disponible pour ce tracé.")
        else if (stats.pointsWithElevation < stats.pointsOut) add("Altitude partielle : seuls ${stats.pointsWithElevation} points sur ${stats.pointsOut} en ont une.")
        stats.simplificationMaxErrorM?.let {
            add("Tracé allégé pour l'appareil : ${stats.pointsIn} points ramenés à ${stats.pointsOut}, écart maximal ${it.toInt()} m.")
        }
        if (options.format == ExportFormat.GPX_ROUTE && stats.legs > 1)
            add("Un itinéraire GPX par tronçon : certains appareils n'importent que le premier.")
        if (route.waypoints.isNotEmpty() && !options.includeWaypoints) add("Étapes non incluses.")
        add("Accès, revêtement et praticabilité ne sont pas garantis par le fichier.")
    }

    /** Nom de fichier sûr et lisible : lettres sans accents, chiffres, tirets ; jamais vide. */
    fun fileName(route: RunningRoute, format: ExportFormat): String {
        val ascii = Normalizer.normalize(route.name, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        val base = ascii.replace(Regex("[^A-Za-z0-9]+"), "-").trim('-').lowercase().take(60).trim('-').ifBlank { "itineraire" }
        return "$base.${format.extension}"
    }

    /** Décimal XML (`xsd:decimal`) : jamais de notation scientifique, indépendant de la locale. */
    fun decimal(value: Double, scale: Int): String {
        require(value.isFinite())
        return BigDecimal(value).setScale(scale, RoundingMode.HALF_EVEN).stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }.toPlainString()
    }

    fun isoUtc(millis: Long): String = DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochMilli(millis).atOffset(ZoneOffset.UTC).withNano(0))

    /** Type d'activité lisible par les applications courantes (texte libre en GPX). */
    fun activity(route: RunningRoute): String = when (route.travel) {
        TravelMode.RUN -> if (route.mode == com.programmesport.RunMode.TRAIL) "trail_running" else "running"
        TravelMode.WALK -> "hiking"
        TravelMode.BIKE -> "cycling"
    }

    fun shapeFr(shape: RouteShape): String = when (shape) {
        RouteShape.GENERATED_LOOP -> "boucle"
        RouteShape.ORDERED -> "itinéraire à étapes"
        RouteShape.CIRCUIT -> "circuit"
        RouteShape.OUT_AND_BACK -> "aller-retour"
        RouteShape.POINT_TO_POINT -> "point à point"
    }
}

/** GPX 1.1 (topografix.com/GPX/1/1), écrit à la main pour un résultat déterministe et lisible. */
class GpxExporter(override val format: ExportFormat) : RouteExporter {
    init { require(format == ExportFormat.GPX_TRACK || format == ExportFormat.GPX_ROUTE) }

    override fun export(route: RunningRoute, options: ExportOptions): ExportResult {
        require(options.format == format)
        val (legs, error) = RouteExport.prepared(route, options)
        val all = legs.flatten()
        val xml = StringBuilder()
        xml.append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        xml.append("""<gpx version="1.1" creator="${esc(options.creator)}" xmlns="http://www.topografix.com/GPX/1/1">""").append('\n')
        // metadata : name, desc, time, keywords, bounds (ordre du schéma GPX 1.1)
        xml.append("  <metadata>\n")
        xml.append("    <name>").append(esc(route.name)).append("</name>\n")
        val desc = "Itinéraire prévu, non réalisé (${RouteExport.shapeFr(route.shape)}). Source : ${route.source}" +
            (route.sourceVersion?.let { " ($it)" } ?: "") + ". Calculé le ${RouteExport.isoUtc(route.computedAt)}."
        xml.append("    <desc>").append(esc(desc)).append("</desc>\n")
        options.exportedAtMillis?.let { xml.append("    <time>").append(RouteExport.isoUtc(it)).append("</time>\n") }
        xml.append("    <keywords>").append(esc("programme-sport, ${RouteExport.activity(route)}")).append("</keywords>\n")
        if (all.isNotEmpty()) {
            xml.append("""    <bounds minlat="${lat(all.minOf { it.lat })}" minlon="${lon(all.minOf { it.lon })}" maxlat="${lat(all.maxOf { it.lat })}" maxlon="${lon(all.maxOf { it.lon })}"/>""").append('\n')
        }
        xml.append("  </metadata>\n")
        val waypoints = if (options.includeWaypoints) route.waypoints else emptyList()
        waypoints.forEach { w ->
            xml.append("""  <wpt lat="${lat(w.point.lat)}" lon="${lon(w.point.lon)}">""")
            w.point.elevation?.let { xml.append("<ele>").append(RouteExport.decimal(it, 1)).append("</ele>") }
            xml.append("<name>").append(esc(w.label)).append("</name><type>étape</type></wpt>\n")
        }
        val activity = RouteExport.activity(route)
        if (format == ExportFormat.GPX_TRACK) {
            xml.append("  <trk>\n    <name>").append(esc(route.name)).append("</name>\n    <type>").append(activity).append("</type>\n")
            legs.forEach { leg ->
                xml.append("    <trkseg>\n")
                leg.forEach { p -> xml.append("      ").append(point("trkpt", p)).append('\n') }
                xml.append("    </trkseg>\n")
            }
            xml.append("  </trk>\n")
        } else {
            legs.forEachIndexed { i, leg ->
                val name = if (legs.size == 1) route.name else "${route.name} — tronçon ${i + 1}/${legs.size}"
                xml.append("  <rte>\n    <name>").append(esc(name)).append("</name>\n    <number>").append(i + 1).append("</number>\n    <type>").append(activity).append("</type>\n")
                leg.forEach { p -> xml.append("    ").append(point("rtept", p)).append('\n') }
                xml.append("  </rte>\n")
            }
        }
        xml.append("</gpx>\n")
        val stats = ExportStats(legs.size, RouteExport.legs(route).sumOf { it.size }, all.size, waypoints.size, all.count { it.elevation != null }, error)
        return ExportResult(format, xml.toString().encodeToByteArray(), RouteExport.fileName(route, format), stats, RouteExport.notices(route, options, stats))
    }

    private fun point(tag: String, p: GeoPoint): String =
        """<$tag lat="${lat(p.lat)}" lon="${lon(p.lon)}">""" + (p.elevation?.let { "<ele>${RouteExport.decimal(it, 1)}</ele>" } ?: "") + "</$tag>"

    private fun lat(v: Double) = RouteExport.decimal(v, 7)
    private fun lon(v: Double) = RouteExport.decimal(v, 7)

    companion object {
        fun esc(s: String): String = buildString(s.length) {
            s.forEach { c ->
                when {
                    c == '&' -> append("&amp;"); c == '<' -> append("&lt;"); c == '>' -> append("&gt;")
                    c == '"' -> append("&quot;"); c == '\'' -> append("&apos;")
                    // Caractères interdits en XML 1.0 : retirés plutôt que de produire un fichier illisible.
                    c.code < 0x20 && c != '\t' && c != '\n' && c != '\r' -> Unit
                    c == '￾' || c == '￿' -> Unit
                    else -> append(c)
                }
            }
        }
    }
}

/** GeoJSON RFC 7946 : une ligne par tronçon (MultiLineString), un point par étape. */
object GeoJsonExporter : RouteExporter {
    override val format = ExportFormat.GEOJSON

    override fun export(route: RunningRoute, options: ExportOptions): ExportResult {
        require(options.format == format)
        val (legs, error) = RouteExport.prepared(route, options)
        fun pos(p: GeoPoint, withEle: Boolean) = "[" + RouteExport.decimal(p.lon, 7) + "," + RouteExport.decimal(p.lat, 7) +
            (if (withEle) "," + RouteExport.decimal(p.elevation!!, 1) else "") + "]"
        fun str(s: String) = "\"" + s.flatMap { c ->
            when {
                c == '"' -> "\\\"".toList(); c == '\\' -> "\\\\".toList()
                c.code < 0x20 -> "\\u%04x".format(c.code).toList()
                else -> listOf(c)
            }
        }.joinToString("") + "\""
        val sb = StringBuilder("{\"type\":\"FeatureCollection\",\"features\":[")
        // Une altitude par tronçon seulement si TOUS ses points en ont une (pas de positions 2D et 3D mêlées).
        val lines = legs.joinToString(",") { leg -> val ele = leg.all { it.elevation != null }; "[" + leg.joinToString(",") { pos(it, ele) } + "]" }
        sb.append("{\"type\":\"Feature\",\"geometry\":{\"type\":\"MultiLineString\",\"coordinates\":[").append(lines).append("]},\"properties\":{")
        sb.append("\"name\":").append(str(route.name)).append(",\"activity\":").append(str(RouteExport.activity(route)))
        sb.append(",\"shape\":").append(str(RouteExport.shapeFr(route.shape))).append(",\"source\":").append(str(route.source))
        sb.append(",\"planned\":true,\"legs\":").append(legs.size)
        sb.append(",\"computedAt\":").append(str(RouteExport.isoUtc(route.computedAt)))
        options.exportedAtMillis?.let { sb.append(",\"exportedAt\":").append(str(RouteExport.isoUtc(it))) }
        sb.append("}}")
        val waypoints = if (options.includeWaypoints) route.waypoints else emptyList()
        waypoints.forEachIndexed { i, w ->
            sb.append(",{\"type\":\"Feature\",\"geometry\":{\"type\":\"Point\",\"coordinates\":").append(pos(w.point, w.point.elevation != null))
            sb.append("},\"properties\":{\"order\":").append(i).append(",\"name\":").append(str(w.label)).append(",\"role\":\"waypoint\"}}")
        }
        sb.append("]}\n")
        val all = legs.flatten()
        val stats = ExportStats(legs.size, RouteExport.legs(route).sumOf { it.size }, all.size, waypoints.size, all.count { it.elevation != null }, error)
        return ExportResult(format, sb.toString().encodeToByteArray(), RouteExport.fileName(route, format), stats, RouteExport.notices(route, options, stats))
    }
}
