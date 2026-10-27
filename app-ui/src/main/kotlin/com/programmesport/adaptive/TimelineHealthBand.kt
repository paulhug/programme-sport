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
import java.time.*

internal data class TimelineHealthRead(val from:LocalDate,val through:LocalDate,val scenes:List<DailyScene>,val status:String) {
    override fun toString()="TimelineHealthRead(REDACTED)"
}

/** Seven civil days only. Reuses the encrypted archive, correction receipts and source-specific daily composer. */
internal suspend fun readTimelineHealth(data:HealthDataStore,through:LocalDate,zone:ZoneId,now:Instant,allowed:Boolean=true):TimelineHealthRead {
    val from=through.minusDays(6)
    if(!allowed)return TimelineHealthRead(from,through,emptyList(),"Lecture Santé désactivée.")
    val read=readDashboard(data,from,through,zone)
    if(read.limited)return TimelineHealthRead(from,through,emptyList(),"Lecture incomplète : aucune valeur présentée.")
    val wanted=setOf("sleep_duration","resting_heart_rate","steps","hrv_rmssd")
    val keys=read.values.filter {it.metric in wanted}.map(SeriesKey::of).distinct()
    val scenes=withContext(Dispatchers.Default) { keys.map { key ->
        DailyComposer(zone).fromValues(key,read.values,from,through,now,intervalObservations=read.intervalObservations,factWindow=read.factWindow)
    } }
    return TimelineHealthRead(from,through,scenes,if(scenes.isEmpty()) "Aucune mesure reçue sur ces sept jours." else "Lecture locale · sources séparées")
}

@Composable
internal fun TimelineHealthBand(allowed:Boolean,through:LocalDate,zone:ZoneId,revision:Any?,now:Instant) {
    val context=LocalContext.current
    // No retained last-value cache: a changed consent/window immediately hides the preceding read.
    val key=listOf(allowed,through,zone.id,revision,now.epochSecond / 60)
    val read by produceState<Pair<List<Any?>,TimelineHealthRead>?>(null,key) {
        value=null
        if(allowed) try {
            val data=withContext(Dispatchers.IO) { HealthDataFiles.openExisting(context) }
            val result=if(data==null) TimelineHealthRead(through.minusDays(6),through,emptyList(),"Aucune archive Santé locale.")
                else readTimelineHealth(data,through,zone,now)
            ensureActive(); value=key to result
        } catch(c:CancellationException) { throw c }
        catch(t:Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            value=key to TimelineHealthRead(through.minusDays(6),through,emptyList(),"Archive Santé indisponible.")
        }
    }
    DisposableEffect(allowed,context) {
        val release=if(allowed)HealthWindowPrivacy.acquire(context.healthActivity()?.window) else ({})
        onDispose { release() }
    }
    Surface(Modifier.fillMaxWidth().padding(horizontal=16.dp).testTag("timeline-health"),shape=MaterialTheme.shapes.large) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text("Santé · ${through.minusDays(6)} → $through",style=MaterialTheme.typography.titleMedium)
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
