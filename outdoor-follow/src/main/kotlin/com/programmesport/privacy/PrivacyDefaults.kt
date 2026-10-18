package com.programmesport.privacy

import com.programmesport.nav.CourseCues
import com.programmesport.nav.LiveGuidance
import com.programmesport.outing.RoadbookFollow
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Réglages vie privée côté moteur. v2 (contrat §15) = DÉCISION PRODUIT DU PROPRIÉTAIRE (11/10/2026 22:21), sous réserve de conformité
 * technique et d'intégration Work : activités enregistrées volontairement et GPX importés conservés en local jusqu'à suppression par la
 * personne ; aucune localisation permanente ni passive ; arrière-plan seulement pendant une activité ou un guidage lancé volontairement ;
 * aucun historique hors activités enregistrées ; instantanés de reprise purgés après 7 jours sans jamais toucher une activité.
 */
object PrivacyDefaults {
    /** Version des défauts : 1 = proposition Grok (v6) ; 2 = décision du propriétaire (v8). */
    const val VERSION = 2
    val RESUME_TTL: Duration = Duration.ofDays(7)
}

/** (1) Heures GPS : conservées pour un GPX importé ET pour une activité enregistrée volontairement (décision propriétaire, v8). */
enum class TrackOrigin { IMPORTED_GPX, RECORDED }

class ReceivedTimesStore(private val root: File) {
    sealed interface Put { object Stored : Put; data class Refused(val reasonFr: String) : Put }

    private fun file(routeId: String): File {
        val h = MessageDigest.getInstance("SHA-256").digest(routeId.toByteArray()).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
        return File(File(root, "times"), "$h.json")
    }

    @Synchronized fun put(routeId: String, origin: TrackOrigin, times: List<Instant?>): Put {
        val f = file(routeId); f.parentFile.mkdirs()
        if (Files.isSymbolicLink(f.parentFile.toPath())) return Put.Refused("Dossier non sûr.")
        val json = buildJsonObject { put("v", 1); put("times", buildJsonArray { times.forEach { add(JsonPrimitive(it?.toEpochMilli())) } }) }
        com.programmesport.place.SafeFiles.writeAtomically(f, File(f.parentFile, f.name + ".tmp")) { it.write(json.toString().toByteArray()) }; return Put.Stored
    }
    @Synchronized fun get(routeId: String): List<Instant?>? = file(routeId).takeIf { it.isFile && !Files.isSymbolicLink(it.toPath()) }?.let { f ->
        runCatching { Json.parseToJsonElement(f.readText()).jsonObject["times"]!!.jsonArray.map { (it as? JsonPrimitive)?.content?.toLongOrNull()?.let(Instant::ofEpochMilli) } }.getOrNull() }
    /** À appeler quand l'itinéraire est supprimé : les heures partent avec lui. */
    @Synchronized fun deleteWithRoute(routeId: String): Boolean = Files.deleteIfExists(file(routeId).toPath())
    /** Retour arrière complet de l'option B (passage à A) : tout effacer. */
    @Synchronized fun deleteAll() { File(root, "times").listFiles()?.filter { it.name.endsWith(".json") || it.name.endsWith(".tmp") }?.forEach { Files.deleteIfExists(it.toPath()) } }
}

/**
 * (2) Localisation : jamais permanente ni passive. Seulement pendant une activité ou un guidage LANCÉ VOLONTAIREMENT ; dans ce cas elle
 * continue en arrière-plan et écran éteint via un service de premier plan de type `location` (Android), et s'arrête à la fin de la session.
 */
object LocationPolicy {
    enum class Permission { DENIED, APPROXIMATE, PRECISE }
    /** Session lancée volontairement par la personne. */
    enum class Session { NONE, RECORDING, GUIDANCE, RECORDING_AND_GUIDANCE }
    /**
     * @property foregroundServiceLocation vrai quand l'app doit tenir un service de premier plan `foregroundServiceType="location"`
     * (notification visible) pour continuer hors écran ; jamais sans session.
     */
    data class Decision(val requestUpdates: Boolean, val precise: Boolean, val background: Boolean, val reasonFr: String, val foregroundServiceLocation: Boolean = false)

