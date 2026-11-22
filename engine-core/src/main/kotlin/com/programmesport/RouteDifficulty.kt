package com.programmesport

enum class DifficultyLevel(val labelFr: String) {
    EASY("Facile"),
    MEDIUM("Moyen"),
    HARD("Difficile"),
    VERY_HARD("Très difficile"),
}

data class DifficultyReading(val level: DifficultyLevel, val hikingMinutes: Int, val effortKm: Double)

object RouteDifficulty {
    fun read(distanceM: Double, ascentM: Double, descentM: Double): DifficultyReading {
        require(distanceM >= 0 && ascentM >= 0 && descentM >= 0) {
            "Distance, dénivelé positif et négatif doivent être positifs ou nuls"
        }
        val effortKm = distanceM / 1000 + ascentM / 100 + descentM / 300
        val hikingMinutes =
            Math.round(distanceM / 1000 / 4.5 * 60 + ascentM / 300 * 60 + descentM / 500 * 60).toInt()
        val level =
            when {
                effortKm < 10 -> DifficultyLevel.EASY
                effortKm < 20 -> DifficultyLevel.MEDIUM
                effortKm < 35 -> DifficultyLevel.HARD
                else -> DifficultyLevel.VERY_HARD
            }
        return DifficultyReading(level, hikingMinutes, effortKm)
    }
}
