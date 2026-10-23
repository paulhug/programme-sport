package com.programmesport.adaptive

import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.*

internal data class HealthHistoryReadingBinding(
    val channels: Map<String,BackfillChannel> = emptyMap(),
    val unread: List<UnreadSpan> = emptyList(),
    val notes: Map<String,String> = emptyMap(),
    val labels: Map<String,String> = emptyMap(),
    val failureFr: String? = null,
    val pending: Boolean = false,
) {
    override fun toString()="HealthHistoryReadingBinding(REDACTED)"
}

/** Même synthèse source/multirésolution, sur l'enveloppe de consultation entière.
 * Ne relit aucun échantillon fin ; les métadonnées sont celles des vraies tâches d'import. */
internal suspend fun readHistoryReadingBinding(data:HealthDataStore,key:SeriesKey,bounds:Pair<LocalDate,LocalDate>,
    zone:ZoneId,now:Instant):HealthHistoryReadingBinding {
    val range=HealthMetricRange(bounds.first.atStartOfDay(zone).toInstant(),bounds.second.plusDays(1).atStartOfDay(zone).toInstant())
    val summary=readHealthSummary(data,range,zone,HealthSummaryResolution.YEAR,includeReadingScopes=true)
    if(summary.limited)return HealthHistoryReadingBinding(failureFr=
        "La provenance de lecture ne peut pas être vérifiée en entier à cette échelle. Aucune couverture de rattrapage n’est supposée.")
    val series=(summary.readingScopes.keys+summary.unknownReadingScopes+HealthSeriesId(key.metric,key.unit,key.sourceKey))
        .filter { it.metric==key.metric && it.unit==key.unit }.distinct()
    val channels=linkedMapOf<String,BackfillChannel>();val unread=mutableListOf<UnreadSpan>();val notes=linkedMapOf<String,String>()
    val labels=summary.buckets.filter { it.series.metric==key.metric && it.series.unit==key.unit }
        .associate { it.series.sourceKey to it.latest.source } +
        summary.descriptors.filter { it.metric==key.metric && it.unit==key.unit }.associate { it.sourceKey to it.source }
    for(s in series) {
        currentCoroutineContext().ensureActive()
        val facts=data.historyBackfillFacts(summary.readingScopes[s].orEmpty(),s in summary.unknownReadingScopes,
            bounds.first,bounds.second,zone,now)
        facts.channel?.let { channels[s.sourceKey]=it }
        facts.noteFr?.let { notes[s.sourceKey]=it }
        if(facts.plan!=null && facts.channel!=null) unread+=HealthSync.unreadSpans(facts.channel,facts.plan,s.sourceKey)
    }
    return HealthHistoryReadingBinding(channels,unread,notes,labels)
}
