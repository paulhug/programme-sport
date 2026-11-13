@file:OptIn(androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi::class)
package com.programmesport.healtharchive

import androidx.health.connect.client.records.*
import kotlin.reflect.KClass

/** Estimate existing archive bounds before JSON allocation. Records/samples are never
 * truncated. Page size adapts only on the Android platform provider (API 34+). */
internal object HealthConnectPageBudget {
    private val nested=setOf(CyclingPedalingCadenceRecord::class,HeartRateRecord::class,PowerRecord::class,
        SkinTemperatureRecord::class,SleepSessionRecord::class,SpeedRecord::class,StepsCadenceRecord::class,
        ExerciseSessionRecord::class)
    fun canAdapt(type:KClass<out Record>)=android.os.Build.VERSION.SDK_INT>=34 && type in nested

    // Lower bounds only: do not narrow the archive's accepted content. Each sample
    // creates an object, time, quantity object, value and unit. A sleep stage creates
    // an object, two timestamps and a stage. Metadata adds nodes, never removes them.
    private fun minimum(record:Record):Pair<Long,Long> {
        val samples=when(record) {
            is CyclingPedalingCadenceRecord->record.samples.size
            is HeartRateRecord->record.samples.size
            is PowerRecord->record.samples.size
            is SkinTemperatureRecord->record.deltas.size
            is SpeedRecord->record.samples.size
            is StepsCadenceRecord->record.samples.size
            else->null
        }
        if(samples!=null)return (2+5L*samples) to (1+5L*samples)
        if(record is SleepSessionRecord)return (2+4L*record.stages.size) to (1+4L*record.stages.size)
        if(record is ExerciseSessionRecord) {
            val nodes=5L*record.segments.size+4L*record.laps.size
            return (3+nodes) to (1+nodes)
        }
        return 1L to 1L
    }
    private fun rejected():Nothing=throw HealthImportFailure(HealthImportFault(
        HealthImportCode.HEALTH_PAGE_VALIDATION_ERROR,HealthImportStage.MAPPING,HealthFailureReason.PAGE_NODES))
    fun requireRecord(record:Record) {
        if(minimum(record).first>ArchiveLimits.MAX_NODES)rejected()
    }
    fun requirePage(records:List<Record>) {
        if(!pageFits(records))rejected()
    }
    fun pageFits(records:List<Record>):Boolean {
        require(records.size<=ArchiveLimits.MAX_RECORDS) {"HEALTH_CHANGE_RESPONSE_LIMIT"}
        var page=0L
        records.forEach { record ->
            val (tree,wire)=minimum(record)
            if(tree>ArchiveLimits.MAX_NODES)rejected()
            page+=wire
        }
        return page<=ArchiveLimits.MAX_NODES+10_000L
    }
    fun nextSize(records:List<Record>,requested:Int):Int {
        // Recover the normal 250-record throughput when density becomes sparse;
        // never retain a small historical page size for a year of one-sample rows.
        val wire=records.sumOf {minimum(it).second}
        return if(wire<(ArchiveLimits.MAX_NODES+10_000L)/4)minOf(ArchiveLimits.MAX_RECORDS,requested*2) else requested
    }
}
