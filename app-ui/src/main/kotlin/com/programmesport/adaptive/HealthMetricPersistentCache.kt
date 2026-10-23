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
    val ruleVersion = "fine-history-1/${HealthBrowseProjection.VERSION}/${HealthDashboard.VERSION}/" +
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
    @Serializable private data class Day(val day:String,val from:String,val until:String,val count:Long,val sum:String,
        val minimum:Value,val maximum:Value,val latest:Value) {
        constructor(d:HealthMetricDayAggregate):this(d.day.toString(),d.from.toString(),d.until.toString(),d.count,d.sum.toString(),
            Value(d.minimum),Value(d.maximum),Value(d.latest))
        fun restore()=HealthMetricDayAggregate(LocalDate.parse(day),Instant.parse(from),Instant.parse(until),count,BigDecimal(sum),
            minimum.restore(),maximum.restore(),latest.restore())
    }
    @Serializable private data class Counts(val metric:String,val unit:String,val sourceKey:String,val excluded:Int,val restored:Int) {
        constructor(c:HealthSeriesExclusions):this(c.series.metric,c.series.unit,c.series.sourceKey,c.excluded,c.restored)
        fun restore()=HealthSeriesExclusions(HealthSeriesId(metric,unit,sourceKey),excluded,restored)
    }
    @Serializable private data class Read(val days:List<Day>,val counts:List<Counts>)
    @Serializable private data class Saved(val version:Int=1,val rule:String="",val key:String,val metric:String,val unit:String,val zone:String,
        val from:String,val until:String,val receipt:String,val sources:List<String>,val reads:Map<String,Read>)

    private inline fun <T> optional(block:()->T):T? = try {block()} catch(c:CancellationException) {throw c}
        catch(t:Throwable) {if(ScreenFailures.fatal(t))throw t;null}

    suspend fun read(data:HealthDataStore,key:String,metric:String,unit:String,range:HealthMetricRange,zone:ZoneId,
        types:Set<String>):Map<String,HealthMetricAggregationRead>? {
        val prefix="1|$metric|$unit|${zone.id}|"
        val encoded=optional {withContext(Dispatchers.IO) {data.settingsSnapshot(names.toSet())}} ?: return null
        for (text in encoded.values) {
            currentCoroutineContext().ensureActive()
            if(!text.startsWith(prefix))continue
            val saved=optional {
                require(text.length<=MAX_ENCODED)
                val bytes=Base64.getDecoder().decode(text.removePrefix(prefix))
                val plain=GZIPInputStream(bytes.inputStream()).use {InputLimits.read(it,MAX_PLAIN)}
                try {Codec.json.decodeFromString<Saved>(plain.decodeToString(throwOnInvalidSequence=true))} finally {plain.fill(0)}
            } ?: continue
            if(saved.version!=1 || saved.rule!=ruleVersion || saved.metric!=metric || saved.unit!=unit || saved.zone!=zone.id)continue
            val hit=optional {
                require(saved.reads.size<=256 && saved.sources.size<=256 && saved.reads.values.sumOf {it.days.size}<=16_384)
                val exact=saved.key==key
                val from=Instant.parse(saved.from);val until=Instant.parse(saved.until)
                if(!exact) {
                    require(from<=range.from && until>=range.until)
                    // Exclusion counts are window totals; without per-day evidence they cannot be sliced.
                    require(saved.reads.values.all {r->r.counts.all {it.excluded==0 && it.restored==0}})
                    val owner=currentCoroutineContext()
                    require(saved.receipt==withContext(Dispatchers.IO) {
                        data.streamingProjectionStamp(from,until,types) {owner.ensureActive()}
                    })
                }
                saved.reads.mapValues { (source,r)->
                    val days=r.days.map {it.restore()}.filter { d->
                        if(d.until<=range.from || d.from>=range.until) false else {
                            require(d.from>=range.from && d.until<=range.until);true
                        }
                    }
                    require(days.map {it.day}.distinct().size==days.size)
                    days.forEach {d->
                        require(d.count>0 && d.minimum.value<=d.maximum.value)
                        require(d.sum>=d.minimum.value*BigDecimal(d.count) && d.sum<=d.maximum.value*BigDecimal(d.count))
                        listOf(d.minimum,d.maximum,d.latest).forEach {v->
                            require(v.metric==metric && v.unit==unit && v.sourceKey==source && v.at>=d.from && v.at<d.until)
                        }
                    }
                    HealthMetricAggregationRead(days,false,HealthExclusionCounts(r.counts.map {it.restore()},true),saved.sources)
                }
            }
            if(hit!=null)return hit
        }
        return null
    }

    suspend fun write(data:HealthDataStore,key:String,metric:String,unit:String,range:HealthMetricRange,zone:ZoneId,
        receipt:String,reads:Map<String,HealthMetricAggregationRead>) {
        if(Duration.between(range.from,range.until)<Duration.ofDays(180) || reads.size>256 ||
            reads.values.sumOf {it.days.size}>16_384 || reads.values.any {it.limited || it.days.any {d->d.quantity!=null}})return
        optional {
            val saved=Saved(rule=ruleVersion,key=key,metric=metric,unit=unit,zone=zone.id,from=range.from.toString(),until=range.until.toString(),
                receipt=receipt,sources=reads.values.firstOrNull()?.sources.orEmpty(),reads=reads.mapValues {(_,r)->Read(r.days.map(::Day),r.exclusions.series.map(::Counts))})
            val plain=Codec.json.encodeToString(saved).toByteArray()
            val compressed=try {
                require(plain.size<=MAX_PLAIN)
                ByteArrayOutputStream().also {out->GZIPOutputStream(out).use {it.write(plain)}}.toByteArray()
            } finally {plain.fill(0)}
            val text="1|$metric|$unit|${zone.id}|"+Base64.getEncoder().encodeToString(compressed)
            if(text.length>MAX_ENCODED)return@optional
            // Stable slot per requested metric/window; revisions replace old disposable results.
            val slot=("$metric:$unit:$range:$zone".hashCode() and Int.MAX_VALUE)%names.size
            withContext(Dispatchers.IO) {data.setting(names[slot],text)}
        }
    }
}
