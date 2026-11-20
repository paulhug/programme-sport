package com.programmesport.regional

import com.programmesport.MapBounds
import kotlin.math.*

/**
 * Module de relief téléchargeable : tuiles d'altitude Terrarium (PNG raster-dem) des zooms 0 à
 * maxZoom couvrant l'emprise choisie. Ce plan ne fait aucun réseau : il décrit seulement le
 * travail, son coût estimé et ses limites, à montrer avant toute action explicite.
 */
class DemModulePlan private constructor(
    val west: Double, val south: Double, val east: Double, val north: Double,
    val maxZoom: Int,
    private val planned: List<Tile>,
) {
    data class Tile(val z: Int, val x: Int, val y: Int)

    val tileCount: Int get() = planned.size
    /** Estimation affichée avant le téléchargement : environ 90 Ko par tuile Terrarium. */
    val estimatedBytes: Long get() = planned.size.toLong() * ESTIMATED_BYTES_PER_TILE
    val maximumTiles: Int get() = MAX_TILES
    val maximumEstimatedBytes: Long get() = MAX_MODULE_BYTES
    val maximumNoticeFr: String get() =
        "Télécharger ce relief : au maximum 1,5 Go estimés (environ 90 Ko par tuile) et 60 000 tuiles ; " +
            "arrêt si la zone dépasse ces limites."

    fun tiles(): List<Tile> = planned.toList()

    companion object {
        /** Ceinture et bretelles : avec 90 Ko estimés par tuile, le plafond d'octets est atteint avant celui-ci. */
        const val MAX_TILES = 60_000
        /** Plafond affiché et appliqué : module de relief publié de 1,5 Go maximum. */
        const val MAX_MODULE_BYTES = 1_500_000_000L
        const val ESTIMATED_BYTES_PER_TILE = 90L * 1024
        /** Marge pour l'index, les métadonnées et l'arrondi du plafond publié. */
        const val INDEX_SLACK_BYTES = 5_000_000L
        /** Budget de tuiles spoolées avant assemblage : le fichier publié reste sous le plafond. */
        const val MAX_RAW_BYTES = MAX_MODULE_BYTES - INDEX_SLACK_BYTES
        const val MAX_TILE_BYTES = PmTiles.MAX_TILE
        /** La source Terrarium admise par MapNetworkPolicy s'arrête au zoom 15. */
        const val MAX_TILE_ZOOM = 15

        fun plan(bounds: MapBounds, maxZoom: Int = 12): DemModulePlan {
            require(bounds.valid()) {
                "Emprise de relief invalide : choisissez une petite zone sans traverser l’antiméridien."
            }
            require(maxZoom in 0..MAX_TILE_ZOOM) {
                "Niveau de détail du relief refusé : zoom $maxZoom, maximum z$MAX_TILE_ZOOM."
            }
            val tiles = ArrayList<Tile>()
            for (z in 0..maxZoom) {
                val n = 1 shl z
                fun x(lon: Double) = floor((lon + 180) / 360 * n).toInt().coerceIn(0, n - 1)
                fun y(lat: Double): Int {
                    val radians = Math.toRadians(lat)
                    return floor((1 - ln(tan(radians) + 1 / cos(radians)) / PI) / 2 * n).toInt().coerceIn(0, n - 1)
                }
                val xs = x(bounds.west)..x(bounds.east)
                val ys = y(bounds.north)..y(bounds.south)
                val total = tiles.size.toLong() + xs.count().toLong() * ys.count()
                require(total * ESTIMATED_BYTES_PER_TILE <= MAX_MODULE_BYTES) {
                    "Zone trop étendue : environ ${describeFr(total * ESTIMATED_BYTES_PER_TILE)} de relief estimés " +
                        "(${total} tuiles), 1,5 Go maximum. Réduisez la zone ou le niveau de détail."
                }
                require(total <= MAX_TILES) {
                    "Zone trop étendue : $total tuiles de relief, 60 000 maximum. " +
                        "Réduisez la zone ou le niveau de détail."
                }
                for (xx in xs) for (yy in ys) tiles += Tile(z, xx, yy)
            }
            return DemModulePlan(bounds.west, bounds.south, bounds.east, bounds.north, maxZoom, tiles)
        }

        private fun describeFr(bytes: Long): String = when {
            bytes >= 1_000_000_000L -> {
                val whole = bytes / 1_000_000_000L
                val tenth = (bytes % 1_000_000_000L) / 100_000_000L
                if (tenth == 0L) "$whole Go" else "$whole,$tenth Go"
            }
            else -> "${(bytes + 500_000L) / 1_000_000L} Mo"
        }
    }
}
