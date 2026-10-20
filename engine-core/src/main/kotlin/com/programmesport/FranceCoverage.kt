package com.programmesport

/**
 * Bascule de fournisseur, pas une frontière juridique.
 * Anneau grossier de la France métropolitaine et de la Corse : l'IGN reste prioritaire à l'intérieur,
 * Copernicus ou BRouter à l'extérieur. Un point limite peut changer de fournisseur sans devenir une altitude.
 */
object FranceCoverage {
    fun contains(lat: Double, lon: Double): Boolean {
        if (!lat.isFinite() || !lon.isFinite()) return false
        return inside(METRO, lon, lat) || inside(CORSICA, lon, lat)
    }

    private fun inside(poly: Array<DoubleArray>, lon: Double, lat: Double): Boolean {
        var inside = false
        var j = poly.lastIndex
        for (i in poly.indices) {
            val xi = poly[i][0]
            val yi = poly[i][1]
            val xj = poly[j][0]
            val yj = poly[j][1]
            if ((yi > lat) != (yj > lat) && lon < (xj - xi) * (lat - yi) / (yj - yi) + xi) inside = !inside
            j = i
        }
        return inside
    }

    private val METRO = arrayOf(
        doubleArrayOf(-1.80, 43.35), doubleArrayOf(-1.55, 43.55), doubleArrayOf(-1.25, 44.60),
        doubleArrayOf(-1.30, 45.50), doubleArrayOf(-1.80, 46.30), doubleArrayOf(-2.50, 47.20),
        doubleArrayOf(-4.20, 47.70), doubleArrayOf(-4.90, 48.05), doubleArrayOf(-5.15, 48.45),
        doubleArrayOf(-4.60, 48.80), doubleArrayOf(-3.00, 48.85), doubleArrayOf(-1.90, 49.00),
        doubleArrayOf(-1.95, 49.70), doubleArrayOf(-1.20, 49.75), doubleArrayOf(-0.40, 49.45),
        doubleArrayOf(1.35, 50.05), doubleArrayOf(1.55, 50.95), doubleArrayOf(2.55, 51.09),
        doubleArrayOf(2.70, 50.95), doubleArrayOf(3.20, 50.78), doubleArrayOf(4.15, 49.98),
        doubleArrayOf(5.90, 49.55), doubleArrayOf(6.50, 49.50), doubleArrayOf(8.23, 49.05),
        doubleArrayOf(7.70, 48.40), doubleArrayOf(7.62, 47.58), doubleArrayOf(6.90, 47.45),
        doubleArrayOf(6.20, 46.55), doubleArrayOf(6.10, 46.40), doubleArrayOf(5.95, 46.25),
        doubleArrayOf(6.02, 46.12), doubleArrayOf(6.35, 46.12), doubleArrayOf(6.95, 45.95),
        doubleArrayOf(6.88, 45.80),         doubleArrayOf(6.82, 45.50), doubleArrayOf(7.05, 45.15),
        doubleArrayOf(7.15, 44.90), doubleArrayOf(7.20, 44.50), doubleArrayOf(7.30, 44.15),
        doubleArrayOf(7.50, 43.78), doubleArrayOf(6.90, 43.30), doubleArrayOf(5.50, 43.02),
        doubleArrayOf(4.70, 43.20), doubleArrayOf(3.60, 43.25), doubleArrayOf(3.15, 42.55),
        doubleArrayOf(2.40, 42.48), doubleArrayOf(1.80, 42.55), doubleArrayOf(1.20, 42.62),
        doubleArrayOf(0.40, 42.70), doubleArrayOf(-0.02, 42.68), doubleArrayOf(-0.20, 42.78),
        doubleArrayOf(-1.30, 43.05), doubleArrayOf(-1.80, 43.35),
    )

    private val CORSICA = arrayOf(
        doubleArrayOf(8.52, 41.37), doubleArrayOf(9.28, 41.37), doubleArrayOf(9.56, 41.60),
        doubleArrayOf(9.45, 42.10), doubleArrayOf(9.30, 42.60), doubleArrayOf(9.15, 43.02),
        doubleArrayOf(8.58, 42.98), doubleArrayOf(8.52, 42.40), doubleArrayOf(8.55, 41.85),
        doubleArrayOf(8.52, 41.37),
    )
}
