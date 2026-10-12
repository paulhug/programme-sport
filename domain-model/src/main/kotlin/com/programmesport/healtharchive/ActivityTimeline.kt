package com.programmesport.healtharchive

import java.math.BigDecimal
import java.time.Duration
import java.time.Instant

enum class TimelineNature { PLANNED, OBSERVED, INFERRED, CONFIRMED }
data class ContextQuantity(val value: String,val unit: String,val source: String)
data class PlannedContextBlock(val id: String,val ordinal: Int,val label: String,val activity: String,
    val prescriptions: Map<String,ContextQuantity>)
data class SessionContextAction(val id: String,val kind: String,val at: Instant,val block: String?,
    val quantities: Map<String,ContextQuantity> = emptyMap(),val revisedPlan: List<PlannedContextBlock>?=null)
data class ActiveSessionContext(val id: String,val program: String,val title: String,val start: Instant,
    val end: Instant?,val blocks: List<PlannedContextBlock>,val actions: List<SessionContextAction>,
    val interruptions: List<SessionContextAction> = emptyList(),val sourceRevision: String,
    val actionHistoryComplete: Boolean = true) {
    override fun toString()="ActiveSessionContext(REDACTED)"
}
data class HealthTimelineItem(val id: String,val nature: TimelineNature,val label: String,
    val at: Instant?,val end: Instant?,val references: List<String>,val confidence: ContextConfidence,
    val quantities: Map<String,ContextQuantity> = emptyMap(),val cause: String? = null,
    val rule: String = ActivityTimeline.VERSION) {
    override fun toString()="HealthTimelineItem(REDACTED)"
}
data class SessionEpisodeAssociation(val sessionId: String,val episodeId: String,
    val confidence: ContextConfidence,val reason: String,val contradictory: Boolean,
    val rule: String = ActivityTimeline.VERSION)
data class HealthTimeline(val items: List<HealthTimelineItem>,val associations: List<SessionEpisodeAssociation>,
    val warnings: List<String>,val rule: String = ActivityTimeline.VERSION)

/** Reconstructible context, not an adaptation command. Planned repetitions remain planned.
 * Physiology may support a hypothesis of effort; it never confirms a particular set by itself. */
