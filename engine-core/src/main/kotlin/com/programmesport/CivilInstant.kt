package com.programmesport

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * CONVERSION COMMUNE : date civile + heure locale + fuseau → instant.
 *
 * Une heure déclarée par l'utilisateur (« cours à 18:00 ») est une heure CIVILE
 * dans un fuseau, jamais une durée écoulée depuis minuit : ajouter des minutes à
 * l'instant de minuit est faux les jours de changement d'heure (jours de 23 h
 * ou 25 h). Cette conversion passe par les règles du fuseau (tzdb du JDK) et
 * DIT explicitement les deux cas où une heure civile ne désigne pas un instant
 * unique — elle n'en choisit jamais un silencieusement :
 *
 * - [Resolution.Nonexistent] : heure sautée au printemps (Europe/Paris, 28/03/2027,
 *   02:00–02:59) ; aucun instant n'affiche cette heure.
 * - [Resolution.Ambiguous] : heure répétée à l'automne (Europe/Paris, 25/10/2026,
 *   02:00–02:59) ; deux instants réels l'affichent.
 *
 * Pur, sans horloge, sans état.
 */
object CivilInstant {

    enum class Issue { NONEXISTENT, AMBIGUOUS }

    sealed interface Resolution {
        /** Instant unique (epoch ms). */
        data class Exact(val at: Long) : Resolution

        /**
         * Heure inexistante. [transitionAt] = instant du saut ; [readingBefore] /
         * [readingAfter] = lectures avec l'ancien / le nouveau décalage — bornes
         * d'incertitude, JAMAIS un horaire retenu.
         */
        data class Nonexistent(val transitionAt: Long, val readingBefore: Long, val readingAfter: Long) : Resolution {
            val earliest: Long get() = minOf(readingBefore, readingAfter)
            val latest: Long get() = maxOf(readingBefore, readingAfter)
        }

        /** Heure ambiguë : [earlier] (avant le recul) et [later] (après), tous deux réels. */
        data class Ambiguous(val earlier: Long, val later: Long) : Resolution
    }

    /** Résout [minuteOfDay] (0..1439) du jour civil [date] dans [zone]. */
    fun resolve(date: LocalDate, minuteOfDay: Int, zone: ZoneId): Resolution {
        require(minuteOfDay in 0 until 24 * 60) { "Heure locale invalide : $minuteOfDay min." }
        val ldt: LocalDateTime = date.atTime(minuteOfDay / 60, minuteOfDay % 60)
        val rules = zone.rules
        val offsets = rules.getValidOffsets(ldt)
        return when (offsets.size) {
            1 -> Resolution.Exact(ldt.toInstant(offsets.single()).toEpochMilli())
            2 -> {
                val a = ldt.toInstant(offsets[0]).toEpochMilli()
                val b = ldt.toInstant(offsets[1]).toEpochMilli()
                Resolution.Ambiguous(minOf(a, b), maxOf(a, b))
            }
            else -> {
                val t = requireNotNull(rules.getTransition(ldt)) { "Transition attendue pour une heure inexistante." }
                Resolution.Nonexistent(
                    transitionAt = t.instant.toEpochMilli(),
                    readingBefore = ldt.toInstant(t.offsetBefore).toEpochMilli(),
                    readingAfter = ldt.toInstant(t.offsetAfter).toEpochMilli(),
                )
            }
        }
    }

    /** Instant exact ou null (heure inexistante/ambiguë) — jamais d'instant inventé. */
    fun exactOrNull(date: LocalDate, minuteOfDay: Int, zone: ZoneId): Long? =
        (resolve(date, minuteOfDay, zone) as? Resolution.Exact)?.at

    /** Premier instant du jour civil (géré par le JDK même si minuit est sauté). */
    fun startOfDay(date: LocalDate, zone: ZoneId): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()

    /**
     * Borne de FIN de fenêtre de disponibilité, conservatrice : heure ambiguë →
     * première occurrence (fenêtre la plus courte) ; heure inexistante → instant
     * du saut (l'heure locale dépasse alors la borne).
     */
    fun windowEnd(date: LocalDate, minuteOfDay: Int, zone: ZoneId): Long = when (val r = resolve(date, minuteOfDay, zone)) {
        is Resolution.Exact -> r.at
        is Resolution.Ambiguous -> r.earlier
        is Resolution.Nonexistent -> r.transitionAt
    }

    fun issueOf(r: Resolution): Issue? = when (r) {
        is Resolution.Exact -> null
        is Resolution.Ambiguous -> Issue.AMBIGUOUS
        is Resolution.Nonexistent -> Issue.NONEXISTENT
    }

    /**
     * Intervalle conservateur [début, fin) couvrant toutes les lectures possibles
     * d'une heure non résolue pour une durée de [minutes] : sert UNIQUEMENT à ne
     * rien proposer par-dessus, jamais à afficher un horaire.
     */
    fun uncertaintyInterval(r: Resolution, minutes: Int): Pair<Long, Long> = when (r) {
        is Resolution.Exact -> r.at to r.at + minutes * 60_000L
        is Resolution.Ambiguous -> r.earlier to r.later + minutes * 60_000L
        is Resolution.Nonexistent -> r.earliest to r.latest + minutes * 60_000L
    }
}
