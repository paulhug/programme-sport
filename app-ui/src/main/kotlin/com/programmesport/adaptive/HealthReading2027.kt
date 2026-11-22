package com.programmesport.adaptive

import com.programmesport.experience.health.ActivityEventInput
import com.programmesport.experience.health.FineMetricInput
import com.programmesport.experience.health.HealthCatalog
import com.programmesport.experience.health.HealthFamily
import com.programmesport.experience.health.HealthPeriod
import com.programmesport.experience.health.SeriesKey
import com.programmesport.experience.health.SleepNightInput
import com.programmesport.experience.health.HealthSync
import com.programmesport.experience.health.SourceRead
import com.programmesport.experience.health.SourceReadKind
import com.programmesport.healtharchive.*
import com.programmesport.HealthDailyCivilScope
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield

/**
 * Lectures Santé 2027 : projections chiffrées de Work déjà dérivées à l'import, puis
 * détails bornés demandés par un geste. La façade traduit ces faits vers les entrées neutres
 * du moteur `experience-2027`, sans reconstruire l'univers à chaque visite.
 */
internal data class HealthUniverseRead(
    val from: LocalDate,
    val through: LocalDate,
    val values: List<HealthDashboardValue>,
    val episodes: List<HealthEpisode>,
    val nights: List<SleepNightInput>,
    val activities: List<ActivityEventInput>,
    val fine: List<FineMetricInput>,
    val limited: Boolean,
    val intervalObservations: List<HealthDashboardValue> = emptyList(),
    val factWindow: HealthMetricRange? = null,
    val exclusions: HealthExclusionCounts = HealthExclusionCounts(emptyList(), false, HealthObservationScope.SCALAR_HEADERS),
) { override fun toString() = "HealthUniverseRead(REDACTED)" }

internal object HealthReading2027 {
    /** Fenêtre lue pour l'accueil (le moteur n'affirme rien au-delà). */
    const val HOME_DAYS = 35L
    /** Fenêtre lue pour une famille : 30 jours montrés, 60 jours précédents pour la plage habituelle. */
    const val FAMILY_DAYS = 90L

    /** The imported projection owns its rule, zone and generation. Legacy preparation is
     * bounded and cancellable on IO; a visit never rebuilds an already projected universe. */
    private suspend fun committedProjection(data: HealthDataStore, from: LocalDate, through: LocalDate,
                                            zone: ZoneId, series:HealthSeriesId?=null, prepareMissing:Boolean=true): HealthDashboardProjection? {
        val owner=currentCoroutineContext()
        suspend fun read()=withContext(Dispatchers.IO) {
            if(series==null)data.dashboardProjection(from,through,zone)
            else data.dashboardAggregateProjection(from,through,zone,series,checkActive={owner.ensureActive()})
        }
        var known=read()
        if(known==null && prepareMissing) {
            // A visit needs its own window, not completion of unrelated historical days.
            while(known==null && withContext(Dispatchers.IO) {data.prepareDashboardProjection(zone,checkActive={owner.ensureActive()})}) {
                owner.ensureActive();yield();known=read()
            }
            if(known==null)known=read()
        }
        owner.ensureActive()
        return known?.takeIf { withContext(Dispatchers.IO) {data.dashboardProjectionGeneration()}==it.generation }
    }

    /** Independent of raw projection readiness: no archive decode or SDK access on entry. */
    suspend fun dailyTotals(data:HealthDataStore,from:LocalDate,through:LocalDate,zone:ZoneId,
        currentDeviceZone:()->ZoneId=ZoneId::systemDefault):HealthConnectDailyRead = withContext(Dispatchers.IO) {
        require(java.time.temporal.ChronoUnit.DAYS.between(from,through) in 0 until HOME_DAYS)
        val owner=currentCoroutineContext();owner.ensureActive()
        val lease=HealthDailyCivilScope.ReadLease(currentDeviceZone(),data.changes.value,data.presentationEpoch.value)
        val window=HealthDailyCivilScope.Window(from,through.plusDays(1),zone)
        val totals=data.healthConnectDailyTotals(from,through.plusDays(1),zone).filter {HealthDailyCivilScope.contains(it,window)}
        val known=totals.isNotEmpty() || data.sourceBounds(HealthImportSource.HEALTH_CONNECT)!=null ||
            data.pendingImports(HealthImportSource.HEALTH_CONNECT).isNotEmpty() ||
            HealthConnectDurableImport.latestManual(data)?.let(HealthManualDailyProgress::hasProgress)==true
        owner.ensureActive()
        check(lease.current(currentDeviceZone(),data.changes.value,data.presentationEpoch.value)) {"HEALTH_DAILY_READ_RETIRED"}
        HealthConnectDailyRead(totals,known)
    }

