package com.programmesport.programme

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.chemin.c7.*
import java.time.*

/** Current metadata is separate from the literal ambition and its immutable adopted document. */
object CanonicalProgramContext {
    data class View(val sourceGoal: Goal, val program: GoalProgram?, val resolved: ResolvedGoal,
        val effectiveGoal: Goal, val sheet: ProgramSheet.Sheet, val citedDates: List<LocalDate>,
        val at: Long, val zoneId: String, val trainingEnabled: Boolean, val factsFr: List<String>) {
        override fun toString()="CanonicalProgramContext.View(REDACTED)"
    }
    data class Reading(val view: View, val goalHead: Entry, val programHead: Entry?, val canonicalRevision: String) {
        override fun toString()="CanonicalProgramContext.Reading(REDACTED)"
    }

    /** Display adapter for already decoded canonical snapshots. No ID-only cache or inferred removal. */
    fun resolve(goal: Goal, programs: List<GoalProgram>, now: Long, zone: ZoneId,
        catalog: List<Exercise> = emptyList()): View {
        require(programs.map { it.id }.distinct().size==programs.size)
        val program=programs.singleOrNull { it.id==goal.programId }
        require(program?.let(GoalPrograms::valid)!=false)
        val resolved=program?.let { GoalPrograms.resolve(it,goal) } ?: ResolvedGoal(goal,goal.priority,goal.deadline,false,false)
        val effective=goal.copy(priority=resolved.priority,deadline=resolved.deadline)
        val today=Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val sheet=ProgramSheet.read(effective,today,catalog,zone)
        val citations=ProgramSheet.citedDeadlines(goal.name)
        val facts=buildList {
            if(goal.programId!=null && program==null) add("Le programme associé est absent : les métadonnées propres sont conservées pour lecture, mais aucune proposition d’entraînement n’est préparée. Relis le rattachement ou détache explicitement l’ambition.")
            add(sheet.deadline?.let { "Échéance effective : ${GoalDates.display(resolved.deadline!!,zone)}" +
                if(resolved.deadlineInherited) " (héritée du programme)." else " (propre à l’ambition)." }
                ?: "Aucune échéance effective ; une date citée dans la phrase ne la rétablit pas.")
            add("Priorité effective : ${resolved.priority}" + if(resolved.priorityInherited) " (héritée du programme)." else " (propre à l’ambition).")
            if(citations.isNotEmpty()) add("Date(s) citée(s) dans la phrase historique : " + citations.joinToString { it.toString() } + ".")
            add("La phrase et le chemin adopté restent historiques ; aucune mesure ou réussite n’est déduite du calendrier.")
        }
        return View(goal,program,resolved,effective,sheet,citations,now,zone.id,
            Coach.active(goal) && (goal.programId==null || program?.status==GoalProgramStatus.ACTIVE),facts)
    }

    /** Binds the exact goal and parent heads, without replacing the caller's authorization projection. */
    fun read(goalId: String, facts: PathFacts, zone: ZoneId): Reading {
        val head=requireNotNull(facts.journal.entries.singleOrNull { it.kind=="goal" && it.entity==goalId && !it.deleted }) {
            "Cette ambition n’a plus de tête canonique disponible."
        }
        val goal=Codec.json.decodeFromString<Goal>(head.payload)
        require(goal.id==goalId)
        val parent=facts.journal.entries.singleOrNull { it.kind=="goal_program" && it.entity==goal.programId && !it.deleted }
        val program=parent?.let { Codec.json.decodeFromString<GoalProgram>(it.payload) }
        require(program==null || program.id==parent.entity)
        val view=resolve(goal,listOfNotNull(program),facts.at,zone,facts.pack.exercises)
        if(view.trainingEnabled) require(facts.journal.input.goals.singleOrNull { it.id==goalId } == view.effectiveGoal) {
            "Les métadonnées effectives de l’ambition doivent être relues depuis le même journal."
        }
        return Reading(view,head,parent,facts.canonicalRevision)
    }

    /** Numbers still come from the literal phrase; only the horizon comes from canonical metadata. */
    fun understand(effectiveGoal: Goal, zone: ZoneId): AmbitionSpec = AmbitionUnderstanding.understand(effectiveGoal.name)
        .copy(horizon=effectiveGoal.deadline?.let { Horizon(GoalDates.display(it,zone),Horizon.Kind.PERIOD) })

    fun project(reading: Reading, facts: PathFacts): PathProject = decorate(projectExact(reading,facts),reading.view)

    /** The replayable projection, without the program facts appended for reading: placement replays exactly this one. */
    fun projectExact(reading: Reading, facts: PathFacts): PathProject {
        checkCurrent(reading,facts)
        require(reading.view.trainingEnabled) { "Ce programme ou cette ambition est en pause : relis son état avant de proposer un chemin." }
        val spec=understand(reading.view.effectiveGoal,ZoneId.of(reading.view.zoneId))
        val selections=AmbitionProtocols.selections(reading.view.sourceGoal,facts)
        return CheminProjector.project(spec,facts,selections)
    }

    fun assess(reading: Reading, held: PathProject, before: SelfJournal, facts: PathFacts,
        refusedProposalIds: Set<String> = emptySet()): PathRevisionEngine.Assessment {
        checkCurrent(reading,facts)
        require(reading.view.trainingEnabled) { "Ce programme ou cette ambition est en pause : aucune nouvelle prescription." }
        val assessment=PathRevisionEngine.assess(held,before,facts,
            AmbitionProtocols.selections(reading.view.sourceGoal,facts),refusedProposalIds,
            listOf(understand(reading.view.effectiveGoal,ZoneId.of(reading.view.zoneId))))
        return assessment.copy(proposal=assessment.proposal?.let { proposal ->
            proposal.copy(recomposed=proposal.recomposed?.let { decorate(it,reading.view) })
        })
    }

    /** An explicitly chosen own value overrides inheritance, even when the raw value was null already. */
    fun ownDeadline(goal: Goal, deadline: Long?): Goal {
        require(deadline==null || deadline in -62135596800000L..253402300799999L)
        return goal.copy(deadline=deadline,inheritProgramDeadline=false)
    }
    fun ownPriority(goal: Goal, priority: Double): Goal {
        require(priority.isFinite() && priority in 0.5..1.5)
        return goal.copy(priority=priority,inheritProgramPriority=false)
    }

    fun decorate(project: PathProject, view: View): PathProject = project.copy(reasonsFr=(project.reasonsFr+view.factsFr).distinct())

    private fun checkCurrent(reading: Reading, facts: PathFacts) {
        require(read(reading.view.sourceGoal.id,facts,ZoneId.of(reading.view.zoneId))==reading) {
            "L’ambition ou son programme parent a changé : relis le calendrier et la priorité."
        }
    }
}
