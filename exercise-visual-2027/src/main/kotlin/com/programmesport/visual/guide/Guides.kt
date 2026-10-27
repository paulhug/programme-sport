package com.programmesport.visual.guide

/**
 * Guides embarqués (`resources/guides/<exerciseId>.json`). Chargés à la demande, une fois : une fiche
 * ouverte ne paie que son propre guide.
 */
object Guides {
    /** Exercices dotés d'un guide complet (le standard minimal des fiches 2027). */
    val IDS = listOf(
        "bench", "deadlift", "pullup", "pushup", "back_squat", "bar_row", "bar_rdl",
        // L-CL-47 proposition d'admission (sous-groupe AUTHORED → GUIDE). Réception Codex requise.
        "farmer", "db_step_up", "bear_crawl", "hanging_knee",
    )

    private val cache = java.util.concurrent.ConcurrentHashMap<String, ExerciseGuide2027>()

    fun of(exerciseId: String): ExerciseGuide2027? {
        if (exerciseId !in IDS) return null
        return cache.getOrPut(exerciseId) {
            val text = requireNotNull(Guides::class.java.getResourceAsStream("/guides/$exerciseId.json")) { "Guide absent : $exerciseId" }
                .use { it.readBytes().toString(Charsets.UTF_8) }
            ExerciseGuide2027.parse(text)
        }
    }

    val ALL: List<ExerciseGuide2027> get() = IDS.mapNotNull { of(it) }
}
