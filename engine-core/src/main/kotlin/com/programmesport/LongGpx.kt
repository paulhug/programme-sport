package com.programmesport

import java.math.BigDecimal
import java.util.UUID

/**
 * Réception du GPX long (laboratoire PR #25, `GpxFormatAdapt.writeParts` / `readParts`).
 * L'identité du lot, l'ordre et les segments sans géométrie sont dans le fichier.
 * [read] et [readFiles] n'utilisent pas les champs mémoire de [Part] : après fermeture,
 * les octets suffisent. Un lot incomplet, doublé, étranger ou incohérent n'est pas assemblé.
 * Aucune droite n'est ajoutée. Aucun point de géométrie n'est retiré. Pas de Douglas-Peucker.
 */
object LongGpx {
    const val MAX_POINTS = 20_000

    data class Part(
        val index: Int,
        val count: Int,
        val lot: String,
        val bytes: ByteArray,
        val pointCount: Int,
        /** Le premier tronçon de géométrie continue la partie précédente. */
        val overlapsPrevious: Boolean,
        /** La partie commence par un segment sans géométrie, ou par un nouveau tronçon. */
        val gapBefore: Boolean,
    )

    data class Exchange(
        val pointCount: Int,
        val distanceM: Double,
        val parts: List<Part>,
        /** Séquence d'origine, y compris les listes vides (trous). Null si l'assemblage est refusé. */
        val rejoined: List<List<GeoPoint>>?,
        val noticesFr: List<String>,
    ) {
        val straightLinesAdded: Boolean
            get() = rejoined != null && rejoined.sumOf { length(it) } > distanceM + 1.0
    }

    /**
     * Export encore en cours. [saved] compte les fichiers déjà écrits.
     * [cancelled] ou [saved] inférieur au nombre de parties : ce n'est pas un export complet.
     */
    data class Session(
        val bytes: List<ByteArray>,
        val names: List<String>,
        val saved: Int,
        val cancelled: Boolean,
        /** Raison de refus, prioritaire sur un texte qui parlerait d'un export en cours. */
        val refusal: String? = null,
    ) {
        val complete: Boolean get() = refusal == null && !cancelled && bytes.isNotEmpty() && saved == bytes.size
        fun pendingName(): String? = if (refusal == null && !cancelled && saved < names.size) names[saved] else null

        fun acknowledgeSaved(): Session {
            require(refusal == null && !cancelled && saved < bytes.size)
            return copy(saved = saved + 1)
        }

        fun cancel(): Session = copy(cancelled = true)

        fun noticeFr(): String = refusal ?: when {
            bytes.isEmpty() -> "Pas de tracé exportable : aucune géométrie n'est inventée."
            cancelled && saved == 0 -> "Export annulé : aucune partie enregistrée. Le parcours n'est pas exporté."
            cancelled -> "Export interrompu : $saved partie(s) sur ${bytes.size} enregistrée(s). Ce n'est pas un export complet."
            saved == 0 -> "Export en ${bytes.size} partie(s). Enregistrez la partie 1/${bytes.size}. Rien n'est encore complet."
            complete -> "Export en ${bytes.size} partie(s) enregistrée(s). Aucune activité réalisée n'a été créée."
            else -> "Partie $saved/${bytes.size} enregistrée. Enregistrez la partie ${saved + 1}/${bytes.size}. L'export n'est pas terminé."
        }
    }

    /** Vrai si l'export historique d'un seul fichier (`RouteMath.gpx` via `RouteMath.valid`) ne peut pas porter ce parcours. */
    fun needsParts(route: RunningRoute): Boolean {
        val segs = route.segments.ifEmpty { listOf(route.points) }
        return segs.any { it.size < 2 } || segs.sumOf { it.size } > MAX_POINTS || !RouteMath.valid(route)
    }

    fun session(exchange: Exchange, stem: String = "programme-sport-parcours"): Session {
        val count = exchange.parts.size
        val names = exchange.parts.map { part ->
            if (count <= 1) "$stem-${part.lot}.gpx" else "$stem-${part.lot}-partie-${part.index}-sur-$count.gpx"
        }
        return Session(exchange.parts.map { it.bytes }, names, saved = 0, cancelled = false)
    }

