package com.programmesport.adaptive

import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.DateTimeException
import kotlinx.serialization.json.*
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class HealthBackfillSlice(val plan: BackfillPlan, val from: LocalDate?, val untilExclusive: LocalDate?)

/** Même table settings chiffrée ; partition par canal ET sélection, y compris au retour à une ancienne sélection. */
private fun ledgerKey(channel: BackfillChannel, selection: String): String = HealthSync.backfillSetting(channel) + "_vtwo_" +
    MessageDigest.getInstance("SHA-256").digest(selection.toByteArray()).take(24).joinToString("") {
        "${('a'.code + ((it.toInt() and 255) ushr 4)).toChar()}${('a'.code + (it.toInt() and 15)).toChar()}"
    }
private fun HealthDataStore.cursor(channel: BackfillChannel, selection: String): BackfillCursor {
    val key = HealthSync.backfillSetting(channel)
    val scoped = ledgerKey(channel, selection)
    val stored = setting(scoped).takeIf { setting("${scoped}_selection") == selection }
        ?: setting(key).takeIf { setting("${key}_selection") == selection }
    return HealthSync.decodeBackfill(stored)
}
private fun HealthDataStore.updateCursor(channel: BackfillChannel, selection: String, active: Boolean = false,
    change: (BackfillCursor) -> BackfillCursor): BackfillCursor {
    val key = HealthSync.backfillSetting(channel)
    val scoped = ledgerKey(channel, selection)
    val encoded = updateSetting(scoped) {
        // Une première ouverture avec une autre sélection ne doit pas écraser le v1 encore actif.
        val previousSelection = setting("${key}_selection")
        val previousValue = setting(key)
        if (previousSelection != null && previousValue != null) {
            val previousKey = ledgerKey(channel, previousSelection)
            if (setting(previousKey) == null) {
                setting(previousKey, previousValue); setting("${previousKey}_selection", previousSelection)
            }
        }
        val updated = change(cursor(channel, selection))
        val value = HealthSync.encodeBackfill(updated)
        setting("${scoped}_selection", selection)
        if (active || setting("${key}_selection") == selection) {
            setting("${key}_selection", selection); setting(key, value)
        }
        value
    }
    return HealthSync.decodeBackfill(encoded)
}
internal suspend fun HealthDataStore.prepareBackfill(channel: BackfillChannel, horizon: LocalDate, zone: ZoneId,
    anchor: Instant?, archiveLastDay: LocalDate?, historyAuthorized: Boolean, permissionFloor: LocalDate?, launch: Boolean,
    selection: String, phase: BackfillPhase = BackfillPhase.RECENT, now: Instant = Instant.now()): HealthBackfillSlice = withContext(Dispatchers.IO) {
    lateinit var plan: BackfillPlan
    val persisted = updateCursor(channel, selection, active = true) { original ->
        var old = original
        // v1 ne portait aucune heure. Le repère connu borne la dernière journée, sans oublier l'historique antérieur.
        val activeRaw = setting(ledgerKey(channel, selection)) ?: setting(HealthSync.backfillSetting(channel))
        if (activeRaw?.startsWith("1|") == true && old.confirmedFrom != null && old.confirmedUntilExclusive != null) {
            val ceiling = (anchor ?: now).atZone(zone).toLocalDate()
            val end = minOf(requireNotNull(old.confirmedUntilExclusive), ceiling)
            old = if (requireNotNull(old.confirmedFrom) < end) old.copy(confirmedUntilExclusive = end)
                else old.copy(confirmedFrom = null, confirmedUntilExclusive = null)
        }
        plan = HealthSync.planBackfill(now.atZone(zone).toLocalDate(), anchor, archiveLastDay, zone, old, horizon, historyAuthorized, permissionFloor, phase)
        if (launch && phase == BackfillPhase.RECENT && (listOfNotNull(anchor, old.recentUntil, old.recentAttemptAt).maxOrNull()?.let { java.time.Duration.between(it, now) < java.time.Duration.ofMinutes(15) } == true))
            plan = plan.copy(request = null, kind = BackfillKind.BLOCKED)
        val window = plan.request
        val updated = if (launch && window != null) HealthSync.markBackfillPending(plan.cursor, window.from, window.untilExclusive).let { if (phase == BackfillPhase.RECENT) it.copy(recentAttemptAt = now) else it } else plan.cursor
        updated
    }
    HealthBackfillSlice(plan.copy(cursor = persisted), plan.request?.from, plan.request?.untilExclusive)
}

