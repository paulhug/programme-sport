package com.programmesport

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Lecture de nouveauté d'un parcours, renvoyée À CÔTÉ de [RunningRoute] : rien n'est persisté,
 * aucun champ sérialisé n'est ajouté au parcours. [newShare] est comprise entre 0.0 et 1.0.
 */
data class NoveltyReading(val routeId: String, val newShare: Double)

/**
 * Grille spatiale (en mètres, projection locale) des passages déjà parcourus. Construite par
 * [RouteNovelty.index], interrogée par [RouteNovelty.newShare]. Immuable après construction.
 * Le stockage est à adressage ouvert sur tableaux primitifs : pas d'objet par point.
 */
class NoveltyIndex internal constructor(
    internal val cellMeters: Double,
    private var keys: LongArray,
    private var heads: IntArray,
    private var lats: DoubleArray,
    private var lons: DoubleArray,
    private var next: IntArray,
    private var size: Int,
    private var cells: Int,
) {
    /** Nombre de points échantillonnés retenus (après densification et dédoublonnage). */
    val pointCount: Int get() = size

    /** Aucun passage connu : tout parcours est entièrement nouveau. */
    val isEmpty: Boolean get() = size == 0

    internal companion object {
        const val EMPTY = -1
        private const val MASK = 0xFFFFFFFFL

        fun create(cellMeters: Double) = NoveltyIndex(
            cellMeters, LongArray(1024) { Long.MIN_VALUE }, IntArray(1024) { EMPTY },
            DoubleArray(1024), DoubleArray(1024), IntArray(1024), 0, 0,
        )

        fun key(row: Int, col: Int): Long = (row.toLong() shl 32) or (col.toLong() and MASK)
    }

    private fun slot(key: Long): Int {
        var h = (key * -0x61c8864680b583ebL).let { it xor (it ushr 29) }.toInt() and (keys.size - 1)
        while (keys[h] != Long.MIN_VALUE && keys[h] != key) h = (h + 1) and (keys.size - 1)
        return h
    }

    /** Tête de la liste de points de la cellule, ou [EMPTY]. */
    internal fun head(row: Int, col: Int): Int {
        val k = key(row, col)
        val s = slot(k)
        return if (keys[s] == k) heads[s] else EMPTY
    }

    internal fun lat(i: Int) = lats[i]
    internal fun lon(i: Int) = lons[i]
    internal fun after(i: Int) = next[i]

    /** Ajoute le point sauf si un point déjà retenu de la même cellule est à moins de [dedupM]. */
    internal fun add(lat: Double, lon: Double, dedupM: Double) {
        val row = RouteNovelty.row(lat, cellMeters)
        val col = RouteNovelty.col(lat, lon, row, cellMeters)
        val k = key(row, col)
        var s = slot(k)
        if (keys[s] == k) {
            var i = heads[s]
            val limit = dedupM * dedupM
            while (i != EMPTY) {
                if (RouteNovelty.squaredMeters(lat, lon, lats[i], lons[i]) < limit) return
                i = next[i]
            }
        } else {
            if ((cells + 1) * 2 > keys.size) {
                grow()
                s = slot(k)
            }
            keys[s] = k
            heads[s] = EMPTY
            cells++
        }
        if (size == lats.size) {
            val n = size * 2
            lats = lats.copyOf(n)
            lons = lons.copyOf(n)
            next = next.copyOf(n)
        }
        lats[size] = lat
        lons[size] = lon
        next[size] = heads[s]
        heads[s] = size
        size++
    }

    private fun grow() {
        val oldKeys = keys
        val oldHeads = heads
        keys = LongArray(oldKeys.size * 2) { Long.MIN_VALUE }
        heads = IntArray(oldKeys.size * 2) { EMPTY }
        for (i in oldKeys.indices) {
            if (oldKeys[i] == Long.MIN_VALUE) continue
            val s = slot(oldKeys[i])
            keys[s] = oldKeys[i]
            heads[s] = oldHeads[i]
        }
    }
}

/**
 * Nouveauté d'un parcours d'après l'historique GPS. Fonctions pures, sans réseau, sans état.
 *
 * - [index] : grille des points déjà parcourus ; chaque segment est densifié tous les 10 m.
 * - [newShare] : part de la longueur du parcours située à plus de `toleranceMeters` de tout
 *   passage ancien (0.0 = déjà tout parcouru, 1.0 = entièrement nouveau).
 */
object RouteNovelty {
    private const val METERS_PER_DEGREE = 111_194.9266 // 2π·R/360 avec R = RouteMath.EARTH_M
    const val DENSIFY_METERS = 10.0

    /**
     * Éclaircissement le long d'une trace : un échantillon au plus tous les 8 m de parcours.
     * Toute position réellement parcourue reste à moins de ~4 m d'un échantillon, négligeable
     * devant la tolérance de 25 m, et on évite d'indexer chaque point d'un GPS à 1 Hz.
     */
    private const val THIN_METERS = 8.0

