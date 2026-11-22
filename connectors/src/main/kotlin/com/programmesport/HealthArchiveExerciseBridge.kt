package com.programmesport

import androidx.health.connect.client.records.ExerciseSessionRecord
import com.programmesport.healtharchive.RawHealthRecord
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Une seule table des sports pour la synchronisation automatique et l'archive : la même séance donne la même activité. */
object HealthExerciseSports {
    fun of(type: Int): String = when (type) {
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "run"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING, ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "bike"
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING, ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "walk"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL, ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "swim"
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING,
        ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS -> "strength"
        ExerciseSessionRecord.EXERCISE_TYPE_ROCK_CLIMBING -> "climb"
        ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING -> "mobility"
        else -> "other"
    }

    /** Une distance de source : un DistanceRecord avec son intervalle, son application d'origine et sa valeur en mètres. */
    data class DistancePart(val start: Instant, val end: Instant, val origin: String, val metres: Double)

    /**
     * Distance d'une séance telle que la source l'a mesurée, IDENTIQUE pour la synchronisation automatique et l'archive :
     * somme des DistanceRecord de la même application, entièrement contenus dans [début, fin]. Aucun : absente.
     */
    fun sessionDistance(start: Instant, end: Instant, origin: String?, parts: List<DistancePart>, trace: ((String) -> Unit)? = null): Double? {
        if (origin.isNullOrBlank() || !end.isAfter(start)) return null
        // Passe de clôture du S21+ : les saisies manuelles Samsung ont une distance dont les bornes ne coïncident pas
        // exactement avec la séance. Admis : bornes à 1 min près, ou au moins 90 % de l'enregistrement dans la séance.
        val tolerance = java.time.Duration.ofMinutes(1)
        val rejected = mutableMapOf<String, Int>()
        val kept = parts.filter { p ->
            val reason = when {
                p.origin != origin -> "autre application"
                !p.metres.isFinite() || p.metres < 0 -> "valeur invalide"
                !p.end.isAfter(p.start) -> if (!p.start.isBefore(start.minus(tolerance)) && !p.start.isAfter(end.plus(tolerance))) null else "hors séance"
                else -> {
                    val inside = java.time.Duration.between(maxOf(p.start, start), minOf(p.end, end)).toMillis().coerceAtLeast(0)
                    val total = java.time.Duration.between(p.start, p.end).toMillis()
                    val nearBounds = !p.start.isBefore(start.minus(tolerance)) && !p.end.isAfter(end.plus(tolerance))
                    if (nearBounds || inside >= total * 0.9) null else "hors séance"
                }
            }
            if (reason != null) rejected[reason] = (rejected[reason] ?: 0) + 1
            reason == null
        }
        trace?.invoke("distance parts=${parts.size} kept=${kept.size} rejected=$rejected")
        return kept.takeIf { it.isNotEmpty() }?.sumOf { it.metres }?.takeIf { it > 0 }
    }

    /** La même activité, avec la distance de la source et une note qui dit d'où elle vient. */
    fun withDistance(record: IncomingHealthRecord, metres: Double?): IncomingHealthRecord {
        if (metres == null) return record
        val activity = Codec.json.decodeFromString(Activity.serializer(), record.payload)
        val notes = activity.notes?.replace("effort et distance non fournis",
            "distance : somme des enregistrements Distance de la même application pendant la séance ; effort non fourni")
        return record.copy(payload = Codec.json.encodeToString(Activity.serializer(), activity.copy(distanceM = metres, notes = notes)))
    }

    fun notes(title: String?, sport: String, type: Int, offsetMissing: Boolean, zone: String): String = listOfNotNull(
        title?.take(160),
        "Durée écoulée entre début et fin, pauses comprises ; effort et distance non fournis.",
        if (sport == "other") "Type Health Connect $type : activité conservée sans transfert sportif supposé." else null,
        if (offsetMissing) "Décalage horaire source absent ; affichage dans $zone." else null,
    ).joinToString(" ")
}