/** Ancienne API bornée : conservée pour les callers historiques ; les imports réels utilisent le reçu ci-dessous. */
internal suspend fun HealthDataStore.confirmBackfill(channel: BackfillChannel, from: LocalDate, untilExclusive: LocalDate, selection: String) = withContext(Dispatchers.IO) {
    updateCursor(channel, selection) { HealthSync.confirmBackfillPending(it, from, untilExclusive) }
}

/** Appel APRÈS confirmation du même run dans HealthDataStore. Zéro mesure n'est pas une preuve ; tâches complètes oui. */
internal suspend fun HealthDataStore.confirmBackfillRead(channel: BackfillChannel, read: HealthImportRun,
    from: LocalDate, untilExclusive: LocalDate, selection: String, zone: ZoneId, automaticSlice: Boolean): Boolean = withContext(Dispatchers.IO) {
    val committed = run(read.id) ?: return@withContext false
    val source = if (channel == BackfillChannel.SAMSUNG_DIRECT) HealthImportSource.SAMSUNG_DIRECT else HealthImportSource.HEALTH_CONNECT
    if (committed.status != HealthImportStatus.CONFIRMED || HealthImportIdentity.source(committed) != source || committed.partial ||
        committed.request != read.request || committed.tasks.isEmpty() || committed.tasks.any { it.cursor?.complete != true || it.failed }) return@withContext false
    val choice = (committed.request["hcChoice"] as? kotlinx.serialization.json.JsonObject) ?: committed.request
    fun text(key: String) = (choice[key] as? kotlinx.serialization.json.JsonPrimitive)?.content
    val families = ((choice[if (channel == BackfillChannel.HEALTH_CONNECT) "types" else "families"] as? kotlinx.serialization.json.JsonArray)
        ?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content } ?: return@withContext false).sorted()
    val expected = "${text("zone")}|${families.joinToString(",")}" + if (channel == BackfillChannel.SAMSUNG_DIRECT) "|${text("route") ?: "false"}" else ""
    if (expected != selection || text("zone") != zone.id || text("from") != from.toString() || text("until") != untilExclusive.toString()) return@withContext false
    val through = Instant.parse(committed.startedAt)
    val start = from.atStartOfDay(zone).toInstant()
    val end = minOf(untilExclusive.atStartOfDay(zone).toInstant(), through)
    if (start >= end) return@withContext false
    for (family in families) {
        val intervals = committed.tasks.filter { task -> task.parent == null &&
            if (channel == BackfillChannel.HEALTH_CONNECT) (task.spec["mode"] as? kotlinx.serialization.json.JsonPrimitive)?.content == "snapshot" && (task.spec["type"] as? kotlinx.serialization.json.JsonPrimitive)?.content == family
            else (task.spec["kind"] as? kotlinx.serialization.json.JsonPrimitive)?.content == family }.map { task ->
            fun bound(key: String): Instant {
                val value = (task.spec[key] as kotlinx.serialization.json.JsonPrimitive).content
                return if (channel == BackfillChannel.HEALTH_CONNECT) Instant.parse(value) else LocalDate.parse(value).atStartOfDay(zone).toInstant()
            }
            bound("from") to bound("until")
        }.sortedBy { it.first }
        var covered = start
        for ((a,b) in intervals) if (a <= covered && b > covered) covered = b
        if (covered < end) return@withContext false
    }
    var accepted = false
    updateCursor(channel, selection) {
        if (automaticSlice && (it.pendingFrom != from || it.pendingUntilExclusive != untilExclusive)) it
        else { accepted = true; BackfillLedger.confirmRead(it, from, untilExclusive, through, zone, manual = !automaticSlice) }
    }
    accepted
}
internal suspend fun HealthDataStore.failBackfill(channel: BackfillChannel, selection: String, from: LocalDate, until: LocalDate, code: String) = withContext(Dispatchers.IO) {
    updateCursor(channel, selection) { BackfillLedger.failed(it, from, until, code) }
}
internal suspend fun HealthDataStore.retryBackfill(channel: BackfillChannel, selection: String, from: LocalDate? = null, until: LocalDate? = null) = withContext(Dispatchers.IO) {
    updateCursor(channel, selection) { BackfillLedger.retry(it, from, until) }
}

