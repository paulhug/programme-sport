package com.programmesport.outing

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Export GPX d'une trace déjà enregistrée. Pas un itinéraire prévu.
 * Le fuseau n'est utilisé que s'il est fourni. Sinon l'heure du nom est UTC, et le nom le dit.
 */
object RecordedTraceExport {
    const val NOT_A_LINE = "Aucune ligne GPS exportable. La trace reste consultable."
    const val NOT_FINISHED = "Terminez la sortie avant l’export. Aucun fichier proposé."
    const val CANCELLED = "Export annulé : aucun fichier écrit."
    const val REFUSED_AFTER_PICKER = "Export refusé : aucune ligne GPS exportable. Aucun octet écrit. Le sélecteur a pu créer un fichier vide : ne le gardez pas."
    const val INTERRUPTED = "Écriture interrompue. Le fichier peut être incomplet : ne le considérez pas comme une trace exportée."
    const val WRITTEN = "Trace GPS exportée. Les coupures restent des coupures. Ce fichier n'est pas une nouvelle activité du journal."

    class Refused(message: String) : IllegalStateException(message)

    data class File(val name: String, val xml: String, val zoneId: String)

    fun exportable(samples: List<GpsSample>, marks: List<OutingMark>): Boolean =
        MeasuredTrace.legs(samples, marks).any { it.size >= 2 }

    /** Même sortie, même nom. Le titre n'y entre pas. */
    fun fileName(id: String, atMs: Long, zone: ZoneId? = null): String {
        require(id.isNotBlank())
        val clock = zone ?: ZoneOffset.UTC
        val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss", Locale.ROOT)
            .format(Instant.ofEpochMilli(atMs).atZone(clock))
        val zoneLabel = if (zone == null) "UTC" else sanitize(zone.id.replace('/', '-')).take(40).ifEmpty { "UTC" }
        val identity = sanitize(id).take(40).ifEmpty { "trace" }
        return "programme-sport-trace-$stamp-$zoneLabel-$identity.gpx"
    }

    fun prepare(id: String, atMs: Long, samples: List<GpsSample>, marks: List<OutingMark>, zone: ZoneId? = null): File {
        if (!exportable(samples, marks)) throw Refused(NOT_A_LINE)
        return File(fileName(id, atMs, zone), RecordedGpx.write(samples, marks), zone?.id ?: "UTC")
    }

    private fun sanitize(value: String) = value.filter { it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' }
}