    /** The first home image may contain complete published days while another day is
     * unavailable. Strict getters and their refusals remain unchanged; no archive is opened. */
    private suspend fun publishedHomeProjection(data:HealthDataStore,from:LocalDate,through:LocalDate,zone:ZoneId):HealthDashboardProjection? {
        if(java.time.temporal.ChronoUnit.DAYS.between(from,through) !in 0 until HOME_DAYS)return null
        val owner=currentCoroutineContext()
        return withContext(Dispatchers.IO) {
            val epoch=data.presentationEpoch.value
            val generation=data.dashboardProjectionGeneration() ?: return@withContext null
            val published=ArrayList<HealthDashboardProjection>()
            var headerCount=0
            var day=from
            while(day<=through) {
                owner.ensureActive()
                data.dashboardProjection(day,day,zone)?.takeIf {it.complete}?.let { part ->
                    if(part.generation!=generation)return@withContext null
                    // Preserve the whole-window scalar budget, including excluded headers.
                    val count=part.values.size+(part.exclusions.excluded ?: 0)
                    if(count>20_000-headerCount)return@withContext null
                    headerCount+=count
                    published+=part
                }
                day=day.plusDays(1)
            }
            owner.ensureActive()
            if(data.presentationEpoch.value!=epoch || data.dashboardProjectionGeneration()!=generation)return@withContext null
            val first=published.firstOrNull() ?: return@withContext null
            first.copy(from=from,through=through,complete=false,
                values=published.flatMap {it.values}.distinctBy {it.id},
                descriptors=published.flatMap {it.descriptors}.groupBy {it.key}.map {(_,values)->values.maxBy {it.at}},
                days=published.flatMap {it.days},
                events=HealthEpisodeViews.singleViews(published.flatMap {it.events},{it.id},{it.identity},{it.observations}).values.sortedByDescending {it.start},
                intervalObservations=published.flatMap {it.intervalObservations}.distinctBy {it.id},
                exclusions=HealthExclusionCounts(emptyList(),false,HealthObservationScope.SCALAR_HEADERS),
                exclusionsByDay=published.flatMap {it.exclusionsByDay.entries}.associate {it.key to it.value},
                timeIssues=published.flatMap {it.timeIssues}.distinctBy {it.revision})
        }
    }

