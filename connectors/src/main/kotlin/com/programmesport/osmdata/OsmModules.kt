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
        /** Budget disque total des cartes et données hors ligne, décidé par le propriétaire : 25 Go au plus. */
        const val BUDGET_BYTES = 25L * 1024 * 1024 * 1024
    }
}

/** Le catalogue : régions françaises (découpage Geofabrik), pays d'Europe, puis le reste du monde (pays, ou États et provinces des grands pays). Tailles indicatives. */
object OsmRegionCatalog {
    private fun fr(slug: String, name: String, mb: Int) = OsmRegion("europe/france/$slug", name, "France", mb * 1_000_000L)
    private fun eu(slug: String, name: String, mb: Int) = OsmRegion("europe/$slug", name, "Europe", mb * 1_000_000L)
    private fun z(id: String, name: String, zone: String, mb: Int) = OsmRegion(id, name, zone, mb * 1_000_000L)
    private fun us(slug: String, name: String, mb: Int) = z("north-america/us/$slug", "$name (États-Unis)", "Amérique du Nord", mb)
    private fun ca(slug: String, name: String, mb: Int) = z("north-america/canada/$slug", "$name (Canada)", "Amérique du Nord", mb)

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
        eu("finland", "Finlande", 650), eu("iceland", "Islande", 60), eu("hungary", "Hongrie", 280), eu("slovakia", "Slovaquie", 220),
        eu("romania", "Roumanie", 400), eu("bulgaria", "Bulgarie", 160), eu("serbia", "Serbie", 150), eu("montenegro", "Monténégro", 30),
        eu("bosnia-herzegovina", "Bosnie-Herzégovine", 100), eu("macedonia", "Macédoine du Nord", 30), eu("malta", "Malte", 10),
        eu("cyprus", "Chypre", 30), eu("estonia", "Estonie", 110), eu("latvia", "Lettonie", 100), eu("lithuania", "Lituanie", 170),
        eu("monaco", "Monaco", 1), eu("liechtenstein", "Liechtenstein", 3), eu("turkey", "Turquie", 650), eu("ukraine", "Ukraine", 750),
        // Reste du monde (owner 21/11) : pays ou États/provinces quand le pays est trop grand pour un seul téléchargement.
        us("california", "Californie", 1_200), us("new-york", "New York", 450), us("nevada", "Nevada", 120), us("arizona", "Arizona", 260),
        us("utah", "Utah", 150), us("colorado", "Colorado", 300), us("texas", "Texas", 750), us("florida", "Floride", 650),
        us("washington", "Washington", 300), us("oregon", "Oregon", 250), us("illinois", "Illinois", 300), us("pennsylvania", "Pennsylvanie", 350),
        us("new-mexico", "Nouveau-Mexique", 110), us("oklahoma", "Oklahoma", 150), us("missouri", "Missouri", 200), us("hawaii", "Hawaï", 40),
        us("alaska", "Alaska", 120), us("massachusetts", "Massachusetts", 230), us("new-jersey", "New Jersey", 230),
        ca("quebec", "Québec", 700), ca("ontario", "Ontario", 800), ca("british-columbia", "Colombie-Britannique", 450), ca("alberta", "Alberta", 300),
        us("alabama", "Alabama", 100),
        us("arkansas", "Arkansas", 90),
        us("connecticut", "Connecticut", 80),
        us("delaware", "Delaware", 30),
        us("district-of-columbia", "District de Columbia", 20),
        us("georgia", "Géorgie", 280),
        us("idaho", "Idaho", 110),
        us("indiana", "Indiana", 170),
        us("iowa", "Iowa", 130),
        us("kansas", "Kansas", 120),
        us("kentucky", "Kentucky", 120),
        us("louisiana", "Louisiane", 130),
        us("maine", "Maine", 80),
        us("maryland", "Maryland", 150),
        us("michigan", "Michigan", 280),
        us("minnesota", "Minnesota", 200),
        us("mississippi", "Mississippi", 80),
        us("montana", "Montana", 120),
        us("nebraska", "Nebraska", 90),
        us("new-hampshire", "New Hampshire", 60),
        us("north-carolina", "Caroline du Nord", 400),
        us("north-dakota", "Dakota du Nord", 60),
        us("ohio", "Ohio", 300),
        us("rhode-island", "Rhode Island", 30),
        us("south-carolina", "Caroline du Sud", 150),
        us("south-dakota", "Dakota du Sud", 60),
        us("tennessee", "Tennessee", 180),
        us("vermont", "Vermont", 40),
        us("virginia", "Virginie", 300),
        us("west-virginia", "Virginie-Occidentale", 80),
        us("wisconsin", "Wisconsin", 200),
        us("wyoming", "Wyoming", 70),
        ca("manitoba", "Manitoba", 120),
        ca("saskatchewan", "Saskatchewan", 130),
        ca("new-brunswick", "Nouveau-Brunswick", 50),
        ca("nova-scotia", "Nouvelle-Écosse", 60),
        ca("newfoundland-and-labrador", "Terre-Neuve-et-Labrador", 80),
        ca("prince-edward-island", "Île-du-Prince-Édouard", 15),
        ca("yukon", "Yukon", 40),
        ca("northwest-territories", "Territoires du Nord-Ouest", 50),
        ca("nunavut", "Nunavut", 50),
        z("europe/belarus", "Biélorussie", "Europe", 250),
        z("europe/moldova", "Moldavie", "Europe", 60),
        z("europe/kosovo", "Kosovo", "Europe", 30),
        z("europe/faroe-islands", "Îles Féroé", "Europe", 5),
        z("europe/georgia", "Géorgie (pays)", "Europe", 60),
        z("europe/azores", "Açores", "Europe", 10),
        z("europe/isle-of-man", "Île de Man", "Europe", 5),
        z("africa/namibia", "Namibie", "Afrique", 60),
        z("africa/botswana", "Botswana", "Afrique", 50),
        z("africa/ethiopia", "Éthiopie", "Afrique", 200),
        z("africa/ghana", "Ghana", "Afrique", 150),
        z("africa/nigeria", "Nigeria", "Afrique", 500),
        z("africa/uganda", "Ouganda", "Afrique", 150),
        z("africa/rwanda", "Rwanda", "Afrique", 40),
        z("africa/mali", "Mali", "Afrique", 100),
        z("africa/burkina-faso", "Burkina Faso", "Afrique", 100),
        z("africa/benin", "Bénin", "Afrique", 60),
        z("africa/togo", "Togo", "Afrique", 40),
        z("africa/cape-verde", "Cap-Vert", "Afrique", 5),
        z("africa/mauritius", "Maurice", "Afrique", 10),
        z("africa/zambia", "Zambie", "Afrique", 100),
        z("africa/zimbabwe", "Zimbabwe", "Afrique", 80),
        z("africa/mozambique", "Mozambique", "Afrique", 150),
        z("africa/libya", "Libye", "Afrique", 60),
        z("africa/mauritania", "Mauritanie", "Afrique", 50),
        z("africa/gabon", "Gabon", "Afrique", 40),
        z("africa/congo-democratic-republic", "RD Congo", "Afrique", 400),
        z("asia/laos", "Laos", "Asie", 60),
        z("asia/myanmar", "Myanmar", "Asie", 150),
        z("asia/bangladesh", "Bangladesh", "Asie", 350),
        z("asia/pakistan", "Pakistan", "Asie", 400),
        z("asia/uzbekistan", "Ouzbékistan", "Asie", 80),
        z("asia/kazakhstan", "Kazakhstan", "Asie", 250),
        z("asia/tajikistan", "Tadjikistan", "Asie", 40),
        z("asia/armenia", "Arménie", "Asie", 30),
        z("asia/azerbaijan", "Azerbaïdjan", "Asie", 60),
        z("asia/iran", "Iran", "Asie", 400),
        z("asia/iraq", "Irak", "Asie", 150),
        z("asia/lebanon", "Liban", "Asie", 30),
        z("asia/gcc-states", "États du Golfe (Arabie saoudite, Émirats, Oman…)", "Asie", 500),
        z("asia/yemen", "Yémen", "Asie", 60),
        z("asia/bhutan", "Bhoutan", "Asie", 20),
        z("asia/maldives", "Maldives", "Asie", 5),
        z("asia/north-korea", "Corée du Nord", "Asie", 30),
        z("asia/east-timor", "Timor oriental", "Asie", 10),
        z("asia/afghanistan", "Afghanistan", "Asie", 150),
        z("asia/turkmenistan", "Turkménistan", "Asie", 40),
        z("asia/syria", "Syrie", "Asie", 60),
        z("south-america/uruguay", "Uruguay", "Amérique du Sud", 60),
        z("south-america/paraguay", "Paraguay", "Amérique du Sud", 60),
        z("south-america/venezuela", "Venezuela", "Amérique du Sud", 150),
        z("south-america/guyana", "Guyana", "Amérique du Sud", 20),
        z("south-america/suriname", "Suriname", "Amérique du Sud", 10),
        z("central-america/belize", "Belize", "Amérique centrale", 15),
        z("central-america/honduras", "Honduras", "Amérique centrale", 80),
        z("central-america/nicaragua", "Nicaragua", "Amérique centrale", 60),
        z("central-america/el-salvador", "Salvador", "Amérique centrale", 50),
        z("central-america/haiti-and-domrep", "Haïti et République dominicaine", "Amérique centrale", 150),
        z("central-america/jamaica", "Jamaïque", "Amérique centrale", 20),
        z("central-america/bahamas", "Bahamas", "Amérique centrale", 15),
        z("north-america/greenland", "Groenland", "Amérique du Nord", 20),
        z("australia-oceania/fiji", "Fidji", "Océanie", 15),
        z("australia-oceania/papua-new-guinea", "Papouasie-Nouvelle-Guinée", "Océanie", 80),
        z("australia-oceania/vanuatu", "Vanuatu", "Océanie", 10),
        z("australia-oceania/samoa", "Samoa", "Océanie", 5),
        z("australia-oceania/wallis-et-futuna", "Wallis-et-Futuna", "Océanie", 2),
        z("russia/central-fed-district", "Russie · District central (Moscou)", "Russie", 900),
        z("russia/northwestern-fed-district", "Russie · Nord-Ouest (Saint-Pétersbourg)", "Russie", 700),
        z("north-america/mexico", "Mexique", "Amérique du Nord", 700),
        z("central-america/costa-rica", "Costa Rica", "Amérique centrale", 60), z("central-america/guatemala", "Guatemala", "Amérique centrale", 90),
        z("central-america/cuba", "Cuba", "Amérique centrale", 50), z("central-america/panama", "Panama", "Amérique centrale", 40),
        z("south-america/brazil", "Brésil", "Amérique du Sud", 1_800), z("south-america/argentina", "Argentine", "Amérique du Sud", 450),
        z("south-america/chile", "Chili", "Amérique du Sud", 300), z("south-america/peru", "Pérou", "Amérique du Sud", 300),
        z("south-america/colombia", "Colombie", "Amérique du Sud", 300), z("south-america/ecuador", "Équateur", "Amérique du Sud", 120),
        z("south-america/bolivia", "Bolivie", "Amérique du Sud", 150),
        z("africa/morocco", "Maroc", "Afrique", 300), z("africa/tunisia", "Tunisie", "Afrique", 90), z("africa/algeria", "Algérie", "Afrique", 250),
        z("africa/senegal-and-gambia", "Sénégal et Gambie", "Afrique", 110), z("africa/south-africa", "Afrique du Sud", "Afrique", 400),
        z("africa/kenya", "Kenya", "Afrique", 250), z("africa/tanzania", "Tanzanie", "Afrique", 400), z("africa/madagascar", "Madagascar", "Afrique", 300),
        z("africa/egypt", "Égypte", "Afrique", 150), z("africa/ivory-coast", "Côte d'Ivoire", "Afrique", 150), z("africa/cameroon", "Cameroun", "Afrique", 250),
        z("asia/japan", "Japon", "Asie", 2_000), z("asia/china", "Chine", "Asie", 1_200), z("asia/india", "Inde", "Asie", 1_400),
        z("asia/thailand", "Thaïlande", "Asie", 450), z("asia/vietnam", "Viêt Nam", "Asie", 350), z("asia/indonesia", "Indonésie", "Asie", 1_600),
        z("asia/nepal", "Népal", "Asie", 200), z("asia/south-korea", "Corée du Sud", "Asie", 250), z("asia/philippines", "Philippines", "Asie", 450),
        z("asia/malaysia-singapore-brunei", "Malaisie, Singapour, Brunei", "Asie", 300), z("asia/israel-and-palestine", "Israël et Palestine", "Asie", 100),
        z("asia/jordan", "Jordanie", "Asie", 40), z("asia/sri-lanka", "Sri Lanka", "Asie", 100), z("asia/cambodia", "Cambodge", "Asie", 60),
        z("asia/taiwan", "Taïwan", "Asie", 150), z("asia/kyrgyzstan", "Kirghizistan", "Asie", 50), z("asia/mongolia", "Mongolie", "Asie", 50),
        z("australia-oceania/australia", "Australie", "Océanie", 900), z("australia-oceania/new-zealand", "Nouvelle-Zélande", "Océanie", 350),
        z("australia-oceania/new-caledonia", "Nouvelle-Calédonie", "Océanie", 20), z("australia-oceania/polynesie-francaise", "Polynésie française", "Océanie", 10),
    )

    fun byId(id: String): OsmRegion? = ALL.firstOrNull { it.id == id }
}
