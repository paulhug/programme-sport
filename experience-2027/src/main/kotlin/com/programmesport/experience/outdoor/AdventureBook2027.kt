package com.programmesport.experience.outdoor

import com.programmesport.Activity
import com.programmesport.GeoPoint
import com.programmesport.OutdoorJournal
import java.util.UUID
import kotlinx.serialization.Serializable

/**
 * N9. Le carnet ne recopie pas les sorties du journal. Il garde des notes et des photos
 * volontaires, rattachées à une activité, une trace, une étape ou un lieu nommé.
 * Une expédition seulement planifiée n'est pas une aventure vécue.
 */
@Serializable
enum class NoteAnchorKind { ADVENTURE, STAGE, PLACE }

@Serializable
data class NoteAnchor(val kind: NoteAnchorKind, val stageId: String? = null, val label: String = "")

@Serializable
data class AdventureNote(
    val id: String,
    val text: String,
    val anchor: NoteAnchor,
    val createdAt: Long,
    val updatedAt: Long,
) {
    override fun toString() = "AdventureNote(id=$id, anchor=${anchor.kind})"
}

@Serializable
data class AdventurePhoto(val id: String, val caption: String = "", val addedAt: Long) {
    override fun toString() = "AdventurePhoto(id=$id)"
}

@Serializable
data class Adventure(
    val id: String,
    val activityId: String? = null,
    val traceId: String? = null,
    val expeditionId: String? = null,
    val dayId: String? = null,
    val title: String,
    val atMillis: Long? = null,
    val lived: Boolean = true,
    val notes: List<AdventureNote> = emptyList(),
    val photos: List<AdventurePhoto> = emptyList(),
) {
    override fun toString() = "Adventure(id=$id, activityId=$activityId, traceId=$traceId, lived=$lived, notes=${notes.size}, photos=${photos.size})"
}

data class TimelineLine(
    val key: String,
    val titleFr: String,
    val atMillis: Long?,
    val activityId: String?,
    val traceId: String?,
    val tracePresent: Boolean,
    val adventureId: String?,
    val expeditionId: String?,
    val dayId: String?,
    val noteCount: Int,
    val photoCount: Int,
    val detailFr: String,
)

data class TimelineScene(val lived: List<TimelineLine>, val plannedFr: List<String>)

data class AdventureView(val line: TimelineLine, val geometry: List<List<GeoPoint>>?, val messageFr: String)

sealed class AdventureResult {
    data class Ok(val adventure: Adventure) : AdventureResult()
    data class Rejected(val messageFr: String) : AdventureResult()
}

object AdventureBook2027 {
    private const val MAX_NOTE = 4_000
    const val MAX_PHOTOS = 80

    fun isOutdoor(activity: Activity): Boolean =
        activity.id.startsWith("outdoor-") ||
            activity.rawObservationIds.any { it.startsWith("outdoor:") } ||
            activity.sources.any { it.name == OutdoorJournal.SOURCE || it.name == OutdoorJournal.INCOMPLETE_SOURCE }

    /** Identifiant de trace seulement s'il existe encore. Jamais une trace inventée. */
    fun traceId(activity: Activity, existingTraceIds: Set<String>): String? {
        val candidates = buildList {
            if (activity.id.startsWith("outdoor-")) add(activity.id.removePrefix("outdoor-"))
            activity.rawObservationIds.forEach { if (it.startsWith("outdoor:")) add(it.removePrefix("outdoor:")) }
        }
        return candidates.firstOrNull { it in existingTraceIds }
    }

    fun remember(activity: Activity, existingTraceIds: Set<String>, expeditionId: String?, dayId: String?): AdventureResult {
        if (!isOutdoor(activity)) return AdventureResult.Rejected("Cette activité n'est pas une sortie Outdoor du journal.")
        val title = activity.notes?.takeIf { it.isNotBlank() } ?: activity.sport
        return AdventureResult.Ok(
            Adventure(
                id = freshId(),
                activityId = activity.id,
                traceId = traceId(activity, existingTraceIds),
                expeditionId = expeditionId,
                dayId = dayId,
                title = title.take(80),
                atMillis = activity.at,
                lived = true,
            ),
        )
    }

    fun addNote(adventure: Adventure, text: String, anchor: NoteAnchor, now: Long): AdventureResult {
        val clean = text.trim()
        if (clean.isEmpty() || clean.length > MAX_NOTE) return AdventureResult.Rejected("Écrivez une note de 1 à 4 000 caractères.")
        if (anchor.kind != NoteAnchorKind.ADVENTURE && anchor.label.isBlank() && anchor.stageId.isNullOrBlank()) {
            return AdventureResult.Rejected("Nommez l'étape ou le lieu. Aucune position n'est devinée.")
        }
        val note = AdventureNote(freshId(), clean, anchor.copy(label = anchor.label.trim().take(80)), now, now)
        return AdventureResult.Ok(adventure.copy(notes = adventure.notes + note))
    }

