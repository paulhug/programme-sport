package com.programmesport.experience.today

import java.time.LocalTime

/**
 * Le ciel du moment (DIRECTION-CLAUDE §8.4) : l'aurore de Jour suit l'heure locale réelle, discrètement. Seule la
 * lueur de fond change ; aucun texte, aucune information ne dépend du ciel.
 */
enum class SkyMoment(val labelFr: String, val startsAt: LocalTime) {
    DAWN("Aube", LocalTime.of(5, 0)),
    DAY("Jour", LocalTime.of(9, 0)),
    DUSK("Crépuscule", LocalTime.of(17, 0)),
    NIGHT("Nuit", LocalTime.of(21, 0));

    companion object {
        fun at(t: LocalTime): SkyMoment = when {
            t < DAWN.startsAt -> NIGHT
            t < DAY.startsAt -> DAWN
            t < DUSK.startsAt -> DAY
            t < NIGHT.startsAt -> DUSK
            else -> NIGHT
        }

        /** Millisecondes jusqu'au prochain changement de ciel : un seul réveil de l'interface par moment, jamais un ticker. */
        fun millisUntilNext(t: LocalTime): Long {
            val next = entries.map { it.startsAt }.filter { it > t }.minOrNull() ?: DAWN.startsAt
            val secs = java.time.Duration.between(t, next).seconds.let { if (it <= 0) it + 86_400 else it }
            return secs * 1000
        }
    }
}
