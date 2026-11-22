package com.programmesport

object OsmPathSurface {
    private val paved = setOf("asphalt", "paved", "concrete", "paving_stones", "sett", "metal", "wood")
    private val unpavedSurfaces =
        setOf("unpaved", "gravel", "fine_gravel", "compacted", "dirt", "earth", "ground", "grass", "sand", "mud", "rock", "pebblestone")

    fun unpaved(surface: String?, highway: String?): Boolean? {
        val s = surface ?: return when (highway) {
            "track" -> true
            else -> null
        }
        return when (s) {
            in paved -> false
            in unpavedSurfaces -> true
            else -> null
        }
    }

    fun labelFr(surface: String?): String? =
        when (surface) {
            "asphalt", "paved", "concrete" -> "Bitume"
            "paving_stones", "sett" -> "Pavés"
            "metal" -> "Métal"
            "wood" -> "Bois"
            "unpaved" -> "Non revêtu"
            "gravel", "fine_gravel" -> "Gravier"
            "compacted" -> "Compacté"
            "dirt", "earth", "ground" -> "Terre"
            "grass" -> "Herbe"
            "sand" -> "Sable"
            "mud" -> "Boue"
            "rock" -> "Rocher"
            "pebblestone" -> "Galets"
            else -> null
        }
}