    fun editNote(adventure: Adventure, noteId: String, text: String, now: Long): AdventureResult {
        val clean = text.trim()
        if (clean.isEmpty() || clean.length > MAX_NOTE) return AdventureResult.Rejected("Écrivez une note de 1 à 4 000 caractères.")
        if (adventure.notes.none { it.id == noteId }) return AdventureResult.Rejected("Note introuvable.")
        return AdventureResult.Ok(
            adventure.copy(notes = adventure.notes.map { if (it.id == noteId) it.copy(text = clean, updatedAt = now) else it }),
        )
    }

    fun deleteNote(adventure: Adventure, noteId: String): Adventure {
        return adventure.copy(notes = adventure.notes.filterNot { it.id == noteId })
    }

    fun addPhoto(adventure: Adventure, caption: String, now: Long): AdventureResult {
        if (caption.length > 200) return AdventureResult.Rejected("Légende trop longue.")
        if (adventure.photos.size >= MAX_PHOTOS) return AdventureResult.Rejected("$MAX_PHOTOS photos au plus par aventure. La copie chiffrée reste limitée à 50 Mio.")
        val photo = AdventurePhoto(freshId(), caption.trim(), now)
        return AdventureResult.Ok(adventure.copy(photos = adventure.photos + photo))
    }

    fun deletePhoto(adventure: Adventure, photoId: String): Adventure =
        adventure.copy(photos = adventure.photos.filterNot { it.id == photoId })

    fun timeline(
        activities: List<Activity>,
        adventures: List<Adventure>,
        existingTraceIds: Set<String>,
        expeditions: List<Expedition>,
    ): TimelineScene {
        val outdoor = activities.filter(::isOutdoor)
        val usedAdventures = mutableSetOf<String>()
        val lived = ArrayList<TimelineLine>()
        outdoor.forEach { activity ->
            val overlay = adventures.firstOrNull { it.lived && (it.activityId == activity.id || (it.traceId != null && it.traceId == traceId(activity, existingTraceIds))) }
            if (overlay != null) usedAdventures += overlay.id
            val trace = overlay?.traceId ?: traceId(activity, existingTraceIds)
            lived += line(
                key = activity.id,
                title = overlay?.title ?: activity.notes?.takeIf { it.isNotBlank() } ?: activity.sport,
                at = activity.at,
                activityId = activity.id,
                traceId = trace,
                tracePresent = trace != null && trace in existingTraceIds,
                adventure = overlay,
                detail = if (trace != null && trace in existingTraceIds) "Sortie du journal, trace encore disponible."
                else "Sortie du journal. Trace absente : le parcours n'est pas recréé.",
            )
        }
        adventures.filter { it.lived && it.id !in usedAdventures }.forEach { adventure ->
            val tracePresent = adventure.traceId != null && adventure.traceId in existingTraceIds
            val activityGone = adventure.activityId != null && outdoor.none { it.id == adventure.activityId }
            if (adventure.activityId == null && adventure.traceId == null && adventure.notes.isEmpty() && adventure.photos.isEmpty()) return@forEach
            lived += line(
                key = adventure.id,
                title = adventure.title,
                at = adventure.atMillis,
                activityId = adventure.activityId?.takeIf { id -> outdoor.any { it.id == id } },
                traceId = adventure.traceId,
                tracePresent = tracePresent,
                adventure = adventure,
                detail = when {
                    activityGone && !tracePresent -> "L'activité et la trace d'origine ne sont plus là. Notes et photos conservées, parcours non recréé."
                    !tracePresent -> "Trace absente. Le parcours n'est pas recréé."
                    else -> "Souvenir rattaché à une trace encore disponible."
                },
            )
        }
        val planned = expeditions.mapNotNull { exp ->
            val linked = exp.days.count { it.activityId != null || it.traceId != null }
            val open = exp.days.size - linked
            when {
                linked == 0 -> "${exp.name} : expédition seulement planifiée."
                open > 0 -> "${exp.name} : $open journée" + (if (open > 1) "s" else "") + " sans sortie vécue rattachée."
                else -> null
            }
        }
        return TimelineScene(lived.sortedWith(compareByDescending<TimelineLine> { it.atMillis ?: Long.MIN_VALUE }), planned)
    }

    /** La géométrie n'est reprise que si la trace est encore là. Un parcours prévu ne la remplace pas. */
    fun livedGeometry(tracePresent: Boolean, traceLines: List<List<GeoPoint>>?): List<List<GeoPoint>>? =
        if (!tracePresent) null else traceLines?.filter { it.size > 1 }?.takeIf { it.isNotEmpty() }

    fun view(line: TimelineLine, traceLines: List<List<GeoPoint>>?): AdventureView {
        val geometry = livedGeometry(line.tracePresent, traceLines)
        val message = if (geometry == null) line.detailFr else "Trace enregistrée affichée. Les photos et les notes peuvent être retirées sans effacer cette trace ni l'activité."
        return AdventureView(line, geometry, message)
    }

    private fun line(
        key: String,
        title: String,
        at: Long?,
        activityId: String?,
        traceId: String?,
        tracePresent: Boolean,
        adventure: Adventure?,
        detail: String,
    ) = TimelineLine(
        key, title, at, activityId, traceId, tracePresent, adventure?.id, adventure?.expeditionId, adventure?.dayId,
        adventure?.notes?.size ?: 0, adventure?.photos?.size ?: 0, detail,
    )

    private fun freshId(): String = UUID.randomUUID().toString().replace("-", "").take(16)
}
