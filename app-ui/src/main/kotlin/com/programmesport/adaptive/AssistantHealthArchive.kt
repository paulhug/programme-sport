package com.programmesport.adaptive

import android.app.Application
import com.programmesport.*
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.*

/** The only archive-facing Assistant adapter. The model cannot call the store or select columns. */
internal class AssistantHealthArchive(private val open:suspend ()->HealthDataStore):AssistantHealthPort {
    companion object {
        fun forApplication(app:Application)=AssistantHealthArchive { withContext(Dispatchers.IO) { HealthDataFiles.open(app) } }
    }
    override suspend fun read(scope:AssistantHealthScope):AssistantHealthAnswer = try {
        withContext(Dispatchers.Default) {
            val data=open()
            val corrections=withContext(Dispatchers.IO) { data.corrections() }
            val types=when(scope.need) {
                AssistantHealthNeed.RESTING_TREND->setOf("RestingHeartRateRecord")
                else->setOf("ExerciseType","ExerciseSessionRecord","DistanceRecord")
            }
            val episodes=linkedMapOf<String,HealthEpisode>()
            suspend fun readWindow(from:Instant,until:Instant):Boolean {
                val window=withContext(Dispatchers.IO) {
                    while(true) { ensureActive();if(!data.indexBrowsePage(from,until))break;yield() }
                    data.overviewRecords(from,until,types=types)
                }
                if(window.limited || window.records.any { it.navigationIssue!=null })return false
                val rebuilt=HealthEpisodes.build(window.records,zone=scope.zone,corrections=corrections)
                rebuilt.forEach { episodes[it.id]=it }
                return episodes.size<=4000
            }
            var earliest=scope.from;var latest=scope.until;var limited=false
            val recent=!scope.explicitPeriod && scope.need in setOf(AssistantHealthNeed.RECENT_BIKE,
                AssistantHealthNeed.COMPARE_5K,AssistantHealthNeed.SESSION_DIFFICULTY)
            if(recent) {
                val bounds=withContext(Dispatchers.IO) { data.bounds() }
                if(bounds!=null) {
                    var day=minOf(bounds.second.atZone(scope.zone).toLocalDate().plusDays(1),scope.until.atZone(scope.zone).toLocalDate())
                    latest=day.atStartOfDay(scope.zone).toInstant()
                    val first=bounds.first.atZone(scope.zone).toLocalDate()
                    var done=false
                    for(i in 0 until 120) {
                        ensureActive()
                        if(day<=first) { done=true;break }
                        val a=maxOf(first,day.minusDays(28))
                        earliest=a.atStartOfDay(scope.zone).toInstant()
                        if(!readWindow(earliest,day.atStartOfDay(scope.zone).toInstant())) { limited=true;break }
                        val count=episodes.values.count { e->when(scope.need) {
                            AssistantHealthNeed.RECENT_BIKE->e.kind==HealthEpisodeKind.BIKE
                            AssistantHealthNeed.COMPARE_5K->AssistantHealthAnalysis.fiveKm(e)
                            else->e.kind in AssistantHealthAnalysis.sports
                        } }
                        if(count>=(if(scope.need==AssistantHealthNeed.COMPARE_5K)2 else 5)) { done=true;break }
                        day=a
                    }
                    if(!done && earliest>bounds.first)limited=true
                }
            } else {
                var day=scope.from.atZone(scope.zone).toLocalDate()
                val end=scope.until.atZone(scope.zone).toLocalDate()
                while(day<end) {
                    ensureActive()
                    val next=minOf(day.plusDays(28),end)
                    if(!readWindow(day.atStartOfDay(scope.zone).toInstant(),next.atStartOfDay(scope.zone).toInstant())) { limited=true;break }
                    day=next
                }
            }
            if(earliest>=latest)AssistantHealthAnalysis.answer(scope,emptyList())
            else AssistantHealthAnalysis.answer(scope.copy(from=earliest,until=latest),if(limited)emptyList() else episodes.values.toList(),limited)
        }
    } catch(c:CancellationException) { throw c }
    catch(t:Throwable) {
        if(ScreenFailures.fatal(t))throw t
        AssistantHealthAnalysis.unavailable(if(healthViewLimit(t))"La vue demandée est trop dense ; choisissez un mois précis dans la question."
            else "La lecture locale n’a pas abouti ; les archives sont conservées. Réessayez depuis Santé.")
    }
}
