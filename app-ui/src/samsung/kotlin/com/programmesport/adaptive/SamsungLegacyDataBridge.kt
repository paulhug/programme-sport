package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.Instant
import kotlinx.serialization.json.*

/** Copy already-confirmed pages into the indexed store. Originals are never changed/deleted.
 * A marker is written only after the final confirmation transaction; retries are idempotent. */
internal object SamsungLegacyDataBridge {
    @Synchronized fun importConfirmed(archive: ReviewedHealthPages, data: HealthDataStore) {
        val markers=(data.setting("legacy_archives")?.let { Json.parseToJsonElement(it).jsonObject } ?: JsonObject(emptyMap())).toMutableMap()
        val pending=(data.setting("legacy_pending")?.let { Json.parseToJsonElement(it).jsonObject } ?: JsonObject(emptyMap())).toMutableMap()
        archive.receipts().forEach { receipt ->
            val version="${receipt.id}:${receipt.pages}"
            if(markers[receipt.id]?.jsonPrimitive?.content==version)return@forEach
            val previous=pending[receipt.id]?.jsonPrimitive?.content?.let(data::run)
            // This task describes a local copy, never a new Samsung read.
            val spec=buildJsonObject { put("legacyArchive",receipt.id);put("confirmedPages",receipt.pages) }
            var run=previous?.takeIf { it.status!=HealthImportStatus.CANCELLED && it.tasks.singleOrNull()?.spec==spec } ?: data.begin(
                buildJsonObject { put("legacyArchive",receipt.id) },listOf(HealthImportTask("legacy",spec)),Instant.now()).also {
                    pending[receipt.id]=JsonPrimitive(it.id);data.setting("legacy_pending",JsonObject(pending).toString())
                }
            if(run.status in setOf(HealthImportStatus.PAUSED,HealthImportStatus.READING)) {
                data.resume(run.id)
                var n=0
                archive.read(receipt.id) { original ->
                    if(n++>=run.pages) {
                        val before=run.tasks.single().cursor ?: ArchiveCursor("legacy.${receipt.id}",run.id,null)
                        val last=n==receipt.pages
                        val after=before.copy(page=before.page+1,token=if(last)null else "legacy-page-$n",complete=last)
                        run=data.append(run.id,"legacy",original.copy(before=before,after=after,requestContext=spec))
                    }
                }
            }
            if(run.status==HealthImportStatus.REVIEW)data.confirm(run.id,true) // already consented in the old UI
            check(data.run(run.id)?.status==HealthImportStatus.CONFIRMED)
            markers[receipt.id]=JsonPrimitive(version);data.setting("legacy_archives",JsonObject(markers).toString())
            pending.remove(receipt.id);data.setting("legacy_pending",JsonObject(pending).toString())
        }
    }
}
