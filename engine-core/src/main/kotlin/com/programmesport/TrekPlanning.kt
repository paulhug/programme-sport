package com.programmesport

import kotlin.math.roundToInt

/**
 * Découpage d'un trek en étapes et vigilance factuelle par étape. Calcul pur sur un tracé déjà calculé et des lieux
 * OpenStreetMap déjà reçus : rien n'est deviné, une donnée absente reste dite absente.
 */
object TrekPlanning {
    data class Stage(val index: Int, val points: List<GeoPoint>, val distanceM: Double, val ascentM: Double?, val highPointM: Double?)

    /** Le long d'un tracé, la distance cumulée de chaque point (m). */
    fun cumulative(points: List<GeoPoint>): DoubleArray {
        val c = DoubleArray(points.size)
        for (i in 1 until points.size) c[i] = c[i - 1] + RouteMath.distance(points[i - 1], points[i])
        return c
    }

    /** Découpe en [days] étapes de longueur proche ; chaque étape commence où finit la précédente. */
    fun split(points: List<GeoPoint>, days: Int): List<Stage> {
        if (points.size < 2 || days < 1) return emptyList()
        val c = cumulative(points); val total = c.last()
        val cuts = (1 until days).map { d -> val target = total * d / days; c.indices.minBy { kotlin.math.abs(c[it] - target) } }
        val bounds = (listOf(0) + cuts + points.lastIndex).distinct().sorted()
        return bounds.zipWithNext().mapIndexed { i, (a, b) -> stage(i + 1, points.subList(a, b + 1)) }
    }

    fun stage(index: Int, points: List<GeoPoint>): Stage {
        val c = cumulative(points)
        val ele = points.mapNotNull { it.elevation }.takeIf { it.size == points.size && it.isNotEmpty() }
        val ascent = ele?.zipWithNext()?.sumOf { (a, b) -> (b - a).coerceAtLeast(0.0) }
        return Stage(index, points, c.lastOrNull() ?: 0.0, ascent, ele?.max())
    }

    /** Points d'eau à moins de [corridorM] du tracé, par position le long du tracé (km). */
    fun waterKms(points: List<GeoPoint>, waters: List<GeoPoint>, corridorM: Double = 500.0): List<Double> {
        if (points.size < 2) return emptyList()
        val c = cumulative(points)
        return waters.mapNotNull { w ->
            val i = points.indices.minBy { RouteMath.distance(points[it], w) }
            if (RouteMath.distance(points[i], w) <= corridorM) c[i] / 1000 else null
        }.sorted()
    }

    /** Le plus long tronçon sans eau (km), départ et arrivée comptés comme bornes. */
    fun longestDryKm(totalKm: Double, waterKms: List<Double>): Double =
        (listOf(0.0) + waterKms.filter { it in 0.0..totalKm } + totalKm).zipWithNext { a, b -> b - a }.maxOrNull() ?: totalKm

    /** Litres à emporter pour un tronçon sec : 0,5 L par heure d'effort, arrondi au demi-litre supérieur. */
    fun litresFor(dryKm: Double, totalKm: Double, totalMinutes: Int): Double {
        val hours = if (totalKm <= 0) 0.0 else dryKm / totalKm * totalMinutes / 60.0
        return (kotlin.math.ceil(hours * 0.5 * 2) / 2).coerceAtLeast(0.5)
    }

    fun km(m: Double) = "%.1f".format(java.util.Locale.FRANCE, m / 1000)

    /** La vigilance d'une étape, en phrases courtes. [lodgingNearEnd] : nom de l'hébergement à moins de 1 km de la fin, s'il y en a un. */
    fun warnings(stage: Stage, minutes: Int, lodgingNearEnd: String?, lodgingKnown: Boolean, waters: List<GeoPoint>?,
        sunsetMarginMin: Long?): List<String> {
        val out = mutableListOf<String>()
        out += when {
            !lodgingKnown -> "Hébergement en fin d'étape : recherche OpenStreetMap indisponible, vérifie avant de partir."
            lodgingNearEnd != null -> "Fin d'étape : $lodgingNearEnd à moins de 1 km (cartographié, ouverture non vérifiée)."
            else -> "Aucun hébergement trouvé à moins de 1 km de la fin d'étape : prévoir tente et duvet."
        }
        val totalKm = stage.distanceM / 1000
        if (waters == null) out += "Eau : recherche OpenStreetMap indisponible ; prévois toute ton eau."
        else {
            val dry = longestDryKm(totalKm, waterKms(stage.points, waters))
            out += if (dry > 10) "Jusqu'à ${"%.1f".format(java.util.Locale.FRANCE, dry)} km sans point d'eau cartographié : emporter " +
                "${"%.1f".format(java.util.Locale.FRANCE, litresFor(dry, totalKm, minutes)).removeSuffix(",0")} L ou un purificateur."
            else "Eau : au plus ${"%.1f".format(java.util.Locale.FRANCE, dry)} km entre deux points d'eau cartographiés."
        }
        if (stage.ascentM != null) out += "D+ ${stage.ascentM.roundToInt()} m" + (stage.highPointM?.let { ", point haut ${it.roundToInt()} m" } ?: "") + "."
        sunsetMarginMin?.let { m ->
            out += if (m >= 60) "Arrivée estimée $m min avant le coucher du soleil (départ 8 h)."
                else if (m >= 0) "Arrivée juste avant la nuit ($m min de marge, départ 8 h) : pars plus tôt ou prends une frontale."
                else "Arrivée estimée ${-m} min après le coucher du soleil (départ 8 h) : raccourcis l'étape ou pars plus tôt."
        }
        return out
    }

    /** Km par jour par défaut selon la pratique (randonnée 20, vélo 80, bikepacking 70). */
    fun defaultKmPerDay(pratique: String): Double = when (pratique) { "velo" -> 80.0; "bikepacking" -> 70.0; "trail" -> 30.0; else -> 20.0 }

    /** Longueur à vol d'oiseau de la ligne départ → via → arrivée (m). */
    fun lineLengthM(anchors: List<GeoPoint>): Double = anchors.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) }

    /** Le point situé à [fraction] (0..1) de la ligne des points d'ancrage, interpolé sur le segment qui le contient. */
    fun along(anchors: List<GeoPoint>, fraction: Double): GeoPoint {
        val total = lineLengthM(anchors); if (anchors.size < 2 || total <= 0) return anchors.first()
        var rest = fraction.coerceIn(0.0, 1.0) * total
        for ((a, b) in anchors.zipWithNext()) {
            val d = RouteMath.distance(a, b)
            if (rest <= d) { val t = if (d == 0.0) 0.0 else rest / d; return GeoPoint(a.lat + (b.lat - a.lat) * t, a.lon + (b.lon - a.lon) * t) }
            rest -= d
        }
        return anchors.last()
    }

    /** Nombre de jours conseillé : la ligne allongée de 25 % (détours des chemins), divisée par les km par jour. */
    fun suggestedDays(anchors: List<GeoPoint>, kmPerDay: Double): Int =
        kotlin.math.ceil(lineLengthM(anchors) * 1.25 / 1000 / kmPerDay).toInt().coerceIn(1, 60)
}