    fun exchange(segments: List<List<GeoPoint>>, name: String = "Parcours prévu"): Exchange {
        val real = segments.map { it.toList() }
        if (real.any { it.size == 1 || it.any { point -> !point.valid() } }) {
            return Exchange(real.sumOf { it.size }, 0.0, emptyList(), null,
                listOf("Géométrie non exportable : point isolé ou invalide. Aucun point n’est retiré pour forcer l’export."))
        }
        val usable = real.filter { it.size >= 2 }
        val holes = real.count { it.size < 2 }
        if (usable.sumOf { it.size } < 2) {
            return Exchange(
                real.sumOf { it.size },
                0.0,
                emptyList(),
                if (real.isEmpty()) emptyList() else null,
                listOf("Pas de tracé reçu : aucune géométrie n'est inventée."),
            )
        }
        val distance = usable.sumOf { length(it) }
        val lot = lotOf(real)
        val files = plan(real)
        val safeName = name.trim().take(160).ifBlank { "Parcours prévu" }
        val parts = files.mapIndexed { i, body ->
            val xml = write(safeName, lot, i + 1, files.size, body)
            val bytes = xml.toByteArray(Charsets.UTF_8)
            check(bytes.size <= GpxImport.MAX_BYTES) { "Partie ${i + 1} : ${bytes.size} octets > ${GpxImport.MAX_BYTES}" }
            val parsed = GpxImport.parse(bytes, 0).single()
            val polys = body.filterIsInstance<Poly>()
            check(parsed.segments == polys.map { it.points }) { "Partie ${i + 1} : la géométrie relue n'est pas celle écrite" }
            check(parsed.imported && parsed.durationEstimateSeconds == null)
            check(parsed.notes.any { it.contains("ne deviennent pas une activité réalisée") })
            check(!xml.contains("<time>"))
            Part(
                index = i + 1,
                count = files.size,
                lot = lot,
                bytes = bytes,
                pointCount = polys.sumOf { it.points.size },
                overlapsPrevious = polys.firstOrNull()?.continues == true,
                gapBefore = body.firstOrNull() is Hole || (i > 0 && polys.firstOrNull()?.continues != true),
            )
        }
        val back = readFiles(parts.map { it.bytes })
        val notices = buildList {
            add("Export en ${parts.size} partie(s), lot $lot : aucun point de géométrie retiré, aucun raccourci ajouté.")
            if (holes > 0) add("$holes segment(s) sans géométrie : leur place est dans le fichier, aucun raccord n'est ajouté.")
            if (back == null) add("Découpage produit, mais l'assemblage a été refusé. Rien n'est inventé à la place.")
        }
        return Exchange(usable.sumOf { it.size }, distance, parts, back, notices)
    }

    /** Assemblage depuis les objets [Part]. Seuls les octets comptent : un lot ou un index modifié en mémoire est ignoré. */
    fun read(parts: List<Part>): List<List<GeoPoint>>? = readFiles(parts.map { it.bytes })

    /** Relit des fichiers fermés. Les trous reviennent à leur place dans la séquence.
     * Null : rien n'est assemblé (partie manquante, double, étrangère, corrompue).
     */
    fun readFiles(files: List<ByteArray>): List<List<GeoPoint>>? {
        if (files.isEmpty()) return emptyList()
        val opened = files.map { open(it) ?: return null }
        if (opened.map { it.lot }.distinct().size != 1) return null
        val count = opened.first().count
        if (count < 1 || opened.size != count || opened.any { it.count != count }) return null
        if (opened.map { it.index }.sorted() != (1..count).toList()) return null
        val out = mutableListOf<MutableList<GeoPoint>>()
        for (file in opened.sortedBy { it.index }) {
            val pending = ArrayDeque(file.geometry)
            for (token in file.suite.split(',')) {
                when (token) {
                    "H" -> out.add(mutableListOf())
                    "P" -> {
                        val geometry = pending.removeFirstOrNull() ?: return null
                        if (geometry.size < 2) return null
                        out.add(geometry.toMutableList())
                    }
                    "C" -> {
                        val geometry = pending.removeFirstOrNull() ?: return null
                        val previous = out.lastOrNull()
                        if (previous == null || previous.isEmpty() || geometry.size < 2 || geometry.first() != previous.last()) {
                            return null
                        }
                        previous.addAll(geometry.drop(1))
                    }
                    else -> return null
                }
            }
            if (pending.isNotEmpty()) return null
        }
        return out.map { it.toList() }
    }

