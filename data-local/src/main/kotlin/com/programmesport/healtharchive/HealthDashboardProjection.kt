package com.programmesport.healtharchive

import java.math.BigDecimal
import java.time.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

/** A committed derived view, stored in the same SQLCipher database as its source archive. */
data class HealthDashboardProjection(
    val from:LocalDate,val through:LocalDate,val zone:ZoneId,val generation:Long,val rule:String,
    val complete:Boolean,val values:List<HealthDashboardValue>,val descriptors:List<HealthMetricDescriptor>,
    val days:List<HealthMetricDayAggregate>,val events:List<HealthDashboardEvent>,
    val intervalObservations:List<HealthDashboardValue> = emptyList(),
    val exclusions:HealthExclusionCounts = HealthExclusionCounts(emptyList(),false,HealthObservationScope.SCALAR_HEADERS),
    val exclusionsByDay:Map<LocalDate,HealthExclusionCounts> = emptyMap(),
    val timeIssues:List<HealthDashboardTimeIssue> = emptyList(),
    /** The whole window exceeded the scalar fact budget: a deterministic refusal (complete=false,
     *  no values), never a partial extract, and never a reason to rescan the raw archive. */
    val overBudget:Boolean = false,
    /** Over budget only: committed days of this window also carry event facts (sessions, nights),
     *  which the full-episode dashboard reader still owns. */
    val overBudgetWithEvents:Boolean = false,
    /** One civil day holds more current dashboard records than the bounded streaming reader
     *  accepts for a day (its per-day page ceiling): that reader owns the dense refusal. */
    val denseDay:Boolean = false,
) { override fun toString()="HealthDashboardProjection(REDACTED)" }

/** Existing time-audit refusals, scoped to their actual source and parent interval. */
data class HealthDashboardTimeIssue(val recordType:String,val sourceKey:String,val revision:String,
    val from:Instant,val until:Instant,val issues:Set<String>) {
    override fun toString()="HealthDashboardTimeIssue(REDACTED)"
}

/** Source-derived event facts. Detailed phases, GPS and sample arrays are never copied here. */
data class HealthDashboardEvent(
    val id:String,val kind:HealthEpisodeKind,val title:String,val start:Instant,val end:Instant,
    val declaredSeconds:BigDecimal?,val distanceMeters:BigDecimal?,val calories:BigDecimal?,
    val sourcesFr:List<String>,val observations:Int,val conflictsFr:List<String>,val personal:Boolean,
    val evidenceRevision:String?,val identity:HealthEpisodeIdentity?,
    val providedSleepSeconds:BigDecimal?,val providedSourceFr:String?,val scoreSamsung:BigDecimal?,
    val sleepSummary:HealthSleepSummary?,
) { override fun toString()="HealthDashboardEvent(REDACTED)" }

internal data class HealthDashboardDayProjection(
    val values:List<HealthDashboardValue>,val descriptors:List<HealthMetricDescriptor>,
    val days:List<HealthMetricDayAggregate>,val events:List<HealthDashboardEvent>,val complete:Boolean=true,
    val intervalObservations:List<HealthDashboardValue> = emptyList(),
    val timeIssues:List<HealthDashboardTimeIssue> = emptyList(),
)
internal data class HealthDashboardRecordProjection(val record:VersionedHealthRecord,
    val values:List<HealthDashboardValue>,val descriptors:List<HealthMetricDescriptor>,
    val days:List<HealthMetricDayAggregate>,val complete:Boolean=true,
    val timeIssues:List<HealthDashboardTimeIssue> = emptyList())

