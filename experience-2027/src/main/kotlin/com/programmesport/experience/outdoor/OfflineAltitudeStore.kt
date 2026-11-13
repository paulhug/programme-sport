package com.programmesport.experience.outdoor

import com.programmesport.outing.OutingPersistence
import kotlinx.serialization.json.Json

/**
 * Grille d'altitude chiffrée, dossier distinct du paquet de carte et des traces GPS.
 * Absente d'une installation ancienne : la lecture reste vide, rien n'est fabriqué.
 */
class OfflineAltitudeStore(private val persistence: OutingPersistence) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Called only after its map-preparation owner has stopped and joined every writer. */
    @Synchronized fun purgeLocalData() {
        persistence.ids().forEach { id -> check(persistence.delete(id)) { "Outdoor altitude erasure not acknowledged." } }
        check(persistence.ids().isEmpty()) { "Outdoor altitude documents remain after erasure." }
    }

    @Synchronized fun save(grid: AltitudeGrid) {
        val id = AltitudeCorridor2027.fileId(grid.routeId)
        val payload = json.encodeToString(AltitudeGrid.serializer(), grid)
        val chunks = payload.chunked(20_000)
        val lines = listOf("1|altitude|${chunks.size}") + chunks
        AtomicOutdoorDocuments.recover(persistence)
        AtomicOutdoorDocuments.publish(persistence, id, lines, keepPreviousAsUndo = false)
    }

    @Synchronized fun read(routeId: String): AltitudeGrid? = runCatching {
        AtomicOutdoorDocuments.recover(persistence)
        val id = AltitudeCorridor2027.fileId(routeId)
        if (id !in persistence.ids()) return null
        val lines = persistence.lines(id)
        if (lines.size < 2) return null
        val header = lines.first().split('|')
        if (header.size != 3 || header[0] != "1" || header[1] != "altitude") return null
        val count = header[2].toInt()
        if (count != lines.size - 1) return null
        json.decodeFromString(AltitudeGrid.serializer(), lines.drop(1).joinToString(""))
    }.getOrNull()
}
