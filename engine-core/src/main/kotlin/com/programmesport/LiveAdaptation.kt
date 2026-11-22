package com.programmesport

import kotlin.math.floor

enum class LiveAdaptationSignal { TOO_HARD, FATIGUE }

data class LiveAdaptationProposal(
    val edit: PlanEdit? = null,
    val factsFr: List<String> = emptyList(),
    val unavailableFr: String? = null,
)

/** Proposes a smaller remaining dose; the existing audited review/confirmation applies it. */
object LiveAdaptation {
    private val blocks = setOf(Block.MAIN, Block.CORE, Block.MOBILITY)

    fun propose(pack: Pack, input: Input, session: Session, signal: LiveAdaptationSignal,
        now: Long): LiveAdaptationProposal {
        fun unavailable(message: String) = LiveAdaptationProposal(unavailableFr = message)
        if (now < session.started || session.finished != null ||
            session.stage !in setOf(Stage.WORK, Stage.REST, Stage.TRANSITION))
            return unavailable("Reprends une séance en cours pour adapter sa suite.")
        val remaining = session.plan.steps.filter {
            it.block in blocks && it.prepares == null && it.id !in session.done + session.skipped + session.retired + session.pending &&
                session.done.containsAll(it.dependsOn)
        }
        val target = remaining.firstOrNull { it.id == session.current } ?: remaining.firstOrNull()
            ?: return unavailable("Aucune étape de travail ne reste à alléger.")
        val recorded = session.actual.count { it.step == target.id }
        val setsLeft = target.sets - recorded
        if (setsLeft <= 0) return unavailable("Cette étape est déjà réalisée ; poursuis vers la suivante.")
        if (session.plan.steps.any { target.id in it.dependsOn && it.id !in session.done + session.skipped + session.retired + session.pending })
            return unavailable("Cette étape prépare la suite : conserve ses prérequis ou termine-la explicitement.")
        val source = when (signal) {
            LiveAdaptationSignal.TOO_HARD -> "Tu as indiqué « trop dur »."
            LiveAdaptationSignal.FATIGUE -> "Tu as indiqué de la fatigue."
        }
        var step = target.copy(
            id = freshId(session, target.id), sets = setsLeft,
            dependsOn = SpecificWarmup.remainingPrerequisites(session, target),
            adjustment = null, suggestion = null,
        )
        // Fatigue reduces volume first. A difficult set reduces its dose first.
        val reps = target.reps
        val seconds = target.seconds
        val distance = target.distanceM
        if (signal == LiveAdaptationSignal.FATIGUE && setsLeft > 1) {
            step = step.copy(sets = maxOf(1, floor(setsLeft * 0.75).toInt()))
        } else {
            step = when {
                reps != null && reps > 1 -> step.copy(reps = maxOf(1, floor(reps * 0.8).toInt()))
                seconds != null && seconds > 1 -> step.copy(seconds = maxOf(1, floor(seconds * 0.8).toInt()))
                distance != null && distance.isFinite() && distance > 0 -> step.copy(distanceM = distance * 0.8)
                setsLeft > 1 -> step.copy(sets = setsLeft - 1)
                else -> return unavailable("La dose restante est déjà minimale. Tu peux passer cette étape ou arrêter la séance.")
            }
        }
        step = step.copy(instruction = "$source Dose restante allégée ; garde une exécution confortable et arrête en cas de douleur.")
        val edit = PlanEdit(PlanEditKind.REPLACE, target.id, step)
        try {
            LiveSessionEditing.review(pack, input, session, edit, now)
        } catch (error: IllegalArgumentException) {
            return unavailable(error.message ?: "Les contraintes actuelles ne permettent pas cette adaptation.")
        }
        val exercise = pack.exercises.firstOrNull { it.id == target.exercise }?.fr ?: target.exercise
        return LiveAdaptationProposal(edit, listOf(source,
            "$exercise · suite prévue : ${target.copy(sets = setsLeft).label()}.",
            "Suite proposée : ${step.label()}.",
            "${session.actual.size} séries enregistrées conservées. La charge et le repos restent ceux de la séance."))
    }

    private fun freshId(session: Session, target: String): String {
        val used = session.plan.steps.map { it.id }.toSet()
        var index = 1
        while ("$target-allege-$index" in used) index++
        return "$target-allege-$index"
    }
}
