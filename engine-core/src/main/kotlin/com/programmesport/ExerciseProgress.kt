package com.programmesport

data class ExerciseLoad(val load: Load, val perSide: Boolean)

/** One activity is one exposure, even if it crosses midnight or contains several work blocks. */
data class ExerciseExposure(
    val activity: String,
    val at: Long,
    val key: ExerciseLoad,
    val sets: List<SetResult>,
    val target: Step?,
    val activityContext: String,
    val completed: Boolean = true,
) {
    val usual
        get() = activityContext == "normal" && sets.all { it.context == "normal" }

    val techniqueKnown
        get() = sets.all { it.techniqueOk == true }

    val totalReps: Long?
        get() = if (sets.all { it.reps != null }) sets.sumOf { it.reps!!.toLong() } else null

    val totalSeconds: Long?
        get() = if (sets.all { it.seconds != null }) sets.sumOf { it.seconds!!.toLong() } else null

    val totalDistance: Double?
        get() =
            if (sets.all { it.distanceM != null })
                sets.sumOf { it.distanceM!! }.takeIf { it.isFinite() }
            else null

    val bestReps
        get() = sets.mapNotNull { it.reps }.maxOrNull()

    val bestSeconds
        get() = sets.mapNotNull { it.seconds }.maxOrNull()

    fun samePrescription(other: ExerciseExposure): Boolean {
        val a = target ?: return false
        val b = other.target ?: return false
        return key == other.key &&
            a.exercise == b.exercise &&
            a.sets == b.sets &&
            a.reps == b.reps &&
            a.seconds == b.seconds &&
            a.distanceM == b.distanceM &&
            a.rest == b.rest &&
            a.tempo == b.tempo &&
            a.rir == b.rir &&
            a.load == b.load &&
            a.perSide == b.perSide &&
            sets.size == other.sets.size &&
            sets.map { it.realRest } == other.sets.map { it.realRest }
    }
}

object ExerciseProgress {
    fun exposures(activities: List<Activity>, exercise: String, now: Long): List<ExerciseExposure> =
        activities
            .filter { ActivityFacts.setsAreFacts(it) && it.at <= now }
            .distinctBy { it.id }
            .flatMap { activity ->
                activity.sets
                    .filter {
                        it.exercise == exercise &&
                            it.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) &&
                            // A source-date correction cannot borrow rows preceding its parent activity.
                            it.at in activity.at..now &&
                            ResultValidation.valid(it)
                    }
                    .groupBy { ExerciseLoad(it.load, it.perSide) }
                    .map { (key, sets) ->
                        val ordered =
                            sets.sortedWith(
                                compareBy<SetResult> { it.step }
                                    .thenBy { it.ordinal }
                                    .thenBy { it.id }
                            )
                        val step = ordered.map { it.step }.distinct().singleOrNull()
                        ExerciseExposure(
                            activity.id,
                            activity.at,
                            key,
                            ordered,
                            activity.targets.singleOrNull { it.id == step },
                            activity.context,
                            ActivityFacts.isCompleted(activity),
                        )
                    }
            }
            .sortedWith(
                compareBy<ExerciseExposure> { it.at }
                    .thenBy { it.activity }
                    .thenBy { it.key.toString() }
            )

    /** A dated descriptive median, never a current 1RM or an automatic prescription. */
    fun recentMedian(
        exposures: List<ExerciseExposure>,
        value: (ExerciseExposure) -> Double?,
    ): Pair<Double, Int>? {
        val last = exposures.lastOrNull() ?: return null
        if (!last.completed || !last.usual || !last.techniqueKnown) return null
        val comparable =
            exposures
                .filter { it.completed && it.usual && it.techniqueKnown && it.samePrescription(last) }
                .takeLast(5)
                .mapNotNull(value)
        if (comparable.size < 3) return null
        return Analytics.median(comparable) to comparable.size
    }
}

data class LoadAdvice(
    val load: Load,
    val reason: String,
    val changed: Boolean,
    val evidence: List<String> = emptyList(),
)

