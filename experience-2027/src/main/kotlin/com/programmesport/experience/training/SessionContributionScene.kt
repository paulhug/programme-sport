package com.programmesport.experience.training

import com.programmesport.LoadKind
import com.programmesport.programme.ProgramProgress
import com.programmesport.programme.ProgramSheet
import com.programmesport.programme.SessionAmbitionContributions
import java.math.BigDecimal
import java.math.RoundingMode

/** Local presentation only. The model receives the domain's separately authorized modelFacts. */
data class SessionContributionScene(val activityId: String, val outcomeFr: String, val sections: List<SessionContributionSection>) {
    override fun toString()="SessionContributionScene(REDACTED)"
}
data class SessionContributionSection(val id: String, val phraseFr: String, val contextFr: List<String>, val rows: List<SessionContributionRow>)
data class SessionContributionRow(val key: String, val titleFr: String, val declaredFr: String?, val beforeFr: String,
    val afterFr: String, val statusFr: String, val factsFr: List<String>, val sources: List<SessionAmbitionContributions.Witness>)

object SessionContributionScenes {
    fun read(reading: SessionAmbitionContributions.Reading): SessionContributionScene = SessionContributionScene(reading.activityId,
        if(reading.afterActivity==null) "Source de réalisation retirée : les repères correspondants ne sont plus actuels."
        else if(reading.afterActivity?.state==com.programmesport.ActivityState.PARTIAL) "Séries partielles enregistrées ; aucune réussite ou capacité validée n’est déduite."
        else "Contributions factuelles de cette source ; aucun objectif n’est marqué atteint automatiquement.",
        reading.ambitions.map { ambition ->
            SessionContributionSection(ambition.id,(ambition.after ?: ambition.before)!!.sourceGoal.name,
                (if(ambition.after==null) listOf("Ambition retirée du contexte actuel ; lecture de ses anciens repères seulement.") else emptyList())+
                    (ambition.after ?: ambition.before)!!.factsFr,ambition.rows.map { row ->
                    val sources=(row.work.map {it.witness}+listOfNotNull(row.activityWork?.let {SessionAmbitionContributions.Witness(it.source)})+row.referenceWitnesses+row.changes.flatMap {it.witnesses})
                        .distinctBy { listOf(it.source.kind,it.source.id,it.source.revision,it.parent?.kind,it.parent?.id,it.parent?.revision) }
                    SessionContributionRow("${row.goal.kind}:${row.goal.exercise}",row.goal.labelFr,
                        row.declaredStart?.let {"Départ déclaré : ${n(it)} ${if(row.goal.kind==ProgramSheet.Kind.REPS) "répétitions" else row.goal.unit}. Sans date de mesure."},
                        row.beforeReference?.let {"Avant : ${point(it,row.goal)}"} ?: "Avant : aucun repère enregistré comparable.",
                        row.afterReference?.let { reference ->
                            if (belongsTo(reference, reading.activityId)) "Après, repère de cette source : ${point(reference,row.goal)}"
                            else "Repère actuel du programme, issu d’une autre source : ${point(reference,row.goal)}. Il ne mesure pas le résultat de cette séance."
                        } ?: "Après : aucun nouveau repère mesuré attribué à cette cible.",
                        when {
                            row.changes.any {it.kind==SessionAmbitionContributions.ChangeKind.WITHDRAWN}->"Repère retiré, pas une baisse de capacité."
                            row.changes.any {it.kind==SessionAmbitionContributions.ChangeKind.RESTORED}->"Repère restauré, pas une nouvelle performance."
                            row.changes.any {it.kind==SessionAmbitionContributions.ChangeKind.CORRECTED}->"Source corrigée, pas un progrès déduit."
                            row.partial && row.work.isNotEmpty()->"Partiel : faits conservés, sans référence validée."
                            row.changes.isNotEmpty()->"Repère enregistré ; sa comparabilité dépend des conditions documentées."
                            row.work.isNotEmpty() || row.activityWork!=null ->"Travail enregistré ; mesure de capacité non établie."
                            else->"Non mesuré dans cette séance."
                        },row.factsFr,sources)
                })
        })
    /** The reference may be the latest PROGRAM point, including a pre-existing test or another workout. */
    private fun belongsTo(point: ProgramProgress.Point, activityId: String): Boolean =
        point.sourceKind == "set" && point.sourceParentId == activityId ||
            point.sourceKind == "activity" && point.sourceId == activityId

    private fun point(point:ProgramProgress.Point,goal:ProgramSheet.Goal):String {
        val unit=when(goal.kind) {
            ProgramSheet.Kind.LIFT ->when(point.loadKind) {LoadKind.PAIR->"kg par main";LoadKind.BAR_TOTAL->"kg au total";LoadKind.MACHINE->"kg affichés";else->"kg"}
            ProgramSheet.Kind.REPS->"répétitions";ProgramSheet.Kind.GRIP,ProgramSheet.Kind.TIME->"s"
            ProgramSheet.Kind.DISTANCE->"m";ProgramSheet.Kind.PACE->"s/km";ProgramSheet.Kind.BODY_WEIGHT->"kg";else->goal.unit
        }
        return (if(point.estimated) "≈ " else "")+n(point.value, point.estimated)+" $unit"+(if(point.estimated) " · estimation du moteur" else " · repère enregistré")
    }
    private fun n(value:Double, approximate:Boolean=false):String {
        val exact = BigDecimal.valueOf(value)
        return (if(approximate) exact.setScale(2,RoundingMode.HALF_UP) else exact)
            .stripTrailingZeros().toPlainString().replace('.',',')
    }
}
