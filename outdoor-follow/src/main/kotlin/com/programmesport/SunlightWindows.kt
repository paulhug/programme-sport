package com.programmesport

import java.time.Instant
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lever et coucher du soleil astronomiques (contrat OUTDOOR-2027 §7 « Avant de partir ») :
 * coucher au point de départ, « partez avant HH:MM pour finir de jour », sortie de nuit dite.
 *
 * Pur, déterministe, sans réseau ni horloge interne : le temps UTC est reçu, le résultat est
 * rendu en UTC — Work l'affiche dans le fuseau du téléphone. Position solaire apparente selon
 * Meeus (ch. 22 et 25, séries tronquées ; les mêmes que suncalc.js, licence BSD-2, crossées
 * ici par test à ±1 min sur sept cas de référence) ; temps sidéral Greenwich Meeus 12.4.
 * La météo réelle, la neige et la visibilité ne sont pas modélisées : « finir de jour » est
 * astronomique, pas une promesse de lumière.
 *
 * La journée astronomique est ancrée sur le **midi solaire local** (transit), pas sur le jour
 * civil UTC : près de l'antiméridien, lever et coucher du même jour local traversent minuit UTC.
 * Lever = dernier passage montant avant le transit, coucher = premier passage descendant après.
 * Le balayage horaire de l'élévation réelle + bissection traite sans cas particulier un
 * événement qui traverse minuit, un jour polaire ou une nuit polaire.
 */
object SunlightWindows {
    /** Zone atmosphérique standard du coucher/lever apparent (degrés), comme suncalc `sunrise`. */
    const val HORIZON_DEG = 90.833

    const val HOUR_MILLIS: Long = 3_600_000L
    const val DAY_MILLIS: Long = 86_400_000L
    private const val J1970 = 2440588.0
    private const val J2000 = 2451545.0
    private const val BISECTION_STEPS = 14

    /** Une journée astronomique : lever et coucher du même jour local (peuvent traverser minuit UTC). */
    data class DayWindow(
        val sunriseUtcMillis: Long? = null,
        val sunsetUtcMillis: Long? = null,
        val polarDay: Boolean = false,
        val polarNight: Boolean = false,
    ) {
        val known: Boolean get() = polarDay || polarNight || (sunriseUtcMillis != null && sunsetUtcMillis != null)
    }

    /**
     * Plan de lumière pour un départ : lever/coucher encadrant le départ, et — si une durée
     * estimée est reçue — la conclusion honnête : finir de jour (astronomique), sortir de nuit
     * dès le départ, ou « impossible de conclure » (durée inconnue). `latestDepartureUtcMillis`
     * est le dernier départ qui finit au coucher ; il peut être déjà passé (« il fallait partir avant »).
     */
    data class Plan(
        val sunriseUtcMillis: Long?,
        val sunsetUtcMillis: Long?,
        val polarDay: Boolean,
        val polarNight: Boolean,
        val durationSeconds: Int?,
        val finishesInDaylight: Boolean?,
        val departsInNight: Boolean?,
        val latestDepartureUtcMillis: Long?,
        val noteFr: String,
    )

    /** Jours juliens depuis J2000 (UTC ; la correction TT−UT ≈ 69 s est négligeable pour le Soleil). */
    private fun daysSinceJ2000(utcMillis: Long): Double = utcMillis / 86_400_000.0 - 0.5 + J1970 - J2000

    /** Ascension droite et déclinaison apparentes du Soleil (Meeus 25.2–25.8), radians. */
    private fun sunCoords(days: Double): Pair<Double, Double> {
        val t = days / 36525.0
        val l0 = Math.toRadians(280.46646 + t * (36000.76983 + t * 0.0003032))
        val m = Math.toRadians(357.52911 + t * (35999.05029 - t * 0.0001537))
        val sinM = sin(m)
        val cosM = cos(m)
        val c = Math.toRadians(
            (1.914602 - t * (0.004817 + t * 0.000014)) * sinM +
                (0.019993 - 0.000101 * t) * 2 * sinM * cosM +
                0.000289 * sinM * (3 - 4 * sinM * sinM)
        )
        val omega = Math.toRadians(125.04 - 1934.136 * t)
        val lon = l0 + c - Math.toRadians(0.00569 + 0.00478 * sin(omega))
        val e = Math.toRadians(23.439291 - t * (0.0130042 + t * (0.00000016 - t * 0.000000504))) +
            Math.toRadians(0.00256) * cos(omega)
        val ra = atan2(cos(e) * sin(lon), cos(lon))
        val dec = asin(sin(e) * sin(lon))
        return ra to dec
    }

    /** Temps sidéral moyen local (Meeus 12.4, terme linéaire), radians : la longitude EST s'ajoute. */
    private fun siderealRad(days: Double, lon: Double): Double =
        Math.toRadians(280.46061837 + 360.98564736629 * days) + Math.toRadians(lon)