    suspend fun universe(data: HealthDataStore, from: LocalDate, through: LocalDate, zone: ZoneId, prepareMissing:Boolean=true, progress: (LocalDate) -> Unit = {}): HealthUniverseRead {
        val known=committedProjection(data,from,through,zone,prepareMissing=prepareMissing)
            ?: if(!prepareMissing)publishedHomeProjection(data,from,through,zone) else null
        if(known==null || !known.complete && prepareMissing)
            return HealthUniverseRead(from,through,emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),true)
        return withContext(Dispatchers.Default) {
            val views=HealthEpisodeViews.singleViews(known.events,{it.id},{it.identity},{it.observations})
            val events=views.values
            val fine=known.descriptors.filter {it.fine}.map {
                FineMetricInput(SeriesKey(it.metric,it.unit,it.sourceKey),it.label,it.family,it.source,it.at)
            }
            val nights=events.filter {it.kind==HealthEpisodeKind.SLEEP}.map { event ->
                SleepNightInput(event.id,event.start,event.end,null,event.providedSleepSeconds,event.providedSourceFr,
                    event.scoreSamsung,event.sourcesFr,event.observations,event.evidenceRevision,
                    phasesKnown=false,summary=event.sleepSummary,identity=event.identity)
            }
            val activities=events.filter {it.kind!=HealthEpisodeKind.SLEEP && it.kind!=HealthEpisodeKind.UNASSIGNED}.map { event ->
                ActivityEventInput(event.id,event.title,event.start,event.end,event.declaredSeconds,event.distanceMeters,
                    event.calories,event.sourcesFr,event.observations,event.conflictsFr.map {metricLabel(it).lowercase()},event.personal,event.evidenceRevision,event.identity)
            }
            // These bounds are used only to open the existing bounded detail reader after a
            // Sources/corrections gesture. No raw event or chronology is loaded on entry.
            val overviews=events.map { event ->
                HealthEpisode(event.id,event.kind,event.title,event.start,event.end,ContextConfidence.UNKNOWN,
                    emptyList(),emptyList(),listOfNotNull(event.evidenceRevision),"")
            }
            // Raw cumulative values give way only to a daily Health Connect total that really exists for their type.
            val totalTypes=withContext(Dispatchers.IO) { runCatching { data.healthConnectDailyTotals(from,through.plusDays(1),zone).map {it.type}.toSet() }.getOrDefault(emptySet()) }
            val superseded={ v:HealthDashboardValue -> HealthConnectDailyPresentation.rawCumulative(v) && HealthConnectDailyPresentation.typeOf(v.metric) in totalTypes }
            HealthUniverseRead(from,through,known.values.filterNot(superseded),overviews,nights,activities,fine,!known.complete || views.ambiguous,
                known.intervalObservations.filterNot(superseded),if(known.complete)HealthMetricRange(from.atStartOfDay(zone).toInstant(),through.plusDays(1).atStartOfDay(zone).toInstant()) else null,known.exclusions)
        }
    }

    /** Legacy preparation runs beside the first home image, never inside its persisted read.
     * Stop as soon as this window is usable; every batch remains cancellable and bounded. */
    suspend fun prepareHomeWindow(data:HealthDataStore,from:LocalDate,through:LocalDate,zone:ZoneId):Boolean {
        val owner=currentCoroutineContext()
        val before=withContext(Dispatchers.IO) {data.dashboardProjectionGeneration()}
        var changed=false
        while(withContext(Dispatchers.IO) {data.dashboardProjection(from,through,zone)}==null) {
            owner.ensureActive()
            val more=withContext(Dispatchers.IO) {data.prepareDashboardProjection(zone,checkActive={owner.ensureActive()})}
            // The final batch may publish facts while returning false (no work remains).
            changed=true
            if(!more)break
            yield()
        }
        return changed && withContext(Dispatchers.IO) {
            data.dashboardProjectionGeneration()!=before || data.dashboardProjection(from,through,zone)!=null
        }
    }

    /**
     * Épisodes de sommeil → nuits du moteur (durée et score fournis rattachés par révision source).
     * `detailed` : les épisodes viennent d'une lecture détaillée (phases présentes si reçues). Sinon ils
     * viennent de la projection compacte de Work, qui ne transporte pas les phases : elles restent « à lire ».
     */
    fun nights(episodes: List<HealthEpisode>, values: List<HealthDashboardValue>, detailed: Boolean = false,
               summaries: List<HealthSleepSummary> = emptyList()): List<SleepNightInput> {
        val sleepValues = values.filter { it.metric == "sleep_duration" || it.metric == "sleep_score" }.groupBy { it.revision }
        val byId = summaries.associateBy { it.episodeId }
        return episodes.filter { it.kind == HealthEpisodeKind.SLEEP }.map { night(it, sleepValues, detailed, byId[it.id]) }
    }

    /**
     * Les phases d'une nuit : une lecture détaillée bornée à la nuit et aux seuls types sommeil (jamais les
     * échantillons cardiaques de la nuit), reconstruite par les règles d'épisodes de Work.
     */
    suspend fun withPhases(data: HealthDataStore, night: SleepNightInput, zone: ZoneId): SleepNightInput =
        withPhases(data, listOf(night), zone).single()

    /**
     * Les phases d'un groupe de nuits qui se recouvrent (une nuit vue par plusieurs sources) : une seule
     * lecture de la fenêtre commune, puis chaque observation reçoit ses propres phases, jamais celles d'une autre.
     */
    suspend fun withPhases(data: HealthDataStore, nights: List<SleepNightInput>, zone: ZoneId): List<SleepNightInput> = withContext(Dispatchers.Default) {
        if (nights.all { it.phasesKnown }) return@withContext nights
        val from = nights.minOf { it.start }; val until = nights.maxOf { it.end }
        val window = withContext(Dispatchers.IO) { data.current(from, until, types = SLEEP_TYPES, detailWindow = true) }
        check(!window.limited) { "HEALTH_VIEW_LIMIT" }
        val corrections = withContext(Dispatchers.IO) { data.corrections() }
        val links = withContext(Dispatchers.IO) { data.links(window.records.map { it.raw.key }.toSet()) }
        val rebuilt = HealthEpisodes.build(window.records, links, zone, corrections).filter { it.kind == HealthEpisodeKind.SLEEP }
        nights.map { night ->
            if (night.phasesKnown) return@map night
            // Son propre épisode d'abord ; sinon celui qui partage ses enregistrements sources.
            val episode = rebuilt.firstOrNull { it.id == night.id }
                ?: rebuilt.firstOrNull { e -> night.evidenceRevision != null && night.evidenceRevision in e.sourceRevisions }
                ?: return@map night // Missing or changed source is unknown, never an invented absence.
            night.copy(overview = HealthEpisodes.sleep(episode), phasesKnown = true, summary = HealthSleepSummaries.episode(episode), identity = episode.identityReference)
        }
    }

    private val SLEEP_TYPES = setOf("SleepType", "SleepSessionRecord")

    fun activities(episodes: List<HealthEpisode>): List<ActivityEventInput> =
        episodes.filter { it.kind != HealthEpisodeKind.SLEEP && it.kind != HealthEpisodeKind.UNASSIGNED }.map(::activity)

    /** Une nuit seule : les deux jours qui l'encadrent (réveil et veille), lus comme l'accueil. */
    suspend fun night(data: HealthDataStore, wakeDay: LocalDate, zone: ZoneId): HealthUniverseRead =
        universe(data, wakeDay.minusDays(1), wakeDay, zone)

    /** Fenêtre fine (≤ 25 h) d'une nuit ou d'une séance, pour la fréquence cardiaque pendant l'épisode. */
    suspend fun episodeHeart(data: HealthDataStore, from: Instant, until: Instant, zone: ZoneId): HealthMetricRead? {
        if (!from.isBefore(until) || java.time.Duration.between(from, until) > java.time.Duration.ofHours(25)) return null
        return try { readHealthMetricWindow(data, HealthMetricRange(from, until), zone, includeEpisodes = false) }
        catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (healthViewLimit(t)) null else throw t }
    }

    /**
     * Recherche dans l'historique : la phrase peut porter une date (« vélo mars 2024 ») ; sans date,
     * tout l'historique connu est parcouru en pages via readHealthSummary. Les comptes et les
     * premières/dernières valeurs restent exacts, sans retenir toutes les mesures. Les épisodes
     * restent bornés. Une lecture trop large est refusée en bloc (jamais de
     * résultats partiels présentés comme complets).
     */
    suspend fun search(data: HealthDataStore, query: String, bounds: Pair<LocalDate, LocalDate>?, zone: ZoneId): HealthSearchRead {
        val dates = com.programmesport.MemoryQuery.fromNaturalText(query.take(200), zone)
        val last = bounds?.second ?: LocalDate.now(zone)
        val first = bounds?.first ?: last.minusDays(364)
        val from = maxOf(first, Instant.ofEpochMilli(dates.from.coerceAtLeast(-30_000_000_000_000L)).atZone(zone).toLocalDate())
        val through = minOf(last, Instant.ofEpochMilli(dates.until.coerceAtMost(30_000_000_000_000L)).atZone(zone).toLocalDate())
        if (from > through) return HealthSearchRead(emptyList(),emptyList(),emptyList(),false)
        val range=HealthMetricRange(from.atStartOfDay(zone).toInstant(),through.plusDays(1).atStartOfDay(zone).toInstant())
        val summary=readHealthSummary(data,range,zone,HealthSummaryResolution.YEAR,query=query)
        if(summary.limited)return HealthSearchRead(emptyList(),emptyList(),emptyList(),true)
        val series=summary.buckets.groupBy {it.series}.map { (key,buckets) ->
            HealthSearchSeries(SeriesKey(key.metric,key.unit,key.sourceKey),buckets.sumOf {it.count},
                buckets.minBy {it.first.at}.first,buckets.maxBy {it.latest.at}.latest)
        }.sortedByDescending {it.latest.at}
        return HealthSearchRead(series,summary.descriptors,summary.episodes,false,summary.exclusions.series.sumOf {it.excluded.toLong()})
    }

    private fun night(e: HealthEpisode, sleepValues: Map<String, List<HealthDashboardValue>>, detailed: Boolean, summary: HealthSleepSummary? = null): SleepNightInput {
        val own = e.sourceRevisions.flatMap { sleepValues[it].orEmpty() }
        val overview = if (detailed) runCatching { HealthEpisodes.sleep(e) }.getOrNull() else null
        return SleepNightInput(e.id, e.start, e.end, overview,
            providedSeconds = own.firstOrNull { it.metric == "sleep_duration" && it.unit == "s" }?.value,
            providedSourceFr = own.firstOrNull { it.metric == "sleep_duration" }?.source,
            scoreSamsung = own.firstOrNull { it.metric == "sleep_score" }?.value,
            sourcesFr = e.seeds.map { HealthMetricExplorer.sourceLabel(it.raw) }.distinct(),
            observations = e.seeds.map { it.raw.key }.distinct().size,
            evidenceRevision = e.sourceRevisions.firstOrNull(),
            phasesKnown = detailed, summary = summary, identity = e.identityReference)
    }

    private fun activity(e: HealthEpisode): ActivityEventInput {
        fun canonical(metric: String, unit: String): BigDecimal? = e.canonicalMetrics.firstOrNull { it.metric == metric }?.canonical
            ?.evidence?.takeIf { it.normalizedUnit == unit }?.normalizedValue
        return ActivityEventInput(e.id, e.title, e.start, e.end,
            declaredSeconds = canonical("duration", "s"), distanceMeters = canonical("distance", "m"), calories = canonical("calories", "kcal"),
            sourcesFr = e.seeds.map { HealthMetricExplorer.sourceLabel(it.raw) }.distinct(),
            observations = e.seeds.map { it.raw.key }.distinct().size,
            conflictsFr = e.canonicalMetrics.filter { it.conflicting }.map { metricLabel(it.metric).lowercase() },
            personal = e.confidence == ContextConfidence.PERSONAL_DECISION,
            evidenceRevision = e.sourceRevisions.firstOrNull(), identity = e.identityReference)
    }

    /**
     * État de lecture des sources, exactement comme l'écran de couverture de Work le calcule ; seuls les
     * états qui peuvent expliquer une absence récente sont rapportés (jamais un faux « tout est à jour »).
     */
    suspend fun readStatus(data: HealthDataStore, today: LocalDate, zone: ZoneId): List<SourceRead> = withContext(Dispatchers.IO) {
        val milestones = data.importMilestones()
        HealthCoverage.sources.mapNotNull { source ->
            val attempts = milestones[source].orEmpty()
            val pending = data.pendingImports(source)
            val latest = HealthCoverage.latestAttempt(attempts + pending.mapNotNull { it.run })
            val confirmed = attempts.firstOrNull { it.status == HealthImportStatus.CONFIRMED }
            val problem = pending.any { it.id == latest?.id && it.problem != null }
            if (latest == null && confirmed == null) return@mapNotNull null
            val ordinary = HealthCoverage.readState(latest, confirmed, problem)
            // REVIEW retains unpublished private pages; an adopted durable run is not
            // awaiting the manual confirmation that this flow no longer offers.
            val state = if(latest?.let {HealthConnectDurableImport.ownsRun(data,it.id)}==true && !problem) {
                when(HealthConnectDurableImport.latestManual(data)?.phase) {
                    HealthManualImportPhase.RUNNING,HealthManualImportPhase.RETRYING -> HealthCoverageReadState.READING
                    HealthManualImportPhase.WAITING_FOREGROUND -> HealthCoverageReadState.PAUSED
                    HealthManualImportPhase.FAILED -> HealthCoverageReadState.PARTIAL
                    HealthManualImportPhase.CANCELLED -> HealthCoverageReadState.CANCELLED
                    else -> ordinary
                }
            } else if(source==HealthImportSource.SAMSUNG_DIRECT && latest?.let {SamsungManualImports.ownsRun(data,it.id)}==true && !problem) {
                when(SamsungManualImports.latest(data)?.phase) {
                    SamsungManualImportPhase.RUNNING, SamsungManualImportPhase.RETRYING -> HealthCoverageReadState.READING
                    SamsungManualImportPhase.FAILED -> HealthCoverageReadState.PARTIAL
                    SamsungManualImportPhase.CANCELLED -> HealthCoverageReadState.CANCELLED
                    else -> ordinary
                }
            } else if(latest!=null && ordinary==HealthCoverageReadState.REVIEW && samsungHasPublishedFamilies(latest)) {
                HealthCoverageReadState.PARTIAL
            } else if(latest!=null && ordinary==HealthCoverageReadState.REVIEW && healthConnectHasPublishedFamilies(latest)) {
                HealthCoverageReadState.PARTIAL
            } else ordinary
            when (state) {
                HealthCoverageReadState.FAILED, HealthCoverageReadState.PARTIAL, HealthCoverageReadState.PAUSED,
                HealthCoverageReadState.READING, HealthCoverageReadState.REVIEW, HealthCoverageReadState.CANCELLED ->
                    SourceRead(coverageSourceName(source), readKind(state))
                HealthCoverageReadState.WINDOW_READ -> {
                    val requested = HealthCoverage.requested(confirmed)
                    val from = requested?.first?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    val until = requested?.second?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    val last = data.sourceBounds(source)?.second?.atZone(zone)?.toLocalDate()
                    if (from != null && until != null && HealthSync.sourceWasReadEmpty(from, until, last, today, true))
                        SourceRead(coverageSourceName(source), SourceReadKind.SOURCE_EMPTY)
                    else null
                }
                else -> null
            }
        }
    }

    /** L'état de couverture, traduit pour l'accueil : seul REVIEW y sera dit « en attente ». */
    fun readKind(state: HealthCoverageReadState): SourceReadKind = when (state) {
        HealthCoverageReadState.REVIEW -> SourceReadKind.REVIEW
        HealthCoverageReadState.READING -> SourceReadKind.READING
        HealthCoverageReadState.PAUSED -> SourceReadKind.PAUSED
        HealthCoverageReadState.CANCELLED -> SourceReadKind.CANCELLED
        HealthCoverageReadState.PARTIAL -> SourceReadKind.PARTIAL
        HealthCoverageReadState.FAILED -> SourceReadKind.FAILED
        else -> SourceReadKind.UNKNOWN
    }

    /** Ce qu'une vue métrique doit lire, selon la nature et la période (jamais des années de mesures fines en mémoire). */
    sealed interface MetricRead {
        data class Values(val values: List<HealthDashboardValue>, val previous: List<HealthDashboardValue>,
                          val episodes: List<HealthEpisode> = emptyList(),
                          val intervalObservations: List<HealthDashboardValue> = emptyList(), val factWindow: HealthMetricRange? = null,
                          val exclusions: HealthExclusionCounts = HealthExclusionCounts(emptyList(), false)) : MetricRead {
            override fun toString() = "MetricRead.Values(REDACTED)"
        }
        data class Aggregates(val days: List<HealthMetricDayAggregate>, val limited: Boolean,
                              val exclusions: HealthExclusionCounts = HealthExclusionCounts(emptyList(), false)) : MetricRead {
            override fun toString() = "MetricRead.Aggregates(REDACTED)"
        }
        data object Limited : MetricRead
    }

    suspend fun metric(data: HealthDataStore, key: SeriesKey, fine: Boolean, period: HealthPeriod, through: LocalDate,
                       first: LocalDate?, zone: ZoneId): MetricRead = withContext(Dispatchers.Default) {
        val from=period.from(through,first)
        val range=HealthMetricRange(from.atStartOfDay(zone).toInstant(),through.plusDays(1).atStartOfDay(zone).toInstant())
        try {
            // Opening a fine day is an explicit, bounded detail request. Broad graphs consume
            // the daily facts computed at import, including when nights/activities coexist.
            if(period==HealthPeriod.DAY && fine) {
                val read=readHealthMetricWindow(data,range,zone,includeSourceSummaries=false)
                return@withContext if(read.limited)MetricRead.Limited else MetricRead.Values(read.values,emptyList(),read.episodes,read.intervalObservations,range,read.exclusions)
            }
            val aggregateSeries=if(fine || period in setOf(HealthPeriod.QUARTER,HealthPeriod.YEAR,HealthPeriod.ALL))
                HealthSeriesId(key.metric,key.unit,key.sourceKey) else null
            val known=committedProjection(data,from,through,zone,aggregateSeries)
            if(known==null || !known.complete)return@withContext MetricRead.Limited
            val admittedTypes=metricRecordTypes(key.metric)
            fun refusesTime(facts:HealthDashboardProjection,from:Instant,until:Instant):Boolean {
                // The legacy default scans all dashboard types. A known scalar witness can
                // narrow that default without inventing a second metric/type catalogue.
                val witnessed=if(admittedTypes==HealthBrowseProjection.dashboardTypes)
                    (facts.values.asSequence()+facts.days.asSequence().map {it.latest})
                        .filter {SeriesKey.of(it)==key}.mapNotNull {it.recordKey?.type}.toSet() else emptySet()
                val types=if(witnessed.isEmpty())admittedTypes else admittedTypes.intersect(witnessed)
                return facts.timeIssues.any { issue ->
                    val a=minOf(issue.from,issue.until)
                    val b=maxOf(issue.from,issue.until)
                    issue.sourceKey==key.sourceKey && issue.recordType in types &&
                        a<until && (if(a==b)a>=from else b>from)
                }
            }
            if(refusesTime(known,range.from,range.until))return@withContext MetricRead.Limited
            val sampled=fine || known.descriptors.any {it.fine && SeriesKey(it.metric,it.unit,it.sourceKey)==key}
            if(sampled || period in setOf(HealthPeriod.QUARTER,HealthPeriod.YEAR,HealthPeriod.ALL)) {
                // Scalar-header exclusions cannot certify a complete fine-point count.
                val exclusions=if(sampled)HealthExclusionCounts(emptyList(),false,HealthObservationScope.WINDOW_OBSERVATIONS) else known.exclusions
                return@withContext MetricRead.Aggregates(known.days.filter {SeriesKey.of(it.latest)==key},false,exclusions)
            }
            val previousFrom=period.days?.let {period.from(through.minusDays(it),first)} ?: from
            val comparison=if(previousFrom<from)committedProjection(data,previousFrom,through,zone) else known
            val facts=comparison?.takeIf {it.complete && !refusesTime(it,it.from.atStartOfDay(zone).toInstant(),it.through.plusDays(1).atStartOfDay(zone).toInstant())} ?: known
            val values=facts.values.filter {SeriesKey.of(it)==key}
            val overviews=facts.events.map {event ->
                HealthEpisode(event.id,event.kind,event.title,event.start,event.end,ContextConfidence.UNKNOWN,
                    emptyList(),emptyList(),listOfNotNull(event.evidenceRevision),"")
            }
            MetricRead.Values(values,values,overviews,facts.intervalObservations,
                HealthMetricRange(facts.from.atStartOfDay(zone).toInstant(),facts.through.plusDays(1).atStartOfDay(zone).toInstant()),known.exclusions)
        } catch(c:CancellationException) {throw c}
        catch(t:Throwable) {if(healthViewLimit(t))MetricRead.Limited else throw t}
    }

    /**
     * Une tranche d'une journée (15 min à 6 h) quand la journée entière dépasse les bornes de lecture :
     * l'ancienne vue horaire, gardée comme capacité, jamais un aperçu partiel de la journée.
     */
    suspend fun slice(data: HealthDataStore, from: Instant, until: Instant, fine: Boolean, zone: ZoneId): MetricRead = try {
        val read = readHealthMetricWindow(data, HealthMetricRange(from, until), zone, includeSourceSummaries = !fine)
        if (read.limited) MetricRead.Limited else MetricRead.Values(read.values, emptyList(), read.episodes, read.intervalObservations,
            HealthMetricRange(from, until), read.exclusions)
    } catch (c: CancellationException) { throw c }
    catch (t: Throwable) { if (healthViewLimit(t)) MetricRead.Limited else throw t }

    /** Une journée de fréquence cardiaque fine (≤ 25 h), avec ses épisodes. */
    suspend fun heartDay(data: HealthDataStore, day: LocalDate, zone: ZoneId): HealthMetricRead =
        readHealthMetricWindow(data, HealthMetricRange(day.atStartOfDay(zone).toInstant(), day.plusDays(1).atStartOfDay(zone).toInstant()), zone)

    /** Clé « métrique|unité|source » transmise par Aujourd'hui (`openHealthMetric`). */
    fun parseKey(text: String?): SeriesKey? {
        val parts = text?.split('|', limit = 3) ?: return null
        return if (parts.size == 3 && parts.all { it.isNotEmpty() }) SeriesKey(parts[0], parts[1], parts[2]) else null
    }

    fun keyText(key: SeriesKey) = "${key.metric}|${key.unit}|${key.sourceKey}"

    fun latestBefore(values: List<HealthDashboardValue>, metric: String, at: Instant): HealthDashboardValue? =
        values.filter { it.metric == metric && it.at <= at }.maxByOrNull { it.at }

    /**
     * Séries d'une famille quand le tableau de bord refuse la fenêtre. Le résumé existant
     * (`readHealthSummary`) fournit les comptes d'observations et la dernière valeur originale.
     * Une identité d'échantillons fins n'a ni compte ni total. `null` : le résumé est refusé en bloc.
     */
    suspend fun familySeriesDoors(data: HealthDataStore, family: HealthFamily, from: LocalDate, through: LocalDate,
                                   zone: ZoneId): List<FamilySeriesDoor>? {
        val range = HealthMetricRange(from.atStartOfDay(zone).toInstant(), through.plusDays(1).atStartOfDay(zone).toInstant())
        val summary = readHealthSummary(data, range, zone, HealthSummaryResolution.MONTH)
        if (summary.limited) return null
        fun belongs(metric: String, familyName: String) = HealthCatalog.spec(metric, familyName).family == family
        val scalar = summary.buckets.filter { belongs(it.series.metric, it.family) }.groupBy { it.series }.map { (id, buckets) ->
            val latest = buckets.maxBy { it.latest.at }.latest
            val excluded = summary.exclusions.series.firstOrNull { it.series == id }?.excluded
            FamilySeriesDoor(SeriesKey(id.metric, id.unit, id.sourceKey), latest.source,
                buckets.sumOf { it.count }, latest.at, latest.value, latest.unit,
                if (summary.exclusions.complete) excluded ?: 0 else null)
        }
        val seen = scalar.map { it.key }.toSet()
        val fine = summary.descriptors.filter { belongs(it.metric, it.family) && SeriesKey(it.metric, it.unit, it.sourceKey) !in seen }
            .map { FamilySeriesDoor(SeriesKey(it.metric, it.unit, it.sourceKey), it.source, null, null, null, null, null) }
        return (scalar + fine).sortedWith(compareBy({ HealthCatalog.spec(it.key.metric).shortFr }, { it.sourceFr }, { it.key.sourceKey }))
    }
}

