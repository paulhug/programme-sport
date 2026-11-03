package com.programmesport.adaptive

import com.programmesport.Codec
import com.programmesport.InputLimits
import com.programmesport.ScreenFailures
import com.programmesport.healtharchive.*
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.time.*
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/** Three disposable projections in the existing encrypted settings table. No source copy,
 * schema/backup change, or work on opening Home. A missing/old/broken cache falls back to sources. */
internal object HealthMetricPersistentCache {
    val ruleVersion = "fine-history-months-2/${HealthBrowseProjection.VERSION}/${HealthDashboard.VERSION}/" +
        com.programmesport.healtharchive.presentation.TrustedHealthDisplay.VERSION
    private val names = listOf("health_fine_cache_a", "health_fine_cache_b", "health_fine_cache_c")
    private const val MAX_PLAIN = 12 * 1024 * 1024
    private const val MAX_ENCODED = 768 * 1024

    @Serializable private data class Value(val metric:String,val family:String,val label:String,val value:String,
        val unit:String,val at:String,val revision:String,val source:String,val path:String,val sourceKey:String,
        val recordKey:RecordKey?,val until:String?,val current:Boolean?,val revised:Boolean?,val decision:String,val observationKey:String?) {
        constructor(v:HealthDashboardValue):this(v.metric,v.family,v.label,v.value.toString(),v.unit,v.at.toString(),v.revision,
            v.source,v.path,v.sourceKey,v.recordKey,v.until?.toString(),v.revisionInfo?.current,v.revisionInfo?.providerRevised,
            v.personalDecision.name,v.observationKey)
        fun restore()=HealthDashboardValue(metric,family,label,BigDecimal(value),unit,Instant.parse(at),revision,source,path,sourceKey,
            recordKey,until?.let(Instant::parse),current?.let {HealthRevisionInfo(it,revised)},HealthPointDecision.valueOf(decision),observationKey)
    }
    @Serializable private data class Quantity(val from:String,val until:String,val observations:Int,
        val total:String?,val issues:List<String>,val covered:Boolean) {
        constructor(q:HealthIntervalTotal):this(q.from.toString(),q.until.toString(),q.observations,
            q.verifiedTotal?.toString(),q.issues.map {it.name},q.receivedIntervalsCoverWindow)
        fun restore(series:HealthSeriesId)=HealthIntervalTotal(series,Instant.parse(from),Instant.parse(until),
            observations,total?.let(::BigDecimal),issues.map {HealthQuantityIssue.valueOf(it)}.toSet(),covered)
    }
    @Serializable private data class Day(val day:String,val from:String,val until:String,val count:Long,val sum:String,
        val minimum:Value,val maximum:Value,val latest:Value,val quantity:Quantity?=null) {
        constructor(d:HealthMetricDayAggregate):this(d.day.toString(),d.from.toString(),d.until.toString(),d.count,d.sum.toString(),
            Value(d.minimum),Value(d.maximum),Value(d.latest),d.quantity?.let(::Quantity))
        fun restore()=HealthMetricDayAggregate(LocalDate.parse(day),Instant.parse(from),Instant.parse(until),count,BigDecimal(sum),
            minimum.restore(),maximum.restore(),latest.restore(),quantity?.restore(HealthSeriesId(latest.metric,latest.unit,latest.sourceKey)))
    }
    @Serializable private data class Counts(val metric:String,val unit:String,val sourceKey:String,val excluded:Int,val restored:Int) {
        constructor(c:HealthSeriesExclusions):this(c.series.metric,c.series.unit,c.series.sourceKey,c.excluded,c.restored)
        fun restore()=HealthSeriesExclusions(HealthSeriesId(metric,unit,sourceKey),excluded,restored)
    }
    @Serializable private data class Read(val days:List<Day>,val counts:List<Counts>)
    @Serializable private data class Month(val from:String,val until:String,val receipt:String,
        val sources:List<String>,val reads:Map<String,Read>)
    @Serializable private data class Saved(val version:Int=2,val rule:String="",val metric:String,val unit:String,
        val zone:String,val months:Map<String,Month>)

    private inline fun <T> optional(block:()->T):T? = try {block()} catch(c:CancellationException) {throw c}
        catch(t:Throwable) {if(ScreenFailures.fatal(t))throw t;null}