internal fun backfillFailureCode(run: HealthImportRun): String = when {
    run.tasks.any { it.result == HealthTaskResult.MISSING_PERMISSION } -> "PERMISSION_REQUIRED"
    run.tasks.any { it.diagnostic?.fault?.reason in setOf(HealthFailureReason.SERIES_LIMIT, HealthFailureReason.RESPONSE_LIMIT) } -> "PROVIDER_LIMIT"
    run.tasks.any { it.result == HealthTaskResult.LOCAL_ERROR } -> "LOCAL_STORAGE_ERROR"
    else -> "TRANSIENT_SOURCE_ERROR"
}

internal fun backfillFailureCode(t: Throwable): String {
    val fault=(t as? HealthImportFailure)?.fault
    return when {
        t.message in setOf("HEALTH_PERMISSION_REQUIRED","HEALTH_PERMISSION_REVOKED","SAMSUNG_PERMISSION_REQUIRED","SAMSUNG_PERMISSION_REVOKED") || fault?.result == HealthTaskResult.MISSING_PERMISSION -> "PERMISSION_REQUIRED"
        t.message == "HEALTH_HISTORY_PERMISSION_REQUIRED" -> "HISTORY_PERMISSION"
        fault?.reason in setOf(HealthFailureReason.SERIES_LIMIT,HealthFailureReason.RESPONSE_LIMIT) -> "PROVIDER_LIMIT"
        fault?.result == HealthTaskResult.LOCAL_ERROR -> "LOCAL_STORAGE_ERROR"
        else -> "TRANSIENT_SOURCE_ERROR"
    }
}

/** Le consentement durable reste une condition relue, jamais un effet de la confirmation de couverture. */
internal suspend fun HealthDataStore.backfillConsentCurrent(channel: BackfillChannel, request: kotlinx.serialization.json.JsonObject): Boolean = withContext(Dispatchers.IO) {
    val key=if(channel==BackfillChannel.HEALTH_CONNECT) "hc_auto_choice" else "auto_choice"
    val raw=setting(key) ?: return@withContext false
    val choice=kotlinx.serialization.json.Json.parseToJsonElement(raw) as? kotlinx.serialization.json.JsonObject ?: return@withContext false
    val envelope=if(channel==BackfillChannel.HEALTH_CONNECT) kotlinx.serialization.json.JsonObject(mapOf("hcChoice" to choice)) else choice
    val target=(request["hcChoice"] as? kotlinx.serialization.json.JsonObject) ?: request
    val from=(target["from"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return@withContext false
    val selected=(choice["from"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return@withContext false
    HealthRecentRead.sameSelection(envelope,request) && LocalDate.parse(selected)<=LocalDate.parse(from)
}

/** Changer un horizon exige les faits affichés encore courants ; aucune période n'est marquée lue. */
internal suspend fun HealthDataStore.changeCatchUpHorizon(channel: BackfillChannel, expectedChoice: String,
    expectedCursor: String?, updatedChoice: String): Unit = withContext(Dispatchers.IO) {
    val choiceKey = when (channel) { BackfillChannel.SAMSUNG_DIRECT -> "auto_choice"; BackfillChannel.HEALTH_CONNECT -> "hc_auto_choice" }
    updateSetting(choiceKey) { current ->
        check(current == expectedChoice && setting(HealthSync.backfillSetting(channel)) == expectedCursor) {
            "Le rattrapage ou la sélection a changé. Aucune modification enregistrée."
        }
        updatedChoice
    }
    Unit
}

/** Le fuseau du choix confirmé affiché, jamais celui d'un formulaire encore en cours d'édition. */
internal fun confirmedCatchUpZone(raw: String?): ZoneId? {
    if (raw == null) return null
    return try {
        val zone = (Json.parseToJsonElement(raw) as? JsonObject)?.get("zone") as? JsonPrimitive ?: return null
        if (!zone.isString) return null
        ZoneId.of(zone.content)
    } catch (_: IllegalArgumentException) { null }
      catch (_: DateTimeException) { null }
}
