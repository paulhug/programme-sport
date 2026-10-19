package com.programmesport.experience.outdoor

import com.programmesport.GeoFidelity

/**
 * Raccord entre la préparation déjà dessinée et une [GeoFidelity.RouteReading].
 * Ne remplace pas [OutdoorPreparation.scene] et n'ouvre pas un second écran.
 * Une durée sans relief, ou des tuiles non lues, ne restent pas un feu vert.
 */
object OutdoorReception {
    fun present(scene: PreparationScene, reading: GeoFidelity.RouteReading): PreparationScene {
        val items = scene.items.map { item ->
            when (item.key) {
                "daylight" -> daylight(item, reading)
                "offline" -> offline(item, reading)
                else -> item
            }
        }
        if (items == scene.items) return scene
        val attention = items.count { it.state == PrepState.ATTENTION }
        val todo = items.count { it.state == PrepState.TODO }
        fun n(c: Int, one: String, many: String) = if (c > 1) "$c $many" else "$c $one"
        val headline = when {
            attention > 0 && todo > 0 -> "${n(attention, "point d’attention", "points d’attention")} et ${n(todo, "chose", "choses")} à faire avant de partir."
            attention > 0 -> "${n(attention, "point d’attention", "points d’attention")} avant de partir."
            todo > 0 -> "${n(todo, "chose", "choses")} à faire avant de partir ; le reste se vérifie sur place."
            else -> "Ce que l’application peut vérifier est prêt ; météo et accès se vérifient sur place."
        }
        return scene.copy(headlineFr = headline, items = items, toLook = attention + todo)
    }

    private fun daylight(item: PrepItem, reading: GeoFidelity.RouteReading): PrepItem {
        if (reading.deadlineAllowed || reading.duration.amount == null) return item
        val at = Regex("coucher du soleil à (\\d{2}:\\d{2})").find(item.detailFr)?.groupValues?.getOrNull(1)
        val gone = Regex("soleil est couché \\((\\d{2}:\\d{2})\\)").find(item.detailFr)?.groupValues?.getOrNull(1)
        val detail = buildString {
            append("Durée indicative, hors relief : ce n’est pas une heure d’arrivée.")
            when {
                at != null -> append(" Aujourd’hui, coucher du soleil à $at.")
                gone != null -> append(" Le soleil est couché ($gone) : si vous partez, c’est une sortie de nuit — lampe et vêtements visibles.")
            }
            append(" Heure astronomique au départ : en vallée ou en forêt, la lumière baisse plus tôt.")
        }
        return item.copy(state = PrepState.UNKNOWN, action = PrepAction.NONE, actionFr = null, detailFr = detail)
    }

    private fun offline(item: PrepItem, reading: GeoFidelity.RouteReading): PrepItem {
        if (reading.offlineMapReady != false || item.state != PrepState.READY) return item
        return item.copy(
            state = PrepState.ATTENTION,
            action = PrepAction.DOWNLOAD_OFFLINE,
            actionFr = "Préparer la carte",
            detailFr = "Le tracé est connu, mais les tuiles demandées n’ont pas été lues. Un tracé ne prouve pas la carte.",
        )
    }
}
