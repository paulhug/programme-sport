package com.programmesport.export

import com.programmesport.GeoPoint
import java.io.StringReader
import java.time.OffsetDateTime
import javax.xml.parsers.SAXParserFactory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

/** Arbre XML minimal, lu sans DTD ni entité externe. */
class XmlNode(val ns: String, val name: String, val attributes: Map<String, String>) {
    val children = mutableListOf<XmlNode>()
    val text = StringBuilder()
    fun child(name: String) = children.firstOrNull { it.name == name }
    fun all(name: String) = children.filter { it.name == name }
}

object SafeXml {
    fun parse(xml: String): XmlNode {
        require(!Regex("<!\\s*(DOCTYPE|ENTITY)", RegexOption.IGNORE_CASE).containsMatchIn(xml)) { "DTD ou entité refusée" }
        val stack = ArrayDeque<XmlNode>()
        var root: XmlNode? = null
        val handler = object : DefaultHandler() {
            override fun resolveEntity(publicId: String?, systemId: String?): InputSource = throw SAXException("entité externe interdite")
            override fun startElement(uri: String, localName: String, qName: String, a: Attributes) {
                val attrs = (0 until a.length).associate { a.getLocalName(it) to a.getValue(it) }
                val node = XmlNode(uri, localName, attrs)
                stack.lastOrNull()?.children?.add(node) ?: run { root = node }
                stack.addLast(node)
            }
            override fun endElement(uri: String, localName: String, qName: String) { stack.removeLast() }
            override fun characters(ch: CharArray, start: Int, length: Int) { stack.lastOrNull()?.text?.append(ch, start, length) }
        }
        val factory = SAXParserFactory.newInstance().apply { isNamespaceAware = true }
        listOf("http://xml.org/sax/features/external-general-entities", "http://xml.org/sax/features/external-parameter-entities",
            "http://apache.org/xml/features/nonvalidating/load-external-dtd").forEach { runCatching { factory.setFeature(it, false) } }
        factory.newSAXParser().parse(InputSource(StringReader(xml)), handler)
        return requireNotNull(root) { "document vide" }
    }
}

/**
 * Contrôle strict d'un GPX 1.1 d'après la spécification (topografix.com/GPX/1/1) : ordre et
 * cardinalité des éléments, attributs obligatoires, bornes et syntaxe des nombres (`xsd:decimal`
 * n'admet pas la notation scientifique), dates `xsd:dateTime`. Ce n'est pas le fichier XSD
 * officiel (inaccessible depuis l'environnement de construction) mais ses règles, encodées et testées.
 */
object GpxValidator {
    const val NS = "http://www.topografix.com/GPX/1/1"

    private data class Slot(val name: String, val max: Int = 1)

    private val gpx = listOf(Slot("metadata"), Slot("wpt", Int.MAX_VALUE), Slot("rte", Int.MAX_VALUE), Slot("trk", Int.MAX_VALUE), Slot("extensions"))
    private val metadata = listOf(Slot("name"), Slot("desc"), Slot("author"), Slot("copyright"), Slot("link", Int.MAX_VALUE), Slot("time"),
        Slot("keywords"), Slot("bounds"), Slot("extensions"))
    private val wpt = listOf("ele", "time", "magvar", "geoidheight", "name", "cmt", "desc", "src").map { Slot(it) } + Slot("link", Int.MAX_VALUE) +
        listOf("sym", "type", "fix", "sat", "hdop", "vdop", "pdop", "ageofdgpsdata", "dgpsid", "extensions").map { Slot(it) }
    private val rte = listOf(Slot("name"), Slot("cmt"), Slot("desc"), Slot("src"), Slot("link", Int.MAX_VALUE), Slot("number"), Slot("type"),
        Slot("extensions"), Slot("rtept", Int.MAX_VALUE))
    private val trk = rte.dropLast(1) + Slot("trkseg", Int.MAX_VALUE)
    private val trkseg = listOf(Slot("trkpt", Int.MAX_VALUE), Slot("extensions"))
    private val decimal = Regex("^[+-]?(\\d+(\\.\\d*)?|\\.\\d+)$")

