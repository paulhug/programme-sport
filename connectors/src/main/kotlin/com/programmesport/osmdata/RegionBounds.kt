package com.programmesport.osmdata

import com.programmesport.MapBounds

/**
 * Boîtes englobantes approximatives des régions du catalogue Geofabrik ([OsmRegionCatalog]),
 * pour planifier le relief téléchargeable de chaque région. OsmModules.kt reste inchangé :
 * cette table vit à part, clée par l'identifiant stable de région.
 *
 * Les valeurs sont des enveloppes volontairement un peu larges (marge d'environ 0,2°) :
 * un relief légèrement débordant reste honnête, un relief trop étroit ne le serait pas.
 */
object RegionBounds {
    fun of(id: String): MapBounds? = TABLE[id]

    /** Identifiants couverts par la table, pour vérifier qu'elle suit exactement le catalogue. */
    val ids: Set<String> get() = TABLE.keys

    private val TABLE: Map<String, MapBounds> = listOf(
        // France (découpage Geofabrik des anciennes régions)
        "europe/france/alsace" to MapBounds(6.80, 47.35, 8.98, 49.10),
        "europe/france/aquitaine" to MapBounds(-2.25, 42.65, 1.55, 45.75),
        "europe/france/auvergne" to MapBounds(2.00, 44.60, 4.60, 46.85),
        "europe/france/basse-normandie" to MapBounds(-1.90, 48.25, 1.05, 49.75),
        "europe/france/bourgogne" to MapBounds(2.80, 46.10, 5.55, 48.45),
        "europe/france/bretagne" to MapBounds(-5.25, 47.25, -1.20, 48.95),
        "europe/france/centre" to MapBounds(0.60, 46.60, 3.20, 48.95),
        "europe/france/champagne-ardenne" to MapBounds(3.35, 47.50, 5.95, 50.30),
        "europe/france/corse" to MapBounds(8.50, 41.30, 9.65, 43.05),
        "europe/france/franche-comte" to MapBounds(5.20, 46.15, 7.25, 48.10),
        "europe/france/haute-normandie" to MapBounds(0.05, 48.60, 1.85, 50.20),
        "europe/france/ile-de-france" to MapBounds(1.40, 48.10, 3.60, 49.30),
        "europe/france/languedoc-roussillon" to MapBounds(1.50, 42.25, 4.90, 44.80),
        "europe/france/limousin" to MapBounds(0.55, 44.90, 2.75, 46.45),
        "europe/france/lorraine" to MapBounds(4.85, 47.75, 7.25, 49.55),
        "europe/france/midi-pyrenees" to MapBounds(-0.55, 42.25, 3.55, 45.15),
        "europe/france/nord-pas-de-calais" to MapBounds(1.00, 49.90, 4.35, 51.15),
        "europe/france/pays-de-la-loire" to MapBounds(-2.60, 46.15, 0.95, 48.65),
        "europe/france/picardie" to MapBounds(1.20, 48.50, 4.30, 50.45),
        "europe/france/poitou-charentes" to MapBounds(-1.55, 45.00, 1.05, 47.25),
        "europe/france/provence-alpes-cote-d-azur" to MapBounds(4.15, 42.90, 7.75, 45.15),
        "europe/france/rhone-alpes" to MapBounds(3.45, 44.15, 7.25, 46.65),
        "europe/france/guadeloupe" to MapBounds(-61.90, 15.70, -60.90, 16.65),
        "europe/france/martinique" to MapBounds(-61.30, 14.30, -60.55, 15.00),
        "europe/france/guyane" to MapBounds(-55.00, 2.00, -51.00, 6.10),
        "europe/france/reunion" to MapBounds(55.20, -21.50, 55.90, -20.40),
        "europe/france/mayotte" to MapBounds(44.90, -13.25, 45.35, -12.50),
        // Europe
        "europe/andorra" to MapBounds(1.30, 42.30, 1.85, 42.90),
        "europe/belgium" to MapBounds(2.40, 49.40, 6.50, 51.60),
        "europe/luxembourg" to MapBounds(5.70, 49.40, 6.60, 50.20),
        "europe/switzerland" to MapBounds(5.80, 45.75, 10.60, 47.90),
        "europe/italy" to MapBounds(6.50, 36.50, 19.00, 47.15),
        "europe/spain" to MapBounds(-9.60, 35.80, 4.50, 43.95),
        "europe/portugal" to MapBounds(-9.80, 36.80, -6.00, 42.30),
        "europe/germany" to MapBounds(5.80, 47.20, 15.10, 55.10),
        "europe/austria" to MapBounds(9.50, 46.35, 17.20, 49.10),
        "europe/netherlands" to MapBounds(3.30, 50.70, 7.30, 53.70),
        "europe/united-kingdom" to MapBounds(-8.20, 49.80, 1.90, 60.90),
        "europe/ireland-and-northern-ireland" to MapBounds(-11.00, 51.30, -5.30, 55.50),
        "europe/slovenia" to MapBounds(13.30, 45.35, 16.70, 46.95),
        "europe/croatia" to MapBounds(13.40, 42.20, 19.55, 46.65),
        "europe/albania" to MapBounds(19.20, 39.60, 21.15, 42.75),
        "europe/greece" to MapBounds(19.30, 34.80, 28.35, 41.85),
        "europe/norway" to MapBounds(4.20, 57.90, 31.50, 71.40),
        "europe/sweden" to MapBounds(10.90, 55.30, 24.25, 69.15),
        "europe/denmark" to MapBounds(7.70, 54.45, 13.15, 57.80),
        "europe/poland" to MapBounds(13.90, 48.90, 24.20, 55.05),
        "europe/czech-republic" to MapBounds(12.00, 48.50, 19.00, 51.15),
    ).toMap()
}