    fun decide(session: Session, appInForeground: Boolean, permission: Permission): Decision = when {
        permission == Permission.DENIED -> Decision(false, false, false, "Localisation refusée : carte, itinéraires, import et activités enregistrées restent utilisables ; pas de position.")
        session == Session.NONE -> Decision(false, false, false, "Aucune activité ni guidage lancé : aucune position demandée (jamais de localisation passive).")
        else -> {
            val bg = !appInForeground
            Decision(true, permission == Permission.PRECISE, bg,
                (if (permission == Permission.APPROXIMATE) "Position approximative : progression indicative. " else "") +
                    "Session lancée volontairement : position suivie, y compris écran éteint, jusqu'à la fin de la session.", foregroundServiceLocation = true)
        }
    }

    /** Compatibilité v6/v7 : `guidanceSessionActive` = guidage lancé. */
    @Deprecated("v8 : utiliser decide(Session, …)")
    fun decide(guidanceSessionActive: Boolean, appInForeground: Boolean, permission: Permission): Decision =
        decide(if (guidanceSessionActive) Session.GUIDANCE else Session.NONE, appInForeground, permission)
}

/**
 * (3) Instantané de reprise (sans coordonnées) : purgé à l'arrivée ou après 7 jours. Ne touche QUE `resume.json` / `resume.json.tmp` :
 * jamais une activité enregistrée ([ActivityStore]) ni un GPX importé.
 */
class ResumeSnapshotStore(private val root: File, private val clock: () -> Instant = Instant::now, private val ttl: Duration = PrivacyDefaults.RESUME_TTL) {
    private val f get() = File(root, "resume.json")

    @Synchronized fun save(s: LiveGuidance.Snapshot, cues: CourseCues.Snapshot? = null, roadbook: RoadbookFollow.Snapshot? = null) {
        if (s.state == LiveGuidance.State.FINISHED) { clear(); return }
        root.mkdirs()
        val json = buildJsonObject {
            put("v", 1); put("savedAt", clock().toEpochMilli()); put("routeKey", s.routeKey); s.alongM?.let { put("alongM", it) }
            put("state", s.state.name); put("movingMs", s.movingMs); put("movingM", s.movingM); s.lastTimeMs?.let { put("lastTimeMs", it) }
            put("recoveredUnmeasuredM", s.recoveredUnmeasuredM); put("gapCount", s.gapCount)
            put("reached", buildJsonArray { s.reachedWaypoints.sorted().forEach { add(JsonPrimitive(it)) } })
            if (cues != null) put("cues", buildJsonObject {
                put("started", cues.started); put("stopped", cues.stopped); cues.alongM?.let { put("alongM", it) }
                put("said", buildJsonArray { cues.said.sorted().forEach { add(JsonPrimitive(it)) } })
            })
            if (roadbook != null) put("roadbook", buildJsonObject {
                put("confirmedM", roadbook.confirmedM)
                put("reached", buildJsonObject { roadbook.reached.keys.sorted().forEach { id -> put(id, roadbook.reached.getValue(id)) } })
                put("reachedAlong", buildJsonObject { roadbook.reachedAlong.keys.sorted().forEach { id -> put(id, roadbook.reachedAlong.getValue(id)) } })
                put("skipped", buildJsonArray { roadbook.skipped.sorted().forEach { add(JsonPrimitive(it)) } })
            })
        }
        com.programmesport.place.SafeFiles.writeAtomically(f, File(root, "resume.json.tmp")) { it.write(json.toString().toByteArray()) }
    }