    fun validate(xml: String): List<String> {
        val root = try { SafeXml.parse(xml) } catch (e: Exception) { return listOf("XML illisible : ${e.message}") }
        val errors = mutableListOf<String>()
        if (root.ns != NS || root.name != "gpx") return listOf("racine attendue : gpx dans l'espace $NS")
        if (root.attributes["version"] != "1.1") errors += "gpx@version doit valoir 1.1"
        if (root.attributes["creator"].isNullOrBlank()) errors += "gpx@creator obligatoire"
        sequence("gpx", root, gpx, errors)
        root.child("metadata")?.let { m ->
            sequence("metadata", m, metadata, errors)
            m.child("time")?.let { dateTime("metadata/time", it, errors) }
            m.child("bounds")?.let { b ->
                listOf("minlat", "maxlat").forEach { coord("bounds@$it", b.attributes[it], -90.0, 90.0, errors) }
                listOf("minlon", "maxlon").forEach { coord("bounds@$it", b.attributes[it], -180.0, 180.0, errors) }
            }
        }
        root.all("wpt").forEachIndexed { i, w -> point("wpt[$i]", w, wpt, errors) }
        root.all("rte").forEachIndexed { i, r ->
            sequence("rte[$i]", r, rte, errors); number("rte[$i]/number", r, errors)
            r.all("rtept").forEachIndexed { k, p -> point("rte[$i]/rtept[$k]", p, wpt, errors) }
        }
        root.all("trk").forEachIndexed { i, t ->
            sequence("trk[$i]", t, trk, errors); number("trk[$i]/number", t, errors)
            t.all("trkseg").forEachIndexed { s, seg ->
                sequence("trk[$i]/trkseg[$s]", seg, trkseg, errors)
                seg.all("trkpt").forEachIndexed { k, p -> point("trk[$i]/trkseg[$s]/trkpt[$k]", p, wpt, errors) }
            }
        }
        return errors
    }

    private fun sequence(path: String, node: XmlNode, slots: List<Slot>, errors: MutableList<String>) {
        var slot = 0
        var count = 0
        node.children.forEach { c ->
            if (c.ns != NS) { errors += "$path : élément étranger ${c.name} hors de <extensions>"; return@forEach }
            while (slot < slots.size && slots[slot].name != c.name) { slot++; count = 0 }
            if (slot == slots.size) { errors += "$path : <${c.name}> inattendu ou mal placé"; return }
            count++
            if (count > slots[slot].max) errors += "$path : <${c.name}> répété"
        }
    }

    private fun point(path: String, p: XmlNode, slots: List<Slot>, errors: MutableList<String>) {
        coord("$path@lat", p.attributes["lat"], -90.0, 90.0, errors)
        coord("$path@lon", p.attributes["lon"], -180.0, 180.0, errors, upperExclusive = true)
        sequence(path, p, slots, errors)
        p.child("ele")?.let { e -> if (!decimal.matches(e.text.trim())) errors += "$path/ele : décimal invalide « ${e.text.trim()} »" }
        p.child("time")?.let { dateTime("$path/time", it, errors) }
    }

    private fun coord(path: String, value: String?, min: Double, max: Double, errors: MutableList<String>, upperExclusive: Boolean = false) {
        if (value == null) { errors += "$path manquant"; return }
        if (!decimal.matches(value)) { errors += "$path : « $value » n'est pas un xsd:decimal"; return }
        val v = value.toDouble()
        if (v < min || v > max || (upperExclusive && v >= max)) errors += "$path : $value hors bornes"
    }

