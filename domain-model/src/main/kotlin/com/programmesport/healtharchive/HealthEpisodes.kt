package com.programmesport.healtharchive

import com.programmesport.healtharchive.presentation.*
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest
import java.time.*
import kotlinx.serialization.json.*

enum class HealthEpisodeKind { RUN, TRAIL, BIKE, WALK, TRAINING, SPORT, SLEEP, DAILY_ACTIVITY, REST, UNASSIGNED }
enum class ContextConfidence { OBSERVED, STRONG_CONCORDANCE, PERSONAL_DECISION, PROBABLE, UNKNOWN }
enum class HealthFindingNature { OBSERVATION, CALCULATION, TREND, CORRELATION, INTERPRETATION, HYPOTHESIS, ESTABLISHED_CAUSE, INSUFFICIENT_DATA }
data class EpisodeMetricPoint(val revision: String, val key: RecordKey, val path: String,
    val metric: String, val start: Instant, val end: Instant, val evidence: DisplayEvidence,
    val isSummary: Boolean = false, val excludedByUser:Boolean = false) {
    val id get() = "$revision:$path"
    override fun toString() = "EpisodeMetricPoint(REDACTED)"
}
data class ContextAttachment(val point: EpisodeMetricPoint, val confidence: ContextConfidence,
    val reason: String, val candidates: List<String> = emptyList(), val rule: String = HealthEpisodes.VERSION)
data class HealthEpisode(val id: String, val kind: HealthEpisodeKind, val title: String,
    val start: Instant, val end: Instant, val confidence: ContextConfidence,
    val seeds: List<VersionedHealthRecord>, val attachments: List<ContextAttachment>,
    val sourceRevisions: List<String>, val explanation: String,
    val rule: String = HealthEpisodes.VERSION,
    val identity: List<EventIdentityDecision> = emptyList(),
    val identityCandidates: List<EventIdentityDecision> = emptyList(),
    val canonicalMetrics: List<MetricResolution> = emptyList(),
    val identityOptions: List<EventIdentityDecision> = emptyList(),
    val identitySources: List<EventObservation> = emptyList(),
    val corrections: List<HealthCorrection> = emptyList(),
    val personalActivity:HealthEpisodeKind? = null,val activityCorrectionConflict:Boolean=false) {
    val sourceTimeIssues get() = seeds.flatMap { HealthTimeAudit.inspect(it.raw).issues }.toSet()
    val identityReference get() = HealthEpisodeIdentity.of(this)
    override fun toString() = "HealthEpisode(REDACTED)"
}
data class EpisodeMetricSeries(val metric: String, val unit: String, val source: String,
    val points: List<EpisodeMetricPoint>, val minimum: BigDecimal, val mean: BigDecimal,
    val maximum: BigDecimal, val rule: String = "episode-descriptive-mean-v1/scale6/HALF_UP",
    val nature: HealthFindingNature = HealthFindingNature.CALCULATION) {
    override fun toString() = "EpisodeMetricSeries(REDACTED)"
}
data class SleepPhase(val stage: String, val start: Instant, val end: Instant,
    val revision: String, val path: String)
data class SleepOverview(val phases: List<SleepPhase>, val secondsByStage: Map<String,BigDecimal>,
    val asleepSeconds: BigDecimal?, val awakeSeconds: BigDecimal?, val coveredSeconds: BigDecimal?,
    val windowSeconds: BigDecimal, val awakenings: Int?, val warnings: List<String>,
    val rule: String = "sleep-stage-intervals-v1")
data class EpisodeAnalysisResult(val episodes: List<Pair<HealthEpisode,List<EpisodeMetricSeries>>>,
    val limited: Boolean, val from: Instant, val until: Instant,
    val availableMetrics: Set<String>, val causalConclusion: String = "CAUSALITY_NOT_ESTABLISHED",
    val rule: String = HealthEpisodes.VERSION) {
    override fun toString()="EpisodeAnalysisResult(REDACTED)"
}
data class EpisodeQuery(val kinds: Set<HealthEpisodeKind>, val metrics: Set<String>,
    val from: Instant, val until: Instant, val limit: Int = 100) {
    init { require(from<until && Duration.between(from,until)<=Duration.ofDays(366) && limit in 1..500 && metrics.size<=16) }
}