    /** Instantané encore valide, sinon null (expiré, illisible : supprimé). */
    @Synchronized fun load(): LiveGuidance.Snapshot? {
        if (Files.isSymbolicLink(f.toPath())) { clear(); return null }
        if (!f.isFile) return null
        val o = runCatching { Json.parseToJsonElement(f.readText()).jsonObject }.getOrNull() ?: run { clear(); return null }
        return runCatching {
            val saved = Instant.ofEpochMilli(o["savedAt"]!!.jsonPrimitive.content.toLong())
            if (Duration.between(saved, clock()) > ttl || saved.isAfter(clock().plusSeconds(300))) { clear(); return null }
            LiveGuidance.Snapshot(o["routeKey"]!!.jsonPrimitive.content, o["alongM"]?.jsonPrimitive?.content?.toDouble(), LiveGuidance.State.valueOf(o["state"]!!.jsonPrimitive.content),
                o["movingMs"]!!.jsonPrimitive.content.toLong(), o["movingM"]!!.jsonPrimitive.content.toDouble(), o["lastTimeMs"]?.jsonPrimitive?.content?.toLong(),
                o["reached"]!!.jsonArray.map { it.jsonPrimitive.content }.toSet(),
                o["recoveredUnmeasuredM"]?.jsonPrimitive?.content?.toDouble() ?: 0.0,
                o["gapCount"]?.jsonPrimitive?.content?.toInt() ?: 0)
        }.getOrElse { clear(); null }
    }

    /**
     * Annonces déjà dites, dans le même fichier que l'instantané de guidage.
     * Absent sur un ancien `resume.json`. Expiré en même temps que lui. Aucune coordonnée.
     */
    @Synchronized fun loadCues(): CourseCues.Snapshot? {
        if (load() == null) return null
        val o = runCatching { Json.parseToJsonElement(f.readText()).jsonObject }.getOrNull() ?: return null
        val c = o["cues"]?.jsonObject ?: return null
        return runCatching {
            CourseCues.Snapshot(
                c["started"]?.jsonPrimitive?.content?.toBoolean() ?: false,
                c["stopped"]?.jsonPrimitive?.content?.toBoolean() ?: false,
                c["said"]?.jsonArray?.map { it.jsonPrimitive.content }?.toSet() ?: emptySet(),
                c["alongM"]?.jsonPrimitive?.content?.toDouble(),
            )
        }.getOrNull()
    }

    /**
     * Progression confirmée du roadbook, dans le même fichier.
     * Identifiants, distances sur le tracé et heures. Pas de latitude.
     * Absent sur un ancien `resume.json` : aucun franchissement n'est inventé.
     */
    @Synchronized fun loadRoadbook(): RoadbookFollow.Snapshot? {
        if (load() == null) return null
        val o = runCatching { Json.parseToJsonElement(f.readText()).jsonObject }.getOrNull() ?: return null
        val c = o["roadbook"]?.jsonObject ?: return null
        return runCatching {
            val reached = c["reached"]?.jsonObject?.entries?.associate { (k, v) -> k to v.jsonPrimitive.content.toLong() } ?: emptyMap()
            val along = c["reachedAlong"]?.jsonObject?.entries?.associate { (k, v) -> k to v.jsonPrimitive.content.toDouble() } ?: emptyMap()
            val skipped = c["skipped"]?.jsonArray?.map { it.jsonPrimitive.content }?.toSet() ?: emptySet()
            RoadbookFollow.Snapshot(
                c["confirmedM"]?.jsonPrimitive?.content?.toDouble() ?: 0.0,
                reached, along, skipped,
            )
        }.getOrNull()
    }

    /** Fin de sortie (arrivée, abandon) : rien ne reste. */
    @Synchronized fun clear() { Files.deleteIfExists(f.toPath()); Files.deleteIfExists(File(root, "resume.json.tmp").toPath()) }
}

/**
 * Activités enregistrées volontairement (décision propriétaire v8) : coordonnées, heures, distances, allures, pauses et analyse,
 * en LOCAL, conservées jusqu'à suppression par la personne (aucune expiration). Fichiers nommés par empreinte de l'identifiant,
 * écritures atomiques sans suivi de lien, verrou de dossier partagé avec les autres magasins.
 */