/** Exact search projection; counts are observations, never quantities or physiological totals. */
internal data class HealthSearchSeries(val key:SeriesKey,val count:Long,val first:HealthDashboardValue,val latest:HealthDashboardValue) {
    override fun toString()="HealthSearchSeries(REDACTED)"
}
internal data class HealthSearchRead(val series:List<HealthSearchSeries>,val descriptors:List<HealthMetricDescriptor>,
    val episodes:List<HealthEpisode>,val limited:Boolean,val excludedScalarHeaders:Long?=null) {
    override fun toString()="HealthSearchRead(REDACTED)"
}

/** Porte vers l'historique déjà monté. `scalarCount` nul : identité d'échantillons fins, pas un total. */
internal data class FamilySeriesDoor(val key: SeriesKey, val sourceFr: String, val scalarCount: Long?,
    val latestAt: Instant?, val latestValue: BigDecimal?, val latestUnit: String?, val excluded: Int?) {
    override fun toString() = "FamilySeriesDoor(REDACTED)"
}

/** Persisted provider aggregates are display facts, never fabricated original revisions. */
internal data class HealthConnectDailyRead(val totals:List<HealthConnectDailyTotal>,val knownSource:Boolean) {
    override fun toString()="HealthConnectDailyRead(REDACTED)"
}
internal object HealthConnectDailyPresentation {
    val types=listOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord","TotalCaloriesBurnedRecord")
    private val rawMetrics=setOf("steps","distance","active_energy","total_energy")
    fun typeOf(metric:String):String? = when(metric) {"steps"->"StepsRecord";"distance"->"DistanceRecord";
        "active_energy"->"ActiveCaloriesBurnedRecord";"total_energy"->"TotalCaloriesBurnedRecord";else->null}
    fun rawCumulative(value:HealthDashboardValue):Boolean {
        if(value.metric !in rawMetrics)return false
        return value.recordKey?.let {it.provider=="health_connect" && it.type in types} ?: run {
            val source=try {kotlinx.serialization.json.Json.parseToJsonElement(value.sourceKey) as? kotlinx.serialization.json.JsonArray}
                catch(_:IllegalArgumentException) {null}
            (source?.firstOrNull() as? kotlinx.serialization.json.JsonPrimitive)?.content=="health_connect"
        }
    }
    fun labels(totals:List<HealthConnectDailyTotal>,day:LocalDate,zone:ZoneId):List<Pair<String,String>> {
        val own=totals.filter {it.day==day.toString() && it.zone==zone.id}.groupBy {it.type}
        return types.map {type->
            val row=own[type]?.maxByOrNull {Instant.parse(it.readAt)}
            val value=row?.value?.takeIf {it.isFinite() && it>=0}
            val label=when(type) {"StepsRecord"->"Pas";"DistanceRecord"->"Distance";"ActiveCaloriesBurnedRecord"->"Énergie active";else->"Énergie totale"}
            val expected=when(type) {"StepsRecord"->"count";"DistanceRecord"->"m";else->"kcal"}
            val text=if(value==null || row?.unit!=expected)"Non reçu" else {
                val number=java.text.NumberFormat.getNumberInstance(java.util.Locale.FRENCH).apply {
                    maximumFractionDigits=if(type=="DistanceRecord")2 else 0
                    minimumFractionDigits=0
                }.format(if(type=="DistanceRecord")value/1000.0 else value)
                number+when(type) {"StepsRecord"->" pas";"DistanceRecord"->" km";else->" kcal"}
            }
            // A cache read during its civil day remains partial after midnight and
            // after permission withdrawal. Another family's newer read must not close it.
            val partial=row!=null && value!=null && row.unit==expected &&
                Instant.parse(row.readAt)<day.plusDays(1).atStartOfDay(zone).toInstant()
            (if(partial)"$label · total partiel" else label) to text
        }
    }
}
