package com.programmesport.physiology

/**
 * Niveau de confiance d'une sortie, fondé sur la quantité et la fraîcheur des données
 * (METHODES.md §5). `INSUFFISANT` signifie : la sortie vaut inconnu.
 */
enum class ConfidenceLevel { HIGH, MEDIUM, LOW, INSUFFICIENT }

data class Confidence(val level: ConfidenceLevel, val reasons: List<String>) {
    companion object {
        val INSUFFICIENT = Confidence(ConfidenceLevel.INSUFFICIENT, emptyList())

        /** La confiance d'ensemble est la plus basse des composantes publiées. */
        fun lowest(parts: List<Confidence>): Confidence =
            parts.maxByOrNull { it.level.ordinal } ?: INSUFFICIENT

        fun down(base: Confidence, reason: String): Confidence =
            when (base.level) {
                ConfidenceLevel.INSUFFICIENT -> base
                else -> Confidence(ConfidenceLevel.entries[base.level.ordinal + 1], base.reasons + reason)
            }
    }
}
