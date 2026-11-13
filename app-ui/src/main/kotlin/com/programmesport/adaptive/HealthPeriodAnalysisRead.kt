package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.ScreenFailures
import com.programmesport.healtharchive.EpisodeEvidenceQuery
import com.programmesport.healtharchive.HealthEpisode
import com.programmesport.healtharchive.HealthEvidenceReport
import java.time.*
import kotlinx.coroutines.*

/** Entry supplies ISO instants/zoned bounds; older callers may still supply civil dates.
 * No truncation to midnight or reinterpretation of an explicit source offset. */
internal fun healthPeriodBounds(from:String,until:String,legacyZone:ZoneId):Pair<Instant,Instant> {
    fun instant(raw:String):Instant = try {Instant.parse(raw)} catch(_:DateTimeException) {
        try {ZonedDateTime.parse(raw).toInstant()} catch(_:DateTimeException) {
            LocalDate.parse(raw).atStartOfDay(legacyZone).toInstant()
        }
    }
    val a=instant(from);val b=instant(until)
    require(a<b)
    return a to b
}

/** Identity keys never walk the episode/JSON graph on Main. Every immutable source/window
 * owns a fresh visible slot immediately, even if its retired worker ignores cancellation. */
@Composable internal fun rememberHealthPeriodAnalysisRead(episodes:List<HealthEpisode>,from:String,until:String,open:Boolean,
    legacyZone:ZoneId=ZoneId.systemDefault(),
    analyze:(List<HealthEpisode>,Instant,Instant)->HealthEvidenceReport=EpisodeEvidenceQuery::analyze):Computed<HealthEvidenceReport> {
    val owner=HealthImportReadOwner(episodes)
    var result by remember(owner,from,until,open,legacyZone,analyze) {mutableStateOf(Computed<HealthEvidenceReport>())}
    LaunchedEffect(owner,from,until,open,legacyZone,analyze) {
        if(!open)return@LaunchedEffect
        try {
            val report=withContext(Dispatchers.Default) {
                ensureActive()
                val (a,b)=healthPeriodBounds(from,until,legacyZone)
                analyze(episodes,a,b).also {ensureActive()}
            }
            ensureActive();result=Computed(report)
        } catch(cancelled:CancellationException) {throw cancelled}
          catch(error:Throwable) {
            if(ScreenFailures.fatal(error))throw error
            ensureActive()
            result=Computed(error="Analyse indisponible. Choisis une période d’un an maximum.")
        }
    }
    return result
}