/**
 * Pont archive Santé → journal sportif (accord du propriétaire du 21/11/2026). Les séances Health Connect déjà rangées
 * dans l'archive par l'import manuel rejoignent l'APERÇU existant de la synchronisation : rien n'entre au journal sans la
 * confirmation habituelle. Même identifiant source (« record/<id Health Connect> ») et même activité que la synchronisation
 * automatique : une séance déjà au journal, déjà en attente ou déjà retirée n'est jamais reproposée. Une séance refusée ne
 * revient pas non plus : chaque proposition est retenue ([offered], identifiants seulement). Une séance déjà au journal sans
 * distance reçoit, une fois, la proposition de sa distance de source en mise à jour. Aucun champ calculé.
 */
class HealthArchiveExerciseBridge(
    private val store: HealthSyncStore,
    private val journal: suspend () -> HealthJournalSnapshot,
    private val sessions: suspend (from: Instant, until: Instant) -> List<RawHealthRecord>,
    /** Les DistanceRecord de l'archive sur l'intervalle d'une séance (lecture bornée à cette séance). */
    private val distances: suspend (from: Instant, until: Instant) -> List<RawHealthRecord> = { _, _ -> emptyList() },
    /** Clés déjà proposées (« record/<id> » pour un ajout, « record/<id>#distance » pour une mise à jour), sans valeur. */
    private val offered: () -> Set<String>,
    private val remember: (Set<String>) -> Unit,
    /** Journal de diagnostic (comptes seulement), branché en debug. */
    private val trace: ((String) -> Unit)? = null,
) {
    /**
     * Distance de la séance telle que la source l'a mesurée : somme des DistanceRecord de la MÊME application, entièrement
     * contenus dans [début, fin]. Samsung Health range la distance d'une séance ainsi. Sans tel enregistrement : absente.
     */
    fun distanceM(session: RawHealthRecord, others: List<RawHealthRecord>): Double? {
        val start = runCatching { Instant.parse(session.time.start) }.getOrNull() ?: return null
        val end = session.time.end?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return null
        val parts = others.filter { it.key.provider == "health_connect" && it.key.type == "DistanceRecord" }.mapNotNull { d ->
            val from = runCatching { Instant.parse(d.time.start) }.getOrNull() ?: return@mapNotNull null
            val until = d.time.end?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return@mapNotNull null
            val q = d.fields["distance"] as? JsonObject ?: return@mapNotNull null
            val metres = q["value"]?.jsonPrimitive?.doubleOrNull?.takeIf { q["unit"]?.jsonPrimitive?.contentOrNull == "m" } ?: return@mapNotNull null
            HealthExerciseSports.DistancePart(from, until, d.provenance.application ?: return@mapNotNull null, metres)
        }
        return HealthExerciseSports.sessionDistance(start, end, session.provenance.application, parts, trace)
    }

    fun record(raw: RawHealthRecord, zone: String, distanceM: Double? = null): IncomingHealthRecord? {
        if (raw.key.provider != "health_connect" || raw.key.type != "ExerciseSessionRecord" || raw.key.externalId.isBlank()) return null
        val start = runCatching { Instant.parse(raw.time.start) }.getOrNull() ?: return null
        val end = raw.time.end?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return null
        val seconds = Duration.between(start, end).seconds
        if (seconds <= 0) return null
        val type = raw.fields["exerciseType"]?.jsonPrimitive?.intOrNull ?: return null
        val sport = HealthExerciseSports.of(type)
        val offset = raw.time.startOffsetSeconds?.let { ZoneOffset.ofTotalSeconds(it).id }
        val updated = (raw.provenance.modifiedAt ?: raw.importedAt).let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: start.toEpochMilli()
        val notes = HealthExerciseSports.notes(raw.fields["title"]?.jsonPrimitive?.contentOrNull, sport, type, offset == null, zone)
        val base = HealthImport.activity("record/${raw.key.externalId}", sport, start.toEpochMilli(), offset ?: zone, seconds,
            raw.provenance.application?.ifBlank { null } ?: "origine non renseignée", updated, notes)
        return HealthExerciseSports.withDistance(base, distanceM)
    }

    /** Ajoute à l'aperçu les séances de l'archive inconnues du journal ; rend leur nombre. */
    suspend fun offer(now: Long, zone: String): Int {
        // Passe 9 : un repère de date d'import manquait les séances publiées après coup par un import long. On retient
        // désormais ce qui a été PROPOSÉ (identifiants seulement) : rien n'est proposé deux fois, rien n'est manqué.
        val already = offered()
        val raw = sessions(Instant.ofEpochMilli(now - 365L * 86_400_000), Instant.ofEpochMilli(now))
        val snapshot = journal()
        val checkpoint = store.load()
        val pending = checkpoint.state.records.map { it.sourceId }.toSet() + checkpoint.state.deletions.map { it.sourceId }
        val known = snapshot.knownSourceIds + snapshot.historicalLinks.keys +
            snapshot.heads.filter { it.source in setOf(HealthImport.SOURCE, HealthSourcePriority.SEPARATE) }.mapNotNull { it.sourceId } + pending
        // Une séance déjà au journal, encore active et SANS distance : sa distance de source, si l'archive l'a, est
        // proposée en mise à jour (à confirmer, jamais silencieuse).
        val withoutDistance = snapshot.heads.filter { !it.deleted && it.kind == "activity" && it.sourceId != null &&
            it.source in setOf(HealthImport.SOURCE, HealthSourcePriority.SEPARATE) }.filter { head ->
            runCatching { Codec.json.decodeFromString(Activity.serializer(), head.payload).distanceM == null }.getOrDefault(false)
        }.mapNotNull { it.sourceId }.toSet()
        var unmapped = 0; var invalid = 0; var waiting = 0
        val candidates = raw.filter { it.key.type == "ExerciseSessionRecord" }.mapNotNull { session ->
            val start = runCatching { Instant.parse(session.time.start) }.getOrNull()
            val end = session.time.end?.let { runCatching { Instant.parse(it) }.getOrNull() }
            val metres = if (start != null && end != null && end > start) distanceM(session, distances(start, end)) else null
            record(session, zone, metres).also { if (it == null) unmapped++ }
        }.filter {
            val ok = it.at < now && HealthImport.validate(it)
            if (!ok) invalid++ else if (it.sourceId in pending) waiting++
            ok && it.sourceId !in pending
        }.distinctBy { it.sourceId }
        val additions = candidates.filter { it.sourceId !in known && it.sourceId !in already }
        trace?.invoke("archive sessions=${raw.count { it.key.type == "ExerciseSessionRecord" }} candidates=${candidates.size} " +
            "known=${candidates.count { it.sourceId in known }} alreadyOffered=${candidates.count { it.sourceId in already }} " +
            "withoutDistance=${withoutDistance.size} additions=${additions.size} unmapped=$unmapped invalid=$invalid waitingInPreview=$waiting " +
            "pendingRecords=${checkpoint.state.records.size} selected=${checkpoint.state.selected.size}")
        val updates = candidates.filter { it.sourceId in withoutDistance && "${it.sourceId}#distance" !in already &&
            runCatching { Codec.json.decodeFromString(Activity.serializer(), it.payload).distanceM != null }.getOrDefault(false) }
        val fresh = additions + updates
        if (fresh.isNotEmpty()) {
            require(checkpoint.state.records.size + checkpoint.state.deletions.size + fresh.size <= 5000) {
                "Trop de changements en attente. Vérifiez l’aperçu enregistré avant de poursuivre."
            }
            store.save(checkpoint.revision, checkpoint.state.copy(records = checkpoint.state.records + fresh,
                selected = checkpoint.state.selected + HealthCategory.EXERCISE))
            remember(already + additions.map { it.sourceId } + updates.map { "${it.sourceId}#distance" })
        }
        return fresh.size
    }

}