    /** Élévation du centre du soleil au-dessus de l'horizon (degrés) à l'instant `utcMillis`. */
    fun elevationDeg(lat: Double, lon: Double, utcMillis: Long): Double {
        require(lat in -90.0..90.0 && lon in -180.0..180.0)
        val d = daysSinceJ2000(utcMillis)
        val (ra, dec) = sunCoords(d)
        val h = siderealRad(d, lon) - ra
        val z = sin(Math.toRadians(lat)) * sin(dec) + cos(Math.toRadians(lat)) * cos(dec) * cos(h)
        return Math.toDegrees(asin(z.coerceIn(-1.0, 1.0)))
    }

    /** Écart signé (degrés) entre l'élévation et l'horizon apparent. */
    private fun horizonGap(lat: Double, lon: Double, utcMillis: Long): Double =
        elevationDeg(lat, lon, utcMillis) - (90.0 - HORIZON_DEG)

    /**
     * Premier passage de l'horizon dans `[fromUtcMillis, toUtcMillis)` dans le sens `rising`
     * (montant : lever ; descendant : coucher), ou null. Balayage horaire puis bissection.
     */
    fun firstCrossing(lat: Double, lon: Double, fromUtcMillis: Long, toUtcMillis: Long, rising: Boolean): Long? {
        var previousAt = fromUtcMillis
        var previous = horizonGap(lat, lon, previousAt)
        var t = fromUtcMillis
        while (t < toUtcMillis) {
            t = minOf(t + HOUR_MILLIS, toUtcMillis)
            val current = horizonGap(lat, lon, t)
            val crossed = if (rising) previous < 0.0 && current >= 0.0 else previous >= 0.0 && current < 0.0
            if (crossed) {
                var lo = previousAt
                var hi = t
                repeat(BISECTION_STEPS) {
                    val mid = (lo + hi) / 2
                    val g = horizonGap(lat, lon, mid)
                    val below = if (rising) g < 0.0 else g >= 0.0
                    if (below) lo = mid else hi = mid
                }
                return (lo + hi) / 2
            }
            previousAt = t
            previous = current
        }
        return null
    }

    /** Dernier passage de l'horizon dans `(fromUtcMillis, toUtcMillis]` dans le sens `rising`, ou null. */
    private fun lastCrossing(lat: Double, lon: Double, fromUtcMillis: Long, toUtcMillis: Long, rising: Boolean): Long? {
        var last = firstCrossing(lat, lon, fromUtcMillis, toUtcMillis, rising) ?: return null
        while (true) {
            val next = firstCrossing(lat, lon, last + HOUR_MILLIS, toUtcMillis, rising) ?: break
            last = next
        }
        return last
    }

    /** Angle ramené dans (-PI, PI]. */
    private fun wrapPi(a: Double): Double {
        var r = a
        val twoPi = 2 * PI
        r -= twoPi * kotlin.math.round(r / twoPi)
        return r
    }

    /**
     * Midi solaire local (transit) du jour le plus proche de `utcMillis` : l'angle horaire
     * local est ramené à zéro par itération (Meeus 15.2 ; dH/dd ≈ 2π/jour). Sans balayage :
     * deux transits encadrent toujours l'ancre, celui le plus proche est rendu, même près de
     * l'antiméridien ou d'un jour polaire.
     */
    fun solarNoonUtcMillis(lat: Double, lon: Double, utcMillis: Long): Long {
        val d0 = daysSinceJ2000(utcMillis)
        // Transit du jour solaire contenant l'ancre, comme suncalc.js (`solarDayTransit`) :
        // le transit le plus proche est d'abord approché par round(toDays(ancre) − J0 −
        // lon/2π) + J0 + lon/2π (arrondi arithmétique half-up : l'ancre exactement à
        // mi-chemin de deux transits désigne la journée qui vient), puis raffiné par trois
        // itérations de l'angle horaire nul (Meeus 15.2 ; dH/dd ≈ 2π/jour). À l'antiméridien,
        // le jour solaire local est décalé du jour civil UTC : lever et coucher peuvent
        // traverser minuit UTC.
        val lw = -Math.toRadians(lon)
        val lonOffset = 0.0009 + lw / (2 * PI)
        var t = kotlin.math.floor(d0 - lonOffset + 0.5) + lonOffset
        repeat(3) {
            val (ra, _) = sunCoords(t)
            val h = wrapPi(siderealRad(t, lon) - ra)
            t -= h / (2 * PI)
        }
        return ((t + J2000 - J1970 + 0.5) * 86_400_000.0).toLong()
    }