/** Rebuildable, versioned derived view. Never mutates a provider record or claims a cause.
 * Strong multi-source identity is resolved above immutable records; ambiguities remain visible. */
object HealthEpisodes {
    const val VERSION="health-context-7-source-preference"
    fun stableId(k:RecordKey):String {
        val bytes=MessageDigest.getInstance("SHA-256").digest(Json.encodeToString(RecordKey.serializer(),k).toByteArray())
        return CharArray(bytes.size*2) {i->"0123456789abcdef"[if(i%2==0)(bytes[i/2].toInt() ushr 4) and 15 else bytes[i/2].toInt() and 15]}.concatToString()
    }
    private fun text(o: JsonObject, key: String) = (o[key] as? JsonPrimitive)?.contentOrNull
    private fun instant(s: String?) = s?.let { runCatching { Instant.parse(it) }.getOrNull() }
    /** Fine series usually share a UTC minute. Validate that prefix once per record instead
     * of running the full ISO calendar parser for every sample. Other ISO forms (offsets,
     * extended years, leap seconds, etc.) retain Instant.parse's exact interpretation. */
    private class PointTimes {
        private var prefix: String? = null
        private var minute: Instant? = null
        fun read(text: String?): Instant? {
            if (text == null) return null
            if (text.length !in 20..30 || text[19] != 'Z' && text[19] != '.' || text.last() != 'Z' ||
                text[4] != '-' || text[7] != '-' || text[10] != 'T' || text[13] != ':' || text[16] != ':' ||
                text[11] == '2' && text[12] == '4') return instant(text)
            val seconds = (text[17] - '0') * 10 + (text[18] - '0')
            if (text[17] !in '0'..'9' || text[18] !in '0'..'9' || seconds > 59 ||
                text.length != 20 && (text[19] != '.' || text.length < 22)) return instant(text)
            var nanos = 0
            if (text.length != 20) {
                for (i in 20 until text.lastIndex) {
                    if (text[i] !in '0'..'9') return instant(text)
                    nanos = nanos * 10 + (text[i] - '0')
                }
                repeat(30 - text.length) { nanos *= 10 }
            }
            if (prefix == null || !text.regionMatches(0, prefix!!, 0, 17)) {
                val candidate = text.substring(0, 17)
                val parsed = instant(candidate + "00Z") ?: return instant(text)
                prefix = candidate; minute = parsed
            }
            return Instant.ofEpochSecond(minute!!.epochSecond+seconds,nanos.toLong())
        }
    }
    private fun metric(field: String, type: String): String? = when(field) {
        "heartRate","beatsPerMinute","HEART_RATE" -> if(type=="RestingHeartRateRecord") "resting_heart_rate" else "heart_rate"
        "oxygenSaturation","OXYGEN_SATURATION" -> "spo2"
        "percentage" -> if(type=="OxygenSaturationRecord") "spo2" else null
        "heartRateVariabilityMillis" -> "hrv_rmssd"
        "skinTemperature","SKIN_TEMPERATURE" -> "skin_temperature"
        "BODY_TEMPERATURE","temperature" -> "body_temperature"
        "delta" -> if(type=="SkinTemperatureRecord") "skin_temperature_delta" else null
        "rate" -> when(type) { "RespiratoryRateRecord" -> "respiratory_rate";"StepsCadenceRecord" -> "cadence";else -> null }
        "speed" -> "speed"
        "cadence","revolutionsPerMinute" -> "cadence"
        "power" -> "power"
        "altitude" -> "altitude"
        "distance" -> "distance"
        "energy","calories" -> "calories"
        "elevation","altitudeGain","FLOOR","floors" -> "elevation"
        "count" -> if(type=="StepsRecord") "steps" else null
        "meanHeartRate" -> "heart_rate"
        "meanSpeed" -> "speed"
        "meanPower" -> "power"
        "meanCadence" -> "cadence"
        else -> null
    }
    private fun knownUnit(metric: String,unit: String?)=when(metric) {
        "heart_rate","resting_heart_rate" -> unit=="bpm"
        "hrv_rmssd" -> unit=="ms"
        "spo2" -> unit=="%"
        "skin_temperature","body_temperature" -> unit=="degC"
        "skin_temperature_delta" -> unit=="degC_delta"
        "respiratory_rate" -> unit=="breaths/min"
        "speed" -> unit=="m/s" || unit=="km/h"
        "cadence" -> unit=="steps/min" || unit=="movement/min" || unit=="rev/min"
        "power" -> unit=="W"
        "distance","altitude" -> unit=="m"
        "calories" -> unit=="kcal"
        "steps" -> unit=="count" || unit=="step"
        "elevation" -> unit=="m" || unit=="floor"
        else -> false
    }
    fun points(source: VersionedHealthRecord): List<EpisodeMetricPoint> {
        val result=ArrayList<EpisodeMetricPoint>()
        visitPoints(source) { point ->
            result.add(point)
            check(result.size<=200_000) { "HEALTH_CONTEXT_POINT_LIMIT" }
        }
        return result
    }
    /** Numeric points retain neither source arrays nor display evidence/timestamp strings. */
    data class QuantifiedPoint(val path:String,val metric:String,val start:Instant,val end:Instant,
        val value:java.math.BigDecimal,val unit:String,val isSummary:Boolean)
    fun visitQuantities(source:VersionedHealthRecord,each:(QuantifiedPoint)->Unit) {
        val reader=TrustedHealthDisplay.NumericQuantityReader()
        visitRawPoints(source) {path,metric,at,to,raw,summary->
            if(reader.read(raw) && knownUnit(metric,reader.unit) && to>=at)
                each(QuantifiedPoint(path,metric,at,to,reader.value!!,reader.unit!!,summary))
        }
    }
    /** Existing evidence API retains the exact timestamp, raw quantity and interpretation. */
    fun visitPoints(source: VersionedHealthRecord, renderText: Boolean = true, each: (EpisodeMetricPoint) -> Unit) {
        visitRawPoints(source) {path,metric,at,to,raw,summary->
            val e=TrustedHealthDisplay.quantity(source.raw,path,raw,at.toString(),renderText)
            if(e?.interpreted==true && e.normalizedValue!=null && knownUnit(metric,e.normalizedUnit) && to>=at)
                each(EpisodeMetricPoint(source.revision,source.raw.key,path,metric,at,to,e,summary))
        }
    }
    private fun visitRawPoints(source:VersionedHealthRecord,
        each:(String,String,Instant,Instant,JsonObject,Boolean)->Unit) {
        val raw=source.raw
        val times=PointTimes()
        val hasSeries=(raw.fields["SERIES_DATA"] as? JsonArray)?.isNotEmpty()==true || (raw.fields["samples"] as? JsonArray)?.isNotEmpty()==true
        fun walk(element: JsonElement, path: String, start: Instant, end: Instant, series: Boolean) {
            when(element) {
                is JsonObject -> {
                    val explicitPoint=times.read(text(element,"timestamp") ?: text(element,"time"))
                    val at=explicitPoint ?: times.read(text(element,"startTime")) ?: start
                    val to=times.read(text(element,"endTime")) ?: if(explicitPoint!=null)at else end
                    element.forEach { (field,value) ->
                        val m=metric(field,raw.key.type) ?: if(field=="value" && text(element,"operation")=="DataType.StepsType.TOTAL")"steps" else null
                        if(m!=null && value is JsonObject && (!hasSeries || path!="fields" || series)) {
                            val pointPath="$path.$field"
                            each(pointPath,m,at,to,value,field.startsWith("mean") || !series && (hasSeries || raw.key.type in setOf("ExerciseType","ProviderAggregate")))
                        }
                        if(value is JsonArray || value is JsonObject && !value.containsKey("unit"))
                            walk(value,"$path.$field",at,to,series || field in setOf("SERIES_DATA","samples","log","route","deltas"))
                    }
                }
                is JsonArray -> {
                    val common=series && path=="fields.samples" && raw.key.type=="HeartRateRecord"
                    element.forEachIndexed { i,e ->
                    val point=if(common)e as? JsonObject else null
                    val quantity=if(point!=null && point.size==2)point["beatsPerMinute"] as? JsonObject else null
                    val time=if(quantity?.containsKey("unit")==true && point!=null)point["time"] as? JsonPrimitive else null
                    // Exact common HC shape. All extra fields, alternate clocks,
                    // nested quantities or other record kinds retain the generic walk.
                    if(quantity!=null && time!=null) {
                        val explicit=times.read(time.contentOrNull)
                        val at=explicit ?: start
                        each("$path[$i].beatsPerMinute","heart_rate",at,if(explicit!=null)at else end,quantity,false)
                    } else walk(e,"$path[$i]",start,end,series)
                }
                }
                else -> Unit
            }
        }
        walk(raw.fields,"fields",Instant.parse(raw.time.start),Instant.parse(raw.time.end ?: raw.time.start),false)
    }
    private fun seed(record: VersionedHealthRecord): HealthEpisode? {
        val r=record.raw;val start=Instant.parse(r.time.start);val end=instant(r.time.end) ?: return null
        if(end<=start)return null
        if(r.key.type !in setOf("SleepType","SleepSessionRecord","ExerciseType","ExerciseSessionRecord"))return null
        val kind=EventProjection.kind(r)
        return HealthEpisode(stableId(r.key),kind,if(kind==HealthEpisodeKind.SLEEP)"Sommeil" else if(r.key.type=="ExerciseSessionRecord")EventProjection.hcTitle(r) else SamsungPresentation.title(r),
            start,end,ContextConfidence.OBSERVED,listOf(record),emptyList(),listOf(record.revision),
            "Épisode enregistré par la source. Les mesures rattachées restent des associations, sans causalité établie."+if(record.navigationIssue!=null)" Résumé trop volumineux ; ouvrez le détail par fenêtre ou la source originale." else "")
    }
    private fun contains(e: HealthEpisode, p: EpisodeMetricPoint) = p.start>=e.start &&
        if(p.end==p.start)p.start<e.end else p.end<=e.end && p.start<e.end

