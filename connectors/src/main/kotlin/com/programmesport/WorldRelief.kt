package com.programmesport

/** Enchaîne les lectures décidées par [ReliefMachine]. Un échec réseau remonte et n'enregistre pas de trous. */
class WorldRelief(
    private val ign: suspend (List<GeoPoint>) -> List<Double?>,
    private val fetch: suspend (url: String, range: String?) -> ReliefBlob,
) {
    suspend fun cells(points: List<GeoPoint>, fetchedOn: String): List<CellAltitude> {
        val machine = ReliefMachine(points, fetchedOn)
        var reply: ReliefReply? = null
        while (true) {
            when (val ask = machine.step(reply)) {
                is ReliefAsk.Ready -> return ask.cells
                is ReliefAsk.Ign -> {
                    val values = ign(ask.indexes.map { points[it] })
                    require(values.size == ask.indexes.size) { "Réponse d'altitude incomplète. Aucune grille n'est enregistrée." }
                    reply = ReliefReply.Ign(values)
                }
                is ReliefAsk.Http -> reply = ReliefReply.Http(ask.id, fetch(ask.url, ask.range))
            }
        }
    }
}

/** Une recherche Overpass, sans cache en clair et sans second essai immédiat. */
class OsmSearch(private val get: suspend (String) -> String) {
    suspend fun lookup(box: OsmPlaces.Box, fetchedOn: String): OsmPlaces.Parse = try {
        OsmPlaces.parse(get(OsmPlaces.url(box)), fetchedOn)
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        OsmPlaces.Parse(emptyList(), 0, OsmPlaces.LICENCE, OsmPlaces.FAILURE_FR, failed = true)
    }

    /** Une seule catégorie (étape d'itinéraire demandée à l'Assistant), même contrat : un échec ne place aucun lieu. */
    /** Une catégorie, instance principale puis instance de secours ; un échec des deux ne place aucun lieu. */
    suspend fun lookup(box: OsmPlaces.Box, category: OsmPlaces.Category, fetchedOn: String, country: String? = null): OsmPlaces.Parse {
        for (host in OsmPlaces.HOSTS) {
            try { return OsmPlaces.parse(get(OsmPlaces.categoryUrl(box, category, country, host)), fetchedOn) }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { /* instance suivante */ }
        }
        return OsmPlaces.Parse(emptyList(), 0, OsmPlaces.LICENCE, OsmPlaces.FAILURE_FR, failed = true)
    }
}
