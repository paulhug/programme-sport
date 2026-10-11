package com.programmesport.place

import com.programmesport.GeoPoint
import com.programmesport.place.PlaceSearch.Candidate
import com.programmesport.place.PlaceSearch.Category

/**
 * Orchestrateur de recherche de lieux SANS coût récurrent (candidat pour Work, aucune UI) :
 * - index GeoNames hors ligne toujours interrogé (monde) ;
 * - IGN en ligne pour la France si un transport est fourni et répond (transport = Work ; tests = rejeu) ;
 * - IGN fait autorité en France : quand IGN a répondu, les entrées GeoNames FRANÇAISES ne sont pas montrées (choix de
 *   source, pas d'identité) mais prêtent leur population à la commune IGN de même nom ET de même code INSEE de contenance ;
 * - fusions entre sources seulement par identifiant explicite (PlaceMerge) ;
 * - jeton de requête : une réponse arrivée après une nouvelle saisie n'est jamais publiée ;
 * - placement manuel toujours proposé, y compris sans résultat ni réseau.
 */
class WorldPlaceSearch(private val offlinePacks: List<GeoNamesIndex>, private val ign: ((String) -> String?)? = null,
                       private val addressPacks: List<OsmAddressPack> = emptyList()) {
    constructor(offline: GeoNamesIndex?, ign: ((String) -> String?)? = null) : this(listOfNotNull(offline), ign)
    private val offline: List<GeoNamesIndex>? = offlinePacks.ifEmpty { null }
    enum class Mode { ONLINE_FR_AND_OFFLINE, OFFLINE_ONLY, NO_SOURCE }

    data class Response(
        val token: Long, val query: String, val mode: Mode, val groups: List<PlaceSearch.Group>,
        val possibleDuplicates: List<PlaceMerge.PossibleDuplicate>, val notesFr: List<String>, val attributionsFr: List<String>,
        /** Toujours vrai : la personne peut placer le point à la main. */
        val manualPlacementOffered: Boolean = true,
    ) {
        /** Codes stables (contrat Claude) des messages ci-dessus. */
        val codes: List<com.programmesport.messages.OutdoorMessage> get() = com.programmesport.messages.OutdoorMessage.codes(notesFr)
    }

    private var latest = 0L

    /** Démarre une requête ; renvoie son jeton. */
    @Synchronized fun begin(): Long = ++latest
    @Synchronized fun isCurrent(token: Long) = token == latest

    fun search(query: String, token: Long = begin(), around: GeoPoint? = null, limit: Int = 15): Response {
        val notes = mutableListOf<String>()
        val geo = addressPacks.flatMap { it.find(query, limit) } + offline.orEmpty().flatMap { it.find(query, limit * 2) }.distinctBy { it.sourceId ?: "${it.name}@${it.point}" }
        val ignText = ign?.let { t -> try { t(query) } catch (e: Exception) { null } }
        val ignCands = ignText?.let { txt -> try { PlaceSearch.fromIgnSearch(txt) } catch (e: RuntimeException) { notes += "Réponse IGN illisible : ignorée."; null } }
        val mode = when { ignCands != null -> Mode.ONLINE_FR_AND_OFFLINE; offline != null -> Mode.OFFLINE_ONLY; else -> Mode.NO_SOURCE }
        if (ign != null && ignCands == null) notes += "Recherche IGN indisponible : résultats hors ligne seulement (villes et localités, pas d'adresses)."
        if (offline == null) notes += "Index hors ligne absent : recherche limitée à la France en ligne."
        val geoShown = if (ignCands != null) geo.filter { !it.countryCode.equals("FR", true) } else geo
        // Population prêtée : même nom normalisé ET code INSEE de contenance = code commune IGN (lien explicite, pas proximité).
        val enrichedIgn = ignCands.orEmpty().map { c ->
            if (c.category != Category.COMMUNE || c.population != null || c.communeCode == null) c
            else geo.firstOrNull { g -> g.containingCommuneCode == c.communeCode && PlaceSearch.normalize(g.name) == PlaceSearch.normalize(c.name) }
                ?.let { g -> c.copy(population = g.population) } ?: c
        }
        val merged = PlaceMerge.merge(query, enrichedIgn, emptyList(), around, geonames = geoShown)
        // Classement final : rang PlaceSearch conservé, sauf entre communes EXACTES où la population connue départage
        // (Paris France avant Paris Texas ; Genève Suisse avant le lieu-dit Genève de l'Aveyron, qui n'est pas une commune).
        fun pop(g: PlaceSearch.Group) = g.members.mapNotNull { it.population }.maxOrNull() ?: -1
        val exactCommunes = merged.groups.filter { it.match == PlaceSearch.Match.EXACT && it.representative.category == Category.COMMUNE }.sortedByDescending(::pop)
        val ordered = if (around == null) exactCommunes + merged.groups.filter { it !in exactCommunes } else merged.groups
        if (ordered.isEmpty()) notes += "Aucun résultat : placez le point directement sur la carte."
        else if (ordered.none { it.match == PlaceSearch.Match.EXACT }) PlaceSearch.noExactNoteFr(query, ordered)?.let { notes += it }
        if (ignCands != null && geoShown.isEmpty() && ordered.isNotEmpty()) notes += "Résultats limités à la France (IGN)."
        return Response(token, query, mode, ordered.take(limit), merged.possibleDuplicates, notes + merged.notesFr, merged.attributionsFr)
    }

    /** Publication : seulement si aucune saisie plus récente n'a commencé. */
    fun publishable(r: Response) = isCurrent(r.token)
}
