package com.programmesport.place

import com.programmesport.GeoPoint

/**
 * Parcours « chercher une ville → la voir sur la carte → repère provisoire → placement précis → confirmer ».
 * Machine d'état pure (réducteur) : la navigation sur la carte ne confirme jamais rien ; un point approximatif
 * (commune, lieu-dit, voie) ne peut pas devenir le point final sans placement par la personne.
 */
object PlacementFlow {
    enum class Phase { IDLE, RESULTS, LOCATED, ADJUSTING, CONFIRMED }
    enum class Basis { USER_PLACED, PRECISE_RESULT }

    data class Provisional(val point: GeoPoint, val precision: PlaceSearch.Precision, val fromGroup: String)
    data class Confirmed(val point: GeoPoint, val basis: Basis, val fromGroup: String?, val labelFr: String)

    data class State(
        val phase: Phase = Phase.IDLE, val query: String = "", val results: List<PlaceSearch.Group> = emptyList(),
        val selected: PlaceSearch.Group? = null, val provisional: Provisional? = null, val userPoint: GeoPoint? = null,
        /** Seule valeur à enregistrer. Survit à une nouvelle recherche tant qu'aucune autre confirmation n'a lieu. */
        val confirmed: Confirmed? = null, val mapCenter: GeoPoint? = null,
    )

    sealed interface Event {
        data class Results(val query: String, val groups: List<PlaceSearch.Group>) : Event
        data class Select(val groupId: String) : Event
        /** Déplacement/zoom de la carte : ne change ni repère, ni confirmation. */
        data class Browse(val center: GeoPoint) : Event
        /** Appui long / glisser du repère : placement par la personne. */
        data class Place(val point: GeoPoint) : Event
        data object Confirm : Event
        data object Cancel : Event
    }

    data class Outcome(val state: State, val refusalFr: String? = null)

    fun reduce(s: State, e: Event): Outcome = when (e) {
        is Event.Results -> Outcome(s.copy(phase = Phase.RESULTS, query = e.query, results = e.groups, selected = null, provisional = null, userPoint = null))
        is Event.Select -> {
            val g = s.results.firstOrNull { it.id == e.groupId }
            if (g == null) Outcome(s, "Résultat inconnu")
            else Outcome(s.copy(phase = Phase.LOCATED, selected = g, provisional = Provisional(g.representative.point, g.representative.precision, g.id), userPoint = null, mapCenter = g.representative.point))
        }
        is Event.Browse -> Outcome(s.copy(mapCenter = e.center))
        is Event.Place -> if (!e.point.valid()) Outcome(s, "Point invalide") else
            Outcome(s.copy(phase = Phase.ADJUSTING, userPoint = e.point))
        Event.Confirm -> when {
            s.userPoint != null -> Outcome(s.copy(phase = Phase.CONFIRMED,
                confirmed = Confirmed(s.userPoint, Basis.USER_PLACED, s.selected?.id, s.selected?.titleFr ?: "Point placé sur la carte")))
            s.provisional != null && s.provisional.precision in setOf(PlaceSearch.Precision.ADDRESS, PlaceSearch.Precision.FEATURE) ->
                Outcome(s.copy(phase = Phase.CONFIRMED, confirmed = Confirmed(s.provisional.point, Basis.PRECISE_RESULT, s.selected?.id, s.selected!!.titleFr)))
            s.provisional != null -> Outcome(s, "Position approximative (${s.selected?.representative?.category?.fr}) : placez le point précisément sur la carte avant de confirmer")
            else -> Outcome(s, "Rien à confirmer")
        }
        Event.Cancel -> Outcome(s.copy(phase = if (s.confirmed != null) Phase.CONFIRMED else Phase.IDLE, selected = null, provisional = null, userPoint = null))
    }
}
