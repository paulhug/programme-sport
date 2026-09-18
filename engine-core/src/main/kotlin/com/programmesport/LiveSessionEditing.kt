package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** Audited structural edits. Existing targets and every recorded set remain intact. */
object LiveSessionEditing {
    private val editableBlocks = setOf(Block.MAIN, Block.CORE, Block.MOBILITY)

    private fun phase(block: Block) =
        when (block) {
            Block.WARMUP -> 0
            Block.COOLDOWN -> 2
            else -> 1
        }

    fun demanding(exercise: Exercise, rir: Int?, paceLow: Int?, easyPace: Int?): Boolean =
        (exercise.type == "strength" && (rir == null || rir <= 3)) ||
            (exercise.type == "run" && (easyPace == null || paceLow == null || paceLow < easyPace))

    fun canUndo(s: Session) =
        s.finished == null &&
            s.planUndo?.let {
                it.action in s.actions && it.actionCount == s.actions.size
            } == true

    fun validReference(plan: Plan, reference: Map<String, Int>?) =
        reference == null ||
            reference.all { (exercise, count) ->
                count > 0 && plan.steps.any { it.exercise == exercise }
            }

    fun validUndo(s: Session): Boolean {
        val u = s.planUndo ?: return true
        val oldIds = u.plan.steps.map { it.id }.toSet()
        fun validTimer(t: Timer?) =
            t == null || (t.seconds >= 0 && (t.frozen == null || t.frozen in 0..t.seconds))
        return canUndo(s) &&
            u.plan.steps.size in 1..200 &&
            SpecificWarmup.validLinks(u.plan.steps) &&
            SpecificWarmup.validLinks(s.plan.steps) &&
            oldIds.size == u.plan.steps.size &&
            u.plan.copy(steps = s.plan.steps) == s.plan &&
            u.plan.steps.all { old -> s.plan.steps.any { it == old } } &&
            s.actual.all { it.step in oldIds } &&
            oldIds.containsAll(s.done + u.pending + u.skipped) &&
            (s.done intersect (u.pending + u.skipped)).isEmpty() &&
            u.skipped.containsAll(u.retired) &&
            validReference(u.plan, u.plannedReference) &&
            (u.current == null || u.current in oldIds) &&
            u.stage !in setOf(Stage.COMPLETE, Stage.ABORTED) &&
            validTimer(u.timer) &&
            validTimer(u.workTimer)
    }

