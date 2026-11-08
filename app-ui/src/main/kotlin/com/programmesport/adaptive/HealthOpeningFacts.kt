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

/** Pause retains local consent bytes without leaving either opening channel active.
 * updateSetting owns the outer archive transaction; both moves commit or roll back together. */
internal fun HealthDataStore.pauseHealthOpeningChoices(legacyEnabled:Boolean=false) {
    updateSetting("auto_choice_paused") { previousSamsung ->
        if(legacyEnabled || setting("auto_pause_legacy_enabled")==null)
            setting("auto_pause_legacy_enabled",legacyEnabled.toString())
        val samsung=setting("auto_choice")
        val hc=setting("hc_auto_choice")
        if(hc!=null)setting("hc_auto_choice_paused",hc)
        setting("auto_choice",null)
        setting("hc_auto_choice",null)
        samsung ?: previousSamsung
    }
}

/** Only an explicit hub resume consumes paused choices. A newer local choice wins. */
internal fun HealthDataStore.resumeHealthOpeningChoices():Boolean? {
    var legacyEnabled:Boolean?=null
    updateSetting("auto_choice_paused") { samsung ->
        legacyEnabled=setting("auto_pause_legacy_enabled")?.let {it=="true"}
        // A completed archive resume may already have consumed the pause receipt.
        // Read the active choices in this same transaction: a repeated/stale UI
        // action is not a first legacy consent, even before the UI recomposes.
        if(legacyEnabled==null && (setting("auto_choice")!=null || setting("hc_auto_choice")!=null))
            legacyEnabled=false
        if(setting("auto_choice")==null && samsung!=null)setting("auto_choice",samsung)
        val hc=setting("hc_auto_choice_paused")
        if(setting("hc_auto_choice")==null && hc!=null)setting("hc_auto_choice",hc)
        setting("hc_auto_choice_paused",null)
        setting("auto_pause_legacy_enabled",null)
        null
    }
    return legacyEnabled
}
