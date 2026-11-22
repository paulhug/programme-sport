package com.programmesport

/**
 * Allure habituelle tirée du journal : la médiane des dernières sorties comparables (≥ 1 km, ≥ 5 min, 90 jours au plus,
 * dont une de moins de 45 jours).
 * Il faut au moins [MIN_SAMPLES] sorties ; sinon rien n'est estimé (jamais d'allure inventée).
 * « Prépare-moi une sortie de 35 min » devient une distance cohérente avec la personne, pas avec une moyenne générique.
 */
object PersonalPace {
    const val MIN_SAMPLES = 3
    private const val MAX_SAMPLES = 8
    private const val WINDOW_MS = 90L * 24 * 3600 * 1000
    /** Sans sortie depuis plus longtemps, la forme a pu changer : on repasse sur une allure générique. */
    private const val RECENT_MS = 45L * 24 * 3600 * 1000

    data class Reading(val kmh: Double, val samples: Int) {
        /** Allure en min/km, pour la course et la marche. */
        val paceFr: String get() {
            val s = Math.round(3600.0 / kmh); return "${s / 60}:${"%02d".format(s % 60)}/km"
        }
    }

    /** Les sports du journal comparables à une pratique demandée. */
    fun sportsFor(practice: String): Set<String> = when (practice) {
        "course", "trail" -> setOf("run")
        "marche" -> setOf("walk")
        "randonnee" -> setOf("hike", "walk", "ruck")
        "velo" -> setOf("bike")
        else -> emptySet()
    }

    fun read(activities: List<Activity>, practice: String, now: Long): Reading? {
        val sports = sportsFor(practice).takeIf { it.isNotEmpty() } ?: return null
        val comparable = activities.filter { it.sport in sports && it.state == ActivityState.COMPLETED && it.at <= now }
        val latest = comparable.maxOfOrNull { it.at } ?: return null
        if (now - latest > RECENT_MS) return null
        val speeds = activities.asSequence()
            .filter { it.sport in sports && it.state == ActivityState.COMPLETED && it.at in (now - WINDOW_MS)..now }
            .sortedByDescending { it.at }
            .mapNotNull { a ->
                val d = a.distanceM?.takeIf { it >= 1000.0 } ?: return@mapNotNull null
                val s = (a.activeDuration ?: a.duration)?.takeIf { it >= 300 } ?: return@mapNotNull null
                (d / 1000.0) / (s / 3600.0)
            }
            .filter { it in 2.0..60.0 }
            .take(MAX_SAMPLES).toList()
        if (speeds.size < MIN_SAMPLES) return null
        val sorted = speeds.sorted()
        val median = if (sorted.size % 2 == 1) sorted[sorted.size / 2] else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2
        // Le trail se court plus lentement que la route : 85 % de l'allure habituelle, faute de mieux.
        return Reading(if (practice == "trail") median * .85 else median, speeds.size)
    }
}