    fun apply(s: Session, a: Action): Session {
        require(s.finished == null && s.stage !in setOf(Stage.COMPLETE, Stage.ABORTED))
        val edit = requireNotNull(a.edit)
        require(s.plan.steps.size <= 200) { "Limite de 200 étapes atteinte" }
        val old = s.plan.steps
        val target = old.find { it.id == edit.target }
        var steps = old
        var skipped = s.skipped
        var pending = s.pending
        var retired = s.retired
        fun retirePreparation(targetId: String) {
            val ids =
                old.filter { it.prepares == targetId && it.id !in s.done }.map { it.id }.toSet()
            require(
                old.none {
                    it.id != targetId &&
                        it.id !in s.done + s.skipped &&
                        it.dependsOn.any { dep -> dep in ids }
                }
            ) {
                "Cette préparation est requise par une autre étape."
            }
            skipped += ids
            retired += ids
            pending -= ids
        }
        when (edit.kind) {
            PlanEditKind.ADD,
            PlanEditKind.REPLACE -> {
                val added = requireNotNull(edit.step) { "Prescription requise" }
                val preparation = edit.preparation
                val inserted = listOfNotNull(preparation, added)
                require(
                    old.size + inserted.size <= 200 &&
                        inserted.map { it.id }.distinct().size == inserted.size &&
                        inserted.all {
                            it.id.isNotBlank() && old.none { previous -> previous.id == it.id }
                        }
                ) {
                    "Identifiant d’étape déjà utilisé"
                }
                require(
                    added.block in editableBlocks &&
                        added.sets in 1..20 &&
                        added.adjustment == null &&
                        added.prepares == null
                ) {
                    "Ajout réservé au travail, tronc et mobilité"
                }
                require(
                    preparation == null ||
                        preparation.prepares == added.id && added.dependsOn.contains(preparation.id)
                ) {
                    "Préparation liée à l’exercice requise"
                }
                require(
                    s.plan.steps.none {
                        it.block == Block.COOLDOWN &&
                            (it.id in s.done || s.actual.any { r -> r.step == it.id })
                    }
                ) {
                    "Le retour au calme a déjà commencé ; terminez cette séance avant d’en préparer une autre."
                }
                if (edit.kind == PlanEditKind.REPLACE) {
                    require(
                        target != null &&
                            target.block in editableBlocks &&
                            target.id !in s.done + s.skipped
                    ) {
                        "Choisissez une étape encore à effectuer"
                    }
                    val retained = SpecificWarmup.remainingPrerequisites(s, target)
                    require(
                        added.block == target.block &&
                            added.dependsOn == retained + listOfNotNull(preparation?.id)
                    ) {
                        "Conserver le bloc et les prérequis de l’étape"
                    }
                    require(
                        old.none { target.id in it.dependsOn && it.id !in s.done + s.skipped }
                    ) {
                        "Cette étape est un prérequis : son remplacement bloquerait la suite."
                    }
                    retirePreparation(target.id)
                    skipped += target.id
                    retired += target.id
                    pending -= target.id
                    steps =
                        old.take(old.indexOf(target) + 1) +
                            inserted +
                            old.drop(old.indexOf(target) + 1)
                } else {
                    require(edit.target == null)
                    val index =
                        old.indexOfFirst { it.block == Block.COOLDOWN }
                            .let { if (it < 0) old.size else it }
                    steps = old.take(index) + inserted + old.drop(index)
                }
            }
            PlanEditKind.REMOVE -> {
                require(
                    edit.step == null &&
                        edit.preparation == null &&
                        target != null &&
                        target.id !in s.done + s.skipped
                ) {
                    "Choisissez une étape encore à effectuer"
                }
                require(target.block in editableBlocks) {
                    "Échauffement et retour au calme restent disponibles"
                }
                require(old.none { target.id in it.dependsOn && it.id !in s.done + s.skipped }) {
                    "Cette étape est un prérequis pour la suite"
                }
                retirePreparation(target.id)
                skipped += target.id
                retired += target.id
                pending -= target.id
            }
            PlanEditKind.REORDER -> {
                require(edit.step == null && edit.preparation == null && edit.target == null)
                require(
                    edit.order.size == old.size && edit.order.toSet() == old.map { it.id }.toSet()
                ) {
                    "L’ordre doit conserver toutes les étapes"
                }
                val fixed = s.done + s.skipped + s.actual.map { it.step }
                require(old.indices.all { old[it].id !in fixed || old[it].id == edit.order[it] }) {
                    "Les étapes déjà réalisées conservent leur place"
                }
                steps = edit.order.map { id -> old.first { it.id == id } }
                require(steps != old) { "L’ordre n’a pas changé" }
            }
        }
        require(SpecificWarmup.validLinks(steps)) {
            "L’échauffement spécifique doit précéder et préparer son exercice."
        }
        require(
            steps
                .filter { it.prepares == null }
                .zipWithNext()
                .all { (a, b) -> phase(a.block) <= phase(b.block) }
        ) {
            "Conserver l’échauffement avant le travail et le retour au calme à la fin"
        }
        require(
            steps.indices.all { index ->
                steps.take(index).map { it.id }.containsAll(steps[index].dependsOn)
            }
        ) {
            "Respectez l’ordre des prérequis"
        }
        val unfinished = steps.filter {
            it.id !in s.done + skipped + pending && s.done.containsAll(it.dependsOn)
        }
        val oldCurrent = old.find { it.id == s.current }
        val current =
            when {
                edit.kind == PlanEditKind.REPLACE &&
                    (edit.target == s.current || oldCurrent?.prepares == edit.target) ->
                    edit.preparation?.id ?: edit.step!!.id
                s.current in skipped -> unfinished.firstOrNull()?.id
                edit.kind == PlanEditKind.REORDER &&
                    s.actual.none { it.step == s.current } &&
                    s.current !in s.done -> unfinished.firstOrNull()?.id
                s.current == null -> unfinished.firstOrNull()?.id
                else -> oldCurrent?.id
            }
        val changed = current != s.current
        val stage =
            if (!changed || s.stage in setOf(Stage.REST, Stage.PAUSED)) s.stage
            else Stage.TRANSITION
        return s.copy(
            plan = s.plan.copy(steps = steps),
            plannedReference =
                (s.plannedReference
                        ?: s.plan.steps
                            .filter { it.block in editableBlocks }
                            .groupBy { it.exercise }
                            .mapValues { (_, v) -> v.sumOf { it.sets } })
                    .let { baseline ->
                        edit.step?.let {
                            if (it.exercise !in baseline) baseline + (it.exercise to it.sets)
                            else baseline
                        } ?: baseline
                    },
            retired = retired,
            current = current,
            pending = pending,
            skipped = skipped,
            stage = stage,
            previous =
                if (changed && s.stage == Stage.PAUSED && s.previous != Stage.REST) Stage.TRANSITION
                else s.previous,
            workTimer = if (changed) null else s.workTimer,
            resumeWorkTimer = if (changed) false else s.resumeWorkTimer,
            corrections =
                s.corrections +
                    SessionCorrection(
                        a.id,
                        "EDIT_PLAN_${edit.kind.name}",
                        a.at,
                        edit.target ?: edit.step?.id,
                    ),
            planUndo =
                PlanEditUndo(
                    a.id,
                    s.actions.size + 1,
                    s.plan,
                    s.current,
                    s.stage,
                    s.previous,
                    s.pending,
                    s.skipped,
                    s.timer,
                    s.workTimer,
                    s.resumeWorkTimer,
                    s.retired,
                    s.plannedReference,
                ),
        )
    }

