package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import java.time.*

internal data class TimelineHealthRead(val from:LocalDate,val through:LocalDate,val scenes:List<DailyScene>,val status:String) {
    override fun toString()="TimelineHealthRead(REDACTED)"
}

/** Window adapter over the existing compact discovery and bounded fine/monthly readers. */
internal suspend fun readTimelineHealth(data:HealthDataStore,through:LocalDate,zone:ZoneId,now:Instant,
    allowed:Boolean=true,from:LocalDate=through.minusDays(6)):TimelineHealthRead = withContext(Dispatchers.Default) {
    fun empty(message:String)=TimelineHealthRead(from,through,emptyList(),message)
    if(!allowed)return@withContext empty("Lecture Santé désactivée.")
    require(!from.isAfter(through) && java.time.temporal.ChronoUnit.DAYS.between(from,through)<=366*5)
    val range=HealthMetricRange(from.atStartOfDay(zone).toInstant(),through.plusDays(1).atStartOfDay(zone).toInstant())
    val owner=currentCoroutineContext()
    suspend fun stamp()=withContext(Dispatchers.IO) {data.streamingProjectionStamp(range.from,range.until,HealthBrowseProjection.dashboardTypes) {owner.ensureActive()}}
    val receipt=stamp() ?: return@withContext empty("Lecture interrompue : archive modifiée.")
    val summary=readHealthSummary(data,range,zone,HealthSummaryResolution.YEAR)
    if(summary.limited || summary.retryRequired)return@withContext empty("Lecture incomplète : aucune valeur présentée.")
    val wanted=setOf("sleep_duration","resting_heart_rate","steps","hrv_rmssd")
    // Catalog entries are positive discovery samples, never an absence proof.
    // Probe the record kinds already read by the canonical daily engines too.
    val canonicalTypes=mapOf("sleep_duration" to setOf("SleepType","SleepSessionRecord"),
        "resting_heart_rate" to setOf("RestingHeartRateRecord"),"steps" to setOf("StepsRecord"),
        "hrv_rmssd" to setOf("HeartRateVariabilityRmssdRecord"))
    val probes=listOf(SeriesKey("resting_heart_rate","bpm",""),SeriesKey("hrv_rmssd","ms",""))
    val keys=(summary.descriptors.map {SeriesKey(it.metric,it.unit,it.sourceKey)} +
        summary.buckets.map {SeriesKey(it.series.metric,it.series.unit,it.series.sourceKey)} +
        summary.intervalSeries.keys.map {SeriesKey(it.metric,it.unit,it.sourceKey)} + probes)
        .filter {it.metric in wanted}.distinct()
    val scenes=mutableListOf<DailyScene>()
    var unattributedIntervals=false
    for(group in keys.groupBy {it.metric to it.unit}.values) {
        ensureActive()
        val key=group.first()
        var sources=emptyMap<String,HealthMetricAggregationRead>()
        val read=readHealthMetricAggregation(data,key.metric,key.unit,key.sourceKey,range,zone,onSources={sources=it},recordTypes=summary.metricTypes[key.metric].orEmpty()+canonicalTypes.getValue(key.metric))
        if(read.limited || read.retryRequired)return@withContext empty("Lecture incomplète : aucune valeur présentée.")
        for((source,result) in sources) {
            if(result.limited || result.retryRequired)return@withContext empty("Lecture incomplète : aucune valeur présentée.")
            val intervalSource=summary.intervalSeries[HealthSeriesId(key.metric,key.unit,source)]
            if(result.days.isEmpty() && intervalSource==null)continue
            if(result.days.isEmpty())unattributedIntervals=true
            if((scenes.size+1)* (java.time.temporal.ChronoUnit.DAYS.between(from,through)+1)>16_384)
                return@withContext empty("Lecture trop dense : ouvrez une période plus courte.")
            scenes+=DailyComposer(zone).fromAggregates(key.copy(sourceKey=source),result.days,from,through,now,dailyValuesLatest=true,emptySourceFr=intervalSource)
        }
    }
    ensureActive()
    if(receipt!=stamp())return@withContext empty("Lecture interrompue : archive modifiée.")
    TimelineHealthRead(from,through,scenes,if(scenes.isEmpty()) "Aucune mesure reçue sur cette période." else if(unattributedIntervals) "Lecture locale · intervalles reçus sans valeur quotidienne déductible · sources séparées" else "Lecture locale · sources séparées")
}

