package com.programmesport.osmdata

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.InputStream
import kotlin.math.floor

/**
 * Base locale d'une région : données OpenStreetMap PUBLIQUES (ODbL), dans un fichier SQLite à part, jamais dans le journal
 * chiffré. Index spatial par cellules de 0,01° (≈ 1 km) : une requête de l'IA lit quelques cellules, en quelques ms.
 */
object OsmLocalSchema {
    const val VERSION = 1
    const val CELL = 0.01
    fun cell(lat: Double, lon: Double): Long = floor(lat / CELL).toLong() * 100_000L + floor(lon / CELL).toLong()

    fun create(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS meta(key TEXT PRIMARY KEY, value TEXT)")
        db.execSQL("CREATE TABLE IF NOT EXISTS places(id INTEGER PRIMARY KEY, osm TEXT, kind TEXT NOT NULL, name TEXT, lat REAL, lon REAL, cell INTEGER, " +
            "opening_hours TEXT, access TEXT, fee TEXT, extra TEXT)")
        db.execSQL("CREATE INDEX IF NOT EXISTS places_cell ON places(cell, kind)")
        db.execSQL("CREATE TABLE IF NOT EXISTS paths(id INTEGER PRIMARY KEY, osm_id INTEGER, highway TEXT, surface TEXT, sac_scale TEXT, lit TEXT, name TEXT, " +
            "cell INTEGER, min_lat REAL, min_lon REAL, max_lat REAL, max_lon REAL, length_m REAL, geometry TEXT)")
        db.execSQL("CREATE INDEX IF NOT EXISTS paths_cell ON paths(cell)")
        db.execSQL("CREATE INDEX IF NOT EXISTS paths_osm ON paths(osm_id)")
        db.execSQL("CREATE TABLE IF NOT EXISTS routes(id INTEGER PRIMARY KEY, osm_id INTEGER, route TEXT, name TEXT, ref TEXT, network TEXT, " +
            "min_lat REAL, min_lon REAL, max_lat REAL, max_lon REAL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS route_ways(route_id INTEGER, way_osm_id INTEGER, seq INTEGER)")
        db.execSQL("CREATE INDEX IF NOT EXISTS route_ways_route ON route_ways(route_id, seq)")
    }

    /** La catégorie locale d'un objet, alignée sur celles de [com.programmesport.OsmPlaces.Category] ; null s'il ne sert pas. */
    fun kind(t: Map<String, String>): String? = when {
        t["amenity"] == "drinking_water" || t["man_made"] == "water_tap" || t["natural"] == "spring" ||
            (t["amenity"] == "fountain" && t["drinking_water"] == "yes") -> "WATER"
        t["tourism"] == "caravan_site" || t["amenity"] == "sanitary_dump_station" ||
            (t["amenity"] == "parking" && t["motorhome"] in setOf("yes", "designated")) -> "VAN"
        t["tourism"] in setOf("alpine_hut", "wilderness_hut", "camp_site", "guest_house", "hostel") || t["amenity"] == "shelter" -> "LODGING"
        t["amenity"] == "toilets" -> "TOILETS"
        t["leisure"] == "track" && (t["sport"] == null || t["sport"]!!.contains("athletics") || t["sport"]!!.contains("running")) -> "TRACK"
        t["leisure"] == "pitch" && t["sport"]?.contains("athletics") == true -> "TRACK"
        t["leisure"] == "fitness_station" && t["fitness_station"] == null -> "FITNESS"
        t["leisure"] == "pitch" && t["sport"]?.let { s -> listOf("fitness", "calisthenics", "street_workout").any { it in s } } == true -> "FITNESS"
        t["leisure"] == "pitch" && t["sport"]?.contains("soccer") == true -> "PITCH"
        t["leisure"] == "stadium" -> "STADIUM"
        t["leisure"] == "park" && t["name"] != null -> "PARK"
        (t["landuse"] == "forest" || t["natural"] == "wood") && t["name"] != null -> "FOREST"
        t["natural"] == "peak" -> "PEAK"
        t["tourism"] == "viewpoint" -> "VIEWPOINT"
        t["shop"] == "bakery" -> "BAKERY"
        t["shop"] in setOf("convenience", "supermarket", "general") -> "SUPPLY"
        t["amenity"] in setOf("cafe", "bar") -> "CAFE"
        t["place"] in setOf("village", "town", "city") -> "VILLAGE"
        else -> null
    }