class ActivityStore(private val root: File) {
    data class Sample(val lat: Double, val lon: Double, val time: Instant?, val elevationM: Double? = null) {
        override fun toString() = "Sample(time=$time, position=<masquée>)"
    }
    data class Pause(val from: Instant, val to: Instant)
    data class Activity(
        val id: String, val origin: TrackOrigin, val startedAt: Instant, val samples: List<Sample>, val pauses: List<Pause> = emptyList(),
        /** Résumé/analyse calculés (distance, allure, D+…), clés libres numériques. */
        val analysis: Map<String, Double> = emptyMap(), val label: String? = null,
    ) { override fun toString() = "Activity(id=$id, origin=$origin, samples=${samples.size})" }

    private val dir get() = File(root, "activities")
    private val lock = com.programmesport.place.StoreLock.of(root)
    private fun file(id: String): File {
        val h = MessageDigest.getInstance("SHA-256").digest(id.toByteArray()).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
        return File(dir, "$h.json")
    }

    fun save(a: Activity) = lock.with {
        dir.mkdirs(); require(!Files.isSymbolicLink(dir.toPath())) { "Dossier des activités non sûr" }
        val json = buildJsonObject {
            put("v", 1); put("id", a.id); put("origin", a.origin.name); put("startedAt", a.startedAt.toEpochMilli()); a.label?.let { put("label", it) }
            put("samples", buildJsonArray { a.samples.forEach { p -> add(buildJsonArray { add(JsonPrimitive(p.lat)); add(JsonPrimitive(p.lon)); add(JsonPrimitive(p.time?.toEpochMilli())); add(JsonPrimitive(p.elevationM)) }) } })
            put("pauses", buildJsonArray { a.pauses.forEach { add(buildJsonArray { add(JsonPrimitive(it.from.toEpochMilli())); add(JsonPrimitive(it.to.toEpochMilli())) }) } })
            put("analysis", buildJsonObject { a.analysis.toSortedMap().forEach { (k, v) -> put(k, v) } })
        }
        val f = file(a.id); com.programmesport.place.SafeFiles.writeAtomically(f, File(dir, f.name + ".tmp")) { it.write(json.toString().toByteArray()) }
    }

    fun load(id: String): Activity? = lock.with { read(file(id)) }

    /** Activités lisibles ; un fichier illisible n'est JAMAIS supprimé automatiquement (il est compté dans `unreadable`). */
    data class Listing(val activities: List<Activity>, val unreadable: Int)
    fun list(): Listing = lock.with {
        val fs = dir.listFiles()?.filter { it.name.endsWith(".json") && !Files.isSymbolicLink(it.toPath()) }.orEmpty()
        val ok = fs.mapNotNull { read(it) }; Listing(ok.sortedBy { it.startedAt }, fs.size - ok.size)
    }

    /** Suppression par la personne (activité + heures associées si `times` fourni). */
    fun delete(id: String, times: ReceivedTimesStore? = null): Boolean = lock.with { times?.deleteWithRoute(id); Files.deleteIfExists(file(id).toPath()) }

    private fun read(f: File): Activity? {
        if (!f.isFile || Files.isSymbolicLink(f.toPath())) return null
        return runCatching {
            val o = Json.parseToJsonElement(f.readText()).jsonObject
            fun l(e: kotlinx.serialization.json.JsonElement) = (e as? JsonPrimitive)?.content?.takeIf { it != "null" }
            Activity(o["id"]!!.jsonPrimitive.content, TrackOrigin.valueOf(o["origin"]!!.jsonPrimitive.content), Instant.ofEpochMilli(o["startedAt"]!!.jsonPrimitive.content.toLong()),
                o["samples"]!!.jsonArray.map { val a = it.jsonArray; Sample(a[0].jsonPrimitive.content.toDouble(), a[1].jsonPrimitive.content.toDouble(), l(a[2])?.toLong()?.let(Instant::ofEpochMilli), l(a[3])?.toDouble()) },
                o["pauses"]!!.jsonArray.map { Pause(Instant.ofEpochMilli(it.jsonArray[0].jsonPrimitive.content.toLong()), Instant.ofEpochMilli(it.jsonArray[1].jsonPrimitive.content.toLong())) },
                o["analysis"]!!.jsonObject.mapValues { it.value.jsonPrimitive.content.toDouble() }, o["label"]?.jsonPrimitive?.content)
        }.getOrNull()
    }
}
