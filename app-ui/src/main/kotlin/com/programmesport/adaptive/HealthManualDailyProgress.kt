package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Read checkpoints only: a verified day may have an absent value, never an invented zero. */
internal object HealthManualDailyProgress {
    data class Span(val from:LocalDate,val until:LocalDate,val zone:String) {
        val days:Long get()=ChronoUnit.DAYS.between(from,until)
        fun phraseFr()="Totaux journaliers vérifiés du $from au ${until.minusDays(1)} ($zone)"
    }
    fun span(state:HealthManualImportState?,type:String):Span? {
        if(type !in HealthConnectDailyAggregateReader.types)return null
        val choice=state?.choice ?: return null
        if(type !in choice.types)return null
        val first=state.dailyUntil[type]?.let(LocalDate::parse) ?: return null
        val from=LocalDate.parse(choice.from);val until=LocalDate.parse(choice.until)
        return if(first>=from && first<until)Span(first,until,choice.zone) else null
    }
    fun hasProgress(state:HealthManualImportState):Boolean = state.dailyUntil.keys.any {span(state,it)!=null}
    fun faultFr(fault:HealthImportFault):String = when {
        fault.reason==HealthFailureReason.QUERY_TIMEZONE_CHANGED->"fuseau de lecture différent : les totaux déjà conservés restent inchangés"
        fault.code==HealthImportCode.HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED->"historique étendu non autorisé lors de la lecture"
        fault.result==HealthTaskResult.MISSING_PERMISSION->"autorisation manquante pour les totaux journaliers"
        fault.result==HealthTaskResult.UNAVAILABLE->"totaux journaliers non disponibles sur ce téléphone"
        fault.result==HealthTaskResult.LOCAL_ERROR->"enregistrement des totaux journaliers interrompu"
        else->"la source n'a pas terminé les totaux journaliers"
    }
    fun partialStatusFr(state:HealthManualImportState):String? {
        if(!hasProgress(state))return null
        val history=state.dailyFaults.values.any {it.code==HealthImportCode.HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED}
        return "Lecture partielle : des totaux journaliers ont déjà été vérifiés. "+
            if(history)"L’historique plus ancien n’est pas autorisé ; les jours déjà lus sont conservés."
            else "Les autres lectures restent à reprendre."
    }
}
