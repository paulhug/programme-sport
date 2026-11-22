package com.programmesport

object HikingDifficultyFr {
    fun fromSacScale(sac: String?): String? =
        when (sac) {
            "hiking" -> "Facile (sentier)"
            "mountain_hiking" -> "Montagne (pied sûr)"
            "demanding_mountain_hiking" -> "Montagne exigeante"
            "alpine_hiking" -> "Alpin (expérience requise)"
            "demanding_alpine_hiking" -> "Alpin exigeant"
            "difficult_alpine_hiking" -> "Alpin difficile"
            else -> null
        }
}