/**
 * D-10 : premier jour de mesure de l'archive Santé locale, pour étendre l'étendue du Fil. Lecture d'index seule
 * ([HealthDataStore.bounds] : dates source, aucun contenu décodé), uniquement avec l'accès Santé accordé ; un consentement
 * retiré efface immédiatement la valeur. Aucune donnée n'est déduite de cette date.
 */
@Composable
internal fun rememberTimelineHealthOrigin(allowed:Boolean,zone:ZoneId):LocalDate? {
    val context=LocalContext.current
    val origin by produceState<LocalDate?>(null,allowed,zone.id) {
        value=null
        if(!allowed)return@produceState
        try {
            withContext(Dispatchers.IO) { HealthDataFiles.openExisting(context) }
            HealthDataFiles.archives.collectLatest { data ->
                value=null
                if(data!=null) data.changes.collectLatest { generation ->
                    val first=withContext(Dispatchers.IO) { data.bounds() }?.first?.atZone(zone)?.toLocalDate()
                    ensureActive()
                    if(data.changes.value==generation)value=first
                }
            }
        } catch(c:CancellationException) { throw c }
        catch(t:Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            value=null
        }
    }
    return origin.takeIf { allowed }
}

/** Daily engines use the civil day only; archive generations and access still invalidate immediately. */
internal fun timelineHealthBandKey(allowed: Boolean, from: LocalDate, through: LocalDate, zone: ZoneId, revision: Any?, now: Instant): List<Any?> =
    listOf(allowed, from, through, zone.id, revision, now.atZone(zone).toLocalDate())

@Composable
internal fun TimelineHealthBand(allowed:Boolean,through:LocalDate,zone:ZoneId,revision:Any?,now:Instant,from:LocalDate=through.minusDays(6)) {
    val context=LocalContext.current
    // No retained last-value cache: a changed consent/window immediately hides the preceding read.
    val key=timelineHealthBandKey(allowed,from,through,zone,revision,now)
    val read by produceState<Pair<List<Any?>,TimelineHealthRead>?>(null,key) {
        value=null
        if(allowed) try {
            withContext(Dispatchers.IO) { HealthDataFiles.openExisting(context) }
            HealthDataFiles.archives.collectLatest { data ->
                value=null
                if(data==null) value=key to TimelineHealthRead(from,through,emptyList(),"Aucune archive Santé locale.")
                else data.changes.collectLatest { generation ->
                    value=null
                    val result=try {readTimelineHealth(data,through,zone,now,from=from)}
                        catch(c:CancellationException) {throw c}
                        catch(t:Throwable) {
                            if(com.programmesport.ScreenFailures.fatal(t))throw t
                            TimelineHealthRead(from,through,emptyList(),"Archive Santé indisponible.")
                        }
                    ensureActive()
                    if(data.changes.value==generation)value=key to result
                }
            }
        } catch(c:CancellationException) { throw c }
        catch(t:Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            value=key to TimelineHealthRead(from,through,emptyList(),"Archive Santé indisponible.")
        }
    }
    DisposableEffect(allowed,context) {
        val release=if(allowed)HealthWindowPrivacy.acquire(context.healthActivity()?.window) else ({})
        onDispose { release() }
    }
    Surface(Modifier.fillMaxWidth().padding(horizontal=16.dp).testTag("timeline-health"),shape=MaterialTheme.shapes.large) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text("Santé · $from → $through",style=MaterialTheme.typography.titleMedium)
            val current=read?.takeIf {allowed && it.first==key}?.second
            Text(if(!allowed) "Lecture Santé désactivée dans les réglages Assistant. Le Fil sportif reste disponible." else current?.status ?: "Lecture Santé…")
            current?.scenes?.forEach { scene ->
                Text("${scene.titleFr} · ${scene.sourceFr} · ${scene.key.unit}",style=MaterialTheme.typography.titleSmall)
                scene.slots.forEach { slot -> when(slot) {
                    is DaySlot.Present -> Text("${slot.day} : ${slot.valueFr} · ${slot.kind.captionFr}${if(slot.partial) " · partiel" else ""}${slot.quantityNoteFr?.let { " · $it" }.orEmpty()}")
                    is DaySlot.Absent -> Text("${slot.day} : aucune mesure reçue")
                    is DaySlot.BeforeHistory -> Text("${slot.day} : avant les premières données")
                    is DaySlot.Future -> Unit
                } }
            }
        }
    }
}
