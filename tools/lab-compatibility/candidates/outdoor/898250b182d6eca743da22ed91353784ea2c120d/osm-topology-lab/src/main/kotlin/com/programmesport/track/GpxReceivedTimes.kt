package com.programmesport.track

import com.programmesport.OfflineCoverage
import com.programmesport.RunningRoute
import java.io.ByteArrayInputStream
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

/**
 * PROPOSITION CANDIDATE (mandat §3.C « temps effectivement reçus ») sans migration du modèle : lit les `<time>`
 * des `trkpt` d'un GPX, alignés point par point sur ce que `GpxImport` a retenu, et attachés à l'empreinte de
 * géométrie (`OfflineCoverage.geometryKey`). Toute modification de la géométrie les rend inapplicables :
 * jamais d'heure transportée sur un tracé modifié, jamais d'heure inventée pour un tracé prévu.
 * Contrat et options de migration : docs/grok/PROPOSAL-GPX-RECEIVED-TIMES.md (décision Work/Claude).
 */
object GpxReceivedTimes {
    enum class Flag {
        /** Aucun point ne porte d'heure : trace planifiée ou anonymisée. */
        NONE_RECEIVED,
        /** Certains points seulement portent une heure. */
        PARTIAL,
        /** Heure sans fuseau (xsd:dateTime local) : ignorée, jamais supposée UTC. */
        NO_TIMEZONE,
        /** Heure illisible : ignorée. */
        UNPARSABLE,
        /** Heure qui recule le long d'un tronçon. */
        NON_MONOTONIC,
        /** Heure postérieure à l'import. */
        FUTURE,
        /** Nombre de points ou COORDONNÉES différents de l'import : aucune heure rattachée. */
        MISALIGNED,
    }

    /** `times[trace][tronçon][point]`, null si non reçue ou ignorée. */
    data class Received(val geometryKeys: List<String>, val times: List<List<List<Instant?>>>, val flags: Set<Flag>) {
        /** Heures applicables seulement au tracé dont la géométrie est restée identique. */
        fun forRoute(index: Int, route: RunningRoute): List<List<Instant?>>? =
            times.getOrNull(index)?.takeIf { geometryKeys.getOrNull(index) == OfflineCoverage.geometryKey(route) }
    }

    fun read(bytes: ByteArray, imported: List<RunningRoute>, importedAt: Instant): Received {
        val xml = bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
        require(!Regex("<!\\s*(DOCTYPE|ENTITY)", RegexOption.IGNORE_CASE).containsMatchIn(xml)) { "GPX refusé : DTD ou entité" }
        val tracks = mutableListOf<MutableList<MutableList<Instant?>>>()
        val flags = mutableSetOf<Flag>()
        val path = mutableListOf<String>(); val text = StringBuilder(64); val pathKey = StringBuilder(64); val pathLens = IntArray(4096); var depth = 0; var current: Instant? = null
        // Coordonnées lues dans le MÊME XML : les heures ne sont rattachées qu'à une géométrie identique (contre-exemple Work, 11/10).
        val coords = mutableListOf<MutableList<MutableList<Pair<Double?, Double?>>>>(); var here: Pair<Double?, Double?> = null to null
        val h = object : DefaultHandler() {
            override fun resolveEntity(publicId: String?, systemId: String?): InputSource = throw SAXException("Entité externe interdite")
            override fun startElement(uri: String, localName: String, qName: String, a: Attributes) {
                path += localName
                if (depth >= pathLens.size) throw SAXException("GPX trop profond")
                pathLens[depth++] = pathKey.length; if (pathKey.isNotEmpty()) pathKey.append('/'); pathKey.append(localName)
                when (pathKey.toString()) {
                    "gpx/trk", "gpx/rte" -> { val t = mutableListOf<MutableList<Instant?>>(); if (localName == "rte") t.add(mutableListOf()); tracks.add(t)
                        coords.add(mutableListOf<MutableList<Pair<Double?, Double?>>>().also { c -> if (localName == "rte") c.add(mutableListOf()) }) }
                    "gpx/trk/trkseg" -> { tracks.last().add(mutableListOf()); coords.last().add(mutableListOf()) }
                    "gpx/trk/trkseg/trkpt", "gpx/rte/rtept" -> { current = null; here = a.getValue("lat")?.trim()?.toDoubleOrNull() to a.getValue("lon")?.trim()?.toDoubleOrNull() }
                }
                text.setLength(0)
            }
            override fun characters(ch: CharArray, start: Int, length: Int) { if (text.length < 64) text.append(ch, start, minOf(length, 64 - text.length)) }
            override fun endElement(uri: String, localName: String, qName: String) {
                when (pathKey.toString()) {
                    "gpx/trk/trkseg/trkpt/time", "gpx/rte/rtept/time" -> current = parse(text.toString().trim(), flags)
                    "gpx/trk/trkseg/trkpt", "gpx/rte/rtept" -> { tracks.last().last().add(current); coords.last().last().add(here) }
                }
                path.removeAt(path.lastIndex); pathKey.setLength(pathLens[--depth])
            }
        }
        SAXParserFactory.newInstance().apply { isNamespaceAware = true }.newSAXParser().parse(ByteArrayInputStream(xml.toByteArray()), h)
        // Alignement sur l'import : mêmes traces, tronçons non vides, nombres de points égaux.
        val kept = tracks.map { t -> t.filter { it.isNotEmpty() } }
        val keptCoords = coords.map { t -> t.filter { it.isNotEmpty() } }
        val aligned = kept.size == imported.size && kept.zip(imported).withIndex().all { (i, tr) -> val (t, r) = tr
            val segs = r.segments.ifEmpty { listOf(r.points) }
            t.size == segs.size && t.zip(segs).all { (a, b) -> a.size == b.size } &&
                keptCoords[i].zip(segs).all { (cs, ps) -> cs.zip(ps).all { (c, p) -> c.first != null && c.second != null &&
                    kotlin.math.abs(c.first!! - p.lat) <= 1e-9 && kotlin.math.abs(c.second!! - p.lon) <= 1e-9 } }
        }
        if (!aligned) return Received(emptyList(), emptyList(), flags + Flag.MISALIGNED)
        val all = kept.flatten().flatten()
        if (all.all { it == null }) flags += Flag.NONE_RECEIVED else if (all.any { it == null }) flags += Flag.PARTIAL
        if (all.any { it != null && it.isAfter(importedAt) }) flags += Flag.FUTURE
        if (kept.flatten().any { seg -> seg.filterNotNull().zipWithNext().any { (x, y) -> y.isBefore(x) } }) flags += Flag.NON_MONOTONIC
        return Received(imported.map(OfflineCoverage::geometryKey), kept, flags)
    }

    private fun parse(v: String, flags: MutableSet<Flag>): Instant? = try {
        OffsetDateTime.parse(v).toInstant()
    } catch (e: DateTimeParseException) {
        if (Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?""").matches(v)) flags += Flag.NO_TIMEZONE else flags += Flag.UNPARSABLE
        null
    }
}
