package com.programmesport

data class TrekFacts(
    val nights: Int,
    val nightsWithoutLodging: Int,
    val longestDryKm: Double,
    val maxAltitudeM: Double?,
    val minTempC: Double?,
    val rainExpected: Boolean,
)

object TrekPackingList {
    fun build(f: TrekFacts): List<String> {
        val items = mutableListOf<String>()
        fun add(item: String) {
            if (item !in items) items.add(item)
        }
        add("Trousse de secours")
        add("Frontale")
        add("Couverture de survie")
        if (f.nightsWithoutLodging > 0) {
            add("Tente")
            add("Duvet")
            add("Matelas")
        }
        if (f.longestDryKm > 10) {
            add("Filtre ou pastilles pour l'eau")
            add("Réserve d'eau de 2 L au moins")
        }
        if (f.maxAltitudeM != null && f.maxAltitudeM > 2000) {
            add("Couche chaude (doudoune)")
            add("Bonnet et gants")
        }
        if (f.minTempC != null && f.minTempC < 5) {
            add("Bonnet et gants")
            add("Sac de couchage confort 0 °C")
        }
        if (f.rainExpected) {
            add("Veste imperméable")
            add("Housse de sac")
        }
        if (f.nights > 0) {
            add("Vêtements de rechange")
        }
        return items
    }
}
