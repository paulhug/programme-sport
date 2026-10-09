package com.programmesport.experience.chart

import com.programmesport.HumanDuration

/**
 * Lacunes d'une série temporelle : un intervalle entre deux observations consécutives nettement
 * plus long que la cadence habituelle de la série n'est pas « une pente », c'est une absence de
 * mesure. Le graphe coupe la ligne et le dit (EXPERIENCE-2027 : « une courbe ne doit jamais
 * masquer des lacunes »). Les observations elles-mêmes ne sont ni modifiées ni interpolées.
 *
 * Cadence habituelle = médiane des intervalles strictement positifs. Lacune = intervalle supérieur
 * à [FACTOR] fois cette médiane et à [FLOOR_MS] (une mesure toutes les 5 min qui en saute deux
 * n'est pas une lacune ; une mesure quotidienne absente trois jours en est une).
 */
object TimeGaps {
    const val FACTOR = 3.0
    const val FLOOR_MS = 15 * 60 * 1000L

    data class Gap(
        /** Index de la dernière observation avant la lacune. */
        val afterIndex: Int,
        val fromMillis: Long,
        val untilMillis: Long,
    ) {
        val millis get() = untilMillis - fromMillis
        val labelFr get() = "Aucune mesure pendant ${HumanDuration.seconds(millis / 1000)}"
    }

    /** Lacunes d'une suite d'instants (millisecondes, ordre croissant). Ordre non croissant : aucune lacune déduite. */
    fun of(times: List<Long>): List<Gap> {
        val threshold = thresholdMillis(times) ?: return emptyList()
        return times.zipWithNext().mapIndexedNotNull { i, (a, b) -> Gap(i, a, b).takeIf { (b - a) > threshold } }
    }

    /**
     * Seuil de lacune de la série (null si la cadence ne peut pas être établie : moins de trois
     * observations, ordre non croissant, instants tous égaux). Sert aussi aux bords d'une fenêtre.
     */
    fun thresholdMillis(times: List<Long>): Double? {
        if (times.size < 3 || times.zipWithNext().any { (a, b) -> b < a }) return null
        val intervals = times.zipWithNext { a, b -> b - a }.filter { it > 0 }.sorted()
        if (intervals.isEmpty()) return null
        return maxOf(intervals[intervals.size / 2].toDouble() * FACTOR, FLOOR_MS.toDouble())
    }

    /**
     * Rang de segment de chaque observation : deux observations se relient seulement si elles ont le
     * même rang (aucune lacune entre elles), quel que soit l'échantillonnage d'affichage.
     */
    fun segments(times: List<Long>): IntArray {
        val after = of(times).map { it.afterIndex }.toHashSet()
        val out = IntArray(times.size)
        var rank = 0
        for (i in times.indices) { out[i] = rank; if (i in after) rank++ }
        return out
    }

    /** Résumé lisible : nombre de lacunes et la plus longue ; null s'il n'y en a pas. */
    fun summaryFr(gaps: List<Gap>): String? = gaps.maxByOrNull { it.millis }?.let { longest ->
        if (gaps.size == 1) "1 lacune : aucune mesure pendant ${HumanDuration.seconds(longest.millis / 1000)}."
        else "${gaps.size} lacunes, la plus longue sans mesure pendant ${HumanDuration.seconds(longest.millis / 1000)}."
    }
}
