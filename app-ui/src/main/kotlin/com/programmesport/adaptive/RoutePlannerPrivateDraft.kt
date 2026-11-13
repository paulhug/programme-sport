package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.*
import kotlinx.serialization.encodeToString

/** Owned by AppModel, never SavedStateHandle/Bundle. Rotation retains edits; process death does not. */
internal class RoutePlannerPrivateDraft {
    var current by mutableStateOf(Fields())
        private set
    var pendingAssistantRequest by mutableStateOf<AssistantRequest?>(null)
        private set

    data class AssistantRequest(val request:RouteRequest,val originLabel:String) {
        override fun toString()="AssistantRequest(REDACTED)"
    }

    /** Manual place choices only. Never persisted, never promoted to a GPS fix. */
    fun offerAssistantRequest(request:RouteRequest,originLabel:String) {
        pendingAssistantRequest=AssistantRequest(request.copy(waypoints=request.waypoints.toList()),originLabel.take(240))
    }

    fun consumeAssistantRequest(planned:RouteRequest?,selected:RunningRoute?,currentRouteIds:Set<String>):AssistantRequest? {
        val offered=pendingAssistantRequest ?: return null
        pendingAssistantRequest=null
        if(planned!=offered.request || selected==null || selected.id !in currentRouteIds ||
            RouteFreshness.publishable(selected,RouteFreshness.Request(offered.request.origin,offered.request.waypoints,
                offered.request.shape,offered.request.travel))==null) {
            current.assistantTransferIssue.value="Cette proposition n’est plus actuelle. Choisis à nouveau le départ avant de calculer ou de démarrer."
            return null
        }
        current.applyAssistantRequest(offered)
        return offered
    }

    /** An explicit manual departure supersedes an unconsumed Assistant offer, only in its own draft. */
    fun confirmManualDeparture(expected:Fields):Boolean {
        if(current!==expected)return false
        pendingAssistantRequest=null;current.assistantTransferIssue.value=null
        return true
    }

    /** Data reset replaces the complete draft, including undo and GPS provenance. */
    fun clear() { pendingAssistantRequest=null;current = Fields(seeded = true) }

    class Fields(private var seeded: Boolean = false) {
        val map = RoutePlannerMapState()
        val assistantTransferIssue = mutableStateOf<String?>(null)
        fun permitsAutomaticDeparture(hasPendingAssistantRequest:Boolean):Boolean =
            !hasPendingAssistantRequest && assistantTransferIssue.value==null &&
                !departureManuallyCleared.value && lat.value.isBlank() && lon.value.isBlank()
        val query = mutableStateOf("")
        val lat = mutableStateOf("")
        val lon = mutableStateOf("")
        val startLabel = mutableStateOf("")
        val venueLat = mutableStateOf("")
        val venueLon = mutableStateOf("")
        val venueLabel = mutableStateOf("")
        val recentPlacesJson = mutableStateOf("[]")
        val stopsJson = mutableStateOf("[]")
        val undoStopsJson = mutableStateOf<String?>(null)
        val gpsWaypointsJson = mutableStateOf("[]")
        val originFromGps = mutableStateOf(false)
        val departureManuallyCleared = mutableStateOf(false)
        val originWaypointId = mutableStateOf(java.util.UUID.randomUUID().toString())
        val editingStopId = mutableStateOf<String?>(null)
        val searchingStop = mutableStateOf<Int?>(null)
        val openedSavedRoute = mutableStateOf<String?>(null)
        val openedSavedRequest = mutableLongStateOf(-1L)
        val openedControllerOwner = mutableStateOf<String?>(null)

        /** CAS against live RAM, not a captured composition's waypoint list. */
        fun commitStops(change:RouteWaypointChange):Boolean {
            val live=Codec.json.decodeFromString<List<RouteWaypoint>>(stopsJson.value)
            if(change.before!=live || change.before==change.after)return false
            stopsJson.value=Codec.json.encodeToString(change.after)
            undoStopsJson.value=Codec.json.encodeToString(change)
            return true
        }

        fun applyAssistantRequest(offered:AssistantRequest) {
            seeded=true
            assistantTransferIssue.value=null
            val request=offered.request
            lat.value=request.origin.lat.toString();lon.value=request.origin.lon.toString()
            startLabel.value=offered.originLabel
            venueLat.value=request.venue?.lat?.toString().orEmpty();venueLon.value=request.venue?.lon?.toString().orEmpty()
            venueLabel.value=if(request.venue==null)"" else "Terrain choisi pour ce parcours"
            stopsJson.value=Codec.json.encodeToString(request.waypoints)
            query.value="";undoStopsJson.value=null;editingStopId.value=null;searchingStop.value=null
            gpsWaypointsJson.value="[]";originFromGps.value=false;departureManuallyCleared.value=false
            originWaypointId.value=java.util.UUID.randomUUID().toString()
            openedSavedRoute.value=null;openedSavedRequest.longValue=-1L;openedControllerOwner.value=null
        }

        fun seed(settings: Settings) {
            if (seeded) return
            seeded = true
            lat.value = settings.departure?.lat?.toString().orEmpty()
            lon.value = settings.departure?.lon?.toString().orEmpty()
            startLabel.value = settings.departureLabel.orEmpty()
        }
    }
}
