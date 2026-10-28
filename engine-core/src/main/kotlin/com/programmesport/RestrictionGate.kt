package com.programmesport

/**
 * Filtre P8 des restrictions déclarées. [SessionActionSafety] et `Coach.kt` ne sont pas modifiés.
 * Une règle inconnue est citée comme non interprétée : elle n'écarte pas tout le catalogue.
 * Aucune séance de remplacement n'est inventée.
 *
 * Réception attendue dans `SessionActionSafety.check`, sans élargir les prédicats déjà écrits.
 * Reproduction exacte du `require` actuel, plus la seule ligne `no_deep_squat` :
 *
 * ```
 * require(pain.none { p ->
 *     ("zone" in p.rules && BodyLocation.affects(p.zone, e.zones)) ||
 *     ("no_run" in p.rules && e.type == "run") || ("no_impact" in p.rules && e.impact) ||
 *     ("no_heavy" in p.rules && step.hard) || ("no_overhead" in p.rules && e.overhead) ||
 *     ("no_deep_squat" in p.rules && RestrictionGate.isDeepSquat(e.id))
 * }) { "Restriction active : passer cette étape ou terminer la séance." }
 * ```
 *
 * Le signal d'alerte reste le `require` déjà présent sur `Pain.redFlag`, avant ce bloc.
 * `no_heavy` reste `step.hard`. Un kilogramme n'est pas une étape `hard`.
 *
 * Écart assumé, à ne pas copier dans `SessionActionSafety` : le filtre P8 traite aussi
 * `step.exercise == "run"` quand la fiche est absente. `SessionActionSafety` fait
 * `pack.exercises.first` avant le `require` et échoue déjà si la fiche manque.
 */
object RestrictionGate {
    const val RED_FLAG = "red_flag"

    /**
     * Squat profond nommé par le pack. Ce n'est pas une amplitude mesurée.
     * `box_squat` reste dehors : le pack dit une profondeur contrôlée jusqu'au banc.
     * `split_squat` reste dehors : c'est une fente statique.
     * Ni l'un ni l'autre n'est proposé ici comme substitution.
     */
    val DEEP_SQUAT_IDS: Set<String> = setOf(
        "squat",
        "goblet_squat",
        "back_squat",
        "front_squat",
        "overhead_squat",
        "db_front_squat",
        "sumo_squat",
        "zercher_squat",
        "hack_squat",
        "smith_squat",
        "pistol",
        "squat_clean",
        "squat_snatch",
    )

    /** Règles lues dans le moteur de production. `no_deep_squat` est interprétée ici seulement. */
    val KNOWN_RULES: Set<String> = setOf(
        "zone",
        "no_run",
        "no_impact",
        "no_heavy",
        "no_overhead",
        "no_deep_squat",
    )

    const val SESSION_ACTION_SAFETY_RECEPTION: String =
        "require(pain.none { p ->\n" +
            "    (\"zone\" in p.rules && BodyLocation.affects(p.zone, e.zones)) ||\n" +
            "    (\"no_run\" in p.rules && e.type == \"run\") || (\"no_impact\" in p.rules && e.impact) ||\n" +
            "    (\"no_heavy\" in p.rules && step.hard) || (\"no_overhead\" in p.rules && e.overhead) ||\n" +
            "    (\"no_deep_squat\" in p.rules && RestrictionGate.isDeepSquat(e.id))\n" +
            "}) { \"Restriction active : passer cette étape ou terminer la séance.\" }"

    fun isOpen(pain: Pain, now: Long): Boolean {
        val until = pain.until
        return pain.at <= now && pain.status != "resolved" && (until == null || until > now)
    }

    fun isDeepSquat(exerciseId: String): Boolean = exerciseId in DEEP_SQUAT_IDS

    fun unmapped(rules: Collection<String>): List<String> =
        rules.filter { it !in KNOWN_RULES }.distinct().sorted()

    fun redFlag(pains: List<Pain>, now: Long): Boolean =
        pains.any { isOpen(it, now) && it.redFlag }

    /** Règles de cette douleur qui rendent l'étape incompatible. Vide si la douleur est close. */
    fun matching(step: Step, exercise: Exercise?, pain: Pain, now: Long): List<String> {
        if (!isOpen(pain, now)) return emptyList()
        val hit = mutableListOf<String>()
        if ("zone" in pain.rules && exercise != null && BodyLocation.affects(pain.zone, exercise.zones)) hit += "zone"
        if ("no_run" in pain.rules && (exercise?.type == "run" || step.exercise == "run")) hit += "no_run"
        if ("no_impact" in pain.rules && exercise?.impact == true) hit += "no_impact"
        if ("no_heavy" in pain.rules && step.hard) hit += "no_heavy"
        if ("no_overhead" in pain.rules && exercise?.overhead == true) hit += "no_overhead"
        if ("no_deep_squat" in pain.rules && isDeepSquat(step.exercise)) hit += "no_deep_squat"
        return hit
    }

    fun matching(step: Step, exercise: Exercise?, pains: List<Pain>, now: Long): List<String> =
        pains.flatMap { matching(step, exercise, it, now) }.distinct().sorted()

    fun exerciseIdOf(subject: String): String? {
        if (!subject.startsWith("exercise:")) return null
        val id = subject.removePrefix("exercise:").substringBefore('|')
        return id.takeIf { it.isNotBlank() }
    }
}