    fun build(records: List<VersionedHealthRecord>, links: List<HealthSourceLink> = emptyList(),
        zone: ZoneId = ZoneId.systemDefault(), corrections: HealthCorrections = HealthCorrections()): List<HealthEpisode> {
        require(records.size<=20_000)
        val original=records.mapNotNull(::seed).associateBy { it.id }
        val observations=records.mapNotNull(EventProjection::observation)
        val observationIndex=observations.associateBy { it.id }
        val revisionSources=records.associate { it.revision to stableId(it.raw.key) }
        val identity=EventIdentityResolver.resolve(observations,corrections)
        val options=identity.decisions.flatMap { listOf(it.left to it,it.right to it) }.groupBy({it.first},{it.second})
        val candidates=identity.candidates.flatMap { listOf(it.left to it,it.right to it) }.groupBy({it.first},{it.second})
        val seeds=identity.events.map { event ->
            val members=event.observations.map { original.getValue(it.id) }.sortedWith(
                compareBy<HealthEpisode> { HealthEpisodeSourcePreference.rank(it.seeds.single()) }.thenBy { it.id })
            val sources=members.flatMap { it.seeds }
            val anchors=event.observations.map { it.id }.toSet()
            val choices=anchors.flatMap { options[it].orEmpty() }.distinct()
            members.first().copy(id=event.id,start=event.start,end=event.end,seeds=sources,sourceRevisions=sources.map { it.revision },
                confidence=if(event.decisions.any { it.kind==EventIdentityKind.SAME_REAL_EVENT_CONFIRMED })ContextConfidence.PERSONAL_DECISION else if(members.size>1)ContextConfidence.STRONG_CONCORDANCE else ContextConfidence.OBSERVED,
                explanation=if(event.decisions.any { it.kind==EventIdentityKind.SAME_REAL_EVENT_CONFIRMED })"Rapprochement incluant votre décision personnelle, ${members.size} observations conservées. Le détail de chaque paire reste disponible."
                    else if(members.size>1)"Un seul épisode rapproché, ${members.size} observations conservées. Observation principale : ${HealthEpisodeSourcePreference.label(sources.first())}. Le détail du rapprochement et chaque source restent disponibles." else members.first().explanation,
                identity=event.decisions,identityCandidates=event.observations.flatMap { candidates[it.id].orEmpty() }.distinct(),
                identityOptions=choices,identitySources=choices.flatMap { listOf(it.left,it.right) }.distinct().mapNotNull(observationIndex::get),
                corrections=corrections.relevant(anchors),
                canonicalMetrics=EventMetricResolver.resolve(sources.flatMap(EventProjection::scalars),MetricContext(event.observations.first().activity,sources.any { EventProjection.indoorMachine(it.raw) })))
        }.sortedWith(compareBy({it.start},{it.id}))
        val points=ArrayList<EpisodeMetricPoint>()
        records.forEach { record->
            val batch=corrections.markPoints(stableId(record.raw.key),points(record));check(points.size+batch.size<=1_000_000) { "HEALTH_CONTEXT_POINT_LIMIT" };points.addAll(batch)
        }
        val linked=links.groupBy { it.child }
        val embeddedByKey=seeds.flatMap { e -> e.seeds.map { it.raw.key to e } }.groupBy({it.first},{it.second})
        val prefixEnd=ArrayList<Instant>(seeds.size)
        seeds.forEach { prefixEnd.add(maxOf(prefixEnd.lastOrNull() ?: it.end,it.end)) }
        fun containing(p: EpisodeMetricPoint): List<HealthEpisode> {
            var lo=0;var hi=seeds.size
            while(lo<hi) { val mid=(lo+hi)/2;if(seeds[mid].start<=p.start)lo=mid+1 else hi=mid }
            val found=ArrayList<HealthEpisode>();var i=lo-1
            while(i>=0 && prefixEnd[i]>p.start) { if(contains(seeds[i],p))found.add(seeds[i]);i-- }
            return found
        }
        val attached=seeds.associate { it.id to ArrayList<ContextAttachment>() }
        val unassigned=ArrayList<ContextAttachment>()
        points.forEach { p ->
            val overlapping=containing(p)
            val embedded=embeddedByKey[p.key].orEmpty().filter { contains(it,p) }
            val sports=overlapping.filter { it.kind!=HealthEpisodeKind.SLEEP }
            val explicit=overlapping.filter { e -> e.kind==HealthEpisodeKind.SLEEP && linked[p.key].orEmpty().any { l -> e.seeds.any { it.raw.key==l.parent } } && contains(e,p) }
            val sleeps=overlapping.filter { it.kind==HealthEpisodeKind.SLEEP }
            val candidates=when { embedded.isNotEmpty()->embedded;sports.isNotEmpty()->sports;explicit.isNotEmpty()->explicit;else->sleeps }
            if(candidates.size==1) {
                val reason=when { embedded.isNotEmpty()->"Mesure contenue dans le record de cet épisode";sports.isNotEmpty()->"Intervalle inclus dans une activité enregistrée";explicit.isNotEmpty()->"Relation sommeil fournie par Samsung, intervalle concordant";else->"Intervalle inclus dans cette nuit" }
                attached.getValue(candidates.single().id).add(ContextAttachment(p,ContextConfidence.OBSERVED,reason))
            } else unassigned.add(ContextAttachment(p,ContextConfidence.UNKNOWN,
                if(candidates.isEmpty())"Aucun contexte suffisamment établi" else "Plusieurs épisodes concurrents ; aucun choix automatique",candidates.map { it.id }))
        }
        val result=seeds.map { e ->
            val a=attached.getValue(e.id)
            val outside=a.map { it.point }.filter { p -> !p.excludedByUser && p.revision !in e.seeds.map { it.revision } && p.metric in setOf("distance","calories","elevation") &&
                seconds(p.start,p.end)>=seconds(e.start,e.end).multiply(BigDecimal("0.8")) }.map(EventProjection::pointMetric)
            e.copy(attachments=a,sourceRevisions=(e.sourceRevisions+a.map { it.point.revision }).distinct(),
                canonicalMetrics=EventMetricResolver.applyCorrections(EventMetricResolver.resolve(e.seeds.flatMap(EventProjection::scalars)+outside,
                    MetricContext(EventProjection.activity(e.seeds.first().raw),e.seeds.any { EventProjection.indoorMachine(it.raw) })),
                    e.seeds.map { stableId(it.raw.key) }.toSet(),revisionSources,corrections))
        }.toMutableList()
        // Evidence windows are intentionally explicit, conservative and non-clinical. Daily totals
        // cannot explain a five-minute event. Heart rate alone is never evidence of physical activity.
        val consumed=mutableSetOf<String>()
        val windows=unassigned.filter { !it.point.excludedByUser && it.candidates.isEmpty() && Duration.between(it.point.start,it.point.end)<=Duration.ofMinutes(5) }
            .groupBy { Math.floorDiv(it.point.start.epochSecond,300) }
        windows.forEach { (bucket, candidates) ->
            val values=candidates.filter { it.point.end<=Instant.ofEpochSecond(bucket*300+300) }
            val signals=values.filter { a -> val p=a.point;val v=p.evidence.normalizedValue!!
                when(p.metric) {
                    "steps" -> v>=BigDecimal("20")
                    "speed" -> p.evidence.normalizedUnit=="m/s" && v>=BigDecimal("0.5")
                    "cadence" -> p.evidence.normalizedUnit in setOf("movement/min","steps/min") && v>=BigDecimal("20")
                    "distance" -> p.evidence.normalizedUnit=="m" && v>=BigDecimal("20")
                    else -> false
                }
            }.map { it.point.metric }.distinct()
            val cardio=values.filter { it.point.metric=="heart_rate" }.map { it.point.evidence.normalizedValue!! }
            val risingCardio=cardio.size>=2 && cardio.max()-cardio.min()>=BigDecimal("20")
            if(signals.size>=2 || signals.size==1 && "steps" in signals && risingCardio) {
                val confidence=if(signals.size>=3) ContextConfidence.STRONG_CONCORDANCE else ContextConfidence.PROBABLE
                val selected=values.map { it.copy(confidence=confidence,reason="Indices de mouvement concordants : ${signals.joinToString()}${if(risingCardio)" ; variation de FC concomitante, cause inconnue" else ""}") }
                consumed.addAll(selected.map { it.point.id })
                result.add(HealthEpisode("daily:$bucket",HealthEpisodeKind.DAILY_ACTIVITY,"Activité quotidienne probable",
                    Instant.ofEpochSecond(bucket*300),Instant.ofEpochSecond(bucket*300+300),confidence,emptyList(),selected,
                    selected.map { it.point.revision }.distinct(),"Association à une période d’activité probable ; geste précis et cause inconnus. Fenêtre de 5 min, règle $VERSION."))
            }
        }
        unassigned.filter { it.point.id !in consumed }.groupBy {
            it.point.start.atZone(zone).toLocalDate() to (it.point.metric=="resting_heart_rate")
        }.forEach { (group,values) ->
            val (day,rest)=group
            result.add(HealthEpisode("${if(rest)"rest" else "unassigned"}:$day:${zone.id}",if(rest)HealthEpisodeKind.REST else HealthEpisodeKind.UNASSIGNED,
                if(rest)"FC au repos fournie" else "Contexte non attribué",day.atStartOfDay(zone).toInstant(),day.plusDays(1).atStartOfDay(zone).toInstant(),
                if(rest)ContextConfidence.OBSERVED else ContextConfidence.UNKNOWN,emptyList(),values,values.map { it.point.revision }.distinct(),
                if(rest)"Mesure identifiée au repos par le fournisseur ; aucune période de repos n’est déduite d’une absence de données."
                else "Résumé de mesures sans contexte certain. Une fréquence cardiaque seule ne prouve ni effort ni repos."))
        }
        // Unknown/non-numeric families remain reachable in a daily context, even without normalizable points.
        val shown=result.flatMap { it.sourceRevisions }.toSet()
        records.filter { it.revision !in shown }.groupBy { Instant.parse(it.raw.time.start).atZone(zone).toLocalDate() }.forEach { (day,rs) ->
            val id="unassigned:$day:${zone.id}";val existing=result.indexOfFirst { it.id==id }
            if(existing>=0)result[existing]=result[existing].copy(sourceRevisions=result[existing].sourceRevisions+rs.map { it.revision })
            else result.add(HealthEpisode(id,HealthEpisodeKind.UNASSIGNED,"Contexte non attribué",day.atStartOfDay(zone).toInstant(),day.plusDays(1).atStartOfDay(zone).toInstant(),ContextConfidence.UNKNOWN,
                emptyList(),emptyList(),rs.map { it.revision },"Données conservées ; aucun contexte ou calcul n’est supposé."))
        }
        return result.map { e->
            val anchors=e.seeds.map { stableId(it.raw.key) }.toSet()
            val relevant=corrections.relevant(anchors+e.attachments.asSequence().mapNotNull { revisionSources[it.point.revision] }.toSet())
            val activity=corrections.activities(anchors)
            if(e.kind in HealthCorrection.PERSONAL_ACTIVITIES && activity.size==1)e.copy(kind=activity.single(),
                title=activityTitle(activity.single())+" · type précisé par vous",corrections=relevant,personalActivity=activity.single(),
                explanation=e.explanation+" Type personnel appliqué à cet événement ; les types fournisseur et le rapprochement source sont conservés.")
            else e.copy(corrections=relevant,activityCorrectionConflict=activity.size>1,explanation=e.explanation+if(activity.size>1)" Types personnels concurrents : précisez de nouveau le type de cet événement." else "")
        }.sortedWith(compareByDescending<HealthEpisode> { it.start }.thenBy { it.id })
    }
    fun activityTitle(kind:HealthEpisodeKind)=when(kind) {
        HealthEpisodeKind.RUN->"Course";HealthEpisodeKind.TRAIL->"Trail";HealthEpisodeKind.BIKE->"Vélo"
        HealthEpisodeKind.WALK->"Marche";HealthEpisodeKind.TRAINING->"Musculation";else->"Autre activité sportive"
    }
    fun series(episode: HealthEpisode): List<EpisodeMetricSeries> = episode.attachments.map { it.point }.filter { !it.isSummary && !it.excludedByUser }
        .groupBy { Triple(it.metric,it.evidence.normalizedUnit,
            MeasurementComparability.attributes(it.key,it.evidence.provenance,it.evidence.mapperVersion,it.evidence.rule)) }.values.map { points ->
            val first=points.first();val values=points.map { it.evidence.normalizedValue!! }
            EpisodeMetricSeries(first.metric,first.evidence.normalizedUnit!!,
                "${first.key.provider} · ${first.evidence.provenance.application ?: "application non fournie"} · ${first.evidence.provenance.deviceId ?: first.evidence.provenance.model ?: "appareil non fourni"} · ${first.key.type}",
                points.sortedWith(compareBy({it.start},{it.id})),values.min(),values.reduce(BigDecimal::add).divide(BigDecimal(values.size),6,RoundingMode.HALF_UP),values.max())
        }
    fun query(episodes: List<HealthEpisode>, query: EpisodeQuery): List<Pair<HealthEpisode,List<EpisodeMetricSeries>>> =
        episodes.filter { it.kind in query.kinds && it.start<query.until && it.end>query.from }.take(query.limit)
            .map { episode ->
                // Whole interval-valued observations must fit; never prorate a provider aggregate.
                val selected=episode.copy(attachments=episode.attachments.filter { a ->
                    a.point.start>=query.from && a.point.start<query.until && a.point.end<=query.until
                })
                selected to series(selected).filter { s -> s.metric in query.metrics }
            }
    /** Structured local access, no SQL or raw dump exposed to a language model. */
    fun analyze(episodes: List<HealthEpisode>,request: EpisodeQuery): EpisodeAnalysisResult {
        val selected=episodes.filter { it.kind in request.kinds && it.start<request.until && it.end>request.from }
        return EpisodeAnalysisResult(query(episodes,request),selected.size>request.limit,request.from,request.until,
            selected.flatMap { it.attachments }.filter { !it.point.excludedByUser && it.point.start>=request.from && it.point.start<request.until && it.point.end<=request.until }
                .map { it.point.metric }.toSet())
    }
    fun sleep(episode: HealthEpisode): SleepOverview {
        require(episode.kind==HealthEpisodeKind.SLEEP)
        val phases=mutableListOf<SleepPhase>();val warnings=mutableListOf<String>()
        fun walk(v: JsonElement,path: String,revision: String,hc: Boolean) {
            when(v) {
                is JsonObject -> {
                    val stage=text(v,"stage")?.let { if(hc)EventProjection.hcStage(it) else it };val from=instant(text(v,"startTime"));val end=instant(text(v,"endTime"))
                    if(stage!=null && from!=null && end!=null) {
                        if(from>=episode.start && end<=episode.end && end>from) phases.add(SleepPhase(stage,from,end,revision,path))
                        else warnings.add("Phase hors intervalle ou durée invalide : conservée dans la source, exclue du calcul.")
                    }
                    v.forEach { (k,e) -> if(e is JsonArray || e is JsonObject)walk(e,"$path.$k",revision,hc) }
                }
                is JsonArray -> v.forEachIndexed { i,e -> walk(e,"$path[$i]",revision,hc) }
                else -> Unit
            }
        }
        episode.seeds.forEach { walk(it.raw.fields,"fields",it.revision,it.raw.key.type=="SleepSessionRecord") }
        val chronicles=phases.groupBy { it.revision }.values.map { it.sortedBy { p->p.start } }
        // Pick one internally coherent source chronology by coverage. Never sum duplicate nights.
        val sorted=chronicles.sortedWith(compareByDescending<List<SleepPhase>> { list ->
            if(list.zipWithNext().any { (a,b)->a.end>b.start })BigDecimal.valueOf(-1) else list.map { seconds(it.start,it.end) }.fold(BigDecimal.ZERO,BigDecimal::add)
        }.thenBy { it.first().revision }).firstOrNull().orEmpty()
        if(chronicles.size>1)warnings.add("Plusieurs chronologies source : référence choisie par couverture cohérente, alternatives conservées dans les sources ; aucun cumul des nuits.")
        val overlap=sorted.zipWithNext().any { (a,b)->a.end>b.start }
        if(overlap)warnings.add("Phases superposées : durées et proportions non calculées.")
        val known=setOf("AWAKE","REM","LIGHT","DEEP","SLEEPING","OUT_OF_BED")
        if(sorted.any { it.stage !in known })warnings.add("Phase non interprétée : pas de sommeil inventé.")
        val totals=if(overlap)emptyMap() else sorted.groupBy { it.stage }.mapValues { (_,items)->items.map { seconds(it.start,it.end) }.reduce(BigDecimal::add) }
        val covered=if(sorted.isEmpty() || overlap)null else totals.values.reduce(BigDecimal::add)
        val completeKnown=sorted.isNotEmpty() && !overlap && sorted.all { it.stage in known }
        val asleep=if(completeKnown)totals.filterKeys { it !in setOf("AWAKE","OUT_OF_BED") }.values.fold(BigDecimal.ZERO,BigDecimal::add) else null
        val awake=if(completeKnown)(totals["AWAKE"] ?: BigDecimal.ZERO)+(totals["OUT_OF_BED"] ?: BigDecimal.ZERO) else null
        // A wake episode is a transition from an observed sleep phase to AWAKE, not each fragment.
        val awakenings=if(completeKnown)sorted.zipWithNext().count { (a,b)->a.stage !in setOf("AWAKE","OUT_OF_BED") && b.stage in setOf("AWAKE","OUT_OF_BED") && a.end==b.start } else null
        val window=seconds(episode.start,episode.end)
        if(covered!=null && covered<window)warnings.add("Chronologie partielle : les intervalles sans stade restent inconnus.")
        return SleepOverview(sorted,totals,asleep,awake,covered,window,awakenings,warnings.distinct())
    }
    fun seconds(from: Instant,until: Instant): BigDecimal = Duration.between(from,until).let { BigDecimal.valueOf(it.seconds).add(BigDecimal.valueOf(it.nano.toLong(),9)) }
}
