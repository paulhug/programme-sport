package com.programmesport.adaptive

import com.programmesport.TravelMode
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.OutingPersistence
import com.programmesport.outing.Roadbook
import java.security.MessageDigest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Roadbook déclaré par l'utilisateur (étapes, pauses, ravitaillements : coordonnées comprises), conservé localement,
 * chiffré par la persistance existante du journal extérieur ([com.programmesport.EncryptedOutingPersistence] dans un
 * dossier dédié, clé Keystore existante, aucune nouvelle clé). Séparé de `resume.json` (qui n'a pas de coordonnées et
 * expire à 7 jours) ; supprimable par l'utilisateur, par parcours ou en totalité. Aucun envoi.
 */
class OutdoorRoadbookStore(private val persistence: OutingPersistence) {
    @Serializable private data class P(val id: String, val role: String, val name: String, val lat: Double, val lon: Double, val note: String? = null, val pauseSeconds: Long? = null)
    @Serializable private data class B(val v: Int = 1, val id: String, val routeKey: String, val kind: String, val departUtcMillis: Long? = null,
        val effortMode: String? = null, val effortMps: Double? = null, val points: List<P> = emptyList(), val attachM: Double = Roadbook.ATTACH_M)
    private val json = Json { ignoreUnknownKeys = true }

    private fun id(routeId: String): String =
        "rb-" + MessageDigest.getInstance("SHA-256").digest(routeId.toByteArray()).joinToString("") { "%02x".format(it) }.take(40)

    @Synchronized fun save(routeId: String, book: Roadbook) {
        val line = json.encodeToString(B.serializer(), B(id = book.id, routeKey = book.routeKey, kind = book.kind.name, departUtcMillis = book.departUtcMillis,
            effortMode = book.effort?.mode?.name, effortMps = book.effort?.speedMps, attachM = book.attachM,
            points = book.points.map { P(it.id, it.role.name, it.name, it.lat, it.lon, it.note, it.pauseSeconds) }))
        val key = id(routeId)
        persistence.delete(key)
        persistence.importAbsent(key, listOf(line))
    }

    /** Null si absent, illisible, ou si le tracé a changé depuis (clé de géométrie différente) : jamais de rattachement inventé. */
    @Synchronized fun load(routeId: String, routeKey: String): Roadbook? = runCatching {
        val b = json.decodeFromString(B.serializer(), persistence.lines(id(routeId)).single())
        if (b.routeKey != routeKey) return null
        Roadbook(b.id, b.routeKey, OutdoorKind.valueOf(b.kind), b.departUtcMillis,
            b.effortMode?.let { Roadbook.Effort(TravelMode.valueOf(it), requireNotNull(b.effortMps)) },
            b.points.map { Roadbook.Point(it.id, Roadbook.Role.valueOf(it.role), it.name, it.lat, it.lon, it.note, it.pauseSeconds) }, b.attachM)
    }.getOrNull()

    @Synchronized fun delete(routeId: String): Boolean = persistence.delete(id(routeId))
    @Synchronized fun deleteAll(): Int = persistence.ids().count { it.startsWith("rb-") && persistence.delete(it) }
    @Synchronized fun count(): Int = persistence.ids().count { it.startsWith("rb-") }
}
