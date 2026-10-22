package com.programmesport.healtharchive

import com.programmesport.healtharchive.presentation.TrustedHealthDisplay
import java.math.BigDecimal
import java.time.Instant
import kotlinx.serialization.json.*

/** Interpretations are separate from the SDK projection. HC constants verified against the
 * pinned connect-client 1.1.0 AAR; keeping the original integer is mandatory. */
object EventProjection {
    const val VERSION="event-projection-2-swim/hc-1.1.0"
    private fun text(o: JsonObject,key: String)=(o[key] as? JsonPrimitive)?.contentOrNull
    fun activity(raw: RawHealthRecord): String = when(raw.key.type) {
        "SleepType","SleepSessionRecord"->"SLEEP"
        "ExerciseType"->when(text(raw.fields,"EXERCISE_TYPE")) {
            "RUNNING","TRACK_RUNNING","TREADMILL"->"RUN"
            "BIKING","MOUNTAIN_BIKING","STATIONARY_BIKING"->"BIKE"
            "WALKING"->"WALK";"HIKING"->"HIKE"
            "WEIGHT_MACHINE","CIRCUIT_TRAINING","PUSH_UPS","PULL_UPS","SIT_UPS","BENCH_PRESS","SQUATS","LUNGES","DEADLIFTS","PLANK"->"TRAINING"
            "POOL_SWIMMING","OPEN_WATER_SWIMMING"->"SWIM"
            "ROWING_MACHINE"->"ROW"
            else->"UNKNOWN"
        }
        "ExerciseSessionRecord"->when(text(raw.fields,"exerciseType")?.toIntOrNull()) {
            56,57->"RUN";8,9->"BIKE";79->"WALK";37->"HIKE";70,81,13->"TRAINING";53,54->"ROW";73,74->"SWIM"
            else->"UNKNOWN"
        }
        else->"UNKNOWN"
    }
    fun indoorMachine(raw: RawHealthRecord)=text(raw.fields,"EXERCISE_TYPE") in setOf("TREADMILL","STATIONARY_BIKING","ROWING_MACHINE") ||
        raw.key.type=="ExerciseSessionRecord" && text(raw.fields,"exerciseType")?.toIntOrNull() in setOf(57,9,54)
    fun kind(raw: RawHealthRecord)=when(activity(raw)) {
        "SLEEP"->HealthEpisodeKind.SLEEP;"RUN"->HealthEpisodeKind.RUN;"BIKE"->HealthEpisodeKind.BIKE
        "WALK","HIKE"->HealthEpisodeKind.WALK;"TRAINING"->HealthEpisodeKind.TRAINING;else->HealthEpisodeKind.SPORT
    }
    fun hcTitle(raw: RawHealthRecord): String=hcSport(text(raw.fields,"exerciseType").orEmpty())
    fun hcSport(code: String): String=when(code.toIntOrNull()) {
        56->"Course";57->"Course sur tapis";8->"Vélo";9->"Vélo stationnaire";79->"Marche";37->"Randonnée"
        70,81->"Musculation";13->"Callisthénie";53->"Aviron";54->"Rameur";83->"Yoga";48->"Pilates"
        73->"Natation en eau libre";74->"Natation en piscine";else->"Activité enregistrée"
    }
    fun hcStage(code: String)=when(code) { "1","7"->"AWAKE";"4"->"LIGHT";"5"->"DEEP";"6"->"REM";"2"->"SLEEPING";"3"->"OUT_OF_BED";else->"UNKNOWN($code)" }
    private val names=mapOf("distance" to "distance","DISTANCE" to "distance","calories" to "calories","CALORIES" to "calories","energy" to "calories",
        "duration" to "duration","DURATION" to "duration","meanHeartRate" to "heart_rate","maxHeartRate" to "max_heart_rate",
        "meanSpeed" to "speed","maxSpeed" to "max_speed","meanCadence" to "cadence","maxCadence" to "max_cadence",
        "meanPower" to "power","maxPower" to "max_power","altitudeGain" to "elevation","altitudeLoss" to "descent",
        "maxAltitude" to "max_altitude","minAltitude" to "min_altitude")
    private fun roleLabel(role: MetricSourceRole)=when(role) {
        MetricSourceRole.WATCH->"Montre ou bracelet déclaré par la source"
        MetricSourceRole.CHEST_STRAP->"Ceinture cardio déclarée par la source"
        MetricSourceRole.MACHINE->"Machine d’entraînement déclarée par la source"
        else->"Rôle non établi"
    }
    fun role(raw: RawHealthRecord): MetricSourceRole = if(raw.key.provider=="health_connect" && raw.provenance.recordingMethod!=3)when(raw.provenance.deviceType) {
        1,6->MetricSourceRole.WATCH;7->MetricSourceRole.CHEST_STRAP;12->MetricSourceRole.MACHINE;else->MetricSourceRole.UNKNOWN
    } else MetricSourceRole.UNKNOWN
    fun pointMetric(point: EpisodeMetricPoint): MetricObservation {
        val p=point.evidence.provenance
        val role=if(point.key.provider=="health_connect" && p.recordingMethod!=3)when(p.deviceType) {
            1,6->MetricSourceRole.WATCH;7->MetricSourceRole.CHEST_STRAP;12->MetricSourceRole.MACHINE;else->MetricSourceRole.UNKNOWN
        } else MetricSourceRole.UNKNOWN
        return MetricObservation(point.metric,point.revision,point.evidence,role,
            if(role==MetricSourceRole.UNKNOWN)null else roleLabel(role))
    }
    fun scalars(record: VersionedHealthRecord): List<MetricObservation> {
        val raw=record.raw
        val fields=mutableListOf("fields" to raw.fields)
        val sessions=raw.fields["SESSIONS"] as? JsonArray
        // Multiple segments are not silently collapsed into the first segment's summary.
        if(sessions?.size==1)(sessions.single() as? JsonObject)?.let { fields.add("fields.SESSIONS[0]" to it) }
        val role=role(raw)
        return fields.flatMap { (path,obj)->obj.mapNotNull { (field,value)->
            val metric=names[field] ?: return@mapNotNull null
            if(value !is JsonObject)return@mapNotNull null
            val evidence=TrustedHealthDisplay.quantity(raw,"$path.$field",value) ?: return@mapNotNull null
            MetricObservation(metric,record.revision,evidence,role,
                if(role==MetricSourceRole.UNKNOWN)null else roleLabel(role))
        } }
    }
    fun observation(record: VersionedHealthRecord): EventObservation? {
        val raw=record.raw
        if(raw.key.type !in setOf("ExerciseType","ExerciseSessionRecord","SleepType","SleepSessionRecord"))return null
        val start=Instant.parse(raw.time.start);val end=raw.time.end?.let(Instant::parse) ?: return null
        if(end<=start)return null
        val metrics=scalars(record)
        fun value(metric: String,unit: String): BigDecimal? = metrics.filter { it.metric==metric && it.evidence.normalizedUnit==unit }
            .singleOrNull()?.evidence?.normalizedValue
        return EventObservation(HealthEpisodes.stableId(raw.key),record.revision,SourceLineage.of(raw),start,end,activity(raw),
            value("distance","m"),value("speed","m/s"),value("heart_rate","bpm"),value("cadence","movement/min"))
    }
}
