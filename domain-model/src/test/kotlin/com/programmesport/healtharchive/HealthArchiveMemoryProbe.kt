package com.programmesport.healtharchive

import java.time.*
import kotlinx.serialization.json.*

/** Reproducible SYNTHETIC heap probe, launched in an isolated 256 MiB JVM.
 * legacy reproduces Run50's full-record overview; indexed projects one source at a time.
 * No Android/SQLCipher/physical validation is claimed by this domain allocation probe. */
object HealthArchiveMemoryProbe {
    private val start=Instant.parse("2023-01-01T08:00:00Z")
    private fun quantity(n:Int,unit:String)=buildJsonObject { put("value",n);put("unit",unit) }
    private fun raw(day:Int):RawHealthRecord {
        val a=start.plusSeconds(day*86400L);val b=a.plusSeconds(3600)
        return RawHealthRecord(RecordKey("samsung_direct","ExerciseType","SYNTHETIC-MEMORY-$day"),
            MeasureTime(a.toString(),b.toString()),Provenance("SYNTHETIC",sdkVersion="SYNTHETIC"),
            "2026-10-04T10:00:00Z",buildJsonObject {
                put("EXERCISE_TYPE","BIKING")
                putJsonArray("SESSIONS") { add(buildJsonObject {
                    put("startTime",a.toString());put("endTime",b.toString());put("exerciseType","BIKING")
                    put("distance",quantity(20000,"m"))
                    putJsonArray("log") { repeat(1200) { n->add(buildJsonObject {
                        put("timestamp",a.plusSeconds(n*3L).toString());put("heartRate",quantity(120+n%20,"bpm"))
                    }) } }
                }) }
            })
    }
    @JvmStatic fun main(args:Array<String>) {
        val mode=args.single();require(mode in setOf("legacy","indexed"))
        val days=365
        val one=Json.encodeToString(RawHealthRecord.serializer(),raw(0)).toByteArray().size
        println("SYNTHETIC mode=$mode days=$days samples=${days*1200} approximateRawBytes=${one.toLong()*days} heapMax=${Runtime.getRuntime().maxMemory()}")
        val records=(0 until days).map { day->
            val original=raw(day)
            VersionedHealthRecord("SYNTHETIC-$day",if(mode=="indexed")HealthBrowseProjection.compact(original) else original)
        }
        val episodes=HealthEpisodes.build(records,zone=ZoneOffset.UTC)
        check(episodes.size==days)
        if(mode=="indexed")check(episodes.all { it.attachments.none { a->!a.point.isSummary } })
        println("SYNTHETIC completed episodes=${episodes.size} finePoints=${episodes.sumOf { e->e.attachments.count { !it.point.isSummary } }}")
    }
}
