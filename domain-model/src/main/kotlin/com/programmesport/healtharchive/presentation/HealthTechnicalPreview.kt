package com.programmesport.healtharchive.presentation

import com.programmesport.healtharchive.RawHealthRecord
import kotlinx.serialization.json.*

/** Technical JSON is an optional view. Large records remain navigable via their field tree. */
object HealthTechnicalPreview {
    fun text(record:RawHealthRecord):String? {
        var bytes=4096L;var nodes=0
        val p=record.provenance
        listOf(record.key.provider,record.key.type,record.key.externalId,record.time.start,record.time.end,record.importedAt,
            record.mapperVersion,record.fidelity,record.sourceChangedAt,p.application,p.deviceId,p.manufacturer,p.model,
            p.clientRecordId,p.modifiedAt,p.sdkVersion).forEach {bytes+=6L*(it?.length ?: 0)}
        fun fits(v:JsonElement,depth:Int):Boolean {
            if(++nodes>40000 || depth>128 || bytes>1024*1024)return false
            bytes+=2
            return when(v) {
                is JsonObject->v.entries.all { (key,value)->bytes+=6L*key.length+4;fits(value,depth+1) }
                is JsonArray->v.all {fits(it,depth+1)}
                is JsonPrimitive->{bytes+=6L*v.content.length;bytes<=1024*1024}
            }
        }
        return if(fits(record.fields,0) && bytes<=1024*1024)SamsungPresentation.technicalJson(record) else null
    }
}