object Progression {
    fun advise(
        target: Step,
        history: List<Activity>,
        inventory: Equipment?,
        now: Long,
        restricted: Boolean,
        policy: Policy,
    ): LoadAdvice {
        fun stay(reason: String, ids: List<String> = emptyList()) =
            LoadAdvice(target.load, reason, false, ids)
        if (restricted) return stay("Restriction active : aucune hausse proposée sur cet exercice.")
        if (target.load.kind in setOf(LoadKind.BODYWEIGHT, LoadKind.BODYWEIGHT_PLUS, LoadKind.BAND))
            return stay(
                "Répétitions, durée et variantes à suivre séparément ; aucune charge supplémentaire déduite."
            )
        if (inventory?.allows(target.load) != true)
            return stay("Matériel ou charge à confirmer dans Exercices → Matériel.")
        if (inventory.hasRange)
            return stay(
                "Charge conservée : les bornes du matériel ne précisent pas ses paliers. Tu peux choisir une autre charge exacte dans cet intervalle pour la prochaine séance."
            )
        if (
            target.block != Block.MAIN ||
                target.reps == null ||
                target.seconds != null ||
                target.distanceM != null ||
                target.sets < 2 ||
                target.rir == null
        )
            return stay(
                "Cible de travail comparable insuffisante : séries, répétitions et RIR cible nécessaires."
            )
        val all = ExerciseProgress.exposures(history, target.exercise, now)
        val latest = all.lastOrNull() ?: return stay("Aucune exposition de travail disponible.")
        if (now - latest.at >= 7L * 86400000)
            return stay(
                "Dernière exposition ancienne : reprendre des repères avant de monter la charge."
            )
        val lastFour = all.takeLast(4)
        val pair = lastFour.takeLast(2)
        if (pair.size < 2 || pair.map { it.activity }.distinct().size < 2)
            return stay("Deux séances distinctes et comparables sont nécessaires.")
        if (pair.last().at - pair.first().at >= 7L * 86400000)
            return stay("Interruption entre les séances : consolider les repères de reprise.")
        fun compatible(e: ExerciseExposure): Boolean {
            val p = e.target ?: return false
            return e.completed &&
                e.usual &&
                e.techniqueKnown &&
                e.key == ExerciseLoad(target.load, target.perSide) &&
                p.exercise == target.exercise &&
                p.block == target.block &&
                p.sets == target.sets &&
                p.reps == target.reps &&
                p.seconds == null &&
                p.distanceM == null &&
                p.load == target.load &&
                p.rest == target.rest &&
                p.tempo == target.tempo &&
                p.rir == target.rir &&
                p.perSide == target.perSide &&
                e.sets.size == target.sets &&
                e.sets.map { it.ordinal }.sorted() == (1..target.sets).toList() &&
                e.sets.all {
                    it.rir != null &&
                        it.reps != null &&
                        (it.realRest == null || it.realRest!! <= target.rest)
                }
        }
        val ids = pair.map { it.activity }
        if (!pair.all(::compatible))
            return stay(
                "Charge conservée : contexte, technique, marge ou prescription non comparables sur les deux dernières séances.",
                ids,
            )
        val success = pair.all { e ->
            e.sets.all { it.reps!! >= target.reps!! && it.rir!! >= maxOf(2, target.rir!!) }
        }
        if (!success) {
            val below = lastFour.count { e ->
                compatible(e) && e.sets.all { it.reps!! < target.reps!! }
            }
            if (lastFour.size == 4 && below >= 3 && lastFour.all(::compatible)) {
                val lower = inventory.values.filter { it < target.load.kg!! }.maxOrNull()
                if (lower != null && target.load.copy(kg = lower).valid())
                    return LoadAdvice(
                        target.load.copy(kg = lower),
                        "Trois séances comparables sous la cible parmi les quatre dernières : recul d’un seul palier confirmé, sans changer les répétitions ni le repos.",
                        true,
                        lastFour.map { it.activity },
                    )
            }
            return stay(
                if (lastFour.size == 4 && below >= 3)
                    "Trois séances sous la cible parmi les quatre dernières : réévaluer un seul paramètre à la fois. Aucune baisse automatique sur une séance isolée."
                else
                    "Consolider la cible : deux réussites avec la marge prévue ne sont pas encore établies.",
                ids,
            )
        }
        val current = target.load.kg ?: return stay("Charge inconnue.")
        val next =
            inventory.values.distinct().sorted().firstOrNull { it > current }
                ?: return stay(
                    "Cible réussie ; aucun palier supérieur confirmé dans le matériel.",
                    ids,
                )
        if (current <= 0 || (next - current) / current > policy.maxLoadJump)
            return stay(
                "Le prochain palier est trop grand pour la règle actuelle : consolider les répétitions.",
                ids,
            )
        return LoadAdvice(
            target.load.copy(kg = next),
            "Deux séances comparables réussies : un seul palier matériel peut être envisagé pour une prochaine séance, après vérification des contraintes du jour.",
            true,
            ids,
        )
    }
}
