package com.programmesport.healtharchive

import java.math.BigDecimal
import java.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable enum class SleepPhaseReadState { NOT_READ, ABSENT, PRESENT, INVALID, LIMITED }
/** Derived source facts only. Detailed phases remain in the raw archive, never truncated here. */
@Serializable data class SleepRecordSummary(val state: SleepPhaseReadState,
    val phaseCount: Int = 0, val stageSeconds: Map<String,String> = emptyMap(),
    val coveredSeconds: String? = null, val windowSeconds: String? = null,
    val warnings: List<String> = emptyList(), val schema: Int = 1) {
    val totals get() = stageSeconds.mapValues { BigDecimal(it.value) }
    override fun toString() = "SleepRecordSummary(REDACTED)"
}
data class HealthSleepSummary(val episodeId: String, val selectedRevision: String?,
    val selectedSource: String?, val facts: SleepRecordSummary, val otherChronologies: Int,
    val allSourcesRead: Boolean, val partialChronology: Boolean) {
    override fun toString() = "HealthSleepSummary(REDACTED)"
}

/** Reuses HealthEpisodes.sleep; no second sleep model, average or lossy timeline compression. */
object HealthSleepSummaries {
    const val FIELD = "_PS_SLEEP_FACTS_V1"
    private val json = Json { encodeDefaults = true }
    private val sleepTypes = setOf("SleepType", "SleepSessionRecord")

    fun derive(raw: RawHealthRecord): SleepRecordSummary {
        require(raw.key.type in sleepTypes)
        val start = runCatching { Instant.parse(raw.time.start) }.getOrNull()
        val end = runCatching { raw.time.end?.let(Instant::parse) }.getOrNull()
        if (start == null || end == null || end <= start || !HealthTimeAudit.inspect(raw).coherent)
            return SleepRecordSummary(SleepPhaseReadState.INVALID, warnings = listOf("SOURCE_INTERVAL_INVALID"))
        var nodes = 0; var malformed = false
        fun audit(v: JsonElement,depth:Int=0) {
            check(++nodes <= ArchiveLimits.MAX_NODES) { "HEALTH_SLEEP_FACT_LIMIT" }
            check(depth<=ArchiveLimits.MAX_JSON_DEPTH) { "HEALTH_SLEEP_FACT_LIMIT" }
            when(v) {
                is JsonObject -> {
                    val stage=v["stage"] as? JsonPrimitive
                    if ("stage" in v && (stage?.contentOrNull.isNullOrBlank() ||
                        !stage!!.isString && stage.booleanOrNull!=null ||
                        listOf("startTime", "endTime").any { name ->
                            runCatching { Instant.parse((v[name] as? JsonPrimitive)?.contentOrNull) }.isFailure
                        })) malformed = true
                    v.forEach { (name, value) ->
                        if (name == "stages" && (value !is JsonArray || value.any { it !is JsonObject || "stage" !in it })) malformed = true
                        audit(value,depth+1)
                    }
                }
                is JsonArray -> v.forEach { audit(it,depth+1) }
                else -> Unit
            }
        }
        try { audit(raw.fields) } catch(e: IllegalStateException) {
            if (e.message != "HEALTH_SLEEP_FACT_LIMIT") throw e
            return SleepRecordSummary(SleepPhaseReadState.LIMITED, warnings = listOf("PHASE_FACT_LIMIT"))
        }
        val seed = VersionedHealthRecord("source", raw)
        val episode = HealthEpisode("source", HealthEpisodeKind.SLEEP, "", start, end,
            ContextConfidence.OBSERVED, listOf(seed), emptyList(), listOf("source"), "")
        val facts = HealthEpisodes.sleep(episode)
        if (facts.secondsByStage.size > 32 || facts.secondsByStage.keys.any { it.length > 100 })
            return SleepRecordSummary(SleepPhaseReadState.LIMITED, warnings = listOf("PHASE_FACT_LIMIT"))
        val invalid = malformed || facts.warnings.any { it.startsWith("Phase hors intervalle") }
        return SleepRecordSummary(if(invalid) SleepPhaseReadState.INVALID else if(facts.phases.isEmpty()) SleepPhaseReadState.ABSENT else SleepPhaseReadState.PRESENT,
            facts.phases.size, if(invalid) emptyMap() else facts.secondsByStage.mapValues { it.value.toPlainString() },
            if(invalid) null else facts.coveredSeconds?.toPlainString(), facts.windowSeconds.toPlainString(),
            (facts.warnings + if(malformed) listOf("PHASE_FIELDS_INVALID") else emptyList()).distinct())
    }

