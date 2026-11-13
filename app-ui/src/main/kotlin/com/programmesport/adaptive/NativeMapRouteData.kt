package com.programmesport.adaptive

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RunningRoute

/** Geometry-only input: route names, advice, recording ticks and camera movement do not re-encode a route. */
internal data class NativeMapRouteData(
    val route: List<List<GeoPoint>>,
    val alternatives: List<List<GeoPoint>>,
    val origin: GeoPoint?,
    val venue: GeoPoint?,
    val waypoints: List<GeoPoint>,
) {
    companion object {
        fun read(route: RunningRoute?, alternatives: List<RunningRoute>, showAll: Boolean,
            origin: GeoPoint?, venue: GeoPoint?, waypoints: List<GeoPoint>) = NativeMapRouteData(
            route?.let(RouteMath::segments).orEmpty(),
            if (showAll) alternatives.filter { it.id != route?.id }.flatMap(RouteMath::segments) else emptyList(),
            origin,venue,waypoints)
    }
}

/** A bounded cache of the five route sources, used only off Main. No geography survives its native view owner. */
internal class NativeMapRouteEncoder {
    private data class Entry(val key: Any?, val json: String)
    private val previous = mutableMapOf<String, Entry>()
    @Synchronized fun prepare(data: NativeMapRouteData, checkActive: () -> Unit = {}): Map<String,String> {
        fun encoded(id: String, key: Any?, encode: () -> String): Pair<String,String> {
            checkActive()
            val old = previous[id]
            if (old != null && old.key == key) return id to old.json
            val json = encode()
            checkActive()
            previous[id] = Entry(key,json)
            return id to json
        }
        return linkedMapOf(
            encoded("route",data.route) { mapRouteSegmentsJson(data.route,checkActive) },
            encoded("alternatives",data.alternatives) { mapRouteSegmentsJson(data.alternatives,checkActive) },
            encoded("origin",data.origin) { mapPointsJson(listOfNotNull(data.origin)) },
            encoded("venue",data.venue) { mapPointsJson(listOfNotNull(data.venue)) },
            encoded("waypoints",data.waypoints) { mapPointsJson(data.waypoints) },
        )
    }
}

/** Native writes are deduplicated per actual Style instance, never by route id or style JSON equality. */
internal class NativeMapSourcePublication {
    private var owner: Any? = null
    private val previous = mutableMapOf<String,String>()
    fun publish(style: Any, sources: Map<String,String>, write: (String,String) -> Unit) {
        if (owner !== style) { owner=style;previous.clear() }
        sources.forEach { (id,json) ->
            if (previous[id] != json) {
                write(id,json)
                previous[id]=json
            }
        }
    }
}
