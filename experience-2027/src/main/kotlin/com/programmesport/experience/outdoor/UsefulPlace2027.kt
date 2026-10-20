package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import com.programmesport.OfflineMapFeature
import com.programmesport.OfflineMapLayer

/**
 * Lieu utile déjà présent dans un paquet hors ligne ouvert.
 * Aucune recherche réseau, aucune position déduite d'un nom, aucune potabilité inventée.
 */
data class UsefulPlace(
    val featureId: String,
    val name: String,
    val kind: StopKind,
    val lat: Double,
    val lon: Double,
    val sourceFr: String,
    val waterFr: String,
    val detailFr: String,
)

object UsefulPlace2027 {
    fun from(feature: OfflineMapFeature): UsefulPlace? {
        val point = feature.paths.firstNotNullOfOrNull { path -> path.firstOrNull(GeoPoint::valid) } ?: return null
        val raw = feature.name?.trim().orEmpty().ifBlank { feature.nature?.trim().orEmpty() }.ifBlank { feature.layer.label }
        if (raw.isEmpty()) return null
        val text = "$raw ${feature.nature.orEmpty()}"
        val spring = feature.layer == OfflineMapLayer.HYDRO_POI
        val hydro = feature.layer == OfflineMapLayer.WATER || feature.layer == OfflineMapLayer.STREAMS
        val kind = when {
            spring -> StopKind.WATER
            contains(text, LODGING) -> StopKind.LODGING
            contains(text, SUPPLY) -> StopKind.SUPPLY
            else -> StopKind.PRACTICAL
        }
        val water = if (spring) "Potabilité inconnue." else ""
        val detail = buildString {
            if (hydro) append("Hydrographie reçue. Un cours d'eau ou un plan d'eau n'est pas une eau potable. ")
            if (feature.layer == OfflineMapLayer.SETTLEMENTS || feature.layer == OfflineMapLayer.LOCALITIES) {
                append("Lieu habité ou lieu-dit. Aucun commerce n'est affirmé. ")
            }
            feature.nature?.takeIf { it.isNotBlank() }?.let { append("Nature indiquée : $it. ") }
            feature.access?.takeIf { it.isNotBlank() }?.let { append("Accès indiqué : $it. ") }
            feature.altitudeM?.takeIf { it.isFinite() && it in -500.0..9000.0 }?.let { append("Altitude indiquée : ${it.toInt()} m. ") }
            append("Ouverture, capacité, réservation et droit d'usage non fournis.")
        }
        val source = "BD TOPO, ${feature.layer.label}, paquet déjà ouvert. Premier point valide de la géométrie reçue. Pas un détour calculé."
        return UsefulPlace(
            feature.id,
            raw.take(80),
            kind,
            point.lat,
            point.lon,
            source.take(200),
            water,
            detail.take(4_000),
        )
    }

    private fun contains(text: String, words: List<String>): Boolean {
        val lower = text.lowercase()
        return words.any { it in lower }
    }

    private val LODGING = listOf("refuge", "cabane", "abri", "camping", "gîte", "gite", "hébergement", "hebergement")
    private val SUPPLY = listOf("commerce", "épicerie", "epicerie", "magasin", "restaurant", "auberge", "alimentation")
}
