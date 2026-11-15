package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

/** Overview loads event envelopes and scalar distances only; fine samples load on opening one
 * episode/day. Both operations have explicit record/byte/point limits and run off the UI thread. */
object HealthDataWorkspace {
    suspend fun overview(data: HealthDataStore,from: Instant,until: Instant,zone: ZoneId): List<HealthEpisode> = withContext(Dispatchers.Default) {
        withContext(Dispatchers.IO) { while(true) { ensureActive();if(!data.indexBrowsePage(from,until))break;yield() } }
        val window=withContext(Dispatchers.IO) { data.overviewRecords(from,until) }
        check(!window.limited) { "HEALTH_VIEW_LIMIT" }
        val corrections=withContext(Dispatchers.IO) { data.corrections() }
        val episodes=HealthEpisodes.build(window.records,zone=zone,corrections=corrections).filter { it.kind!=HealthEpisodeKind.UNASSIGNED }.toMutableList()
        val days=withContext(Dispatchers.IO) { data.measurementDays(from,until,zone,episodes.map { it.start to it.end }) }
        days.forEach { (day,count)->episodes.add(HealthEpisode("day:$day:${zone.id}",HealthEpisodeKind.UNASSIGNED,"Mesures du jour · $count sources",
            day.atStartOfDay(zone).toInstant(),day.plusDays(1).atStartOfDay(zone).toInstant(),ContextConfidence.UNKNOWN,emptyList(),emptyList(),emptyList(),
            "Ouvre cette journée pour les mesures et leur contexte. Les séries fines sont chargées à la demande, sans réduire les données archivées.")) }
        try { withContext(Dispatchers.IO) { audit(data,episodes.filter { it.seeds.isNotEmpty() }) } }
        catch(c: CancellationException) { throw c }
        catch(t: Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            // A derived audit failure must never disable the proven raw reading/archive path.
            for(i in episodes.indices)episodes[i]=episodes[i].copy(explanation=episodes[i].explanation+" Audit de reconstruction non enregistré ; les sources restent conservées. Réessaie l’ouverture.")
        }
        episodes.sortedWith(compareByDescending<HealthEpisode> { it.start }.thenBy { it.id })
    }
    suspend fun detail(data: HealthDataStore,overview: HealthEpisode,zone: ZoneId,from:Instant=overview.start,until:Instant=overview.end): HealthEpisode = withContext(Dispatchers.Default) {
        val receipt=withContext(Dispatchers.IO) {data.projectionStamp(from,until,limit=10_000)}
        check(receipt!=null) { "HEALTH_VIEW_LIMIT" }
        val window=withContext(Dispatchers.IO) { data.current(from,until,detailWindow=true) }
        check(!window.limited) { "HEALTH_VIEW_LIMIT" }
        val rebuilt=HealthEpisodes.build(window.records,withContext(Dispatchers.IO) { data.links(window.records.map { it.raw.key }.toSet()) },zone,
            withContext(Dispatchers.IO) { data.corrections() })
        ensureActive()
        check(receipt==withContext(Dispatchers.IO) {data.projectionStamp(from,until,limit=10_000)}) { "HEALTH_EVENT_CHANGED" }
        if(overview.id.startsWith("day:")) {
            // A day is a browsing scope, not one activity. No totals across its episodes.
            overview.copy(attachments=rebuilt.flatMap { it.attachments },sourceRevisions=window.records.map { it.revision },
                corrections=rebuilt.flatMap { it.corrections }.distinctBy { it.id },
                explanation="Mesures de cette journée, sources distinctes. Les activités et nuits restent des événements séparés ; aucun cumul de leurs séries.")
        } else rebuilt.firstOrNull {it.id==overview.id}
            ?: rebuilt.filter { candidate ->
                candidate.kind==overview.kind && candidate.start<overview.end && overview.start<candidate.end &&
                    (candidate.sourceRevisions.any {it in overview.sourceRevisions} ||
                        candidate.seeds.any {r->overview.seeds.any {s->s.raw.key==r.raw.key}})
            }.singleOrNull() ?: error("HEALTH_EVENT_CHANGED")
    }
    /** A projection prepared in the background between the two receipts is a concurrent write, not a
     *  failure: read the same window again (bounded); a persistent change is still refused. */
    suspend fun sessionObservations(data: HealthDataStore,from: Instant,until: Instant,zone: ZoneId): List<HealthEpisode> {
        repeat(2) {
            try { return sessionObservationsOnce(data,from,until,zone) }
            catch (e: IllegalStateException) { if (e.message != "HEALTH_EVENT_CHANGED") throw e }
        }
        return sessionObservationsOnce(data,from,until,zone)
    }
    private suspend fun sessionObservationsOnce(data: HealthDataStore,from: Instant,until: Instant,zone: ZoneId): List<HealthEpisode> = withContext(Dispatchers.Default) {
        require(from<until && Duration.between(from,until)<=Duration.ofDays(2)) { "HEALTH_SESSION_WINDOW_LIMIT" }
        val receipt=withContext(Dispatchers.IO) {data.projectionStamp(from,until,limit=10_000)}
        check(receipt!=null) { "HEALTH_VIEW_LIMIT" }
        val window=withContext(Dispatchers.IO) { data.current(from,until,detailWindow=true) }
        check(!window.limited) { "HEALTH_VIEW_LIMIT" }
        val result=HealthEpisodes.build(window.records,withContext(Dispatchers.IO) { data.links(window.records.map { it.raw.key }.toSet()) },zone,
            withContext(Dispatchers.IO) { data.corrections() })
        ensureActive()
        check(receipt==withContext(Dispatchers.IO) {data.projectionStamp(from,until,limit=10_000)}) { "HEALTH_EVENT_CHANGED" }
        result
    }
    private fun audit(data: HealthDataStore,episodes: List<HealthEpisode>) {
        data.recordDerivations(episodes.map { e->e.id to buildJsonObject {
            put("rule",e.rule);put("identityRule",EventIdentityResolver.VERSION);put("metricRule",EventMetricResolver.VERSION)
            put("start",e.start.toString());put("end",e.end.toString())
            put("revisions",JsonArray(e.sourceRevisions.map(::JsonPrimitive)))
            put("personalDecisions",JsonArray(e.corrections.map { JsonPrimitive(it.id) }))
            putJsonArray("decisions") { e.identity.forEach { d->add(buildJsonObject {
                put("left",d.left);put("right",d.right);put("kind",d.kind.name);put("score",d.score)
                put("rule",d.rule)
                put("factors",JsonArray(d.factors.map { JsonPrimitive("${it.code}:${it.points}:${it.detail}") }));put("contradictions",JsonArray(d.contradictions.map(::JsonPrimitive)))
            }) } }
            putJsonArray("metrics") { e.canonicalMetrics.forEach { m->add(buildJsonObject {
                put("metric",m.metric);put("canonicalRevision",m.canonical?.revision);put("canonicalPath",m.canonical?.evidence?.path)
                put("rule",m.rule)
                put("alternatives",JsonArray(m.alternatives.map { JsonPrimitive("${it.revision}:${it.evidence.path}") }));put("confidence",m.confidence.name);put("reason",m.reason)
            }) } }
        } })
    }
}