    fun encode(raw: RawHealthRecord): JsonElement = json.encodeToJsonElement(SleepRecordSummary.serializer(), derive(raw))
    fun source(record: VersionedHealthRecord): SleepRecordSummary {
        if (record.navigationIssue != null) return SleepRecordSummary(SleepPhaseReadState.LIMITED)
        if (!record.navigationSummary) return derive(record.raw)
        val encoded = record.raw.fields[FIELD] ?: return SleepRecordSummary(SleepPhaseReadState.NOT_READ)
        return runCatching {
            json.decodeFromJsonElement(SleepRecordSummary.serializer(), encoded).also { summary ->
                require(summary.schema == 1 && summary.phaseCount in 0..200_000 && summary.stageSeconds.size <= 32 && summary.warnings.size <= 16)
                require(summary.stageSeconds.keys.all { it.length in 1..100 } && summary.warnings.all { it.length<=512 })
                val decimal=Regex("[0-9]{1,20}(\\.[0-9]{1,9})?")
                require((summary.stageSeconds.values + listOfNotNull(summary.coveredSeconds,summary.windowSeconds)).all { it.matches(decimal) })
                require(summary.totals.values.all { it.signum() >= 0 })
                val covered = summary.coveredSeconds?.let(::BigDecimal)
                val window = summary.windowSeconds?.let(::BigDecimal)
                val a=Instant.parse(record.raw.time.start);val b=Instant.parse(record.raw.time.end)
                require(b>a && HealthTimeAudit.inspect(record.raw).coherent)
                require(window == null || window.compareTo(HealthEpisodes.seconds(a,b))==0)
                require(window == null || window.signum() > 0)
                require(covered == null || window != null && covered.signum() >= 0 && covered <= window &&
                    covered.compareTo(summary.totals.values.fold(BigDecimal.ZERO, BigDecimal::add)) == 0)
                require(summary.state == SleepPhaseReadState.PRESENT || summary.stageSeconds.isEmpty() && covered == null)
                require(summary.state != SleepPhaseReadState.PRESENT || summary.phaseCount>0)
                require(summary.state != SleepPhaseReadState.PRESENT || window!=null &&
                    (covered!=null || summary.stageSeconds.isEmpty() && summary.warnings.any {it.startsWith("Phases superposées")}))
                require(summary.state != SleepPhaseReadState.ABSENT || summary.phaseCount==0)
            }
        }.getOrElse { SleepRecordSummary(SleepPhaseReadState.INVALID, warnings = listOf("COMPACT_FACTS_INVALID")) }
    }

    fun episode(e: HealthEpisode): HealthSleepSummary {
        require(e.kind == HealthEpisodeKind.SLEEP)
        val sources = e.seeds.map { it to source(it) }
        val read = sources.all { it.second.state !in setOf(SleepPhaseReadState.NOT_READ, SleepPhaseReadState.LIMITED, SleepPhaseReadState.INVALID) }
        val chronicles = sources.filter { it.second.phaseCount > 0 && it.second.state == SleepPhaseReadState.PRESENT }
        val chosen = chronicles.sortedWith(compareByDescending<Pair<VersionedHealthRecord,SleepRecordSummary>> {
            it.second.coveredSeconds?.let(::BigDecimal) ?: BigDecimal.valueOf(-1)
        }.thenBy { it.first.revision }).firstOrNull()
        val facts = chosen?.second ?: sources.firstOrNull { it.second.state != SleepPhaseReadState.ABSENT }?.second
            ?: sources.firstOrNull()?.second ?: SleepRecordSummary(SleepPhaseReadState.NOT_READ)
        val covered = facts.coveredSeconds?.let(::BigDecimal)
        return HealthSleepSummary(e.id, chosen?.first?.revision, chosen?.first?.raw?.let(HealthMetricExplorer::sourceKey), facts,
            (chronicles.size - if(chosen == null) 0 else 1).coerceAtLeast(0), read,
            covered != null && covered < HealthEpisodes.seconds(e.start, e.end))
    }
}
