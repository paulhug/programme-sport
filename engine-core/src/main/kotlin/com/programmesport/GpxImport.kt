package com.programmesport

import java.io.StringReader
import java.util.UUID
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

/** Local GPX reading only. Never resolves links, extensions, entities or an external schema. */
object GpxImport {
    const val MAX_BYTES = 4_000_000

    fun parse(bytes: ByteArray, at: Long): List<RunningRoute> {
        require(bytes.size <= MAX_BYTES) { "GPX trop volumineux : maximum 4 Mo" }
        val xml = bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
        require(
            '\u0000' !in xml &&
                !Regex("<!\\s*(DOCTYPE|ENTITY)", RegexOption.IGNORE_CASE).containsMatchIn(xml)
        ) {
            "GPX refusé : utiliser un fichier UTF-8 sans DTD ni entité externe"
        }
        val output = mutableListOf<RunningRoute>()
        val path = mutableListOf<String>()
        var namespace = ""
        var rootSeen = false
        var segments = mutableListOf<List<GeoPoint>>()
        var segment = mutableListOf<GeoPoint>()
        var point: GeoPoint? = null
        var pointCount = 0
        var name = ""
        var text = StringBuilder()
        val handler =
            object : DefaultHandler() {
                override fun resolveEntity(publicId: String?, systemId: String?): InputSource =
                    throw SAXException("Entité externe interdite")

                override fun startElement(
                    uri: String,
                    localName: String,
                    qName: String,
                    attributes: Attributes,
                ) {
                    if (path.isEmpty()) {
                        require(
                            !rootSeen &&
                                localName == "gpx" &&
                                uri in
                                    setOf(
                                        "",
                                        "http://www.topografix.com/GPX/1/0",
                                        "http://www.topografix.com/GPX/1/1",
                                    )
                        ) {
                            "Ce fichier n’est pas un GPX 1.0 ou 1.1"
                        }
                        require(attributes.getValue("version") in setOf("1.0", "1.1")) {
                            "Version GPX non prise en charge"
                        }
                        namespace = uri
                        rootSeen = true
                    }
                    path += if (uri == namespace) localName else "extension"
                    require(path.size <= 64) { "GPX trop imbriqué" }
                    val key = path.joinToString("/")
                    when (key) {
                        "gpx/trk",
                        "gpx/rte" -> {
                            require(output.size < 50) { "Maximum 50 traces par fichier" }
                            segments = mutableListOf()
                            segment = mutableListOf()
                            name = ""
                        }
                        "gpx/trk/trkseg" -> segment = mutableListOf()
                        "gpx/trk/trkseg/trkpt",
                        "gpx/rte/rtept" -> {
                            pointCount++
                            require(pointCount <= 20000) { "Maximum 20 000 points par fichier" }
                            point =
                                GeoPoint(
                                        requireNotNull(attributes.getValue("lat")).toDouble(),
                                        requireNotNull(attributes.getValue("lon")).toDouble(),
                                    )
                                    .also {
                                        require(it.valid()) { "Coordonnée GPX invalide" }
                                    }
                        }
                    }
                    text = StringBuilder()
                }

                override fun characters(ch: CharArray, start: Int, length: Int) {
                    if (path.joinToString("/") in setOf("gpx/trk/name", "gpx/rte/name", "gpx/trk/trkseg/trkpt/ele", "gpx/rte/rtept/ele")) {
                        require(text.length.toLong() + length <= 2048) { "Champ GPX trop long" }
                    }
                    if (text.length < 2048)
                        text.append(ch, start, minOf(length, 2048 - text.length))
                }

                override fun endElement(uri: String, localName: String, qName: String) {
                    when (path.joinToString("/")) {
                        "gpx/trk/name",
                        "gpx/rte/name" -> name = text.toString().trim().also {
                            require(it.length <= 160) { "Nom GPX trop long : maximum 160 caractères" }
                        }
                        "gpx/trk/trkseg/trkpt/ele",
                        "gpx/rte/rtept/ele" -> {
                            point =
                                requireNotNull(point)
                                    .copy(elevation = text.toString().trim().toDouble())
                                    .also {
                                        require(it.valid()) { "Altitude GPX invalide" }
                                    }
                        }
                        "gpx/trk/trkseg/trkpt",
                        "gpx/rte/rtept" -> {
                            segment += requireNotNull(point)
                            point = null
                        }
                        "gpx/trk/trkseg" -> if (segment.isNotEmpty()) segments += segment.toList()
                        "gpx/trk",
                        "gpx/rte" -> {
                            if (localName == "rte" && segment.isNotEmpty())
                                segments += segment.toList()
                            val points = segments.flatten()
                            val distance = segments.sumOf {
                                it.zipWithNext().sumOf { pair ->
                                    RouteMath.distance(pair.first, pair.second)
                                }
                            }
                            require(points.size >= 2 && distance in 1.0..1_000_000.0) {
                                "Trace sans trajet exploitable ou dépassant 1 000 km"
                            }
                            val closed =
                                segments.size == 1 &&
                                    RouteMath.distance(points.first(), points.last()) <= 1
                            val elevations = segments.map { RouteMath.ascent(it) }
                            output +=
                                RunningRoute(
                                    id = UUID.randomUUID().toString(),
                                    name = name.ifBlank { "Trace GPX ${output.size + 1}" },
                                    origin = points.first(),
                                    points = points,
                                    distanceM = distance,
                                    requestedDistanceM = null,
                                    durationEstimateSeconds = null,
                                    ascentM =
                                        if (elevations.all { it != null }) elevations.sumOf { it!! }
                                        else null,
                                    mode = RunMode.EASY,
                                    source = "Fichier GPX importé",
                                    sourceVersion = null,
                                    computedAt = at,
                                    notes =
                                        listOf(
                                            "Distance mesurée sur les points du fichier. Accès, revêtement et continuité non vérifiés.",
                                            "${segments.size} segment(s) conservé(s), sans raccord ajouté. Les horodatages ne deviennent pas une activité réalisée.",
                                        ),
                                    segments = segments.toList(),
                                    imported = true,
                                    closed = closed,
                                )
                        }
                    }
                    path.removeAt(path.lastIndex)
                    text = StringBuilder()
                }
            }
        val factory = SAXParserFactory.newInstance().apply { isNamespaceAware = true }
        listOf(
                "http://xml.org/sax/features/external-general-entities",
                "http://xml.org/sax/features/external-parameter-entities",
                "http://apache.org/xml/features/nonvalidating/load-external-dtd",
            )
            .forEach { feature ->
                runCatching { factory.setFeature(feature, false) }
            }
        try {
            factory.newSAXParser().parse(InputSource(StringReader(xml)), handler)
        } catch (e: SAXException) {
            throw IllegalArgumentException("GPX illisible : structure XML invalide", e)
        }
        require(rootSeen && output.isNotEmpty()) {
            "Aucune trace ni itinéraire dans ce GPX ; les points isolés ne suffisent pas"
        }
        return output
    }
}