    /**
     * Journée astronomique locale contenant `utcMillis` : lever du matin local (dernier passage
     * montant avant le transit) et coucher du soir local (premier passage descendant après).
     * Les instants rendus peuvent traverser minuit UTC près de l'antiméridien.
     */
    fun dayWindow(lat: Double, lon: Double, utcMillis: Long): DayWindow {
        val noon = solarNoonUtcMillis(lat, lon, utcMillis)
        val sunrise = lastCrossing(lat, lon, noon - DAY_MILLIS, noon, rising = true)
        val sunset = firstCrossing(lat, lon, noon, noon + DAY_MILLIS, rising = false)
        if (sunrise == null && sunset == null) {
            val gap = horizonGap(lat, lon, noon)
            return if (gap >= 0.0) DayWindow(polarDay = true) else DayWindow(polarNight = true)
        }
        return DayWindow(sunrise, sunset)
    }

    /**
     * Plan de lumière d'une sortie : lever/coucher encadrant le départ (le coucher est le
     * premier après le départ ; le lever sert au repérage jour/nuit du départ). Sans durée
     * estimée, rien n'est conclu sur l'arrivée — « durée non estimée » est dit tel quel.
     */
    fun plan(lat: Double, lon: Double, departUtcMillis: Long, durationSeconds: Int?): Plan {
        require(durationSeconds == null || durationSeconds > 0) { "Durée estimée invalide" }
        val noon = solarNoonUtcMillis(lat, lon, departUtcMillis)
        val sunset = firstCrossing(lat, lon, maxOf(departUtcMillis, noon - DAY_MILLIS), noon + 2 * DAY_MILLIS, rising = false)
        val sunrise = lastCrossing(lat, lon, noon - DAY_MILLIS, minOf(departUtcMillis, noon), rising = true)
        val departsInNight = horizonGap(lat, lon, departUtcMillis) < 0.0
        if (sunrise == null && sunset == null) {
            val polarDay = !departsInNight
            val note = if (polarDay) "Le soleil ne se couche pas (jour polaire) : la fin de jour n'a pas de borne astronomique."
            else "Nuit polaire : le soleil ne se lève pas ; la sortie commence et finit de nuit."
            return Plan(null, null, polarDay, !polarDay, durationSeconds, null, departsInNight, null, note)
        }
        val durationMs = durationSeconds?.let { it * 1000L }
        val finish = durationMs?.let { departUtcMillis + it }
        // Correctif CE4 (Grok, autorisé par le propriétaire) : un départ de nuit ne se compare pas au PROCHAIN coucher.
        // L'arrivée est « de jour » seulement si elle a lieu après le prochain lever et avant le coucher qui le suit.
        val nextSunrise = if (departsInNight) firstCrossing(lat, lon, departUtcMillis, departUtcMillis + 2 * DAY_MILLIS, rising = true) else null
        val sunsetAfterRise = nextSunrise?.let { r -> firstCrossing(lat, lon, r, r + 2 * DAY_MILLIS, rising = false) }
        val finishesInDaylight = finish?.let { f ->
            if (!departsInNight) { if (sunset != null) f <= sunset else true }
            else nextSunrise != null && f >= nextSunrise && (sunsetAfterRise == null || f <= sunsetAfterRise)
        }
        // Heure limite de départ : définie seulement pour un départ de jour (départ de nuit = déjà hors fenêtre).
        val latestDeparture = durationMs?.let { d -> if (sunset != null && !departsInNight) sunset - d else null }
        val note = buildString {
            if (durationSeconds == null) {
                append("Durée non estimée : l'arrivée de jour ne peut pas être conclue sans allure.")
            } else if (departsInNight) {
                append(when {
                    finishesInDaylight == true -> "Départ de nuit, arrivée estimée après le lever du soleil (astronomique ; la météo réelle n'est pas modélisée)."
                    nextSunrise == null -> "Départ de nuit et aucun lever du soleil dans les 48 h : la sortie se déroule de nuit (astronomique)."
                    finish!! < nextSunrise -> "Départ de nuit, arrivée estimée avant le lever du soleil : sortie entièrement de nuit (astronomique)."
                    else -> "Départ de nuit, arrivée estimée après le coucher suivant : la sortie finit de nuit (astronomique)."
                })
            } else if (sunset == null) {
                append("Le soleil ne se couche pas pendant cette sortie : la fin de jour n'a pas de borne astronomique.")
            } else if (finishesInDaylight == true) {
                append("Fin estimée avant le coucher du soleil (astronomique ; la météo réelle n'est pas modélisée).")
            } else {
                append("Fin estimée après le coucher du soleil : la sortie finit de nuit (astronomique).")
            }
            if (departsInNight) append(" Le départ a lieu avant le lever ou après le coucher : sortie de nuit dès le départ.")
        }
        return Plan(sunrise, sunset, false, false, durationSeconds, finishesInDaylight, departsInNight, latestDeparture, note)
    }
}
