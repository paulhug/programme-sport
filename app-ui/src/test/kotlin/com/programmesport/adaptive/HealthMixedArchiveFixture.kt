package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.*
import java.math.BigDecimal
import kotlinx.serialization.json.*

/** Fixed, synthetic data only: sparse old years, denser recent months, source dates != receipt. */
internal object HealthMixedArchiveFixture {
    val zone:ZoneId=ZoneId.of("Europe/Paris")
    val from:LocalDate=LocalDate.of(2021,1,1)
    val through:LocalDate=LocalDate.of(2026,9,30)
    const val RECEIVED="2026-10-08T12:00:00.987654321Z"
    private fun record(id:String,type:String,start:ZonedDateTime,end:ZonedDateTime?=null,producer:Int=0,fields:JsonObject) =
        RawHealthRecord(RecordKey("health_connect",type,"SYNTHETIC-mixed-$id"),
            MeasureTime(start.toInstant().toString(),end?.toInstant()?.toString(),start.offset.totalSeconds,end?.offset?.totalSeconds),
            Provenance("synthetic.producer.$producer",deviceId="SYNTHETIC-DEVICE-$producer",manufacturer="SYNTHETIC",
                model=if(producer==0)"watch" else "phone/import",clientRecordId="SYNTHETIC-$id",clientRecordVersion=1,
                modifiedAt=start.plusDays(2).toInstant().toString(),sdkVersion="SYNTHETIC"),RECEIVED,fields)
    private fun quantity(value:BigDecimal,unit:String)=buildJsonObject { put("value",JsonPrimitive(value));put("unit",unit) }
    fun heart(id:String,start:ZonedDateTime,count:Int,stepSeconds:Long,producer:Int=0)=record(id,"HeartRateRecord",start,
        start.plusSeconds(count*stepSeconds),producer,buildJsonObject {
            put("heartRate",quantity(BigDecimal("999"),"bpm")) // Deliberately incompatible with the fine mean.
            putJsonArray("samples") { repeat(count) { index -> add(buildJsonObject {
                put("time",start.toInstant().plusSeconds(index*stepSeconds).plusNanos(123456789).toString())
                put("beatsPerMinute",quantity(BigDecimal(58+index%73).add(BigDecimal("0.125")),"bpm"))
            }) } }
        })
    val initial:List<RawHealthRecord> by lazy {
        buildList {
            repeat(69) { month ->
                val day=from.plusMonths(month.toLong()).plusDays(8)
                add(record("weight-$month","WeightRecord",day.atTime(8,30).atZone(zone).plusNanos(987654321),producer=month%3,
                    fields=buildJsonObject { put("weight",quantity(BigDecimal("70.123456789").add(BigDecimal(month).movePointLeft(2)),"kg")) }))
                if(month%3==0) add(heart("old-heart-$month",day.atTime(11,0).atZone(zone),60,60))
                if(month%2==0) {
                    val start=day.plusDays(4).atTime(10,0).atZone(zone)
                    add(record("activity-$month","ExerciseSessionRecord",start,start.plusMinutes(47).plusNanos(123456789),producer=month%2,
                        fields=buildJsonObject { put("exerciseType",56);put("title","SYNTHETIC marche") }))
                }
            }
            // Dense recent fortnight with secondary device every third day. Still bounded per day.
            repeat(14) { index ->
                val day=through.minusDays(13L-index)
                add(heart("recent-heart-$index",day.atTime(8,0).atZone(zone),2400,10))
                if(index%3==0) add(heart("secondary-heart-$index",day.atTime(8,0).atZone(zone),180,60,1))
                val start=day.atTime(18,0).atZone(zone)
                add(record("recent-activity-$index","ExerciseSessionRecord",start,start.plusMinutes(51),producer=1,
                    fields=buildJsonObject { put("exerciseType",56);put("title","SYNTHETIC sortie") }))
                add(record("steps-$index","StepsRecord",day.atStartOfDay(zone),day.plusDays(1).atStartOfDay(zone),producer=1,
                    fields=buildJsonObject { put("count",quantity(BigDecimal(if(index==0)0 else 4000+index*31),"count")) }))
            }
            // Overnight envelopes cross both 23h and 25h days; offsets and nanoseconds stay explicit.
            for(day in listOf(LocalDate.of(2025,3,29),LocalDate.of(2025,10,25))) {
                val start=day.atTime(22,0).atZone(zone)
                add(heart("dst-$day",start,480,60))
                add(record("sleep-$day","SleepSessionRecord",start,start.plusHours(9).plusNanos(111222333),producer=2,
                    fields=buildJsonObject { put("title","SYNTHETIC sommeil sans phases") }))
            }
        }
    }
    val revision:RawHealthRecord get() {
        val original=initial.first { it.key.externalId.endsWith("weight-0") }
        return original.copy(fields=buildJsonObject { put("weight",quantity(BigDecimal("71.987654321"),"kg")) },
            provenance=original.provenance.copy(clientRecordVersion=2,modifiedAt="2026-10-09T13:00:00Z"),
            importedAt="2026-10-12T00:00:00Z",sourceChangedAt="2026-10-09T13:00:00Z")
    }
    val seriesRevision:RawHealthRecord get() {
        val original=initial.first { it.key.externalId.endsWith("recent-heart-0") }
        val samples=(original.fields["samples"] as JsonArray).toMutableList()
        samples[50]=JsonObject((samples[50] as JsonObject)+("beatsPerMinute" to quantity(BigDecimal("105.625"),"bpm")))
        return original.copy(fields=JsonObject(original.fields+("samples" to JsonArray(samples))),
            provenance=original.provenance.copy(clientRecordVersion=2,modifiedAt="2026-10-09T13:00:00Z"),
            importedAt="2026-10-12T00:00:00Z",sourceChangedAt="2026-10-09T13:00:00Z")
    }
    val late:RawHealthRecord get() = heart("late-import",LocalDate.of(2022,7,17).atTime(9,0).atZone(zone),180,30,2)
}
