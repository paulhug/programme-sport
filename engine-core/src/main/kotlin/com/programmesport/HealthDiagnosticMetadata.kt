package com.programmesport

import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.SamsungPresentation
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Safe technical projection. Never carries request JSON, identifiers, counts, dates,
 * source values, cursors, SDK messages or arbitrary exception class names. */
object HealthDiagnosticMetadata {
    enum class Reading { RECORDS, DAILY_TOTALS }
    enum class Attempt { CURRENT, PREVIOUS }
    data class Row(val family:String?,val reading:Reading,val stage:HealthImportStage,
        val code:HealthImportCode,val reason:HealthFailureReason,val exception:HealthExceptionClass?,val attempt:Attempt=Attempt.CURRENT)

    fun rows(run:HealthImportRun,allowedHealthFamilies:Set<String>,dailyRunId:String?=null,
        dailyFaults:Map<String,HealthImportFault> = emptyMap()):List<Row> {
        val source=HealthImportIdentity.source(run)
        if(source !in setOf(HealthImportSource.HEALTH_CONNECT,HealthImportSource.SAMSUNG_DIRECT))return emptyList()
        fun text(task:HealthImportTask,key:String)=(task.spec[key] as? JsonPrimitive)?.contentOrNull
        fun row(family:String?,reading:Reading,fault:HealthImportFault,attempt:Attempt=Attempt.CURRENT)=
            Row(family,reading,fault.stage,fault.code,fault.reason,fault.exceptionClass,attempt)
        val raw=run.tasks.mapNotNull {task->task.diagnostic?.fault?.let {fault->
            val family=when(source) {
                HealthImportSource.HEALTH_CONNECT->text(task,"type")?.takeIf {it in allowedHealthFamilies && it in SamsungPresentation.healthConnectFamilies}
                else->{
                    val kind=text(task,"kind").orEmpty()
                    val candidate=if(kind=="ASSOCIATED_SLEEP")text(task,"child") else kind.substringAfter(':',"")
                    candidate?.takeIf {it in SAMSUNG_FAMILIES && (kind=="ASSOCIATED_SLEEP" || kind.substringBefore(':') in setOf("RECORD","CHANGES","TOTAL"))}
                }
            }
            row(family,Reading.RECORDS,fault,if(task.failed)Attempt.CURRENT else Attempt.PREVIOUS)
        }}
        // Cancellation may compact task descriptors while retaining the structured cause.
        // Without a task descriptor, no family can be attributed; expose closed enums only.
        val retained=if(run.tasks.isEmpty())run.diagnostic?.fault?.let {
            listOf(row(null,Reading.RECORDS,it))
        }.orEmpty() else emptyList()
        val daily=if(source==HealthImportSource.HEALTH_CONNECT && run.id==dailyRunId)
            dailyFaults.filterKeys {it in DAILY_FAMILIES && it in allowedHealthFamilies}.toSortedMap().map {(family,fault)->
                row(family,Reading.DAILY_TOTALS,fault)
            } else emptyList()
        return (raw+retained+daily).distinct()
    }
    val DAILY_FAMILIES=setOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord","TotalCaloriesBurnedRecord")
    private val SAMSUNG_FAMILIES=setOf("EXERCISE","SLEEP","HEART_RATE","BODY_COMPOSITION","BLOOD_GLUCOSE",
        "BLOOD_OXYGEN","BLOOD_PRESSURE","WATER_INTAKE","ENERGY_SCORE","SKIN_TEMPERATURE","BODY_TEMPERATURE",
        "NUTRITION","FLOORS_CLIMBED","SLEEP_APNEA","IRREGULAR_HEART_RHYTHM_NOTIFICATION")
}
