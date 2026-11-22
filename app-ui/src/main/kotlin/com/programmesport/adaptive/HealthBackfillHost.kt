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
    checkActive:()->Unit={},change: (BackfillCursor) -> BackfillCursor): BackfillCursor {
    val key = HealthSync.backfillSetting(channel)
    val scoped = ledgerKey(channel, selection)
    val encoded = updateSetting(scoped) {
        checkActive()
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
        checkActive()
        value
    }
    return HealthSync.decodeBackfill(encoded)
}
internal suspend fun HealthDataStore.prepareBackfill(channel: BackfillChannel, horizon: LocalDate, zone: ZoneId,
    anchor: Instant?, archiveLastDay: LocalDate?, historyAuthorized: Boolean, permissionFloor: LocalDate?, launch: Boolean,
    selection: String, phase: BackfillPhase = BackfillPhase.RECENT, now: Instant = Instant.now(),checkActive:()->Unit={}): HealthBackfillSlice = withContext(Dispatchers.IO) {
    lateinit var plan: BackfillPlan
    val persisted = updateCursor(channel, selection, active = true,checkActive=checkActive) { original ->
        if (channel == BackfillChannel.HEALTH_CONNECT) {
            // Reçu daté d'une vérification effective de l'hôte ; pas un consentement, pas un droit supposé actuel.
            val access=buildJsonObject {
                put("selection",selection);put("at",now.toString());put("authorized",historyAuthorized)
                permissionFloor?.let { put("floor",it.toString()) }
            }
            setting(ledgerKey(channel,selection)+"_access",access.toString())
        }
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
    from: LocalDate, untilExclusive: LocalDate, selection: String, zone: ZoneId, automaticSlice: Boolean,checkActive:()->Unit={}): Boolean = withContext(Dispatchers.IO) {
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
    updateCursor(channel, selection,checkActive=checkActive) {
        if (automaticSlice && (it.pendingFrom != from || it.pendingUntilExclusive != untilExclusive)) it
        else { accepted = true; BackfillLedger.confirmRead(it, from, untilExclusive, through, zone, manual = !automaticSlice) }
    }
    accepted
}
/** Resume an already-created, identity-checked slice without treating it as a new recent refresh. */
internal suspend fun HealthDataStore.resumeBackfillRead(channel: BackfillChannel, selection: String, from: LocalDate, until: LocalDate,checkActive:()->Unit={}) = withContext(Dispatchers.IO) {
    updateCursor(channel, selection,checkActive=checkActive) { HealthSync.markBackfillPending(it, from, until) }
}
internal suspend fun HealthDataStore.failBackfill(channel: BackfillChannel, selection: String, from: LocalDate, until: LocalDate, code: String,checkActive:()->Unit={}) = withContext(Dispatchers.IO) {
    updateCursor(channel, selection,checkActive=checkActive) { BackfillLedger.failed(it, from, until, code) }
}
internal suspend fun HealthDataStore.retryBackfill(channel: BackfillChannel, selection: String, from: LocalDate? = null, until: LocalDate? = null,checkActive:()->Unit={}) = withContext(Dispatchers.IO) {
    updateCursor(channel, selection,checkActive=checkActive) { BackfillLedger.retry(it, from, until) }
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

/** Plan local de la sélection affichée, jamais un appel fournisseur ni une autorisation nouvelle. */
internal data class HistoryBackfillFacts(val channel: BackfillChannel?, val plan: BackfillPlan?,
    val noteFr: String?, val selection: String? = null)

internal suspend fun HealthDataStore.historyBackfillFacts(scopes: Set<HealthImportReadingScope>,
    unknownOrigin: Boolean, from: LocalDate, through: LocalDate, zone: ZoneId, now: Instant): HistoryBackfillFacts = withContext(Dispatchers.IO) {
    val sources=scopes.map { it.source }.toSet()
    val channel=when(sources.singleOrNull()) {
        HealthImportSource.SAMSUNG_DIRECT -> BackfillChannel.SAMSUNG_DIRECT
        HealthImportSource.HEALTH_CONNECT -> BackfillChannel.HEALTH_CONNECT
        else -> null
    }
    if (channel == null) return@withContext HistoryBackfillFacts(null,null,
        if (scopes.isEmpty() || unknownOrigin || sources.size > 1) "L’origine de lecture de cette série n’est pas entièrement attestée. Aucune période n’est déclarée relue." else null)
    fun unavailable(message: String)=HistoryBackfillFacts(channel,null,message)
    if (unknownOrigin || scopes.any { it.families.isEmpty() }) return@withContext unavailable(
        "La sélection à l’origine de certaines mesures est inconnue. Le rattrapage de cette série doit être vérifié dans les sources.")
    val key=if(channel==BackfillChannel.HEALTH_CONNECT) "hc_auto_choice" else "auto_choice"
    val raw=setting(key) ?: return@withContext unavailable("Aucun rattrapage confirmé pour cette source de mesures. Choisis les familles et la période dans les sources.")
    val choice=try { Json.parseToJsonElement(raw) as? JsonObject } catch (_: IllegalArgumentException) { null }
        ?: return@withContext unavailable("La sélection de rattrapage enregistrée n’est pas lisible. Vérifie-la dans les sources ; aucune période n’est inventée.")
    fun text(name:String)=(choice[name] as? JsonPrimitive)?.takeIf { it.isString }?.content
    val array=choice[if(channel==BackfillChannel.HEALTH_CONNECT) "types" else "families"] as? JsonArray
        ?: return@withContext unavailable("Les familles de la sélection ne sont pas vérifiables.")
    if(array.any { it !is JsonPrimitive || !it.isString || it.content.isBlank() || it.content.length > 160 })
        return@withContext unavailable("Les familles de la sélection ne sont pas vérifiables.")
    val selected=array.map { (it as JsonPrimitive).content }.toSet()
    if(selected.size != array.size)return@withContext unavailable("La sélection contient des familles répétées ; vérifie-la dans les sources.")
    val required=scopes.flatMap { it.families }.toSet()
    if (selected.isEmpty() || !selected.containsAll(required)) return@withContext unavailable(
        "La sélection actuelle ne relit pas toutes les familles de cette série. Les périodes d’une autre sélection ne valent pas couverture.")
    val savedZone=try { text("zone")?.let(ZoneId::of) } catch (_: DateTimeException) { null }
    if (savedZone == null || savedZone != zone) return@withContext unavailable(
        "Le fuseau de lecture de cette sélection diffère de celui de l’historique. Vérifie le rattrapage dans les sources.")
    val horizon=try { text("from")?.let(LocalDate::parse) } catch (_: DateTimeException) { null }
        ?: return@withContext unavailable("La date de départ du rattrapage n’est pas attestée pour cette sélection.")
    val end=try { text("until")?.let(LocalDate::parse) } catch (_: DateTimeException) { null }
    if(end==null || end<=horizon || (choice["route"] != null && (choice["route"] as? JsonPrimitive)?.booleanOrNull == null))
        return@withContext unavailable("La période ou les conditions de la sélection ne sont pas vérifiables.")
    val selection=savedZone.id + "|" + selected.sorted().joinToString(",") +
        if(channel==BackfillChannel.SAMSUNG_DIRECT) "|" + ((choice["route"] as? JsonPrimitive)?.booleanOrNull ?: false) else ""
    val base=HealthSync.backfillSetting(channel);val scoped=ledgerKey(channel,selection)
    val values=settingsSnapshot(setOf(key,base,base+"_selection",scoped,scoped+"_selection",scoped+"_access"))
    if(values[key]!=raw)return@withContext unavailable("La sélection a changé pendant la lecture. Réessaye ; aucune couverture n’est déduite de l’ancien choix.")
    val encoded=values[scoped].takeIf { values[scoped+"_selection"]==selection }
        ?: values[base].takeIf { values[base+"_selection"]==selection }
    if(encoded == null)return@withContext unavailable("Cette sélection n’a pas encore de période de lecture attestée. Ouvre les sources pour préparer son rattrapage.")
    val cursor=HealthSync.decodeBackfill(encoded)
    val normalized=HealthSync.encodeBackfill(cursor)
    val legacy=listOf("1",cursor.horizon?.toString().orEmpty(),if(cursor.historyAuthorized) "1" else "0",
        cursor.confirmedFrom?.toString().orEmpty(),cursor.confirmedUntilExclusive?.toString().orEmpty(),
        cursor.pendingFrom?.toString().orEmpty(),cursor.pendingUntilExclusive?.toString().orEmpty(),cursor.refusal.orEmpty()).joinToString("|")
    if(encoded != normalized && encoded != normalized.substringBeforeLast('|') && encoded != legacy)
        return@withContext unavailable("Le reçu de lecture n’est pas vérifiable. Aucune période n’est déclarée couverte ; ouvre les sources.")
    var floor:LocalDate?=null
    var permissionNote:String?=null
    if(channel==BackfillChannel.HEALTH_CONNECT) {
        val access=try { values[scoped+"_access"]?.let { Json.parseToJsonElement(it) as? JsonObject } } catch (_: IllegalArgumentException) { null }
        fun instant(value:String?)=try { value?.let(Instant::parse) } catch (_: DateTimeException) { null }
        fun day(value:String?)=try { value?.let(LocalDate::parse) } catch (_: DateTimeException) { null }
        val checked=instant((access?.get("at") as? JsonPrimitive)?.content)
        val granted=(access?.get("authorized") as? JsonPrimitive)?.booleanOrNull
        val observedSelection=(access?.get("selection") as? JsonPrimitive)?.content
        if(checked == null || checked > now || observedSelection != selection || granted == null)
            return@withContext unavailable("L’autorisation d’historique n’est pas vérifiable dans cette archive locale. Ouvre les sources pour la vérifier, sans lecture automatique.")
        floor=if(granted) null else day((access?.get("floor") as? JsonPrimitive)?.content)
        if(granted != cursor.historyAuthorized)return@withContext unavailable("Les preuves de permission et de lecture ne correspondent plus. Vérifie les sources.")
        if(floor?.isAfter(checked.atZone(savedZone).toLocalDate())==true)return@withContext unavailable("La limite de lecture n’est pas cohérente avec sa date de vérification.")
        if(!granted && floor==null)return@withContext unavailable("La limite de lecture n’a pas été conservée. Aucune date de permission n’est devinée.")
        permissionNote="État des autorisations observé le " + checked.atZone(savedZone).toLocalDate() + " à " +
            checked.atZone(savedZone).toLocalTime().withSecond(0).withNano(0) + ". Les sources revérifient les droits avant toute lecture."
    }
    // Une plage choisie mais non relue n'est ni une absence de mesures ni une autorisation de lire.
    val today=now.atZone(savedZone).toLocalDate()
    val plan=HealthSync.planBackfill(today,null,null,savedZone,cursor,horizon,cursor.historyAuthorized,floor,BackfillPhase.HISTORY)
    val note=listOfNotNull(permissionNote,plan.refusalFr,
        "La couverture concerne la sélection de familles confirmée ; elle n’atteste pas l’exhaustivité du fournisseur.").joinToString(" ")
    HistoryBackfillFacts(channel,plan,note,selection)
}
