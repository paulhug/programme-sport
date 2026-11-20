package com.programmesport.osmdata

import kotlinx.coroutines.flow.StateFlow

/**
 * Module « Données détaillées » (chantier « Cartes téléchargeables + IA », 20/11) : un extrait OpenStreetMap régional
 * (Geofabrik, ODbL) téléchargé puis réduit en une base SQLite locale de lieux, chemins et itinéraires balisés.
 *
 * Données PUBLIQUES : la base est séparée du journal chiffré, n'en partage ni le fichier ni les schémas, et peut être
 * supprimée sans rien perdre de personnel. Téléchargement et traitement en arrière-plan, bridés, en Wi-Fi par défaut.
 *
 * CONTRAT figé pour l'écran « Cartes téléchargées » : [OsmModules] (catalogue, états, actions, tailles).
 */
data class OsmRegion(
    /** Identifiant Geofabrik, par ex. « europe/france/rhone-alpes ». Stable : c'est la clé de l'état et des fichiers. */
    val id: String,
    val nameFr: String,
    /** Le groupe affiché : « France » ou « Europe ». */
    val groupFr: String,
    /** Taille annoncée du fichier PBF, en octets, à titre indicatif (la vraie taille vient de l'en-tête au téléchargement). */
    val approxDownloadBytes: Long,
) {
    val pbfUrl: String get() = "https://${OsmModules.HOST}/$id-latest.osm.pbf"
    val md5Url: String get() = "$pbfUrl.md5"
}

/** L'état d'une région, tel que l'écran l'affiche. */
sealed class OsmModuleState {
    data object NotInstalled : OsmModuleState()
    /** En attente : Wi-Fi absent (si exigé), batterie faible ou carte en cours d'usage. [reasonFr] dit pourquoi. */
    data class Waiting(val reasonFr: String) : OsmModuleState()
    data class Downloading(val bytes: Long, val totalBytes: Long?) : OsmModuleState()
    data object Verifying : OsmModuleState()
    /** Traitement par morceaux ; [fraction] de 0 à 1. */
    data class Processing(val fraction: Float) : OsmModuleState()
    data class Ready(val databaseBytes: Long, val dataDateIso: String?, val places: Int, val paths: Int, val routes: Int) : OsmModuleState()
    data class Failed(val reasonFr: String, val retryable: Boolean) : OsmModuleState()
}

/** L'API du module, consommée par l'écran « Cartes téléchargées » et par l'IA ([LocalOsmIndex]). */
interface OsmModules {
    val catalog: List<OsmRegion>
    /** États par identifiant de région ; une région absente de la carte est [OsmModuleState.NotInstalled]. */
    val states: StateFlow<Map<String, OsmModuleState>>
    /** Programme le téléchargement puis le traitement ; [wifiOnly] vrai par défaut. Sans effet si déjà prêt ou en cours. */
    fun download(regionId: String, wifiOnly: Boolean = true)
    /** Arrête un téléchargement ou un traitement ; garde la partie déjà reçue pour reprendre (Range). */
    fun pause(regionId: String)
    /** Supprime fichier et base de la région. */
    fun delete(regionId: String)
    /** Octets occupés par tous les modules (fichiers en cours et bases). */
    fun installedBytes(): Long
    /** Octets encore libres dans le budget du chantier ([BUDGET_BYTES]). */
    fun remainingBudgetBytes(): Long = (BUDGET_BYTES - installedBytes()).coerceAtLeast(0)
    /** Ligne de mesure lisible pour le diagnostic (durée du traitement, taille de la base, latence de la dernière requête de l'IA). */
    fun diagnosticFr(regionId: String): String? = null

    companion object {
        const val HOST = "download.geofabrik.de"
        /** Budget disque total des cartes et données hors ligne, décidé par le propriétaire : 15 Go au plus. */
        const val BUDGET_BYTES = 15L * 1024 * 1024 * 1024
    }
}

/** Le catalogue : régions françaises (découpage Geofabrik), puis pays d'Europe. Tailles indicatives de novembre 2026. */
object OsmRegionCatalog {
    private fun fr(slug: String, name: String, mb: Int) = OsmRegion("europe/france/$slug", name, "France", mb * 1_000_000L)
    private fun eu(slug: String, name: String, mb: Int) = OsmRegion("europe/$slug", name, "Europe", mb * 1_000_000L)

    val ALL: List<OsmRegion> = listOf(
        fr("alsace", "Alsace", 120), fr("aquitaine", "Aquitaine", 330), fr("auvergne", "Auvergne", 170), fr("basse-normandie", "Basse-Normandie", 150),
        fr("bourgogne", "Bourgogne", 190), fr("bretagne", "Bretagne", 310), fr("centre", "Centre-Val de Loire", 220),
        fr("champagne-ardenne", "Champagne-Ardenne", 120), fr("corse", "Corse", 40), fr("franche-comte", "Franche-Comté", 130),
        fr("haute-normandie", "Haute-Normandie", 110), fr("ile-de-france", "Île-de-France", 330), fr("languedoc-roussillon", "Languedoc-Roussillon", 280),
        fr("limousin", "Limousin", 90), fr("lorraine", "Lorraine", 170), fr("midi-pyrenees", "Midi-Pyrénées", 360),
        fr("nord-pas-de-calais", "Nord-Pas-de-Calais", 200), fr("pays-de-la-loire", "Pays de la Loire", 360), fr("picardie", "Picardie", 130),
        fr("poitou-charentes", "Poitou-Charentes", 190), fr("provence-alpes-cote-d-azur", "Provence-Alpes-Côte d'Azur", 320),
        fr("rhone-alpes", "Rhône-Alpes", 520), fr("guadeloupe", "Guadeloupe", 20), fr("martinique", "Martinique", 20), fr("guyane", "Guyane", 20),
        fr("reunion", "La Réunion", 30), fr("mayotte", "Mayotte", 10),
        eu("andorra", "Andorre", 5), eu("belgium", "Belgique", 600), eu("luxembourg", "Luxembourg", 40), eu("switzerland", "Suisse", 480),
        eu("italy", "Italie", 1_900), eu("spain", "Espagne", 1_300), eu("portugal", "Portugal", 380), eu("germany", "Allemagne", 4_300),
        eu("austria", "Autriche", 750), eu("netherlands", "Pays-Bas", 1_300), eu("united-kingdom", "Royaume-Uni", 1_900), eu("ireland-and-northern-ireland", "Irlande", 320),
        eu("slovenia", "Slovénie", 300), eu("croatia", "Croatie", 200), eu("albania", "Albanie", 60), eu("greece", "Grèce", 360), eu("norway", "Norvège", 1_300),
        eu("sweden", "Suède", 700), eu("denmark", "Danemark", 470), eu("poland", "Pologne", 1_900), eu("czech-republic", "Tchéquie", 900),
    )

    fun byId(id: String): OsmRegion? = ALL.firstOrNull { it.id == id }
}
