package com.programmesport

/** Reuses the existing easy, controlled calibration protocol; never extrapolates to heavy work. */
object SpecificWarmup {
    fun eligible(pack: Pack, exercise: String, reps: Int?, rir: Int?): Boolean =
        exercise in CalibrationPlanning(pack).exerciseIds && reps in 4..10 && rir in 4..10

    fun create(pack: Pack, main: Step, load: Load, id: String, inventory: List<Equipment>): Step {
        require(
            eligible(pack, main.exercise, main.reps, main.rir) &&
                !main.hard &&
                main.seconds == null &&
                main.distanceM == null &&
                !main.perSide
        ) {
            "Ce protocole prépare uniquement les mouvements contrôlés à dose facile (4 à 10 répétitions, RIR au moins 4)."
        }
        val exercise = pack.exercises.single { it.id == main.exercise }
        val result =
            main.copy(
                id = id,
                block = Block.WARMUP,
                sets = 1,
                reps = 4,
                load = load,
                rest = main.rest,
                tempo = "2 / 1 / 2",
                rir = null,
                hard = false,
                dependsOn = main.dependsOn,
                adjustment = null,
                suggestion = null,
                prepares = main.id,
                instruction =
                    exercise.technique.execution +
                        " Répéter le geste facilement, sans fatigue recherchée. Si 4 répétitions ne sont pas faciles, arrêter et choisir une variante ou une charge plus accessible.",
                purpose =
                    "Préparation spécifique de l’exercice ajouté ; exclue des références et du volume de travail.",
            )
        require(sameOrLighter(load, main.load)) {
            "Choisissez le même matériel et une charge d’échauffement au plus égale à celle du travail."
        }
        val errors = Validator(pack).stepErrors(result, inventory)
        require(errors.isEmpty()) { errors.joinToString(" · ") }
        return result
    }

    private fun sameOrLighter(warm: Load, work: Load): Boolean =
        warm.valid() &&
            work.valid() &&
            if (work.kind == LoadKind.BODYWEIGHT) warm == work
            else
                warm.kg != null &&
                    work.kg != null &&
                    work.kind !in setOf(LoadKind.BAND, LoadKind.ADDED_UNKNOWN_TARE) &&
                    warm == work.copy(kg = warm.kg) &&
                    warm.kg!! <= work.kg!!

    /** Validates stored links without judging old loads against today's equipment. */
    fun validLinks(steps: List<Step>): Boolean =
        steps.withIndex().all { (index, warm) ->
            val target = warm.prepares ?: return@all true
            val workIndex = steps.indexOfFirst { it.id == target }
            val work = steps.getOrNull(workIndex) ?: return@all false
            workIndex > index &&
                warm.id != work.id &&
                warm.block == Block.WARMUP &&
                work.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) &&
                warm.exercise == work.exercise &&
                warm.sets == 1 &&
                warm.reps == 4 &&
                warm.seconds == null &&
                warm.distanceM == null &&
                warm.rir == null &&
                !warm.hard &&
                warm.adjustment == null &&
                warm.suggestion == null &&
                warm.tempo == "2 / 1 / 2" &&
                !warm.perSide &&
                work.dependsOn.contains(warm.id) &&
                (work.dependsOn - warm.id).containsAll(warm.dependsOn) &&
                sameOrLighter(warm.load, work.load)
        }

    fun remainingPrerequisites(session: Session, target: Step): Set<String> =
        target.dependsOn -
            session.plan.steps.filter { it.prepares == target.id }.map { it.id }.toSet()
}