    /** Vrai si ces octets portent l'identité de lot écrite par [exchange]. Un GPX ordinaire ne l'est pas. */
    fun isClosedPart(bytes: ByteArray): Boolean = runCatching {
        Regex("<keywords>[^<]*programme-sport-partie=").containsMatchIn(bytes.decodeToString(throwOnInvalidSequence = true))
    }.getOrDefault(false)

    /**
     * Reconstruit le parcours prévu depuis les octets des fichiers, après fermeture.
     * Une partie manquante, double, étrangère ou illisible n'est pas complétée.
     */
    fun restore(files: List<ByteArray>, name: String, travel: TravelMode, at: Long): RunningRoute {
        require(files.isNotEmpty()) { "Import annulé : aucune partie lue. Rien n’est assemblé." }
        val segments = readFiles(files)
            ?: throw IllegalArgumentException(
                "Parties manquantes, en double, étrangères ou illisibles : rien n’est assemblé.",
            )
        return plannedRoute(segments, name, travel, at)
            ?: throw IllegalArgumentException("Pas de tracé reçu : aucune géométrie n’est inventée.")
    }

    /** Parcours prévu reconstruit. Les trous restent des segments vides. Jamais une activité réalisée. */
    fun plannedRoute(segments: List<List<GeoPoint>>, name: String, travel: TravelMode, at: Long): RunningRoute? {
        val usable = segments.filter { it.size >= 2 }
        val origin = usable.firstOrNull()?.firstOrNull() ?: return null
        val points = segments.flatten()
        if (points.size < 2) return null
        val distance = usable.sumOf { length(it) }
        if (!distance.isFinite() || distance !in 1.0..1_000_000.0) return null
        val elevations = usable.map { RouteMath.ascent(it) }
        val holes = segments.count { it.size < 2 }
        return RunningRoute(
            id = UUID.randomUUID().toString(),
            name = name.trim().take(160).ifBlank { "Parcours prévu" },
            origin = origin,
            points = points,
            distanceM = distance,
            requestedDistanceM = null,
            durationEstimateSeconds = null,
            ascentM = if (elevations.all { it != null }) elevations.sumOf { it!! } else null,
            mode = RunMode.EASY,
            source = "Fichier GPX importé",
            computedAt = at,
            notes = listOf(
                "Distance mesurée sur les points du fichier. Accès, revêtement et continuité non vérifiés.",
                "$holes segment(s) sans géométrie conservé(s), sans raccord ajouté. Les horodatages ne deviennent pas une activité réalisée.",
            ),
            segments = segments,
            imported = true,
            closed = false,
            travel = travel,
        )
    }

    private class Poly(val points: List<GeoPoint>, val continues: Boolean)
    private object Hole

    private data class Opened(val index: Int, val count: Int, val lot: String, val suite: String, val geometry: List<List<GeoPoint>>)

    private fun open(bytes: ByteArray): Opened? {
        val xml = runCatching { bytes.decodeToString(throwOnInvalidSequence = true) }.getOrNull() ?: return null
        val keywords = Regex("<keywords>([^<]*)</keywords>").find(xml)?.groupValues?.get(1) ?: return null
        val header = Regex("""programme-sport-partie=(\d+)/(\d+);lot=([0-9a-f]{16});suite=([PHC](?:,[PHC])*)""").find(keywords) ?: return null
        val index = header.groupValues[1].toIntOrNull() ?: return null
        val count = header.groupValues[2].toIntOrNull() ?: return null
        if (index !in 1..count || count > 10_000) return null
        val geometry = runCatching { GpxImport.parse(bytes, 0).single().segments }.getOrNull() ?: return null
        return Opened(index, count, header.groupValues[3], header.groupValues[4], geometry)
    }

