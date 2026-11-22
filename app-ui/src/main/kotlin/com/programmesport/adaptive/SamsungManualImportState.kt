package com.programmesport.adaptive

import com.programmesport.healtharchive.HealthDataStore
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable internal enum class SamsungManualImportPhase { RUNNING, RETRYING, SUCCEEDED, FAILED, CANCELLED }
internal data class SamsungManualImportState(val phase:SamsungManualImportPhase,val failedFamilies:Set<String>,val finishedAt:String?)

/** Source-neutral metadata reader: never initializes the optional Samsung SDK. */
internal object SamsungManualImports {
    const val SETTING="samsung_manual_import_job"
    internal fun ticket(data:HealthDataStore):JsonObject? = validate(data.setting(SETTING))
    internal fun validate(raw:String?):JsonObject? = try {
        raw?.let { text ->
            val value=Json.parseToJsonElement(text).jsonObject
            require(samsungManualTicketValid(value))
            require(value.getValue("version").jsonPrimitive.int==1 && value.getValue("source").jsonPrimitive.content=="SAMSUNG_DIRECT")
            require(value.getValue("token").jsonPrimitive.content.matches(Regex("[a-f0-9]{32}")))
            SamsungManualImportPhase.valueOf(value.getValue("phase").jsonPrimitive.content)
            require(value.getValue("step").jsonPrimitive.int>=0)
            val choice=value.getValue("choice").jsonObject
            require(samsungManualChoiceValid(choice))
            require(!choice.getValue("automatic").jsonPrimitive.boolean)
            val first=LocalDate.parse(choice.getValue("from").jsonPrimitive.content)
            val last=LocalDate.parse(choice.getValue("until").jsonPrimitive.content)
            require(ChronoUnit.DAYS.between(first,last) in 1..36601)
            ZoneId.of(choice.getValue("zone").jsonPrimitive.content)
            val families=choice.getValue("families").jsonArray.map {it.jsonPrimitive.content}
            require(families.isNotEmpty() && families.size<=35 && families.distinct()==families &&
                families.all {it.matches(Regex("(RECORD|TOTAL):[A-Z0-9_]+"))})
            require(!choice.getValue("route").jsonPrimitive.boolean || "RECORD:EXERCISE" in families)
            val ids=value.getValue("runIds").jsonArray.map {it.jsonPrimitive.content}
            require(ids.size<=5000 && ids.distinct()==ids && ids.all {it.matches(Regex("[a-f0-9]{32}"))})
            value["runId"]?.jsonPrimitive?.contentOrNull?.let {require(it in ids)}
            require(value.getValue("replayIds").jsonArray.all {it.jsonPrimitive.content in ids})
            value["continuationFrom"]?.jsonPrimitive?.contentOrNull?.let {require(LocalDate.parse(it) in first..last)}
            val next=LocalDate.parse(value.getValue("nextFrom").jsonPrimitive.content)
            require(next in first..last)
            value["windowUntil"]?.jsonPrimitive?.contentOrNull?.let {require(LocalDate.parse(it) in next.plusDays(1)..last)}
            for (name in listOf("selected","failedFamilies","allFailures"))
                require(value.getValue(name).jsonArray.all {it.jsonPrimitive.content in families})
            require(value.getValue("attempts").jsonObject.all {(family,count)->family in families && count.jsonPrimitive.int in 0..3})
            value["finishedAt"]?.jsonPrimitive?.contentOrNull?.let(Instant::parse)
            value["retryAt"]?.jsonPrimitive?.longOrNull?.let {require(it>=0)}
            value
        }
    } catch(_:Exception) {null}
    fun latest(data:HealthDataStore):SamsungManualImportState?=ticket(data)?.let {
        SamsungManualImportState(SamsungManualImportPhase.valueOf(it.getValue("phase").jsonPrimitive.content),
            it.getValue("failedFamilies").jsonArray.map {item->item.jsonPrimitive.content}.toSet(),
            it["finishedAt"]?.jsonPrimitive?.contentOrNull)
    }
    fun ownsRun(data:HealthDataStore,id:String):Boolean=ticket(data)?.getValue("runIds")?.jsonArray?.any {it.jsonPrimitive.content==id}==true
    fun acceptsWork(data:HealthDataStore,token:String):Boolean=ticket(data)?.let {
        it.getValue("token").jsonPrimitive.content==token && it.getValue("phase").jsonPrimitive.content in setOf("RUNNING","RETRYING")
    }==true
}
