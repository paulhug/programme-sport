package com.programmesport.adaptive

import com.programmesport.experience.health.BackfillChannel
import com.programmesport.experience.health.ChannelAccess
import com.programmesport.experience.health.ChannelAction
import com.programmesport.experience.health.ChannelFacts
import com.programmesport.experience.health.HealthSync
import com.programmesport.experience.health.HistoryAccess2027
import com.programmesport.experience.health.SourceCoverage
import com.programmesport.healtharchive.HealthDataStore
import com.programmesport.healtharchive.HealthImportIdentity
import com.programmesport.healtharchive.HealthImportSource
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/*
 * L-CL-28 — adaptateur de lecture, sans effet de bord : ni IPC fournisseur, ni écriture du registre, ni mise en pause d'un
 * import en attente. Il lit ce que l'archive locale sait déjà d'un canal et le rend à `HealthChannels.scene`.
 * L'accès du canal (autorisations Samsung ou Health Connect) et l'autorisation d'historique viennent de l'hôte qui les a
 * vérifiés ; sans vérification, ils restent [ChannelAccess.UNKNOWN] et null.
 */

internal fun BackfillChannel.importSource() = when (this) {
    BackfillChannel.SAMSUNG_DIRECT -> HealthImportSource.SAMSUNG_DIRECT
    BackfillChannel.HEALTH_CONNECT -> HealthImportSource.HEALTH_CONNECT
}

/** La sélection de synchronisation à l'ouverture d'un canal, telle que stockée (`auto_choice` / `hc_auto_choice`). */
internal data class OpeningSelection(val from: LocalDate, val zone: ZoneId, val key: String)

internal fun openingSelection(channel: BackfillChannel, raw: String?): OpeningSelection? = runCatching {
    val choice = Json.parseToJsonElement(requireNotNull(raw)) as JsonObject
    fun text(k: String) = (choice[k] as? JsonPrimitive)?.contentOrNull
    val zone = requireNotNull(text("zone"))
    val families = ((choice[if (channel == BackfillChannel.HEALTH_CONNECT) "types" else "families"] as JsonArray)
        .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }).sorted().joinToString(",")
    // Même clé que les hôtes : « zone|familles » (Health Connect), « zone|familles|route » (Samsung).
    val key = if (channel == BackfillChannel.HEALTH_CONNECT) "$zone|$families" else "$zone|$families|${text("route") ?: "false"}"
    OpeningSelection(LocalDate.parse(requireNotNull(text("from"))), ZoneId.of(zone), key)
}.getOrNull()

internal fun openingSetting(channel: BackfillChannel) = if (channel == BackfillChannel.HEALTH_CONNECT) "hc_auto_choice" else "auto_choice"
internal fun anchorSetting(channel: BackfillChannel) = if (channel == BackfillChannel.HEALTH_CONNECT) "hc_auto_last" else "auto_last"

/** Les gestes que les écrans d'import savent faire depuis la carte ; les gestes d'un import en attente restent à son panneau. */
internal val HOST_CHANNEL_ACTIONS = setOf(ChannelAction.SET_UP, ChannelAction.GRANT, ChannelAction.READ_RECENT, ChannelAction.READ_NEXT,
    ChannelAction.RETRY_PERIOD, ChannelAction.STOP_AT, ChannelAction.ALLOW_HISTORY)

internal suspend fun HealthDataStore.channelFacts(channel: BackfillChannel, access: ChannelAccess = ChannelAccess.UNKNOWN,
    readingNow: Boolean = false, history: HistoryAccess2027? = null, lastErrorCode: String? = null,
    supported: Set<ChannelAction> = HOST_CHANNEL_ACTIONS, now: Instant = Instant.now(),
    systemZone: ZoneId = ZoneId.systemDefault()): ChannelFacts = withContext(Dispatchers.IO) {
    val source = channel.importSource()
    val selection = openingSelection(channel, setting(openingSetting(channel)))
    val zone = selection?.zone ?: systemZone
    val anchor = setting(anchorSetting(channel))
    val archiveLast = sourceBounds(source)?.second
    val hc = channel == BackfillChannel.HEALTH_CONNECT
    val floor = if (hc && history != HistoryAccess2027.GRANTED) HealthSync.historyPermissionFloor(now, zone) else null
    val plan = selection?.let {
        peekBackfillPlan(channel, it.from, zone, HealthSync.automaticAnchor(anchor).instant, archiveLast?.atZone(zone)?.toLocalDate(),
            !hc || history == HistoryAccess2027.GRANTED, floor, it.key, now)
    }
    ChannelFacts(channel, access, selection?.from, plan, pendingImports(source).firstOrNull(), readingNow,
        runs().filter { HealthImportIdentity.source(it) == source }, anchor, archiveLast, now, zone, history,
        floor.takeIf { history != null }, lastErrorCode, supported)
}

/** La couverture d'un canal pour l'historique (CV-SANTE-5) ; null sans sélection (rien n'est affirmé). */
internal fun ChannelFacts.sourceCoverage(): SourceCoverage? = plan?.let { p ->
    SourceCoverage(channel, com.programmesport.experience.health.HealthChannels.covered(p, now.atZone(zone).toLocalDate()), historyFloor)
}
