package com.programmesport.adaptive

import android.app.Application
import com.programmesport.*
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.*

/** The only archive-facing Assistant adapter. The model cannot call the store or select columns. */
internal class AssistantHealthArchive(private val permitted:suspend ()->Boolean={true},
    private val accessRevision:(()->Any)?=null,
    private val currentZone:(()->ZoneId)?=null,
    private val open:suspend ()->HealthDataStore):AssistantHealthPort {
    companion object {
        fun forApplication(app:Application,accessRevision:(()->Any)?=null,currentZone:(()->ZoneId)?=null,permitted:suspend ()->Boolean={true})=
            AssistantHealthArchive(permitted=permitted,accessRevision=accessRevision,currentZone=currentZone,open={ withContext(Dispatchers.IO) { HealthDataFiles.open(app) } })
    }
    private fun denied()=AssistantHealthAnalysis.unavailable("L’accès aux archives est désactivé dans Paramètres → Assistant / IA.")
    override suspend fun read(scope:AssistantHealthScope):AssistantHealthAnswer = try {
        val authorization=accessRevision?.invoke()
        if(!permitted())denied() else {
        var sourcesCurrent:()->Boolean={false}
        val answer=withContext(Dispatchers.Default) {
            val data=open()
            val revision = data.changes.value
            val presentationEpoch = data.presentationEpoch.value
            sourcesCurrent={data.changes.value==revision && data.presentationEpoch.value==presentationEpoch}
            if(scope.need==AssistantHealthNeed.METRIC)return@withContext readMetric(data,scope)
            val corrections=withContext(Dispatchers.IO) { data.corrections() }
            val types=when(scope.need) {
                AssistantHealthNeed.RESTING_TREND->setOf("RestingHeartRateRecord")
                else->setOf("ExerciseType","ExerciseSessionRecord","DistanceRecord")
            }
            var episodes=emptyList<HealthEpisode>()
            var competingViews=false
            suspend fun readWindow(from:Instant,until:Instant):Boolean {
                val window=withContext(Dispatchers.IO) {
                    while(true) { ensureActive();if(!data.indexBrowsePage(from,until))break;yield() }
                    data.overviewRecords(from,until,types=types)
                }
                if(window.limited || window.records.any { it.navigationIssue!=null })return false
                val rebuilt=HealthEpisodes.build(window.records,zone=scope.zone,corrections=corrections)
                val views=HealthEpisodeViews.singleViews(episodes+rebuilt, {it.id}, {it.identityReference},
                    {it.sourceRevisions.size+it.attachments.size})
                episodes=views.values
                competingViews=competingViews || views.ambiguous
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
                        val count=episodes.count { e->when(scope.need) {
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
            if (data.changes.value != revision || data.presentationEpoch.value != presentationEpoch)
                return@withContext AssistantHealthAnalysis.unavailable("Les sources ou tes corrections ont changé pendant la lecture. Réessaie pour relire les faits à jour.")
            val computed=if(competingViews)AssistantHealthAnalysis.unavailable("Des vues de fenêtres concurrentes ne permettent pas de compter les séances sûrement. Les observations distinctes restent dans les sources.")
            else if(earliest>=latest)AssistantHealthAnalysis.answer(scope,emptyList())
            else AssistantHealthAnalysis.answer(scope.copy(from=earliest,until=latest),if(limited)emptyList() else episodes,limited)
            // V1.1 lot 4 : Samsung n'écrit pas de FC au repos. Sans elle, le flux cardiaque continu donne un
            // « rythme habituel », dit comme tel, jamais présenté comme une FC au repos.
            if(scope.need==AssistantHealthNeed.RESTING_TREND && computed.text.startsWith("Je peux suivre l'évolution de ta FC au repos. Aucune mesure"))
                heartRateHabit(data,scope)?.let { rows -> AssistantHealthAnswer(
                    "Ta source n'enregistre pas de FC au repos. Voici ton rythme cardiaque habituel, lu sur le flux continu de la période :\n"+
                        rows.joinToString("\n")+"\nCe n'est pas une FC au repos mesurée ; calcul descriptif, aucune conclusion médicale.",
                    computed.facts+rows+listOf("Méthode — moyenne et valeur basse de chaque jour, puis médiane sur la période, source par source.")) } ?: computed
            else computed
        }
        // Revocation during a long bounded read also prevents delivering the just-read facts.
        if(!permitted() || accessRevision?.invoke() !== authorization)denied()
        else if(!sourcesCurrent() || currentZone?.invoke()?.normalized()?.let {it!=scope.zone.normalized()}==true)
            AssistantHealthAnalysis.unavailable("Les sources, tes corrections ou le fuseau ont changé pendant la lecture. Réessaie pour relire les faits à jour.")
        else answer
        }
    } catch(c:CancellationException) { throw c }
    catch(t:Throwable) {
        if(ScreenFailures.fatal(t))throw t
        AssistantHealthAnalysis.unavailable(if(healthViewLimit(t))"La vue demandée est trop dense ; choisissez un mois précis dans la question."
            else "La lecture locale n’a pas abouti ; les archives sont conservées. Réessaie depuis Santé.")
    }

    /** Rythme habituel par source : médiane des moyennes quotidiennes et des valeurs basses quotidiennes. */
    private suspend fun heartRateHabit(data:HealthDataStore,scope:AssistantHealthScope):List<String>? {
        var sources:Map<String,HealthMetricAggregationRead>?=null
        val read=readHealthMetricAggregation(data,"heart_rate","bpm","assistant-all-sources",HealthMetricRange(scope.from,scope.until),scope.zone,
            onSources={ sources=it })
        if(read.limited)return null
        fun median(v:List<java.math.BigDecimal>)=v.sorted().let { s-> if(s.size%2==1)s[s.size/2] else (s[s.size/2-1]+s[s.size/2]).divide(java.math.BigDecimal(2)) }
        fun n(v:java.math.BigDecimal)=v.setScale(0,java.math.RoundingMode.HALF_UP).toPlainString()
        val rows=sources.orEmpty().values.filter { !it.limited && it.days.distinctBy { d->d.day }.size>=3 }.take(4).mapIndexed { i,src->
            val days=src.days.distinctBy { it.day }
            "Source ${i+1} : moyenne quotidienne habituelle ${n(median(days.map { it.mean }))} bpm, valeur basse quotidienne habituelle "+
                "${n(median(days.map { it.minimum.value }))} bpm, sur ${days.size} jours."
        }
        return rows.ifEmpty { null }
    }

    private suspend fun readMetric(data:HealthDataStore,scope:AssistantHealthScope):AssistantHealthAnswer {
        val context=scope.metric!!
        val range=HealthMetricRange(scope.from,scope.until)
        if(Duration.between(scope.from,scope.until)<=Duration.ofHours(25)) {
            val read=readHealthMetricWindow(data,range,scope.zone)
            if(read.limited)return AssistantHealthMetricAnalysis.answer(context,scope.zone,null,true)
            val values=read.values.filter { it.metric==context.metric && it.unit==context.unit && it.sourceKey==context.sourceKey }
            val stats=HealthMetricExplorer.statistics(values,scope.zone)
            val latest=values.maxByOrNull { it.at }
            val evidence=stats?.let { AssistantHealthMetricEvidence(it.observations.toLong(),it.daysObserved,
                it.minimum.value,it.minimum.at,it.maximum.value,it.maximum.at,it.mean,latest!!.value,latest.at,
                it.lowerQuartile,it.upperQuartile) }
            return AssistantHealthMetricAnalysis.answer(context,scope.zone,evidence)
        }
        val read=readHealthMetricAggregation(data,context.metric,context.unit,context.sourceKey,range,scope.zone)
        if(read.limited)return AssistantHealthMetricAnalysis.answer(context,scope.zone,null,true)
        val evidence=HealthMetricAggregates.statistics(read.days)?.let { AssistantHealthMetricEvidence(
            it.observations,it.daysObserved,it.minimum.value,it.minimum.at,it.maximum.value,it.maximum.at,
            it.mean,it.latest.value,it.latest.at,it.dayLowerQuartile,it.dayUpperQuartile,dailyQuartiles=true) }
        return AssistantHealthMetricAnalysis.answer(context,scope.zone,evidence)
    }
}
