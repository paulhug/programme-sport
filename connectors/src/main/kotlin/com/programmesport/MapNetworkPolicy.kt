package com.programmesport

import java.net.URI
import java.net.URL

enum class MapChannel { ROUTING, TILE, RELIEF, PLACES, OSM_EXTRACT }

object MapNetworkPolicy {
    // photon.komoot.io : recherche mondiale de lieux (OpenStreetMap, sans clé). Absente jusqu’au 20/11, elle était refusée en silence.
    private val routing = setOf("data.geopf.fr", "brouter.de", "photon.komoot.io")
    private val tiles = setOf("data.geopf.fr", "tile.openstreetmap.org")
    private val copernicusPath =
        Regex("/(Copernicus_DSM_COG_10_[NS]\\d{2}_00_[EW]\\d{3}_00_DEM)/(Copernicus_DSM_COG_10_[NS]\\d{2}_00_[EW]\\d{3}_00_DEM)\\.tif")
    private val terrariumPath = Regex("/terrarium/(\\d{1,2})/(\\d{1,7})/(\\d{1,7})\\.png")

    fun url(value: String, tile: Boolean = false): URL = url(value, if (tile) MapChannel.TILE else MapChannel.ROUTING)

    fun url(value: String, channel: MapChannel): URL {
        require(value.length <= 32768 && value.none { it.code < 33 || it == '\\' }) {
            "Adresse réseau invalide"
        }
        val uri = URI(value)
        require(
            uri.scheme == "https" &&
                allowed(uri, channel) &&
                uri.rawUserInfo == null &&
                uri.fragment == null &&
                uri.port in setOf(-1, 443)
        ) {
            "Adresse réseau non autorisée"
        }
        return uri.toURL()
    }

    private fun allowed(uri: URI, channel: MapChannel): Boolean = when (channel) {
        MapChannel.ROUTING -> uri.host in routing
        MapChannel.TILE -> uri.host in tiles || terrainTile(uri) || overlayTile(uri) || satelliteTile(uri) || OpenOrthophotos.tile(uri)
        MapChannel.RELIEF -> relief(uri)
        MapChannel.PLACES -> places(uri)
        MapChannel.OSM_EXTRACT -> osmExtract(uri)
    }

    /** Module « Données détaillées » : seulement les extraits régionaux Geofabrik du catalogue (.osm.pbf et sa somme .md5), « -latest » ou daté (redirection 301 de Geofabrik). */
    private val extractPath = Regex("/((?:africa|asia|australia-oceania|central-america|europe|north-america|south-america|russia)/[a-z-]+(/[a-z-]+)?)-(latest|[0-9a-z]{1,24}(-[0-9a-z]{1,24})?)\\.osm\\.pbf(\\.md5)?")
    /** Disposition 2026 de Geofabrik (recette S21+) : la redirection mène à /<région>/<dernier segment>-latest.osm.pbf(.md5). */
    private val nestedPath = Regex("/((?:africa|asia|australia-oceania|central-america|europe|north-america|south-america|russia)/[a-z-]+(?:/[a-z-]+)?)/([a-z-]+)-(latest|[0-9a-z]{1,24}(-[0-9a-z]{1,24})?)\\.osm\\.pbf(\\.md5)?")
    private fun osmExtract(uri: URI): Boolean {
        // Hôte du catalogue, ou un sous-domaine du même éditeur (miroir ou CDN vers lequel Geofabrik redirige).
        val host = uri.host ?: return false
        if ((host != com.programmesport.osmdata.OsmModules.HOST && !host.endsWith(".geofabrik.de")) || uri.rawQuery != null) return false
        val path = uri.path ?: ""
        val flat = extractPath.matchEntire(path)?.groupValues?.get(1)
        val nested = nestedPath.matchEntire(path)?.groupValues?.takeIf { it[1].substringAfterLast('/') == it[2] }?.get(1)
        return listOfNotNull(flat, nested).any { com.programmesport.osmdata.OsmRegionCatalog.byId(it) != null }
    }

