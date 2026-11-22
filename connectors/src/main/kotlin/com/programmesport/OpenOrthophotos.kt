package com.programmesport

import java.net.URI

/**
 * Photos aériennes nationales ouvertes (10 à 60 cm), assemblées en mosaïque sous l'IGN et au-dessus de Sentinel-2 :
 * une imagerie gratuite qui rivalise avec les offres payantes là où les États publient leurs orthophotos.
 * Chaque source ne se charge que dans son emprise ([bounds]) ; ailleurs, l'imagerie mondiale reste visible.
 */
object OpenOrthophotos {
    data class Source(
        val id: String, val countryFr: String, val template: String, val host: String, val pathPrefix: String,
        /** ouest, sud, est, nord */
        val bounds: DoubleArray, val maxzoom: Int, val tms: Boolean = false, val creditFr: String,
    )

    val ALL = listOf(
        Source("ortho-us", "États-Unis", "https://basemap.nationalmap.gov/arcgis/rest/services/USGSImageryOnly/MapServer/tile/{z}/{y}/{x}",
            "basemap.nationalmap.gov", "/arcgis/rest/services/USGSImageryOnly/MapServer/tile/", doubleArrayOf(-125.0, 24.4, -66.9, 49.4), 16,
            creditFr = "USGS National Map"),
        Source("ortho-es", "Espagne", "https://tms-pnoa-ma.idee.es/1.0.0/pnoa-ma/{z}/{x}/{y}.jpeg",
            "tms-pnoa-ma.idee.es", "/1.0.0/pnoa-ma/", doubleArrayOf(-9.4, 35.9, 4.4, 43.8), 18, tms = true, creditFr = "PNOA © IGN España"),
        Source("ortho-nl", "Pays-Bas", "https://service.pdok.nl/hwh/luchtfotorgb/wmts/v1_0/Actueel_orthoHR/EPSG:3857/{z}/{x}/{y}.jpeg",
            "service.pdok.nl", "/hwh/luchtfotorgb/wmts/v1_0/Actueel_orthoHR/EPSG:3857/", doubleArrayOf(3.2, 50.7, 7.3, 53.6), 18, creditFr = "PDOK Luchtfoto"),
        Source("ortho-de-nw", "Rhénanie-du-Nord–Westphalie", "https://www.wmts.nrw.de/geobasis/wmts_nw_dop/tiles/nw_dop/EPSG_3857_16/{z}/{x}/{y}.jpeg",
            "www.wmts.nrw.de", "/geobasis/wmts_nw_dop/tiles/nw_dop/EPSG_3857_16/", doubleArrayOf(5.8, 50.3, 9.5, 52.6), 18, creditFr = "Geobasis NRW"),
        Source("ortho-at", "Autriche", "https://mapsneu.wien.gv.at/basemap/bmaporthofoto30cm/normal/google3857/{z}/{y}/{x}.jpeg",
            "mapsneu.wien.gv.at", "/basemap/bmaporthofoto30cm/normal/google3857/", doubleArrayOf(9.5, 46.3, 17.2, 49.1), 18, creditFr = "basemap.at"),
        Source("ortho-ch", "Suisse", "https://wmts.geo.admin.ch/1.0.0/ch.swisstopo.swissimage/default/current/3857/{z}/{x}/{y}.jpeg",
            "wmts.geo.admin.ch", "/1.0.0/ch.swisstopo.swissimage/default/current/3857/", doubleArrayOf(5.9, 45.8, 10.5, 47.85), 18, creditFr = "swisstopo SWISSIMAGE"),
    )

    private val tail = Regex("([0-9]{1,2})/([0-9]{1,7})/([0-9]{1,7})(\\.jpe?g)?")

    /** Une tuile d'une des sources, sans requête ni autre chemin : liste blanche par hôte et préfixe exacts. */
    fun tile(uri: URI): Boolean {
        if (uri.scheme != "https" || uri.rawQuery != null || uri.port !in setOf(-1, 443)) return false
        val path = uri.path ?: return false
        val source = ALL.firstOrNull { it.host == uri.host && path.startsWith(it.pathPrefix) } ?: return false
        val m = tail.matchEntire(path.removePrefix(source.pathPrefix)) ?: return false
        val zoom = m.groupValues[1].toInt()
        val a = m.groupValues[2].toLong(); val b = m.groupValues[3].toLong()
        return zoom in 0..19 && a in 0 until (1L shl zoom) && b in 0 until (1L shl zoom)
    }

    /** Sources dont l'emprise touche la vue, pour les crédits. */
    fun creditsAround(lat: Double, lon: Double): List<String> =
        ALL.filter { lon in it.bounds[0]..it.bounds[2] && lat in it.bounds[1]..it.bounds[3] }.map { it.creditFr }
}
