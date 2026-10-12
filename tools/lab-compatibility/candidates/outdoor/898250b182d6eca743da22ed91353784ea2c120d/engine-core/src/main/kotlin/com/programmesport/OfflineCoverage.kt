package com.programmesport

/**
 * Couverture d'un paquet hors ligne existant pour l'itinéraire COURANT (mandat §3.C : « paquet couvrant
 * la nouvelle route ou devenu périmé », « refus des annonces de couverture non vérifiées »).
 *
 * Seule l'emprise (`manifest.bounds`) est vérifiée : être dans l'emprise ne prouve pas que chaque couche
 * contient des objets, ni que les données sont à jour. Un paquet préparé pour un autre tracé est dit tel.
 * Une emprise `MapBounds` ne franchit pas l'antiméridien : une portion au-delà est déclarée non couverte.
 */
object OfflineCoverage {
    enum class Status { COVERED_SAME_ROUTE, COVERED_ROUTE_CHANGED, PARTIAL, NOT_COVERED }

    data class Portion(val leg: Int, val fromM: Double, val toM: Double)

    data class Result(val status: Status, val coveredFraction: Double, val uncovered: List<Portion>, val noticeFr: String)

    /**
     * Empreinte de la GÉOMÉTRIE seule (tronçons et points au micro-degré, SHA-256). Les métadonnées de demande
     * (forme, étapes, mode) relèvent de `RouteFreshness` : un même tracé réimporté depuis un GPX garde la même clé.
     */
    fun geometryKey(route: RunningRoute): String {
        // Même texte canonique qu'avant (« lat,lon » en millionièmes, « ; » entre points, « / » entre tronçons), construit sans
        // String.format (−90 % d'allocations mesurées, indépendant de la locale) : clés déjà stockées inchangées.
        val sb = StringBuilder()
        RouteMath.segments(route).forEachIndexed { i, s -> if (i > 0) sb.append('/')
            s.forEachIndexed { j, p -> if (j > 0) sb.append(';'); sb.append(Math.round(p.lat * 1e6)).append(',').append(Math.round(p.lon * 1e6)) } }
        val text = sb.toString()
        return java.security.MessageDigest.getInstance("SHA-256").digest(text.encodeToByteArray()).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
    }

    fun check(manifest: OfflineMapManifest, current: RunningRoute, stepM: Double = 25.0): Result {
        require(stepM in 1.0..500.0)
        val legs = RouteMath.segments(current)
        val uncovered = mutableListOf<Portion>()
        var total = 0.0
        var inside = 0.0
        legs.forEachIndexed { i, leg ->
            var at = 0.0
            var open: Double? = null
            leg.zipWithNext().forEach { (a, b) ->
                val len = RouteMath.distance(a, b)
                val n = maxOf(1, kotlin.math.ceil(len / stepM).toInt())
                for (k in 0 until n) {
                    val t0 = k.toDouble() / n; val t1 = (k + 1).toDouble() / n
                    val p0 = lerp(a, b, t0); val p1 = lerp(a, b, t1)
                    val piece = len / n
                    val ok = manifest.bounds.contains(p0) && manifest.bounds.contains(p1)
                    total += piece
                    if (ok) { inside += piece; open?.let { uncovered += Portion(i, it, at + piece * k); open = null } }
                    else if (open == null) open = at + piece * k
                }
                at += len
            }
            open?.let { uncovered += Portion(i, it, at) }
        }
        val fraction = if (total <= 0) 0.0 else inside / total
        val same = geometryKey(manifest.route) == geometryKey(current)
        val status = when {
            uncovered.isEmpty() && same -> Status.COVERED_SAME_ROUTE
            uncovered.isEmpty() -> Status.COVERED_ROUTE_CHANGED
            inside > 0 -> Status.PARTIAL
            else -> Status.NOT_COVERED
        }
        val notice = when (status) {
            Status.COVERED_SAME_ROUTE -> "Carte hors ligne préparée pour ce tracé : emprise vérifiée, contenu et fraîcheur des données non garantis."
            Status.COVERED_ROUTE_CHANGED -> "Le tracé a changé depuis la préparation de la carte ; il reste dans son emprise, mais le paquet n’a pas été préparé pour lui."
            Status.PARTIAL -> "Une partie du tracé (${"%.0f".format(java.util.Locale.ROOT, (1 - fraction) * 100)} %) sort de la carte hors ligne ; préparez une nouvelle carte avant de partir."
            Status.NOT_COVERED -> "Ce tracé n’est pas couvert par la carte hors ligne."
        }
        return Result(status, fraction, uncovered, notice)
    }

    /** Interpolation par le plus court chemin en longitude (une arête qui franchit 180° ne passe pas par 0°). */
    private fun lerp(a: GeoPoint, b: GeoPoint, t: Double): GeoPoint {
        var d = b.lon - a.lon
        if (d > 180) d -= 360 else if (d < -180) d += 360
        var lon = a.lon + d * t
        if (lon > 180) lon -= 360 else if (lon < -180) lon += 360
        return GeoPoint(a.lat + (b.lat - a.lat) * t, lon)
    }
}