    /** Tuiles d'altitude mondiales libres (Terrarium, AWS Open Data) pour le relief 3D et l'ombrage, partout. */
    const val TERRAIN_TILES = "https://s3.amazonaws.com/elevation-tiles-prod/terrarium/{z}/{x}/{y}.png"
    private val terrainPath = Regex("/elevation-tiles-prod/terrarium/([0-9]{1,2})/([0-9]{1,6})/([0-9]{1,6})\\.png")
    fun terrainTile(uri: URI): Boolean = uri.host == "s3.amazonaws.com" && uri.rawQuery == null &&
        terrainPath.matchEntire(uri.path ?: "")?.destructured?.let { (z, x, y) ->
            val zoom = z.toInt(); zoom in 0..15 && x.toInt() in 0 until (1 shl zoom) && y.toInt() in 0 until (1 shl zoom)
        } == true

    /** Imagerie satellite mondiale sans nuages (Sentinel-2 cloudless 2020, EOX, CC BY-NC-SA 4.0), sous les photos IGN. */
    const val SATELLITE_TILES = "https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless-2020_3857/default/g/{z}/{y}/{x}.jpg"
    private val satellitePath = Regex("/wmts/1\\.0\\.0/s2cloudless-2020_3857/default/g/([0-9]{1,2})/([0-9]{1,6})/([0-9]{1,6})\\.jpg")
    fun satelliteTile(uri: URI): Boolean = uri.host == "tiles.maps.eox.at" && uri.rawQuery == null &&
        satellitePath.matchEntire(uri.path ?: "")?.destructured?.let { (z, y, x) ->
            val zoom = z.toInt(); zoom in 0..16 && x.toLong() in 0 until (1L shl zoom) && y.toLong() in 0 until (1L shl zoom)
        } == true

    /** Surcouches thématiques complètes, monde entier, très fournies en Europe : vélo (CyclOSM), randonnée et VTT (Waymarked Trails). */
    const val CYCLE_TILES = "https://a.tile-cyclosm.openstreetmap.fr/cyclosm-lite/{z}/{x}/{y}.png"
    const val HIKING_TILES = "https://tile.waymarkedtrails.org/hiking/{z}/{x}/{y}.png"
    const val MTB_TILES = "https://tile.waymarkedtrails.org/mtb/{z}/{x}/{y}.png"
    const val SKI_TILES = "https://tile.waymarkedtrails.org/slopes/{z}/{x}/{y}.png"
    const val CYCLE_ROUTE_TILES = "https://tile.waymarkedtrails.org/cycling/{z}/{x}/{y}.png"
    private val overlayPath = Regex("/(cyclosm-lite|hiking|mtb|slopes|cycling)/([0-9]{1,2})/([0-9]{1,7})/([0-9]{1,7})\\.png")
    fun overlayTile(uri: URI): Boolean {
        if (uri.rawQuery != null) return false
        val m = overlayPath.matchEntire(uri.path ?: "") ?: return false
        val (kind, z, x, y) = m.destructured
        val hostOk = (kind == "cyclosm-lite" && uri.host == "a.tile-cyclosm.openstreetmap.fr") ||
            (kind != "cyclosm-lite" && uri.host == "tile.waymarkedtrails.org")
        val zoom = z.toInt()
        return hostOk && zoom in 0..18 && x.toLong() in 0 until (1L shl zoom) && y.toLong() in 0 until (1L shl zoom)
    }

    private fun relief(uri: URI): Boolean {
        if (uri.rawQuery != null) return false
        val path = uri.path ?: return false
        return when (uri.host) {
            CopernicusDem.HOST -> {
                val match = copernicusPath.matchEntire(path) ?: return false
                match.groupValues[1] == match.groupValues[2]
            }
            Terrarium.HOST -> {
                val match = terrariumPath.matchEntire(path) ?: return false
                match.groupValues[1].toInt() in 0..15
            }
            else -> false
        }
    }

    private fun places(uri: URI): Boolean {
        if (uri.host !in OsmPlaces.HOSTS || uri.path != "/api/interpreter") return false
        val query = uri.rawQuery ?: return false
        return query.startsWith("data=") && query.length <= 8_000
    }
}