/** Explicit wire types retain original witnesses and evidence; no reflection or UI object is persisted. */
internal object HealthDashboardProjectionCodec {
    private val json=Json {encodeDefaults=true}
    @Serializable private data class Value(val metric:String,val family:String,val label:String,val value:String,
        val unit:String,val at:String,val revision:String,val source:String,val path:String,val sourceKey:String,
        val recordKey:RecordKey?,val until:String?,val current:Boolean?,val revised:Boolean?,val decision:String,val observationKey:String?) {
        constructor(v:HealthDashboardValue):this(v.metric,v.family,v.label,v.value.toString(),v.unit,v.at.toString(),v.revision,
            v.source,v.path,v.sourceKey,v.recordKey,v.until?.toString(),v.revisionInfo?.current,v.revisionInfo?.providerRevised,
            v.personalDecision.name,v.observationKey)
        fun restore()=HealthDashboardValue(metric,family,label,BigDecimal(value),unit,Instant.parse(at),revision,source,path,sourceKey,
            recordKey,until?.let(Instant::parse),current?.let {HealthRevisionInfo(it,revised)},HealthPointDecision.valueOf(decision),observationKey)
    }
    @Serializable private data class Quantity(val from:String,val until:String,val observations:Int,val total:String?,
        val issues:List<String>,val covered:Boolean) {
        constructor(q:HealthIntervalTotal):this(q.from.toString(),q.until.toString(),q.observations,q.verifiedTotal?.toString(),q.issues.map {it.name},q.receivedIntervalsCoverWindow)
        fun restore(series:HealthSeriesId)=HealthIntervalTotal(series,Instant.parse(from),Instant.parse(until),observations,
            total?.let(::BigDecimal),issues.map {HealthQuantityIssue.valueOf(it)}.toSet(),covered)
    }
    @Serializable private data class Day(val day:String,val from:String,val until:String,val count:Long,val sum:String,
        val minimum:Value,val maximum:Value,val latest:Value,val quantity:Quantity?) {
        constructor(d:HealthMetricDayAggregate):this(d.day.toString(),d.from.toString(),d.until.toString(),d.count,d.sum.toString(),Value(d.minimum),Value(d.maximum),Value(d.latest),d.quantity?.let(::Quantity))
        fun restore()=HealthMetricDayAggregate(LocalDate.parse(day),Instant.parse(from),Instant.parse(until),count,BigDecimal(sum),
            minimum.restore(),maximum.restore(),latest.restore(),quantity?.restore(HealthSeriesId(latest.metric,latest.unit,latest.sourceKey)))
    }
    @Serializable private data class Descriptor(val metric:String,val family:String,val label:String,val unit:String,
        val source:String,val sourceKey:String,val revision:String,val at:String,val fine:Boolean) {
        constructor(d:HealthMetricDescriptor):this(d.metric,d.family,d.label,d.unit,d.source,d.sourceKey,d.revision,d.at.toString(),d.fine)
        fun restore()=HealthMetricDescriptor(metric,family,label,unit,source,sourceKey,revision,Instant.parse(at),fine)
    }
    @Serializable private data class Factor(val code:String,val points:Int,val detail:String) {
        constructor(f:IdentityFactor):this(f.code,f.points,f.detail)
        fun restore()=IdentityFactor(code,points,detail)
    }
    @Serializable private data class Decision(val left:String,val right:String,val kind:String,val score:Int,
        val factors:List<Factor>,val contradictions:List<String>,val rule:String) {
        constructor(d:EventIdentityDecision):this(d.left,d.right,d.kind.name,d.score,d.factors.map(::Factor),d.contradictions,d.rule)
        fun restore()=EventIdentityDecision(left,right,EventIdentityKind.valueOf(kind),score,factors.map {it.restore()},contradictions,rule)
    }
    @Serializable private data class Identity(val eventId:String,val observations:List<String>,val grouped:List<Decision>,
        val unresolved:List<Decision>,val distinct:List<Decision>) {
        constructor(i:HealthEpisodeIdentity):this(i.eventId,i.observations,i.grouped.map(::Decision),i.unresolved.map(::Decision),i.distinct.map(::Decision))
        fun restore()=HealthEpisodeIdentity(eventId,observations,grouped.map {it.restore()},unresolved.map {it.restore()},distinct.map {it.restore()})
    }
    @Serializable private data class Sleep(val episodeId:String,val selectedRevision:String?,val selectedSource:String?,
        val facts:SleepRecordSummary,val otherChronologies:Int,val allSourcesRead:Boolean,val partialChronology:Boolean) {
        constructor(s:HealthSleepSummary):this(s.episodeId,s.selectedRevision,s.selectedSource,s.facts,s.otherChronologies,s.allSourcesRead,s.partialChronology)
        fun restore()=HealthSleepSummary(episodeId,selectedRevision,selectedSource,facts,otherChronologies,allSourcesRead,partialChronology)
    }
    @Serializable private data class Event(val id:String,val kind:String,val title:String,val start:String,val end:String,
        val seconds:String?,val distance:String?,val calories:String?,val sources:List<String>,val observations:Int,
        val conflicts:List<String>,val personal:Boolean,val revision:String?,val identity:Identity?,
        val sleepSeconds:String?,val sleepSource:String?,val score:String?,val sleep:Sleep?) {
        constructor(e:HealthDashboardEvent):this(e.id,e.kind.name,e.title,e.start.toString(),e.end.toString(),e.declaredSeconds?.toString(),
            e.distanceMeters?.toString(),e.calories?.toString(),e.sourcesFr,e.observations,e.conflictsFr,e.personal,e.evidenceRevision,e.identity?.let(::Identity),
            e.providedSleepSeconds?.toString(),e.providedSourceFr,e.scoreSamsung?.toString(),e.sleepSummary?.let(::Sleep))
        fun restore()=HealthDashboardEvent(id,HealthEpisodeKind.valueOf(kind),title,Instant.parse(start),Instant.parse(end),seconds?.let(::BigDecimal),
            distance?.let(::BigDecimal),calories?.let(::BigDecimal),sources,observations,conflicts,personal,revision,identity?.restore(),
            sleepSeconds?.let(::BigDecimal),sleepSource,score?.let(::BigDecimal),sleep?.restore())
    }
    @Serializable private data class TimeIssue(val recordType:String,val sourceKey:String,val revision:String,
        val from:String,val until:String,val issues:Set<String>) {
        constructor(v:HealthDashboardTimeIssue):this(v.recordType,v.sourceKey,v.revision,v.from.toString(),v.until.toString(),v.issues)
        fun restore()=HealthDashboardTimeIssue(recordType,sourceKey,revision,Instant.parse(from),Instant.parse(until),issues)
    }
    @Serializable private data class SavedDay(val values:List<Value>,val descriptors:List<Descriptor>,val days:List<Day>,
        val events:List<Event>,val complete:Boolean,val intervals:List<Value>,val timeIssues:List<TimeIssue>)
    @Serializable private data class SavedRecord(val revision:String,val raw:RawHealthRecord,val problem:String?,val current:Boolean?,val revised:Boolean?,
        val values:List<Value>,val descriptors:List<Descriptor>,val days:List<Day>,val complete:Boolean,val timeIssues:List<TimeIssue>)
    fun day(value:HealthDashboardDayProjection):String=json.encodeToString(SavedDay(value.values.map(::Value),value.descriptors.map(::Descriptor),value.days.map(::Day),value.events.map(::Event),value.complete,value.intervalObservations.map(::Value),value.timeIssues.map(::TimeIssue)))
    fun day(text:String):HealthDashboardDayProjection=json.decodeFromString<SavedDay>(text).let {d->
        HealthDashboardDayProjection(d.values.map {it.restore()},d.descriptors.map {it.restore()},d.days.map {it.restore()},d.events.map {it.restore()},d.complete,d.intervals.map {it.restore()},d.timeIssues.map {it.restore()})
    }
    fun record(value:HealthDashboardRecordProjection):String {
        val r=value.record
        return json.encodeToString(SavedRecord(r.revision,r.raw,r.navigationIssue,r.revisionInfo?.current,r.revisionInfo?.providerRevised,
            value.values.map(::Value),value.descriptors.map(::Descriptor),value.days.map(::Day),value.complete,value.timeIssues.map(::TimeIssue)))
    }
    fun record(text:String):HealthDashboardRecordProjection=json.decodeFromString<SavedRecord>(text).let {r->
        HealthDashboardRecordProjection(VersionedHealthRecord(r.revision,r.raw,navigationSummary=true,navigationIssue=r.problem,
            revisionInfo=r.current?.let {HealthRevisionInfo(it,r.revised)}),r.values.map {it.restore()},r.descriptors.map {it.restore()},r.days.map {it.restore()},r.complete,r.timeIssues.map {it.restore()})
    }
}
