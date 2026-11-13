package com.programmesport.regional

import kotlin.math.*

/** User-selected rectangle only; neither a trace nor a background prefetch request. */
class RegionalVectorDownloadPlan private constructor(
    val west: Double, val south: Double, val east: Double, val north: Double,
    private val planned: List<Tile>,
) {
    data class Tile(val z: Int, val x: Int, val y: Int)
    val tileCount: Int get() = planned.size
    val maximumArchiveBytes: Long get() = MAX_ARCHIVE_BYTES
    val maximumDownloadBytes: Long get() = MAX_DOWNLOAD_BYTES
    val maximumNoticeFr: String get() =
        "Télécharger cette zone : au maximum 50 Mo transférés, 50 Mo de carte conservée ; arrêt si la zone dépasse cette limite."
    fun tiles(): List<Tile> = planned.toList()

    companion object {
        const val MAX_TILES = 3000
        const val MAX_DOWNLOAD_BYTES = 50_000_000L
        const val MAX_ARCHIVE_BYTES = 50_000_000L
        // Raw tiles are spooled to disk; the streaming writer holds one tile at a time.
        const val MAX_RAW_BYTES = 48_000_000L
        const val MAX_TILE_BYTES = 2 * 1024 * 1024
        private const val MERCATOR_LIMIT = 85.0511287798066

        fun create(west: Double, south: Double, east: Double, north: Double): RegionalVectorDownloadPlan {
            require(listOf(west, south, east, north).all { it.isFinite() })
            require(west >= -180 && east <= 180 && west < east &&
                south >= -MERCATOR_LIMIT && north <= MERCATOR_LIMIT && south < north) {
                "Choisissez une petite zone sans traverser l’antiméridien."
            }
            val tiles = ArrayList<Tile>()
            for (z in 0..14) {
                val n = 1 shl z
                fun x(lon: Double) = floor((lon + 180) / 360 * n).toInt().coerceIn(0, n - 1)
                fun y(lat: Double): Int {
                    val radians = Math.toRadians(lat)
                    return floor((1 - ln(tan(radians) + 1 / cos(radians)) / PI) / 2 * n).toInt().coerceIn(0, n - 1)
                }
                val xs = x(west)..x(east)
                val ys = y(north)..y(south)
                require(tiles.size.toLong() + xs.count().toLong() * ys.count() <= MAX_TILES) {
                    "Zone trop grande : 3 000 tuiles maximum. Réduisez la zone."
                }
                for (xx in xs) for (yy in ys) tiles += Tile(z, xx, yy)
            }
            return RegionalVectorDownloadPlan(west, south, east, north, tiles)
        }
    }
}