    val PATH_HIGHWAYS = setOf("path", "footway", "track", "cycleway", "bridleway", "steps", "pedestrian")
    fun route(t: Map<String, String>): Boolean = t["type"] == "route" && t["route"] in setOf("hiking", "foot", "running", "bicycle", "mtb")
}

/**
 * Import d'un extrait PBF en trois lectures, mémoire bornée : (1) relations balisées et leurs chemins, (2) chemins utiles
 * et leurs nœuds échantillonnés, (3) nœuds : lieux, et coordonnées des nœuds retenus. Insertions par lots dans une transaction.
 */
class OsmImporter(private val db: SQLiteDatabase, private val sampleEvery: Int = 6, private val onProgress: (Float) -> Unit = {},
    private val keepGoing: () -> Boolean = { true }) {
    data class Stats(val places: Int, val paths: Int, val routes: Int, val dataDateIso: String?)

    private class WayKeep(val id: Long, val tags: Map<String, String>, val refs: LongArray, val kind: String?, val path: Boolean)

    fun import(open: () -> InputStream, totalBytes: Long): Stats {
        OsmLocalSchema.create(db)
        // 1. Relations balisées.
        val routeRels = ArrayList<Triple<Long, Map<String, String>, LongArray>>()
        var date: String? = null
        open().use { OsmPbf.read(it, object : OsmPbf.Visitor {
            override fun header(timestampSeconds: Long?) { date = timestampSeconds?.let { java.time.Instant.ofEpochSecond(it).toString().take(10) } }
            override fun relation(id: Long, tags: Map<String, String>, memberIds: LongArray, types: IntArray, roles: List<String>) {
                if (OsmLocalSchema.route(tags)) routeRels += Triple(id, tags, memberIds.filterIndexed { i, _ -> types.getOrNull(i) == 1 }.toLongArray())
            }
            override fun block(bytesRead: Long): Boolean { onProgress(.33f * bytesRead / totalBytes.coerceAtLeast(1)); return keepGoing() }
        }) }
        val routeWays = HashSet<Long>().apply { routeRels.forEach { r -> r.third.forEach { add(it) } } }
        // 2. Chemins utiles (sentiers, lieux en surface, chemins des itinéraires balisés).
        val ways = ArrayList<WayKeep>()
        open().use { OsmPbf.read(it, object : OsmPbf.Visitor {
            override fun way(id: Long, tags: Map<String, String>, refs: LongArray) {
                val kind = OsmLocalSchema.kind(tags); val path = tags["highway"] in OsmLocalSchema.PATH_HIGHWAYS || id in routeWays
                if (kind == null && !path || refs.isEmpty()) return
                val sampled = if (kind != null && !path) refs else refs.filterIndexed { i, _ -> i % sampleEvery == 0 || i == refs.lastIndex }.toLongArray()
                ways += WayKeep(id, tags, sampled, kind, path)
            }
            override fun block(bytesRead: Long): Boolean { onProgress(.33f + .33f * bytesRead / totalBytes.coerceAtLeast(1)); return keepGoing() }
        }) }
        val wanted = ways.flatMap { w -> w.refs.asIterable() }.toLongArray().apply { sort() }.distinct().toLongArray()
        val lats = DoubleArray(wanted.size) { Double.NaN }; val lons = DoubleArray(wanted.size) { Double.NaN }
        var places = 0
        db.beginTransaction()
        try {
            // 3. Nœuds : lieux, et coordonnées des nœuds des chemins retenus.
            open().use { OsmPbf.read(it, object : OsmPbf.Visitor {
                override fun node(id: Long, lat: Double, lon: Double, tags: Map<String, String>) {
                    val i = java.util.Arrays.binarySearch(wanted, id); if (i >= 0) { lats[i] = lat; lons[i] = lon }
                    if (tags.isEmpty()) return
                    OsmLocalSchema.kind(tags)?.let { insertPlace("n$id", it, tags, lat, lon); places++ }
                }
                override fun block(bytesRead: Long): Boolean { onProgress(.66f + .3f * bytesRead / totalBytes.coerceAtLeast(1)); return keepGoing() }
            }) }
            fun point(ref: Long): Pair<Double, Double>? = java.util.Arrays.binarySearch(wanted, ref).takeIf { it >= 0 && !lats[it].isNaN() }?.let { lats[it] to lons[it] }
            var paths = 0
            for (w in ways) {
                val pts = w.refs.toList().mapNotNull { point(it) }; if (pts.isEmpty()) continue
                if (w.kind != null && !w.path) { insertPlace("w${w.id}", w.kind, w.tags, pts.map { it.first }.average(), pts.map { it.second }.average()); places++; continue }
                val length = pts.zipWithNext().sumOf { (a, b) -> com.programmesport.RouteMath.distance(com.programmesport.GeoPoint(a.first, a.second), com.programmesport.GeoPoint(b.first, b.second)) }
                db.insert("paths", null, ContentValues().apply {
                    put("osm_id", w.id); put("highway", w.tags["highway"]); put("surface", w.tags["surface"]); put("sac_scale", w.tags["sac_scale"])
                    put("lit", w.tags["lit"]); put("name", w.tags["name"]); put("cell", OsmLocalSchema.cell(pts[pts.size / 2].first, pts[pts.size / 2].second))
                    put("min_lat", pts.minOf { it.first }); put("min_lon", pts.minOf { it.second }); put("max_lat", pts.maxOf { it.first }); put("max_lon", pts.maxOf { it.second })
                    put("length_m", length); put("geometry", pts.joinToString(";") { "%.5f,%.5f".format(java.util.Locale.ROOT, it.first, it.second) })
                }); paths++
            }
            for ((id, tags, members) in routeRels) {
                val rowId = db.insert("routes", null, ContentValues().apply { put("osm_id", id); put("route", tags["route"]); put("name", tags["name"])
                    put("ref", tags["ref"]); put("network", tags["network"]) })
                members.forEachIndexed { seq, wayId -> db.insert("route_ways", null, ContentValues().apply { put("route_id", rowId); put("way_osm_id", wayId); put("seq", seq) }) }
            }
            // Emprise de chaque itinéraire, depuis ses chemins.
            db.execSQL("UPDATE routes SET min_lat=(SELECT MIN(p.min_lat) FROM route_ways rw JOIN paths p ON p.osm_id=rw.way_osm_id WHERE rw.route_id=routes.id), " +
                "min_lon=(SELECT MIN(p.min_lon) FROM route_ways rw JOIN paths p ON p.osm_id=rw.way_osm_id WHERE rw.route_id=routes.id), " +
                "max_lat=(SELECT MAX(p.max_lat) FROM route_ways rw JOIN paths p ON p.osm_id=rw.way_osm_id WHERE rw.route_id=routes.id), " +
                "max_lon=(SELECT MAX(p.max_lon) FROM route_ways rw JOIN paths p ON p.osm_id=rw.way_osm_id WHERE rw.route_id=routes.id)")
            db.insertWithOnConflict("meta", null, ContentValues().apply { put("key", "data_date"); put("value", date) }, SQLiteDatabase.CONFLICT_REPLACE)
            db.insertWithOnConflict("meta", null, ContentValues().apply { put("key", "schema"); put("value", OsmLocalSchema.VERSION.toString()) }, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
            onProgress(1f)
            return Stats(places, paths, routeRels.size, date)
        } finally { db.endTransaction() }
    }

    private fun insertPlace(osm: String, kind: String, t: Map<String, String>, lat: Double, lon: Double) {
        db.insert("places", null, ContentValues().apply {
            put("osm", osm); put("kind", kind); put("name", t["name:fr"] ?: t["name"]); put("lat", lat); put("lon", lon); put("cell", OsmLocalSchema.cell(lat, lon))
            put("opening_hours", t["opening_hours"]); put("access", t["access"]); put("fee", t["fee"])
            put("extra", listOfNotNull(t["drinking_water"]?.let { "drinking_water=$it" }, t["sport"]?.let { "sport=$it" }, t["ele"]?.let { "ele=$it" },
                t["surface"]?.let { "surface=$it" }, t["lit"]?.let { "lit=$it" }).joinToString(";"))
        })
    }

    companion object {
        fun open(file: File): SQLiteDatabase = SQLiteDatabase.openOrCreateDatabase(file, null)
    }
}

/**
 * Lecture par l'IA : les lieux d'une catégorie dans une boîte, depuis la base locale, en premier ; null si aucune base ne
 * couvre la boîte (l'outil passe alors à Overpass). Rend le même type que la recherche en ligne.
 */
class LocalOsmIndex(private val databases: () -> List<Pair<SQLiteDatabase, com.programmesport.OsmPlaces.Box>>) {
    fun covers(box: com.programmesport.OsmPlaces.Box): Boolean = databases().any { (_, b) -> b.south <= box.south && b.west <= box.west && b.north >= box.north && b.east >= box.east }

    fun places(category: com.programmesport.OsmPlaces.Category, box: com.programmesport.OsmPlaces.Box, limit: Int = 40): com.programmesport.OsmPlaces.Parse? {
        val db = databases().firstOrNull { (_, b) -> b.south <= box.south && b.west <= box.west && b.north >= box.north && b.east >= box.east }?.first ?: return null
        val kind = when (category) { com.programmesport.OsmPlaces.Category.PEAK -> "PEAK"; else -> category.name }
        // Une base construite avant l'ajout d'une catégorie (VAN, 21/11) ne la contient pas : la recherche en ligne prend le relais.
        db.rawQuery("SELECT 1 FROM places WHERE kind = ? LIMIT 1", arrayOf(kind)).use { if (!it.moveToFirst()) return null }
        val cells = ArrayList<Long>()
        var lat = floor(box.south / OsmLocalSchema.CELL); while (lat <= floor(box.north / OsmLocalSchema.CELL)) {
            var lon = floor(box.west / OsmLocalSchema.CELL); while (lon <= floor(box.east / OsmLocalSchema.CELL)) { cells += lat.toLong() * 100_000L + lon.toLong(); lon++ }; lat++ }
        if (cells.size > 4_000) return null // boîte trop grande pour une lecture rapide : la recherche en ligne la découpe
        val out = ArrayList<com.programmesport.OsmPlaces.Place>()
        db.rawQuery("SELECT osm, name, lat, lon, opening_hours, access, fee, extra FROM places WHERE kind = ? AND cell IN (${cells.joinToString(",")}) " +
            "AND lat BETWEEN ? AND ? AND lon BETWEEN ? AND ? LIMIT $limit",
            arrayOf(kind, box.south.toString(), box.north.toString(), box.west.toString(), box.east.toString())).use { c ->
            while (c.moveToNext()) {
                val name = c.getString(1) ?: "Lieu cartographié"
                val detail = listOfNotNull(c.getString(4)?.let { "Horaires : $it" }, c.getString(5)?.let { "Accès : $it" }, c.getString(6)?.let { "Payant : $it" })
                    .joinToString(" · ")
                val water = if (kind == "WATER") (c.getString(7)?.takeIf { "drinking_water=yes" in it }?.let { "Potabilité indiquée : oui." } ?: "Potabilité inconnue.") else ""
                out += com.programmesport.OsmPlaces.Place(name.take(80), kind, c.getDouble(2), c.getDouble(3), "Données détaillées hors ligne (OpenStreetMap, ODbL)", water, detail,
                    openingHours = c.getString(4)?.trim()?.take(400)?.takeIf { it.isNotEmpty() })
            }
        }
        return com.programmesport.OsmPlaces.Parse(out, 0, com.programmesport.OsmPlaces.LICENCE + " · base locale", "")
    }

    /** Un itinéraire balisé de la base : nom, référence, type, réseau, et son tracé (chemins connus, dans l'ordre). */
    data class MarkedRoute(val osmId: Long, val route: String, val name: String?, val ref: String?, val network: String?,
        val segments: List<List<com.programmesport.GeoPoint>>, val lengthM: Double)

    /** Les itinéraires balisés qui traversent la boîte ; null si aucune base ne la couvre. Les plus proches du centre d'abord. */
    fun markedRoutes(box: com.programmesport.OsmPlaces.Box, kinds: Set<String> = setOf("hiking", "foot", "running", "bicycle", "mtb"), limit: Int = 8): List<MarkedRoute>? {
        val db = databases().firstOrNull { (_, b) -> b.south <= box.south && b.west <= box.west && b.north >= box.north && b.east >= box.east }?.first ?: return null
        val cLat = (box.south + box.north) / 2; val cLon = (box.west + box.east) / 2
        val found = ArrayList<Triple<Long, Long, Array<String?>>>()
        db.rawQuery("SELECT id, osm_id, route, name, ref, network FROM routes WHERE route IN (${kinds.joinToString(",") { "'" + it.replace("'", "") + "'" }}) " +
            "AND max_lat >= ? AND min_lat <= ? AND max_lon >= ? AND min_lon <= ? " +
            "ORDER BY ABS((min_lat+max_lat)/2 - ?) + ABS((min_lon+max_lon)/2 - ?) LIMIT $limit",
            arrayOf(box.south.toString(), box.north.toString(), box.west.toString(), box.east.toString(), cLat.toString(), cLon.toString())).use { c ->
            while (c.moveToNext()) found += Triple(c.getLong(0), c.getLong(1), arrayOf(c.getString(2), c.getString(3), c.getString(4), c.getString(5)))
        }
        return found.map { (rowId, osmId, f) ->
            val segments = ArrayList<List<com.programmesport.GeoPoint>>(); var length = 0.0
            db.rawQuery("SELECT p.geometry, p.length_m FROM route_ways rw JOIN paths p ON p.osm_id = rw.way_osm_id WHERE rw.route_id = ? ORDER BY rw.seq",
                arrayOf(rowId.toString())).use { c ->
                while (c.moveToNext()) {
                    segments += c.getString(0).split(';').mapNotNull { pt -> pt.split(',').takeIf { it.size == 2 }?.let { com.programmesport.GeoPoint(it[0].toDouble(), it[1].toDouble()) } }
                    length += c.getDouble(1)
                }
            }
            MarkedRoute(osmId, f[0] ?: "hiking", f[1], f[2], f[3], segments, length)
        }
    }

    /** La base qui couvre ce point (une petite boîte autour), sinon null. */
    private fun databaseAt(lat: Double, lon: Double): SQLiteDatabase? =
        databases().firstOrNull { (_, b) -> b.south <= lat - 0.0005 && b.west <= lon - 0.0007 && b.north >= lat + 0.0005 && b.east >= lon + 0.0007 }?.first

    /**
     * Ce que la base locale sait du lieu et du chemin au plus près de ce point (lecture seule). Null si aucune base ne couvre
     * le point ; un [LocalFacts] vide si la base le couvre sans rien connaître là. Les rayons sont ceux d'un toucher du doigt.
     */
    fun facts(point: com.programmesport.GeoPoint, placeRadiusM: Double = 40.0, pathRadiusM: Double = 25.0): LocalFacts? {
        if (!point.valid()) return null
        val db = databaseAt(point.lat, point.lon) ?: return null
        val dLat = 0.00015 * (maxOf(placeRadiusM, pathRadiusM) / 15.0)
        val dLon = dLat / kotlin.math.cos(Math.toRadians(point.lat)).coerceAtLeast(0.2)
        val cells = cellsAround(point.lat - dLat, point.lat + dLat, point.lon - dLon, point.lon + dLon) ?: return null
        // Un chemin n'est rangé que dans la cellule de son milieu : on lit aussi les cellules voisines pour les chemins longs.
        val pathCells = cellsAround(point.lat - dLat - PATH_MARGIN, point.lat + dLat + PATH_MARGIN, point.lon - dLon - PATH_MARGIN, point.lon + dLon + PATH_MARGIN) ?: return null
        var place: LocalPlaceFacts? = null; var placeD = Double.MAX_VALUE
        db.rawQuery("SELECT name, kind, lat, lon, opening_hours, access, fee, extra FROM places WHERE cell IN (${cells.joinToString(",")}) " +
            "AND lat BETWEEN ? AND ? AND lon BETWEEN ? AND ?",
            arrayOf((point.lat - dLat).toString(), (point.lat + dLat).toString(), (point.lon - dLon).toString(), (point.lon + dLon).toString())).use { c ->
            while (c.moveToNext()) {
                val d = com.programmesport.RouteMath.distance(point, com.programmesport.GeoPoint(c.getDouble(2), c.getDouble(3)))
                if (d <= placeRadiusM && d < placeD) {
                    val extra = c.getString(7).orEmpty().split(';').mapNotNull { kv -> kv.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
                    place = LocalPlaceFacts(c.getString(0), c.getString(1), c.getString(4)?.trim()?.takeIf { it.isNotEmpty() },
                        c.getString(5), c.getString(6), extra["surface"], extra["lit"])
                    placeD = d
                }
            }
        }
        var path: LocalPathFacts? = null; var pathD = Double.MAX_VALUE
        db.rawQuery("SELECT highway, surface, sac_scale, lit, name, geometry FROM paths WHERE cell IN (${pathCells.joinToString(",")}) " +
            "AND max_lat >= ? AND min_lat <= ? AND max_lon >= ? AND min_lon <= ? LIMIT 400",
            arrayOf((point.lat - dLat).toString(), (point.lat + dLat).toString(), (point.lon - dLon).toString(), (point.lon + dLon).toString())).use { c ->
            while (c.moveToNext()) {
                val d = nearestVertexM(point, c.getString(5))
                if (d <= pathRadiusM && d < pathD) {
                    path = LocalPathFacts(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4)); pathD = d
                }
            }
        }
        return LocalFacts(place, path)
    }

    /**
     * Le revêtement et l'éclairage d'un tracé, d'après les chemins de la base locale. Le tracé est échantillonné tous les ~40 m ;
     * un point compte pour le chemin connu le plus proche à moins de [matchRadiusM]. Null si aucune base ne couvre tout le tracé,
     * ou si la zone est trop dense pour une lecture rapide.
     */
    fun routeSurface(points: List<com.programmesport.GeoPoint>, classifier: PathSurfaceClassifier = PathSurfaceClassifier.DEFAULT,
        matchRadiusM: Double = 20.0): RouteSurfaceReading? {
        val valid = points.filter { it.valid() }
        if (valid.size < 2) return null
        val south = valid.minOf { it.lat } - 0.0004; val north = valid.maxOf { it.lat } + 0.0004
        val west = valid.minOf { it.lon } - 0.0006; val east = valid.maxOf { it.lon } + 0.0006
        val db = databases().firstOrNull { (_, b) -> b.south <= south && b.west <= west && b.north >= north && b.east >= east }?.first ?: return null
        val cells = cellsAround(south - PATH_MARGIN, north + PATH_MARGIN, west - PATH_MARGIN, east + PATH_MARGIN) ?: return null
        // Échantillon : un point tous les ~40 m le long du tracé.
        val samples = ArrayList<com.programmesport.GeoPoint>()
        var since = Double.MAX_VALUE; var previous: com.programmesport.GeoPoint? = null
        for (p in valid) {
            since = if (previous == null) Double.MAX_VALUE else since + com.programmesport.RouteMath.distance(previous, p)
            if (since >= 40.0) { samples += p; since = 0.0 }
            previous = p
        }
        if (samples.isEmpty()) return null
        // Les sommets des chemins de la zone, rangés par cellule de ~25 m, avec leur surface et leur éclairage.
        class V(val lat: Double, val lon: Double, val surface: String?, val lit: String?)
        val grid = HashMap<Long, MutableList<V>>()
        fun key(lat: Double, lon: Double) = kotlin.math.floor(lat / 0.00025).toLong() * 1_000_000L + kotlin.math.floor(lon / 0.00035).toLong()
        var rows = 0
        db.rawQuery("SELECT surface, lit, geometry FROM paths WHERE cell IN (${cells.joinToString(",")}) AND max_lat >= ? AND min_lat <= ? AND max_lon >= ? AND min_lon <= ? LIMIT 60001",
            arrayOf(south.toString(), north.toString(), west.toString(), east.toString())).use { c ->
            while (c.moveToNext()) {
                if (++rows > 60_000) return null
                val s = c.getString(0); val lit = c.getString(1)
                c.getString(2).split(';').forEach { pt ->
                    val xy = pt.split(','); if (xy.size == 2) { val la = xy[0].toDoubleOrNull(); val lo = xy[1].toDoubleOrNull()
                        if (la != null && lo != null) grid.getOrPut(key(la, lo)) { ArrayList(2) } += V(la, lo, s, lit) } }
            }
        }
        var matched = 0; var known = 0; var unpaved = 0; var litKnown = 0; var litYes = 0
        for (p in samples) {
            var best: V? = null; var bestD = matchRadiusM
            val kl = kotlin.math.floor(p.lat / 0.00025).toLong(); val ko = kotlin.math.floor(p.lon / 0.00035).toLong()
            for (dy in -1L..1L) for (dx in -1L..1L) grid[(kl + dy) * 1_000_000L + (ko + dx)]?.forEach { v ->
                val d = com.programmesport.RouteMath.distance(p, com.programmesport.GeoPoint(v.lat, v.lon))
                if (d <= bestD) { best = v; bestD = d }
            }
            val v = best ?: continue
            matched++
            classifier.unpaved(v.surface)?.let { known++; if (it) unpaved++ }
            v.lit?.trim()?.lowercase()?.takeIf { it == "yes" || it == "no" }?.let { litKnown++; if (it == "yes") litYes++ }
        }
        val n = samples.size.toDouble()
        return RouteSurfaceReading(if (known > 0) unpaved.toDouble() / known else null, if (litKnown > 0) litYes.toDouble() / litKnown else null,
            matched / n, known / n)
    }

    private companion object { const val PATH_MARGIN = 2 * OsmLocalSchema.CELL }

    private fun cellsAround(south: Double, north: Double, west: Double, east: Double): List<Long>? {
        val cells = ArrayList<Long>()
        var lat = floor(south / OsmLocalSchema.CELL)
        while (lat <= floor(north / OsmLocalSchema.CELL)) {
            var lon = floor(west / OsmLocalSchema.CELL)
            while (lon <= floor(east / OsmLocalSchema.CELL)) { cells += lat.toLong() * 100_000L + lon.toLong(); lon++ }
            lat++
        }
        return cells.takeIf { it.size <= 4_000 }
    }

    private fun nearestVertexM(p: com.programmesport.GeoPoint, geometry: String?): Double {
        var best = Double.MAX_VALUE
        geometry?.split(';')?.forEach { pt ->
            val xy = pt.split(','); if (xy.size == 2) { val la = xy[0].toDoubleOrNull(); val lo = xy[1].toDoubleOrNull()
                if (la != null && lo != null) best = minOf(best, com.programmesport.RouteMath.distance(p, com.programmesport.GeoPoint(la, lo))) }
        }
        return best
    }
}