package com.programmesport.experience.health

/*
 * Lot B (Santé 2027) — ce qu'est une valeur affichée, dit en un mot à côté d'elle : une mesure observée telle que la
 * source l'a fournie, un calcul de l'application, une somme reçue non vérifiée, une valeur partielle, ou une période sans
 * mesure. Rien n'est recalculé ici : la nature vient des scènes déjà composées (`DayValueKind`, `DaySlot.partial`,
 * statistiques descriptives).
 */
enum class ValueNature(val labelFr: String) {
    OBSERVED("Mesure observée"),
    CALCULATED("Calcul"),
    RECEIVED_UNVERIFIED("Somme reçue, non vérifiée"),
    PARTIAL("Partielle"),
    UNCOVERED("Sans mesure"),
}

object HealthMeasureNature {
    /** La nature d'un jour présent : la valeur du jour telle que composée, partielle d'abord. */
    fun of(kind: DayValueKind, partial: Boolean): ValueNature = when {
        partial -> ValueNature.PARTIAL
        kind == DayValueKind.OBSERVED || kind == DayValueKind.LATEST_OF_DAY -> ValueNature.OBSERVED
        kind == DayValueKind.RECEIVED_UNVERIFIED -> ValueNature.RECEIVED_UNVERIFIED
        else -> ValueNature.CALCULATED
    }

    /**
     * Ce que montre une ligne de l'accueil : la valeur la plus récente reçue. Pour une quantité par intervalles (pas,
     * distance), c'est un intervalle, pas le total d'une journée.
     */
    fun lineCaptionFr(nature: MetricNature): String =
        if (nature == MetricNature.INTERVAL_QUANTITY) "Dernier intervalle reçu" else "Dernière mesure"

    /** « 1 jour sur 30 avec une mesure » : la couverture d'une période de jours, absence jamais lue comme zéro. */
    fun coverageFr(daysWithValue: Int, totalDays: Int): String = when {
        totalDays <= 0 -> ""
        daysWithValue == 0 -> "Aucun jour avec une mesure sur $totalDays"
        else -> "$daysWithValue jour${if (daysWithValue > 1) "s" else ""} sur $totalDays avec une mesure"
    }
}
