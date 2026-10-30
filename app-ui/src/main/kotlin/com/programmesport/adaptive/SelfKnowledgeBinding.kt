package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.self.*
import java.time.Instant
import java.time.ZoneId

/** First sport-only P8 slice. Health observations and constraints are outside this presentation. */
internal object SelfKnowledgeBinding {
    /** D-14 : le débrief P8 d'une séance enregistrée, sur le même journal sportif que la page « Ce que je sais » (santé exclue). */
    fun debrief(state:Snapshot,pack:Pack,now:Long,zone:ZoneId,activityId:String):SelfReview {
        val authorized=AssistantModelPrivacy.world(assistantWorld(state,pack,now,zone))
        val input=authorized.input.copy(pain=emptyList())
        val ids=input.activities.map {it.id}.toSet()+input.goals.map {it.id}+input.sessions.map {it.id}+authorized.tests.map {it.id}
        val entries=state.entries.filter {it.entity in ids}.map {it.copy(payload="")}
        return SelfModel.debrief(pack,SelfJournal(input,tests=authorized.tests,entries=entries),now,activityId)
    }

    fun read(state:Snapshot,pack:Pack,now:Long,zone:ZoneId):SelfKnowledgePresentation {
        val authorized=AssistantModelPrivacy.world(assistantWorld(state,pack,now,zone))
        val input=authorized.input.copy(pain=emptyList())
        val ids=input.activities.map {it.id}.toSet()+input.goals.map {it.id}+input.sessions.map {it.id}+authorized.tests.map {it.id}
        val entries=state.entries.filter {it.entity in ids}.map {it.copy(payload="")}
        val report=SelfModel.read(pack,SelfJournal(input,tests=authorized.tests,entries=entries),now)
        val projected = SelfKnowledgeSurface.project(report, assistantHealthAccess = false,
            emptyReasonFr = "Aucun constat sportif accompagné de sources dans le journal courant.")
        val presentation = projected.beliefs.associateBy { it.id }
        val conclusions = report.contracts.conclusions.associateBy { it.findingId }
        val findings=report.findings.filter {it.method in setOf("GOAL_LINK","QUALITY_EXPOSURE","FREQUENCY","STRENGTH_SERIES","RUN_SERIES","RUN_TEST")}.mapNotNull {f->
            val belief = presentation[f.id] ?: return@mapNotNull null
            val evidence=f.sources.mapNotNull {source->
                val node=when(source.kind) {
                    "activity"->input.activities.firstOrNull {it.id==source.id}?.let {SelfNode.Activity(it.id)}
                    "goal"->input.goals.firstOrNull {it.id==source.id}?.let {SelfNode.Goal(it.id)}
                    "session"->input.sessions.firstOrNull {it.id==source.id}?.let {SelfNode.Session(it.id)}
                    "exercise"->pack.exercises.firstOrNull {it.id==source.id}?.let {SelfNode.Exercise(it.id)}
                    "set"->input.sessions.firstOrNull {s->s.actual.any {it.id==source.id}}?.let {SelfNode.SetRecord(it.id,source.id)}
                    "test"->authorized.tests.firstOrNull {it.id==source.id}?.let {SelfNode.Test(it.id)}
                    else->null
                } ?: return@mapNotNull null
                SelfBeliefEvidence("${source.kind} · ${source.id} · révision ${source.revision ?: "non fournie"}",node)
            }
            if(evidence.isEmpty())null else SelfBeliefFinding(f.id,
                "${belief.statementFr}${conclusions[f.id]?.let { "\n${it.whyFr}" }.orEmpty()}\n${Instant.ofEpochMilli(f.periodFrom).atZone(zone).toLocalDate()} → ${Instant.ofEpochMilli(f.periodUntil).atZone(zone).toLocalDate()} · ${f.engine}",
                when(f.nature) {
                    EpistemicNature.DECLARATION->SelfKnowledgeNature.DECLARED
                    EpistemicNature.MEASUREMENT->SelfKnowledgeNature.MEASURED
                    EpistemicNature.ESTIMATION->SelfKnowledgeNature.ESTIMATED
                    EpistemicNature.DEDUCTION->SelfKnowledgeNature.INFERRED
                },SelfKnowledgeConfidence.valueOf(belief.confidence.name),evidence,belief.reviewedOn)

        }
        return SelfKnowledge.present(findings,emptyList(),"Aucun constat sportif accompagné de sources dans le journal courant.")
    }
}
