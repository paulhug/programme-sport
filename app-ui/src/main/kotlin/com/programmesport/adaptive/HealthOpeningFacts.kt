package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.experience.health.BackfillChannel
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.json.*

/** Lecture de faits de présentation dans le store déjà ouvert ; aucune permission/lecture fournisseur/écriture. */
internal data class HealthOpeningFacts(val channels: Set<BackfillChannel>, val samsungDirectActive: Boolean)
internal fun healthOpeningFacts(data: HealthDataStore): HealthOpeningFacts {
    fun authorized(key: String, selectionKey: String): Boolean = runCatching {
        val raw = data.setting(key) ?: return@runCatching false
        val choice = Json.parseToJsonElement(raw).jsonObject
        if (choice["automatic"]?.jsonPrimitive?.booleanOrNull != true) return@runCatching false
        val from = LocalDate.parse(choice["from"]?.jsonPrimitive?.content)
        val until = LocalDate.parse(choice["until"]?.jsonPrimitive?.content)
        ZoneId.of(choice["zone"]?.jsonPrimitive?.content)
        from < until && (choice[selectionKey] as? JsonArray)?.isNotEmpty() == true
    }.getOrDefault(false)
    val channels = buildSet {
        if (authorized("auto_choice", "families")) add(BackfillChannel.SAMSUNG_DIRECT)
        if (authorized("hc_auto_choice", "types")) add(BackfillChannel.HEALTH_CONNECT)
    }
    return HealthOpeningFacts(channels, data.sourceBounds(HealthImportSource.SAMSUNG_DIRECT) != null)
}
