package com.programmesport

import androidx.health.connect.client.records.ExerciseSessionRecord
import com.programmesport.healtharchive.RawHealthRecord
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.serialization.json.contentOrNull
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
 * revient pas non plus : seules les séances ENTRÉES dans l'archive après le dernier passage ([watermark], date d'import) sont
 * proposées, quelle que soit leur date de pratique (un historique importé plus tard est donc bien proposé). Aucun champ calculé.
 */
class HealthArchiveExerciseBridge(
    private val store: HealthSyncStore,
    private val journal: suspend () -> HealthJournalSnapshot,
    private val sessions: suspend (from: Instant, until: Instant) -> List<RawHealthRecord>,
    private val watermark: () -> Long?,
    private val setWatermark: (Long) -> Unit,
) {
    fun record(raw: RawHealthRecord, zone: String): IncomingHealthRecord? {
        if (raw.key.provider != "health_connect" || raw.key.type != "ExerciseSessionRecord" || raw.key.externalId.isBlank()) return null
        val start = runCatching { Instant.parse(raw.time.start) }.getOrNull() ?: return null
        val end = raw.time.end?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return null
        val seconds = Duration.between(start, end).seconds
        if (seconds <= 0) return null
        val type = raw.fields["exerciseType"]?.jsonPrimitive?.intOrNull ?: return null
        val sport = HealthExerciseSports.of(type)
        val offset = raw.time.startOffsetSeconds?.let { ZoneOffset.ofTotalSeconds(it).id }
        val updated = (raw.provenance.modifiedAt ?: raw.importedAt).let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: start.toEpochMilli()
        return HealthImport.activity("record/${raw.key.externalId}", sport, start.toEpochMilli(), offset ?: zone, seconds,
            raw.provenance.application?.ifBlank { null } ?: "origine non renseignée", updated,
            HealthExerciseSports.notes(raw.fields["title"]?.jsonPrimitive?.contentOrNull, sport, type, offset == null, zone))
    }

    /** Ajoute à l'aperçu les séances de l'archive inconnues du journal ; rend leur nombre. */
    suspend fun offer(now: Long, zone: String): Int {
        val since = watermark()
        if (since != null && since >= now) return 0
        val raw = sessions(Instant.ofEpochMilli(now - 365L * 86_400_000), Instant.ofEpochMilli(now)).filter { r ->
            val imported = runCatching { Instant.parse(r.importedAt).toEpochMilli() }.getOrNull() ?: return@filter false
            imported <= now && (since == null || imported > since)
        }
        val snapshot = journal()
        val checkpoint = store.load()
        val known = snapshot.knownSourceIds + snapshot.historicalLinks.keys +
            snapshot.heads.filter { it.source in setOf(HealthImport.SOURCE, HealthSourcePriority.SEPARATE) }.mapNotNull { it.sourceId } +
            checkpoint.state.records.map { it.sourceId } + checkpoint.state.deletions.map { it.sourceId }
        val fresh = raw.mapNotNull { record(it, zone) }.filter { it.at < now && HealthImport.validate(it) && it.sourceId !in known }
            .distinctBy { it.sourceId }
        if (fresh.isNotEmpty()) {
            require(checkpoint.state.records.size + checkpoint.state.deletions.size + fresh.size <= 5000) {
                "Trop de changements en attente. Vérifiez l’aperçu enregistré avant de poursuivre."
            }
            store.save(checkpoint.revision, checkpoint.state.copy(records = checkpoint.state.records + fresh,
                selected = checkpoint.state.selected + HealthCategory.EXERCISE))
        }
        setWatermark(now)
        return fresh.size
    }
}
