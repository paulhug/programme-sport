package com.programmesport.experience.training

import com.programmesport.*

/** Descriptive comparison only: every past dose is a real source series, never a synthetic minimum. */
object NextSessionComparison {
    fun of(source: Session, next: Plan, exercises: Map<String, Exercise>, now: Long): List<NextSportSessionBinding.ChangeView> {
        val closedAt = minOf(source.finished ?: return emptyList(), now)
        val steps = ((source.initialPlan ?: source.plan).steps + source.plan.steps).associateBy { it.id }
        fun work(step: Step) = step.prepares == null && step.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY)
        return next.steps.filter(::work).flatMap { proposed ->
            source.actual.filter { it.exercise == proposed.exercise && steps[it.step]?.let(::work) == true }
                .groupBy { it.step }.map { (stepId, records) ->
                    val original = steps.getValue(stepId)
                    val accepted = records.filter { it.exercise == original.exercise && it.block == original.block && ResultValidation.valid(it) &&
                        it.at in source.started..closedAt }.distinctBy { it.id }.sortedBy { it.ordinal }
                    val conventions = accepted.all { it.perSide == proposed.perSide && it.load.kind == proposed.load.kind &&
                        it.load.equipment == proposed.load.equipment && it.load.tare == proposed.load.tare && it.load.band == proposed.load.band }
                    val notices = buildList {
                        if (source.stage != Stage.COMPLETE) add("Séance source partielle : cette comparaison ne valide aucun gain de niveau.")
                        if (source.plan.calibration || accepted.any { it.context == "calibration" }) add("Prise de repères : aucun record n’est établi ici.")
                        if (source.corrections.isNotEmpty()) add("Les valeurs actuelles corrigées et les retraits sont pris en compte ; aucun gain n’est déduit de la correction.")
                        if (accepted.size != records.size) add("Certaines séries ont des valeurs ou une date non exploitables ; consulte leur source.")
                        if (!conventions) add("Charges non comparables : matériel, tare, convention ou compte par côté différents.")
                        if (proposed.seconds != null && accepted.any { it.seconds == null }) add("Durée réalisée absente : aucune comparaison de cadence.")
                        else if (proposed.seconds != null && accepted.any { it.seconds != proposed.seconds }) add("Fenêtres de durée différentes : aucune comparaison de cadence.")
                    }
                    NextSportSessionBinding.ChangeView(
                        exerciseFr = exercises[proposed.exercise]?.fr ?: proposed.exercise,
                        beforeFr = accepted.joinToString(" ; ") { "série ${it.ordinal} : ${LiveSessions.setText(it)}" }
                            .ifEmpty { "Aucune série exploitable pour cette comparaison." },
                        afterFr = Prescriptions.of(proposed, exercises[proposed.exercise]).lineFr,
                        whyFr = proposed.adjustment?.takeIf { source.id in it.evidence || it.episode == source.id }?.reason,
                        sourceStepId = stepId,
                        sourceResultIds = records.map { it.id }.distinct(),
                        noticeFr = notices.takeIf { it.isNotEmpty() }?.joinToString(" "),
                    )
                }
        }
    }
}