    private fun Month.restore(metric:String,unit:String,range:HealthMetricRange):Map<String,HealthMetricAggregationRead> {
        require(reads.size<=256 && sources.size<=256 && reads.values.sumOf {it.days.size}<=16_384)
        return reads.mapValues { (source,r)->
            val days=r.days.map {it.restore()}
            require(days.map {it.day}.distinct().size==days.size)
            days.forEach {d->
                require(d.from>=range.from && d.until<=range.until && d.count>0 && d.minimum.value<=d.maximum.value)
                require(d.sum>=d.minimum.value*BigDecimal(d.count) && d.sum<=d.maximum.value*BigDecimal(d.count))
                if(metric=="steps") {
                    val q=requireNotNull(d.quantity)
                    require(q.from==d.from && q.until==d.until && q.observations.toLong()==d.count)
                    require(q.verifiedTotal==null || (q.issues.isEmpty() && q.verifiedTotal==d.sum))
                } else require(d.quantity==null)
                listOf(d.minimum,d.maximum,d.latest).forEach {v->
                    require(v.metric==metric && v.unit==unit && v.sourceKey==source && v.at<d.until)
                    if(metric=="steps")require(v.at>=d.from || v.until?.let {it>d.from && it>v.at}==true)
                    else require(v.at>=d.from)
                }
            }
            val counts=r.counts.map {it.restore()}
            require(counts.all {it.series==HealthSeriesId(metric,unit,source) && it.excluded>=0 && it.restored>=0})
            HealthMetricAggregationRead(days,false,HealthExclusionCounts(counts,true),sources)
        }
    }