    fun undo(s: Session, a: Action): Session {
        require(canUndo(s) && validUndo(s)) {
            "Une autre action a suivi : adaptez à nouveau la suite sans effacer le réalisé."
        }
        val previous = requireNotNull(s.planUndo)
        return s.copy(
            plan = previous.plan,
            current = previous.current,
            stage = previous.stage,
            previous = previous.previous,
            pending = previous.pending,
            skipped = previous.skipped,
            timer = previous.timer,
            workTimer = previous.workTimer,
            resumeWorkTimer = previous.resumeWorkTimer,
            retired = previous.retired,
            plannedReference = previous.plannedReference,
            planUndo = null,
            corrections =
                s.corrections + SessionCorrection(a.id, "UNDO_PLAN_EDIT", a.at, previous.action),
        )
    }

    /**
     * Uses the same equipment/restriction/readiness rules as new prescriptions, without rewriting
     * any other step.
     */
    fun review(pack: Pack, input: Input, s: Session, edit: PlanEdit, now: Long): List<String> {
        apply(
            s,
            Action("structural-check", s.id, ActionKind.EDIT_PLAN, now, 0, "check", edit = edit),
        )
        val notes = mutableListOf("Les ${s.actual.size} résultats déjà enregistrés sont conservés.")
        edit.step?.let { step ->
            val errors = Validator(pack).stepErrors(step, input.equipment).toMutableList()
            val e = requireNotNull(pack.exercises.find { it.id == step.exercise })
            if (step.perSide != e.unilateral) errors += "Vérifiez la dose par côté"
            if (
                e.equipment.any { id ->
                    pack.equipment.any { it.id == id && it.kind != LoadKind.BODYWEIGHT }
                } && step.load.kind == LoadKind.BODYWEIGHT
            )
                errors += "Cet exercice exige une charge et un matériel confirmés"
            if (step.rir?.let { it !in 0..10 } == true || step.rest !in 0..86400)
                errors += "Repos ou RIR invalide"
            if (e.type == "strength" && step.reps != null && step.tempo.isNullOrBlank())
                errors += "Tempo requis pour ce mouvement de force"
            if (!TempoInput.valid(step.tempo))
                errors += "Vérifiez les secondes de chaque phase du tempo"
            if (demanding(e, step.rir, step.paceLow, input.settings.easyPace) && !step.hard)
                errors += "Effort exigeant : contraintes à vérifier"
            val candidate =
                Plan(
                    "custom-live-${s.id}",
                    s.plan.name,
                    s.plan.sport,
                    // The selected display block must not bypass return-to-training checks.
                    listOf(step.copy(block = Block.MAIN)),
                    calibration = s.plan.calibration,
                )
            errors += PrescriptionPlanning(pack, now).prepare(candidate, input).errors
            val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
            val fatigueInput =
                if (s.actual.isEmpty()) input
                else
                    input.copy(
                        activities =
                            input.activities.filterNot { it.id == s.id } +
                                SessionReducer.activity(s.copy(finished = now), "UTC")
                    )
            errors +=
                engine.stepSafetyErrors(
                    step,
                    input,
                    s.plan.calibration,
                    engine.replay(fatigueInput),
                )
            edit.preparation?.let { warm ->
                val expected =
                    SpecificWarmup.create(
                        pack,
                        step.copy(dependsOn = step.dependsOn - warm.id),
                        warm.load,
                        warm.id,
                        input.equipment,
                    )
                require(warm == expected) { "Vérifiez le protocole de préparation spécifique." }
                errors +=
                    engine.stepSafetyErrors(
                        warm,
                        input,
                        s.plan.calibration,
                        engine.replay(fatigueInput),
                    )
                notes +=
                    "Échauffement spécifique : ${e.fr} · ${warm.label()} · à effectuer avant le travail, sans crédit de travail."
            }
            require(errors.isEmpty()) { errors.distinct().joinToString(" · ") }
            notes += "${e.fr} : ${step.label()}"
            if (edit.kind == PlanEditKind.REPLACE)
                notes +=
                    "Remplacement choisi manuellement : les qualités travaillées peuvent différer. Aucun crédit n’est donné au travail abandonné."
        }
        if (edit.kind == PlanEditKind.REMOVE)
            notes +=
                "Seule la suite de cette étape est abandonnée ; ses séries validées restent dans le journal."
        if (edit.kind == PlanEditKind.REORDER)
            notes += "L’ordre de la suite change ; charges, doses et prérequis sont conservés."
        return notes
    }
}