object ActivityTimeline {
    const val VERSION="activity-timeline-1"
    fun build(session: ActiveSessionContext,episodes: List<HealthEpisode>,now: Instant): HealthTimeline {
        require(session.blocks.size<=1000 && session.actions.size<=20_000 && episodes.size<=20_000)
        val end=session.end ?: now
        require(end>=session.start)
        val items=mutableListOf<HealthTimelineItem>()
        session.blocks.sortedBy { it.ordinal }.forEach { block->items.add(HealthTimelineItem("planned:${session.id}:${block.id}",TimelineNature.PLANNED,
            block.label,null,null,listOf(session.sourceRevision,block.id),ContextConfidence.OBSERVED,block.prescriptions)) }
        items.add(HealthTimelineItem("start:${session.id}",TimelineNature.CONFIRMED,"Séance Programme Sport démarrée",session.start,null,
            listOf(session.sourceRevision),ContextConfidence.OBSERVED))
        val actions=session.actions.filter { it.at>=session.start && it.at<=end }.sortedWith(compareBy({it.at},{it.id}))
        require(session.blocks.size+actions.sumOf { it.revisedPlan?.size ?: 0 }<=20_000) { "HEALTH_TIMELINE_LIMIT" }
        fun planAt(at: Instant)=actions.lastOrNull { it.at<=at && it.revisedPlan!=null }?.revisedPlan ?: session.blocks
        actions.forEach { a->
            a.revisedPlan?.forEach { block->items.add(HealthTimelineItem("planned:${a.id}:${block.id}",TimelineNature.PLANNED,
                "Prescription révisée : ${block.label}",a.at,null,listOf(session.sourceRevision,a.id,block.id),ContextConfidence.OBSERVED,block.prescriptions)) }
            val label=when(a.kind) {
                "VALIDATE"->"Série / étape validée manuellement"
                "READY"->"Passage à l’étape suivante déclaré"
                "PAUSE"->"Pause déclarée";"RESUME"->"Reprise déclarée"
                "OCCUPIED"->"Équipement occupé déclaré";"SKIP"->"Étape passée par l’utilisateur"
                "FINISH"->"Fin de séance déclarée";"ABORT"->"Séance arrêtée"
                "START_TIMER"->"Minuteur d’effort démarré";"PAUSE_TIMER"->"Minuteur d’effort suspendu"
                "EXTEND"->"Repos prolongé dans le minuteur"
                "EDIT_PLAN","UNDO_PLAN_EDIT"->"Prescription modifiée"
                "EDIT_RESULT","UNDO_LAST","RESET_STEP","RESET_SESSION"->"Résultat / suivi corrigé : consulter les valeurs actuelles"
                else->"Action de séance enregistrée"
            }
            items.add(HealthTimelineItem(a.id,TimelineNature.CONFIRMED,label,a.at,null,listOf(session.sourceRevision,a.id),ContextConfidence.OBSERVED,a.quantities))
        }
        session.interruptions.forEach { a->items.add(HealthTimelineItem(a.id,TimelineNature.CONFIRMED,
            "Interruption annotée : ${a.kind}",a.at,null,listOf(session.sourceRevision,a.id),ContextConfidence.OBSERVED,cause="USER_ANNOTATION")) }
        // READY after a validation measures the interval between clicks, not a physiological rest.
        actions.forEachIndexed { index,action->if(action.kind=="VALIDATE") {
            val next=actions.subList(index+1,actions.size).firstOrNull { it.kind in setOf("READY","VALIDATE","FINISH","ABORT") }
            if(next?.kind=="READY") {
                val observed=HealthEpisodes.seconds(action.at,next.at)
                val planned=planAt(action.at).find { it.id==action.block }?.prescriptions?.get("rest")
                val annotations=session.interruptions.filter { it.at>=action.at && it.at<=next.at }
                items.add(HealthTimelineItem("interval:${action.id}",TimelineNature.OBSERVED,
                    "Intervalle entre validation et reprise · cause ${if(annotations.isEmpty())"inconnue" else "annotée par l’utilisateur"}",action.at,next.at,
                    listOf(action.id,next.id)+annotations.map { it.id },ContextConfidence.OBSERVED,
                    buildMap { put("observed_interval",ContextQuantity(observed.toPlainString(),"s","user_action_timestamps"));planned?.let { put("planned_rest",it) } },
                    cause=if(annotations.isEmpty())null else "USER_ANNOTATION"))
            }
        } }
        val stale=session.end==null && Duration.between(actions.lastOrNull()?.at ?: session.start,now)>Duration.ofHours(24)
        val associations=episodes.filter { !stale && it.end>session.start && it.start<end && it.kind !in setOf(HealthEpisodeKind.UNASSIGNED,HealthEpisodeKind.REST) }.map { e->
            val observed=e.seeds.map { EventProjection.activity(it.raw) }.filter { it!="UNKNOWN" }.toSet()
            val expected=planAt(e.start).map { it.activity }.filter { it!="UNKNOWN" }.toSet()
            val contradiction=observed.isNotEmpty() && expected.isNotEmpty() && observed.intersect(expected).isEmpty()
            val coverage=HealthEpisodes.seconds(maxOf(e.start,session.start),minOf(e.end,end))
                .divide(HealthEpisodes.seconds(e.start,e.end),6,java.math.RoundingMode.HALF_UP)
            val confidence=if(contradiction)ContextConfidence.UNKNOWN else if(coverage>=BigDecimal("0.8"))ContextConfidence.STRONG_CONCORDANCE else ContextConfidence.PROBABLE
            items.add(HealthTimelineItem("observed:${e.id}",TimelineNature.OBSERVED,e.title,e.start,e.end,e.sourceRevisions,ContextConfidence.OBSERVED))
            if(!contradiction) {
                val matching=planAt(e.start).filter { it.activity in observed }
                val validated=actions.filter { it.kind=="VALIDATE" }.mapNotNull { it.block }.toSet()
                if(matching.size==1 && matching.single().id !in validated)items.add(HealthTimelineItem("inferred:${e.id}",TimelineNature.INFERRED,
                    "Effort compatible avec ${matching.single().label}, sans validation manuelle ; séries et répétitions non établies",
                    maxOf(e.start,session.start),minOf(e.end,end),e.sourceRevisions+session.sourceRevision,ContextConfidence.PROBABLE))
            }
            SessionEpisodeAssociation(session.id,e.id,confidence,if(contradiction)"Type observé contradictoire avec le programme : lien temporel seulement" else "Chevauchement avec une intention de séance déclarée ; attribution dérivée réévaluable",contradiction)
        }
        val physiology=episodes.filter { it.kind==HealthEpisodeKind.UNASSIGNED }.flatMap { it.attachments }.map { it.point }
            .filter { !it.excludedByUser && it.metric=="heart_rate" && it.start>=session.start && it.end<=end && it.evidence.normalizedUnit=="bpm" && it.evidence.normalizedValue?.signum()==1 }
            .distinctBy { it.id }.sortedBy { it.start }
        if(!stale && physiology.isNotEmpty()) {
            items.add(HealthTimelineItem("physiology:${session.id}",TimelineNature.OBSERVED,
                "Mesures cardio reçues pendant la séance déclarée ; activité précise non identifiée",physiology.first().start,physiology.last().end,
                physiology.map { it.revision }.distinct(),ContextConfidence.OBSERVED))
            val elapsed=HealthEpisodes.seconds(physiology.first().start,physiology.last().end)
            val values=physiology.map { it.evidence.normalizedValue!! }
            val coherent=physiology.size>=3 && elapsed>=BigDecimal("30") && values.max()-values.min()>=BigDecimal("20") &&
                physiology.zipWithNext().all { (a,b)->Duration.between(a.start,b.start)<=Duration.ofMinutes(5) }
            if(coherent && actions.none { it.kind=="VALIDATE" })items.add(HealthTimelineItem("possible-effort:${session.id}",TimelineNature.INFERRED,
                "Un effort est possible pendant cette variation cardio et l’intention de séance. Sans validation manuelle, le mouvement, les séries et la cause restent inconnus.",
                physiology.first().start,physiology.last().end,physiology.map { it.revision }.distinct()+session.sourceRevision,ContextConfidence.PROBABLE))
        }
        if(associations.isEmpty() && physiology.isEmpty())items.add(HealthTimelineItem("waiting:${session.id}",TimelineNature.INFERRED,
            "Aucune observation d’appareil reçue pour cette séance ; l’activité n’est pas réputée absente",null,null,listOf(session.sourceRevision),ContextConfidence.UNKNOWN))
        return HealthTimeline(items,associations,buildList {
            if(!session.actionHistoryComplete)add("Session antérieure au suivi détaillé : historique des actions incomplet, aucun timestamp reconstitué arbitrairement.")
            if(session.end==null)add("Session active : les sources peuvent arriver en fin de séance ou plus tard ; aucun temps réel promis.")
            if(stale)add("Séance non clôturée sans action depuis plus de 24 h : pas de rattachement automatique à une intention ancienne.")
            if(associations.any { it.contradictory })add("Des observations contredisent le programme ; chronologie conservée sans la forcer à suivre le prévu.")
        })
    }
}
