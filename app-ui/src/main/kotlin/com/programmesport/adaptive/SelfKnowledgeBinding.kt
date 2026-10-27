package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.self.*
import java.time.Instant
import java.time.ZoneId

/** First sport-only P8 slice. Health observations and constraints are outside this presentation. */
internal object SelfKnowledgeBinding {
    fun read(state:Snapshot,pack:Pack,now:Long,zone:ZoneId):SelfKnowledgePresentation {
        val authorized=AssistantModelPrivacy.world(assistantWorld(state,pack,now,zone))
        val input=authorized.input.copy(pain=emptyList())
        val ids=input.activities.map {it.id}.toSet()+input.goals.map {it.id}+authorized.tests.map {it.id}
        val entries=state.entries.filter {it.entity in ids}.map {it.copy(payload="")}
        val report=SelfModel.read(pack,SelfJournal(input,tests=authorized.tests,entries=entries),now)
        val findings=report.findings.filter {it.method in setOf("GOAL_LINK","QUALITY_EXPOSURE","FREQUENCY")}.mapNotNull {f->
            val evidence=f.sources.mapNotNull {source->
                val node=when(source.kind) {
                    "activity"->input.activities.firstOrNull {it.id==source.id}?.let {SelfNode.Activity(it.id)}
                    "goal"->input.goals.firstOrNull {it.id==source.id}?.let {SelfNode.Goal(it.id)}
                    "test"->authorized.tests.firstOrNull {it.id==source.id}?.let {SelfNode.Test(it.id)}
                    else->null
                } ?: return@mapNotNull null
                SelfBeliefEvidence("${source.kind} · ${source.id} · révision ${source.revision ?: "non fournie"}",node)
            }
            if(evidence.isEmpty())null else SelfBeliefFinding(f.id,
                "${f.whyFr}\n${Instant.ofEpochMilli(f.periodFrom).atZone(zone).toLocalDate()} → ${Instant.ofEpochMilli(f.periodUntil).atZone(zone).toLocalDate()} · ${f.engine}",
                when(f.nature) {
                    EpistemicNature.DECLARATION->SelfKnowledgeNature.DECLARED
                    EpistemicNature.MEASUREMENT->SelfKnowledgeNature.MEASURED
                    EpistemicNature.ESTIMATION->SelfKnowledgeNature.ESTIMATED
                    EpistemicNature.DEDUCTION->SelfKnowledgeNature.INFERRED
                },when(f.status) {
                    EvidenceStatus.CONSTAT->SelfKnowledgeConfidence.SUPPORTED
                    EvidenceStatus.TENDANCE_CONDITIONNELLE->SelfKnowledgeConfidence.CONDITIONAL_TREND
                    EvidenceStatus.HYPOTHESE->SelfKnowledgeConfidence.HYPOTHESIS
                    EvidenceStatus.INSUFFISANT->SelfKnowledgeConfidence.INSUFFICIENT
                },evidence,Instant.ofEpochMilli(now).atZone(zone).toLocalDate())
        }
        return SelfKnowledge.present(findings,emptyList(),"Aucun constat sportif accompagné de sources dans le journal courant.")
    }
}