    private fun plan(segments: List<List<GeoPoint>>): List<List<Any>> {
        val files = mutableListOf<MutableList<Any>>()
        var file = mutableListOf<Any>()
        var used = 0
        fun geometry(body: List<Any>) = body.filterIsInstance<Poly>()
        fun flush() {
            if (geometry(file).isEmpty()) return
            files += file
            file = mutableListOf()
            used = 0
        }
        for (seg in segments) {
            if (seg.size < 2) {
                file += Hole
                continue
            }
            var index = 0
            var piece = 0
            while (index < seg.size) {
                val continues = piece > 0
                var capacity = MAX_POINTS - used
                var maxNew = if (continues) capacity - 1 else capacity
                if (maxNew < (if (continues) 1 else 2)) {
                    flush()
                    capacity = MAX_POINTS - used
                    maxNew = if (continues) capacity - 1 else capacity
                }
                if (maxNew < 1) break
                var take = minOf(maxNew, seg.size - index)
                // Un dernier pas plus court qu'un mètre ne forme pas une partie que GpxImport peut relire.
                // On laisse davantage de points réels pour la suite : rien n'est inventé, rien n'est retiré.
                val minimum = if (continues) 1 else 2
                while (take > minimum && index + take < seg.size &&
                    length(seg.subList(index + take - 1, seg.size)) < 1.0
                ) {
                    take--
                }
                val start = if (continues) index - 1 else index
                val slice = seg.subList(start, index + take).toList()
                require(slice.size in 2..MAX_POINTS)
                require(length(slice) >= 1.0) { "Tronçon trop court pour être relu sans inventer de points" }
                file += Poly(slice, continues)
                used += slice.size
                index += take
                piece++
            }
        }
        if (geometry(file).isNotEmpty()) files += file
        else if (file.isNotEmpty() && files.isNotEmpty()) files.last().addAll(file)
        return files
    }

    private fun write(name: String, lot: String, index: Int, count: Int, body: List<Any>): String {
        fun decimal(value: Double) = BigDecimal.valueOf(value).toPlainString()
        val suite = body.joinToString(",") { atom ->
            when (atom) {
                is Hole -> "H"
                is Poly -> if (atom.continues) "C" else "P"
                else -> error("atome")
            }
        }
        val keywords = "programme-sport-partie=$index/$count;lot=$lot;suite=$suite"
        val tracks = body.filterIsInstance<Poly>().joinToString("") { poly ->
            val points = poly.points.joinToString("") { p ->
                val ele = p.elevation?.let { "<ele>${decimal(it)}</ele>" } ?: ""
                "<trkpt lat=\"${decimal(p.lat)}\" lon=\"${decimal(p.lon)}\">$ele</trkpt>"
            }
            "<trkseg>$points</trkseg>"
        }
        val desc = "Parcours prévu, non réalisé. $keywords"
        return """<?xml version="1.0" encoding="UTF-8"?>
<gpx version="1.1" creator="Programme Sport" xmlns="http://www.topografix.com/GPX/1/1"><metadata><keywords>${xml(keywords)}</keywords><desc>${xml(desc)}</desc></metadata><trk><name>${xml(name)}</name>$tracks</trk></gpx>"""
    }

    private fun xml(s: String): String {
        val out = StringBuilder(s.length)
        for (ch in s) {
            when (ch) {
                '&' -> out.append('&').append("amp;")
                '<' -> out.append('&').append("lt;")
                '>' -> out.append('&').append("gt;")
                '"' -> out.append('&').append("quot;")
                '\'' -> out.append('&').append("apos;")
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    private fun lotOf(segments: List<List<GeoPoint>>): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        fun number(value: Long) { digest.update(java.nio.ByteBuffer.allocate(8).putLong(value).array()) }
        number(segments.size.toLong())
        segments.forEach { points ->
            number(points.size.toLong()) // La même géométrie avec d'autres coupures n'est pas le même lot.
            points.forEach { p ->
                number(p.lat.toRawBits()); number(p.lon.toRawBits())
                number(if (p.elevation == null) 0L else 1L)
                p.elevation?.let { number(it.toRawBits()) }
            }
        }
        return digest.digest().take(8).joinToString("") { "%02x".format(it.toInt() and 255) }
    }

    private fun length(points: List<GeoPoint>) =
        points.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) }
}
