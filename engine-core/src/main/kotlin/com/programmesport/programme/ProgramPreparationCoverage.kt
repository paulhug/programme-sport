package com.programmesport.programme

import com.programmesport.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import java.time.ZoneId

/** Availability of actual current candidates. This never changes a method seal or credits a result. */
object ProgramPreparationCoverage {
    const val NO_SESSIONS_LABEL = "Aucune séance proposée"
    enum class State { EXERCISE_PREPARATION, GENERAL_PREPARATION, NO_CURRENT_PREPARATION }
    data class StepReference(val candidateId: String, val planId: String, val stepId: String, val exerciseId: String)
    data class Row(val goal: ProgramSheet.Goal, val state: State, val steps: List<StepReference>,
        val sources: List<SourceRef>, val explanationFr: String, val limitationFr: String) {
        override fun toString()="ProgramPreparationCoverage.Row(REDACTED)"
    }
    data class Availability(val candidateCount: Int, val explanationFr: String)
    data class Reading(val goalId: String, val goalHeadId: String, val programHeadId: String?,
        val canonicalRevision: String, val at: Long, val project: PathProject?, val rows: List<Row>,
        val availability: Availability, val ambition: com.programmesport.chemin.AmbitionSpec) {
        val preparedGoalCount get()=rows.count { it.state!=State.NO_CURRENT_PREPARATION }
        override fun toString()="ProgramPreparationCoverage.Reading(REDACTED)"
    }

    /** Presentation of the exact candidate list, not the BUILT seal of the available methods. */
    fun availability(project: PathProject?): Availability {
        val count=project?.sessions?.size ?: 0
        return Availability(count, when {
            project==null -> "Relis le programme avant de présenter une séance actuelle."
            count==0 -> "Les méthodes du chemin et leurs limites restent lisibles, mais aucune séance n’est proposée avec les disponibilités et contraintes relues. Aucune cible n’est retirée."
            else -> "$count séance(s) conditionnelle(s) proposée(s). Leur présence ne garantit pas une préparation de chaque cible ; aucune performance n’est déduite de ces prescriptions."
        })
    }

    fun read(canonical: CanonicalProgramContext.Reading, project: PathProject?, facts: PathFacts): Reading {
        val view=canonical.view
        require(CanonicalProgramContext.read(view.sourceGoal.id,facts,ZoneId.of(view.zoneId))==canonical) {
            "L’ambition ou son programme a changé : relis les sources de préparation."
        }
        val current=project.takeIf { view.trainingEnabled }
        if(current!=null) {
            require(current.canonicalRevision==facts.canonicalRevision && current.at==facts.at &&
                current.ambitions.singleOrNull()==CanonicalProgramContext.understand(view.effectiveGoal,ZoneId.of(view.zoneId))) {
                "La proposition ne correspond plus au même programme canonique."
            }
            require(PathPrescriptionCritic.violations(current,facts).isEmpty()) {
                "La proposition doit être relue avant d’annoncer ses préparations."
            }
        }
        data class Work(val candidate:PathSessionCandidate,val step:Step)
        val work=current?.sessions.orEmpty().flatMap { candidate -> candidate.plan.steps.filter {
            it.block in setOf(Block.MAIN,Block.CORE,Block.MOBILITY) && it.prepares==null
        }.map { Work(candidate,it) } }
        val compositionMethods=current?.coverage.orEmpty().filter {
            it.requirement.selection.capacityId=="composition_respiration.body_composition"
        }.flatMap { it.methodIds }.toSet()
        val rows=view.sheet.goals.map { goal ->
            val exercise=if(goal.kind==ProgramSheet.Kind.GRIP) "dead_hang" else goal.exercise
            val named=work.filter { exercise!=null && it.step.exercise==exercise }
            val specific=when(goal.kind) {
                ProgramSheet.Kind.BODY_WEIGHT,ProgramSheet.Kind.CARDIO -> emptyList()
                else -> named.filter { item -> goal.windowSeconds?.let {
                    item.step.sets==1 && item.step.seconds==it && !item.step.perSide
                } ?: true }
            }
            val general=when(goal.kind) {
                ProgramSheet.Kind.BODY_WEIGHT -> work.filter { it.candidate.methodId in compositionMethods }
                ProgramSheet.Kind.CARDIO -> work.filter { item -> facts.pack.exercises.find { it.id==item.step.exercise }
                    ?.transfers?.get("aerobic")?.let { it>0 }==true }
                ProgramSheet.Kind.GRIP -> emptyList() // a pull transfer never substitutes for a hang exercise
                else -> named
            }
            val selected=if(specific.isNotEmpty()) specific else general
            val state=when {
                specific.isNotEmpty() -> State.EXERCISE_PREPARATION
                general.isNotEmpty() -> State.GENERAL_PREPARATION
                else -> State.NO_CURRENT_PREPARATION
            }
            val explanation=when(state) {
                State.EXERCISE_PREPARATION -> "Un exercice de cette cible est présent dans les séances proposées ; c’est une préparation, pas une performance réalisée."
                State.GENERAL_PREPARATION -> "Une préparation générale est présente ; elle ne prouve ni la cible ni ses conditions de mesure."
                State.NO_CURRENT_PREPARATION -> if(!view.trainingEnabled)
                    "Cette ambition ou son programme ne permet pas de nouvelle préparation actuellement ; ses cibles sont conservées."
                    else "Aucune séance actuelle de ce projet ne prépare cette cible dans les conditions demandées. Relis les disponibilités, le matériel et les restrictions avant de recomposer."
            }
            val limitation=when(goal.kind) {
                ProgramSheet.Kind.BODY_WEIGHT -> "Aucune mesure de poids ou de composition corporelle n’est déduite de ces séances."
                ProgramSheet.Kind.GRIP -> "Le grip reste distinct des tractions ; sa mesure dépend du protocole et des conditions déclarés."
                ProgramSheet.Kind.CARDIO -> "Une préparation cardio ne mesure pas un chrono, une allure ou une capacité."
                else -> if(goal.windowSeconds!=null && specific.isEmpty() && named.isNotEmpty())
                    "L’exercice est présent, mais pas dans la fenêtre demandée : aucun résultat comparable n’est déduit."
                    else "Les charges, conventions, côtés et protocoles restent à relire ; aucune cible future ne devient un niveau mesuré."
            }
            Row(goal,state,selected.map { StepReference(it.candidate.id,it.candidate.plan.id,it.step.id,it.step.exercise) }.distinct(),
                selected.flatMap { it.candidate.sources }.distinct(),explanation,limitation)
        }
        return Reading(view.sourceGoal.id,canonical.goalHead.id,canonical.programHead?.id,facts.canonicalRevision,facts.at,
            current,rows,availability(current),CanonicalProgramContext.understand(view.effectiveGoal,ZoneId.of(view.zoneId)))
    }
}
