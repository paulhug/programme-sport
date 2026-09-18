package com.programmesport

data class CalibrationItem(val step: Step, val issues: List<String>)

data class CalibrationReview(val items: List<CalibrationItem>) {
    val usable
        get() = items.isNotEmpty() && items.all { it.issues.isEmpty() }
}

/** An explicit submaximal session. No starting load is inferred from an old record. */
class CalibrationPlanning(private val pack: Pack) {
    // Controlled, bilateral repetition movements. Complex, ballistic and asymmetric protocols
    // require a separate protocol; their catalogue entries remain available to the manual builder.
    val exerciseIds =
        setOf(
            "wall_pushup",
            "incline_pushup",
            "knee_pushup",
            "pushup",
            "squat",
            "bridge",
            "sit_stand",
            "hip_hinge",
            "double_calf",
            "bench",
            "db_bench",
            "low_row",
            "lat_pulldown",
            "leg_press",
            "leg_curl",
            "leg_extension",
            "chest_press",
            "goblet_squat",
            "db_rdl",
            "biceps_curl",
            "triceps_pushdown",
            "lateral_raise",
        )

    fun create(
        id: String,
        exerciseId: String,
        load: Load,
        warmupLoad: Load,
        inventory: List<Equipment>,
        reps: Int = 6,
        rest: Int = 90,
        acknowledged: Boolean,
    ): Plan {
        require(acknowledged) {
            "Confirmez avoir choisi une difficulté facile à contrôler aujourd’hui."
        }
        val e = pack.exercises.single { it.id == exerciseId }
        require(e.id in exerciseIds && !e.unilateral) {
            "Ce mouvement n’a pas encore de parcours de repères dédié."
        }
        require(reps in 4..10) { "Choisissez de 4 à 10 répétitions, sans recherche de maximum." }
        require(rest in 60..300) { "Choisissez un repos de 60 à 300 secondes." }
        val needed =
            e.equipment.map { key ->
                inventory.find { it.id == key && it.confirmed }
                    ?: error("Matériel à confirmer dans Exercices → Matériel.")
            }
        val loaded = needed.any { it.kind != LoadKind.BODYWEIGHT }
        if (loaded) {
            require(
                needed.any { it.kind != LoadKind.BODYWEIGHT && it.allows(load) } &&
                    needed.any { it.kind != LoadKind.BODYWEIGHT && it.allows(warmupLoad) }
            ) {
                "Choisissez deux charges disponibles et confirmées sur le matériel de cet exercice."
            }
            require(load.kind !in setOf(LoadKind.ADDED_UNKNOWN_TARE, LoadKind.BAND)) {
                "Cette convention nécessite un parcours de repères spécifique."
            }
            require(load.copy(kg = warmupLoad.kg) == warmupLoad && warmupLoad.kg!! <= load.kg!!) {
                "L’échauffement doit utiliser le même matériel et une charge au plus égale à la cible."
            }
        } else
            require(load == Load(LoadKind.BODYWEIGHT) && warmupLoad == load) {
                "Ce parcours utilise le poids du corps sans charge ajoutée."
            }
        val base = pack.templates.first { it.id == "foundation" }
        val main =
            Step(
                "reference-main",
                e.id,
                Block.MAIN,
                2,
                reps = reps,
                load = load,
                rest = rest,
                tempo = "2 / 1 / 2",
                rir = 4,
                instruction =
                    e.technique.execution +
                        " Garder environ 4 répétitions en réserve ; arrêter la série si la technique se dégrade ou si une douleur apparaît.",
                purpose = "Repère sous-maximal déclaré ; aucun maximum ni charge maximale estimée.",
            )
        val warmup =
            main.copy(
                id = "reference-warmup",
                block = Block.WARMUP,
                sets = 1,
                reps = 4,
                load = warmupLoad,
                rir = null,
                instruction =
                    e.technique.execution +
                        " Répéter le geste facilement, sans fatigue recherchée. Si 4 répétitions ne sont pas faciles, arrêter et choisir une variante ou une charge plus accessible.",
                purpose = "Préparation spécifique ; exclue des références de travail.",
            )
        val result =
            Plan(
                "custom-calibration-$id",
                "Repères · ${e.fr}",
                "strength",
                base.steps.filter { it.block == Block.WARMUP } +
                    warmup +
                    main +
                    base.steps.filter {
                        it.block in setOf(Block.CORE, Block.MOBILITY, Block.COOLDOWN)
                    },
                reasons =
                    listOf(
                        "Charge choisie explicitement ; 2 séries sous-maximales. Renseigner le RIR réel et la technique de chaque série pour établir le repère."
                    ),
                calibration = true,
                pack = pack.version,
                parameters = pack.policy.version,
            )
        val errors = Validator(pack).errors(result, inventory)
        require(errors.isEmpty()) { errors.joinToString(" ; ") }
        return result
    }

    companion object {
        const val REASON =
            "Charge choisie explicitement ; 2 séries sous-maximales. Renseigner le RIR réel et la technique de chaque série pour établir le repère."

        fun review(plan: Plan, activity: Activity, now: Long): CalibrationReview {
            val targets = activity.targets.ifEmpty { plan.steps }.filter { it.block == Block.MAIN }
            return CalibrationReview(
                targets.map { target ->
                    val exposures =
                        ExerciseProgress.exposures(listOf(activity), target.exercise, now)
                    val e = exposures.singleOrNull {
                        it.target?.id == target.id &&
                            it.key == ExerciseLoad(target.load, target.perSide)
                    }
                    val issues =
                        when {
                            activity.at > now ->
                                listOf("Résultat daté dans le futur : pas de référence actuelle.")
                            now - activity.at >= 28L * 86400000 ->
                                listOf(
                                    "Repère historique : nouvelle prise de repères nécessaire après au moins 28 jours."
                                )
                            e == null ->
                                listOf(
                                    "Travail absent, charge modifiée ou prescription ambiguë : repère à compléter."
                                )
                            else -> WorkReference.issues(e)
                        }
                    CalibrationItem(target, issues)
                }
            )
        }
    }
}