    /** Deux échantillons de l'index plus proches que cela, dans une même cellule, sont fusionnés. */
    private const val DEDUP_METERS = 4.0

    // cos(latitude) tabulé tous les 0,01° : une grille en mètres sans appel trigonométrique par point.
    private val cosTable = DoubleArray(17_001) { cos(Math.toRadians(it / 100.0 - 85.0)) }

    private fun cosLat(lat: Double): Double =
        cosTable[((lat.coerceIn(-85.0, 85.0) + 85.0) * 100.0 + 0.5).toInt()]

    internal fun row(lat: Double, cellMeters: Double): Int =
        floor(lat * METERS_PER_DEGREE / cellMeters).toInt()

    /** Colonne de [lon] dans la rangée [row] : l'échelle est celle du centre de la rangée. */
    internal fun col(lat: Double, lon: Double, row: Int, cellMeters: Double): Int =
        floor(lon * METERS_PER_DEGREE * rowCos(row, cellMeters) / cellMeters).toInt()

    private fun rowCos(row: Int, cellMeters: Double): Double =
        cosLat((row + 0.5) * cellMeters / METERS_PER_DEGREE)

    internal fun squaredMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dy = (lat2 - lat1) * METERS_PER_DEGREE
        val dx = (lon2 - lon1) * METERS_PER_DEGREE * cosLat((lat1 + lat2) * 0.5)
        return dx * dx + dy * dy
    }

    private fun usable(p: GeoPoint) = p.lat.isFinite() && p.lon.isFinite() && p.lat in -85.0..85.0 && p.lon in -180.0..180.0

    /**
     * Indexe l'historique : un point tous les 10 m au plus le long de chaque segment de chaque
     * parcours. Les points invalides sont ignorés et coupent la trace (aucune ligne droite inventée
     * à travers un trou). Une trace d'un seul point est indexée telle quelle.
     */
    fun index(history: List<List<GeoPoint>>, cellMeters: Double = 25.0): NoveltyIndex {
        require(cellMeters.isFinite() && cellMeters >= 1.0) { "La cellule doit faire au moins 1 m" }
        val index = NoveltyIndex.create(cellMeters)
        for (track in history) {
            var prev: GeoPoint? = null
            var pending: GeoPoint? = null // dernier point vu mais non indexé (éclaircissement)
            var since = 0.0               // longueur parcourue depuis le dernier échantillon indexé
            for (p in track) {
                if (!usable(p)) {
                    pending?.let { index.add(it.lat, it.lon, DEDUP_METERS) }
                    prev = null
                    pending = null
                    continue
                }
                val a = prev
                if (a == null) {
                    index.add(p.lat, p.lon, DEDUP_METERS)
                    since = 0.0
                    pending = null
                } else {
                    val length = sqrt(squaredMeters(a.lat, a.lon, p.lat, p.lon))
                    if (length > DENSIFY_METERS) {
                        // Segment long : densifié tous les 10 m (jamais plus de 10 m entre échantillons).
                        val steps = ceil(length / DENSIFY_METERS).toInt()
                        for (s in 1..steps) {
                            val t = s.toDouble() / steps
                            index.add(a.lat + (p.lat - a.lat) * t, a.lon + (p.lon - a.lon) * t, DEDUP_METERS)
                        }
                        since = 0.0
                        pending = null
                    } else {
                        since += length
                        if (since >= THIN_METERS) {
                            index.add(p.lat, p.lon, DEDUP_METERS)
                            since = 0.0
                            pending = null
                        } else pending = p
                    }
                }
                prev = p
            }
            pending?.let { index.add(it.lat, it.lon, DEDUP_METERS) }
        }
        return index
    }

    private fun hasPassageWithin(index: NoveltyIndex, lat: Double, lon: Double, limit: Double, ring: Int): Boolean {
        val cell = index.cellMeters
        val row = row(lat, cell)
        val limitSq = limit * limit
        for (dr in -ring..ring) {
            val r = row + dr
            val col = col(lat, lon, r, cell)
            for (dc in -ring..ring) {
                var i = index.head(r, col + dc)
                while (i != NoveltyIndex.EMPTY) {
                    if (squaredMeters(lat, lon, index.lat(i), index.lon(i)) <= limitSq) return true
                    i = index.after(i)
                }
            }
        }
        return false
    }

    /**
     * Part (0.0..1.0) de la longueur de [route] éloignée de plus de [toleranceMeters] de tout
     * passage de [index]. La longueur est échantillonnée tous les 10 m (milieu de chaque pas).
     * Parcours vide : 0.0 (rien de nouveau à proposer). Parcours d'un seul point : 1.0 ou 0.0
     * selon que ce point est loin ou près d'un passage ancien. Index vide : 1.0.
     */
    fun newShare(route: List<GeoPoint>, index: NoveltyIndex, toleranceMeters: Double = 25.0): Double {
        require(toleranceMeters.isFinite() && toleranceMeters >= 0.0) { "Tolérance invalide" }
        val ring = max(1, ceil(toleranceMeters / index.cellMeters).toInt())
        var total = 0.0
        var fresh = 0.0
        var single: GeoPoint? = null
        var prev: GeoPoint? = null
        for (p in route) {
            if (!usable(p)) {
                prev = null
                continue
            }
            val a = prev
            if (a == null) {
                if (single == null) single = p
            } else {
                val length = sqrt(squaredMeters(a.lat, a.lon, p.lat, p.lon))
                if (length > 0.0) {
                    val steps = max(1, ceil(length / DENSIFY_METERS).toInt())
                    val part = length / steps
                    for (s in 0 until steps) {
                        val t = (s + 0.5) / steps
                        val lat = a.lat + (p.lat - a.lat) * t
                        val lon = a.lon + (p.lon - a.lon) * t
                        total += part
                        if (index.isEmpty || !hasPassageWithin(index, lat, lon, toleranceMeters, ring)) fresh += part
                    }
                }
            }
            prev = p
        }
        if (total <= 0.0) {
            val p = single ?: return 0.0
            return if (index.isEmpty || !hasPassageWithin(index, p.lat, p.lon, toleranceMeters, ring)) 1.0 else 0.0
        }
        return (fresh / total).coerceIn(0.0, 1.0)
    }

    /** Écart à la distance demandée, ramené à 0..1 sur la tolérance de ±10 % de l'application. */
    private fun gapRatio(distanceM: Double, targetM: Double): Double =
        if (targetM > 0.0) (abs(distanceM - targetM) / (0.10 * targetM)).coerceIn(0.0, 1.0) else 0.0

    /**
     * Score de classement, plus petit = meilleur :
     * `(1 − p) × écart_distance + p × (1 − newShare)`, avec `p` = [preference] bornée à 0..1 et
     * `écart_distance` = |distance − cible| / (10 % de la cible), plafonné à 1.
     * p = 0 : seul l'écart de distance compte. p = 1 : seule la nouveauté compte.
     */
    fun score(preference: Double, distanceM: Double, targetM: Double, newShare: Double): Double {
        val p = preference.coerceIn(0.0, 1.0)
        return (1.0 - p) * gapRatio(distanceM, targetM) + p * (1.0 - newShare.coerceIn(0.0, 1.0))
    }

    /**
     * Classe [routes] par [score] croissant. Tri stable : à score égal, l'ordre reçu est conservé
     * (l'ordre actuel de l'application sert donc de départage). [preference] ≤ 0 : [routes] est
     * renvoyée telle quelle, STRICTEMENT identique à l'existant.
     */
    fun rank(
        routes: List<RunningRoute>,
        targetM: Double,
        preference: Double,
        index: NoveltyIndex,
        toleranceMeters: Double = 25.0,
    ): List<RunningRoute> {
        if (!(preference > 0.0)) return routes
        return routes
            .map { it to score(preference, it.distanceM, targetM, newShare(it.points, index, toleranceMeters)) }
            .sortedBy { it.second } // stable
            .map { it.first }
    }

    /** Tolérance du proxy en ligne droite : plus large que celle du tracé réel routé. */
    private const val PROXY_TOLERANCE_METERS = 50.0

    /**
     * Graine de génération qui explore d'autres directions. Les cinq boucles de [RouteMath.waypoints]
     * partent à `graine × 47° + variante × 72°`. On compare [candidates] graines consécutives
     * (graine, graine + 1…) sur la nouveauté moyenne de leurs triangles de départ (en ligne droite,
     * avant routage) et on garde la meilleure. À égalité, la graine demandée est conservée ; avec un
     * index vide ou sans nouveauté à gagner, elle est donc inchangée. Aucune requête réseau.
     */
    fun explorationSeed(
        origin: GeoPoint,
        targetM: Double,
        seed: Int,
        index: NoveltyIndex,
        candidates: Int = 8,
        variants: Int = 5,
    ): Int {
        if (index.isEmpty || candidates < 2 || variants < 1) return seed
        var best = seed
        var bestShare = -1.0
        for (k in 0 until candidates) {
            val candidate = seed + k
            var sum = 0.0
            for (v in 0 until variants) {
                sum += newShare(RouteMath.waypoints(origin, targetM, candidate, v), index, PROXY_TOLERANCE_METERS)
            }
            val mean = sum / variants
            if (mean > bestShare + 1e-9) {
                bestShare = mean
                best = candidate
            }
        }
        return best
    }

    /** Lectures de nouveauté pour une liste de parcours, dans le même ordre (non persistées). */
    fun readings(routes: List<RunningRoute>, index: NoveltyIndex, toleranceMeters: Double = 25.0): List<NoveltyReading> =
        routes.map { NoveltyReading(it.id, newShare(it.points, index, toleranceMeters)) }
}