    private fun number(path: String, node: XmlNode, errors: MutableList<String>) {
        node.child("number")?.let { if (!Regex("^\\d+$").matches(it.text.trim())) errors += "$path : entier positif attendu" }
    }

    private fun dateTime(path: String, node: XmlNode, errors: MutableList<String>) {
        if (runCatching { OffsetDateTime.parse(node.text.trim()) }.isFailure) errors += "$path : date ISO 8601 avec fuseau attendue"
    }
}

/** Relecture d'un GPX pour les contrôles aller-retour (étapes, tronçons, altitudes). */
object GpxReader {
    data class Waypoint(val name: String?, val point: GeoPoint, val type: String?)
    data class Document(val name: String?, val time: String?, val waypoints: List<Waypoint>, val trackSegments: List<List<GeoPoint>>, val routes: List<List<GeoPoint>>, val trackPointTimes: Int)

    fun read(xml: String): Document {
        val root = SafeXml.parse(xml)
        fun pt(n: XmlNode) = GeoPoint(n.attributes.getValue("lat").toDouble(), n.attributes.getValue("lon").toDouble(), n.child("ele")?.text?.toString()?.trim()?.toDouble())
        val segments = root.all("trk").flatMap { it.all("trkseg") }.map { seg -> seg.all("trkpt").map(::pt) }
        return Document(
            name = root.child("metadata")?.child("name")?.text?.toString(),
            time = root.child("metadata")?.child("time")?.text?.toString(),
            waypoints = root.all("wpt").map { Waypoint(it.child("name")?.text?.toString(), pt(it), it.child("type")?.text?.toString()) },
            trackSegments = segments,
            routes = root.all("rte").map { r -> r.all("rtept").map(::pt) },
            trackPointTimes = root.all("trk").flatMap { it.all("trkseg") }.sumOf { seg -> seg.all("trkpt").count { it.child("time") != null } },
        )
    }
}

/** Contrôle RFC 7946 de ce que produit [GeoJsonExporter] : types, ordre lon/lat, bornes, tronçons séparés. */
object GeoJsonValidator {
    fun validate(text: String): List<String> {
        val errors = mutableListOf<String>()
        val root = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrElse { return listOf("JSON illisible : ${it.message}") }
        if (root["type"]?.jsonPrimitive?.content != "FeatureCollection") errors += "FeatureCollection attendue"
        val features = root["features"] as? JsonArray ?: return errors + "features manquant"
        features.forEachIndexed { i, f ->
            val o = f as? JsonObject ?: return@forEachIndexed run { errors += "feature $i : objet attendu" }
            if (o["type"]?.jsonPrimitive?.content != "Feature") errors += "feature $i : type Feature attendu"
            val g = o["geometry"]?.jsonObject ?: return@forEachIndexed run { errors += "feature $i : geometry manquante" }
            when (g["type"]?.jsonPrimitive?.content) {
                "Point" -> position("feature $i", g["coordinates"]!!.jsonArray, errors)
                "MultiLineString" -> g["coordinates"]!!.jsonArray.forEachIndexed { l, line ->
                    val pts = line.jsonArray
                    if (pts.size < 2) errors += "feature $i ligne $l : au moins deux positions"
                    pts.forEach { position("feature $i ligne $l", it.jsonArray, errors) }
                    if (pts.map { it.jsonArray.size }.distinct().size > 1) errors += "feature $i ligne $l : positions 2D et 3D mêlées"
                }
                else -> errors += "feature $i : géométrie non prévue"
            }
        }
        return errors
    }

    private fun position(path: String, p: JsonArray, errors: MutableList<String>) {
        if (p.size !in 2..3) { errors += "$path : position à 2 ou 3 nombres"; return }
        val lon = (p[0] as JsonPrimitive).double; val lat = (p[1] as JsonPrimitive).double
        if (lon !in -180.0..180.0 || lat !in -90.0..90.0) errors += "$path : [lon, lat] hors bornes ($lon, $lat)"
    }
}