    /** Exact local months are independent after a daily append, provider revision or correction.
     * The caller also holds/checks a whole-window receipt, so no mixed snapshot is published. */
    suspend fun readOrBuild(data:HealthDataStore,metric:String,unit:String,range:HealthMetricRange,zone:ZoneId,
        types:Set<String>,onInvalidated:()->Unit = {},profile:HealthReadProfile?=null,typeScope:String?=null,
        build:suspend (List<HealthMetricRange>)->List<Map<String,HealthMetricAggregationRead>>?):Map<String,HealthMetricAggregationRead>? {
        val expectedRule=ruleVersion+(if(metric=="steps")"/received-interval-proof-1" else "")+typeScope?.let {"/types:$it"}.orEmpty()
        val prefix="2|$metric|$unit|${zone.id}|"
        val stored=profile.measure(HealthReadProfile.Phase.CACHE_READ) {optional {withContext(Dispatchers.IO) {data.settingsSnapshot(names.toSet())}}.orEmpty()}
        var saved:Saved?=null
        for(text in stored.values) {
            if(!text.startsWith(prefix))continue
            saved=optional {
                require(text.length<=MAX_ENCODED)
                val plain=GZIPInputStream(Base64.getDecoder().decode(text.removePrefix(prefix)).inputStream()).use {
                    InputLimits.read(it,MAX_PLAIN)
                }
                try {profile.measure(HealthReadProfile.Phase.CACHE_DECODE) {Codec.json.decodeFromString<Saved>(plain.decodeToString(throwOnInvalidSequence=true))}}
                finally {plain.fill(0)}
            }?.takeIf {it.version==2 && it.rule==expectedRule && it.metric==metric && it.unit==unit && it.zone==zone.id && it.months.size<=1201}
            if(saved!=null)break
        }
        val frames=saved?.months.orEmpty().toMutableMap()
        val bySource=linkedMapOf<String,MutableList<HealthMetricDayAggregate>>()
        val counts=linkedMapOf<HealthSeriesId,Pair<Int,Int>>()
        val sources=linkedSetOf<String>()
        val owner=currentCoroutineContext()
        suspend fun stamp(part:HealthMetricRange)=withContext(Dispatchers.IO) {
            profile.measure(HealthReadProfile.Phase.STAMP) {data.streamingProjectionStamp(part.from,part.until,types,scopedCorrections=true) {owner.ensureActive()}}
        }
        data class Part(val month:String,val range:HealthMetricRange,val receipt:String,
            val old:Month?,var reads:Map<String,HealthMetricAggregationRead>?)
        val parts=ArrayList<Part>()
        var from=range.from
        while(from<range.until) {
            owner.ensureActive()
            val month=from.atZone(zone).toLocalDate().withDayOfMonth(1)
            val until=minOf(range.until,month.plusMonths(1).atStartOfDay(zone).toInstant())
            val part=HealthMetricRange(from,until)
            val proof=stamp(part) ?: run {onInvalidated();return null}
            val old=frames[month.toString()]
            val reads=if(old!=null && old.from==from.toString() && old.until==until.toString() && old.receipt==proof)
                optional {old.restore(metric,unit,part)} else null
            parts.add(Part(month.toString(),part,proof,old,reads))
            from=until
        }
        var changed=false
        var next=0
        while(next<parts.size) {
            owner.ensureActive()
            if(parts[next].reads!=null) {next++;continue}
            // At most one civil year of missing months per pass. A valid month breaks
            // the run: its source pages are never decoded just to rebuild its neighbours.
            var end=next+1
            while(end<parts.size && end-next<12 && parts[end].reads==null)end++
            val missing=parts.subList(next,end)
            var rebuilt=profile.measure(HealthReadProfile.Phase.CACHE_BUILD) {build(missing.map {it.range})}
            // Many producers can exceed the compact accumulator budget of a batch.
            // Keep the former one-month capability rather than rejecting that archive.
            if(rebuilt==null && missing.size>1) {
                val individual=ArrayList<Map<String,HealthMetricAggregationRead>>()
                for(part in missing)individual.add(build(listOf(part.range))?.singleOrNull() ?: return null)
                rebuilt=individual
            }
            if(rebuilt==null || rebuilt.size!=missing.size)return null
            for((index,part) in missing.withIndex()) {
                val reads=rebuilt[index]
                if(reads.values.any {it.limited || !it.exclusions.complete})return null
                if(part.receipt!=stamp(part.range)) {onInvalidated();return null}
                part.reads=reads
                // A short preview must not evict a wider month used by the history.
                val old=part.old
                val keepsWiderFrame=old!=null && optional {
                    val oldFrom=Instant.parse(old.from);val oldUntil=Instant.parse(old.until)
                    oldFrom<=part.range.from && oldUntil>=part.range.until &&
                        (oldFrom<part.range.from || oldUntil>part.range.until)
                }==true
                if(!keepsWiderFrame) {
                    frames[part.month]=Month(part.range.from.toString(),part.range.until.toString(),part.receipt,
                        reads.values.flatMap {it.sources}.distinct().sorted(),reads.mapValues {(_,r)->Read(r.days.map(::Day),r.exclusions.series.map(::Counts))})
                    changed=true
                }
            }
            next=end
        }
        for(part in parts) {
            owner.ensureActive()
            for((source,r) in part.reads ?: return null) {
                bySource.getOrPut(source) {arrayListOf()}.addAll(r.days)
                sources.addAll(r.sources)
                r.exclusions.series.forEach {c->
                    val oldCount=counts[c.series] ?: (0 to 0)
                    counts[c.series]=Math.addExact(oldCount.first,c.excluded) to Math.addExact(oldCount.second,c.restored)
                }
            }
        }
        val names=sources.sorted()
        val result=bySource.mapValues { (source,days)->
            require(days.map {it.day}.distinct().size==days.size)
            if(days.sumOf {it.count}>400_000_000L)return null
            val excluded=counts.filterKeys {it.sourceKey==source}.map {(series,c)->HealthSeriesExclusions(series,c.first,c.second)}
            HealthMetricAggregationRead(days.sortedBy {it.day},false,HealthExclusionCounts(excluded,true),names)
        }
        if(changed && (typeScope==null || result.values.any {it.sources.isNotEmpty() || it.days.isNotEmpty() || it.exclusions.series.isNotEmpty()}))profile.measure(HealthReadProfile.Phase.CACHE_SAVE) {write(data,Saved(rule=expectedRule,metric=metric,unit=unit,zone=zone.id,months=frames))}
        return result
    }

    private suspend fun write(data:HealthDataStore,saved:Saved) {
        if(saved.months.size>1201 || saved.months.values.sumOf {m->m.reads.values.sumOf {it.days.size}}>16_384)return
        optional {
            val plain=Codec.json.encodeToString(saved).toByteArray()
            val compressed=try {
                require(plain.size<=MAX_PLAIN)
                ByteArrayOutputStream().also {out->GZIPOutputStream(out).use {it.write(plain)}}.toByteArray()
            } finally {plain.fill(0)}
            val text="2|${saved.metric}|${saved.unit}|${saved.zone}|"+Base64.getEncoder().encodeToString(compressed)
            if(text.length>MAX_ENCODED)return@optional
            val slot=("${saved.metric}:${saved.unit}:${saved.zone}".hashCode() and Int.MAX_VALUE)%names.size
            // A disposable cache must not invalidate another reader's strict source stamp.
            withContext(Dispatchers.IO) {data.trySaveFineProjectionCache(names[slot],text)}
        }
    }
}
