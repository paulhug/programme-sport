package com.programmesport.offline

import com.programmesport.GeoPoint
import com.programmesport.ItineraryHold
import com.programmesport.MapBounds
import com.programmesport.OfflineCoverage
import com.programmesport.OfflineMapManifest
import com.programmesport.RouteMath
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.outing.CoursePlan
import com.programmesport.place.PlaceIndexStore
import java.time.LocalDate

/**
 * Préparation d'une sortie sans réseau. Aucun téléchargement, aucun effacement de pack,
 * aucun routage. La couverture « prête » n'est vraie que si les tuiles demandées ont été lues.
 * Une emprise, un fichier ou un manifeste ne suffisent pas.
 *
 * Le téléchargement reste à `OfflineMapService`. Le rendu reste à l'intégrateur.
 * L'appelant passe [assess] `today` : la date par défaut est l'horloge de la JVM, pas une date figée.
 */
object OfflinePreparation {
    const val TILE_SAMPLE = 32
    const val CORRIDOR_MARGIN_M = 250

    enum class Trace { ON_DEVICE, NOT_CURRENT }

    /** Tuiles réellement lues au zoom demandé. */
    enum class MapTiles { VERIFIED, PARTIAL, NOT_INSTALLED, UNUSABLE }

    enum class Places { INDEX_USABLE, INDEX_ABSENT, INDEX_UNUSABLE }

    /** Jamais un routage hors ligne : ce moteur n'en a pas. */
    enum class Recalc { NEEDS_NETWORK, IMPORTED_NOT_RECALCULABLE, REQUEST_IMPOSSIBLE, SOURCE_UNAVAILABLE }

    enum class Integrity { VALID, STALE, MISSING, CORRUPT, MIXED, NONE }

    data class Gps(
        /** L'enregistrement et le suivi du moteur ne contactent pas le réseau. */
        val engineWithoutNetwork: Boolean,
        /** Non mesuré ici : permission Android. */
        val permissionVerified: Boolean,
        /** Non mesuré ici : fournisseur de positions. */
        val providerVerified: Boolean,
    )

    data class TileRef(val z: Int, val x: Int, val y: Int)

    data class Retrieval(
        val zoom: Int,
        val stepM: Double,
        val marginM: Double,
        val requiredTiles: Int,
        val presentTiles: Int,
        val missingTileCount: Int,
        /** Échantillon borné. Le compte complet est [missingTileCount]. */
        val missingTilesSample: List<TileRef>,
        /** Découpage géographique du tracé, une fois. Vide s'il n'y a pas de géométrie. */
        val corridor: OfflineCorridor.Plan,
        /** Vrai si `OfflineCorridor.plan` a refusé au moins un tronçon. Une liste vide n'est alors pas « rien à préparer ». */
        val corridorRefused: Boolean,
        /**
         * Emprises géographiques encore à obtenir. Vide si les tuiles du zoom sont toutes présentes.
         * Vide aussi si les anciennes emprises couvrent déjà le trait : la liste qui compte alors
         * est [missingTilesSample], pas une seconde copie des tuiles déjà lues.
         * Ne contient pas une consigne d'effacement.
         */
        val fetchParts: List<OfflineCorridor.Part>,
        /** Emprises déjà tenues qui couvrent encore quelque chose. Ne pas les retélécharger. */
        val reuseBounds: List<MapBounds>,
        /** Emprises devenues inutiles. Conservées : l'effacement est une décision de la personne. */
        val unusedBounds: List<MapBounds>,
    )

    data class Report(
        val trace: Trace,
        val map: MapTiles,
        val places: Places,
        val gps: Gps,
        val recalc: Recalc,
        val integrity: Integrity,
        /** Part des tuiles demandées réellement présentes. Pas une part d'emprise. */
        val tileFraction: Double,
        /** Vrai seulement pour le badge carte : tuiles lues, demande alignée, packs de tuiles valides et non périmés. */
        val announceMapReady: Boolean,
        /** Ce que dirait l'emprise seule, si un manifeste est fourni. Jamais une annonce de carte prête. */
        val boundsWouldSayCovered: Boolean?,
        val retrieval: Retrieval,
        val osmAttributionsFr: List<String>,
        val placeAttributionsFr: List<String>,
        val geometryKey: String?,
        val revision: Long?,
        /** Longueur vérifiée. Les répétitions d'un [CoursePlan] ne la multiplient pas. */
        val checkedLengthM: Double,
        val repeatFactor: Int,
        val noticeFr: String,
    )

    fun assess(
        geometry: RunningRoute?,
        hold: ItineraryHold? = null,
        tiles: TilePackStore? = null,
        places: PlaceIndexStore? = null,
        openedArchives: List<PmTiles> = emptyList(),
        zoom: Int = 14,
        marginM: Double = 300.0,
        stepM: Double = 50.0,
        repeats: Int = 1,
        today: LocalDate = LocalDate.now(),
        maxAgeDays: Long = 400,
        previousBounds: List<MapBounds> = emptyList(),
        boundsManifest: OfflineMapManifest? = null,
    ): Report {
        require(repeats >= 1)
        require(zoom in 0..22)
        val gps = Gps(engineWithoutNetwork = true, permissionVerified = false, providerVerified = false)
        val aligned = aligned(geometry, hold)
        val key = geometry?.let { OfflineCoverage.geometryKey(it) }
        val length = geometry?.let { lengthOf(it) } ?: 0.0
        val opened = tiles?.open()
        val placeOpened = places?.open()
        val archives = (opened?.archives?.values?.toList().orEmpty() + openedArchives)
        val tileHealth = opened?.health?.values.orEmpty()
        val integrity = integrity(tiles, opened, places, placeOpened, today, maxAgeDays, openedArchives.isNotEmpty())
        val coverage = if (geometry != null && geometry.points.isNotEmpty() && archives.isNotEmpty()) {
            TileCoverage.check(geometry, archives, zoom, marginM, stepM)
        } else null
        val usableArchive = (opened?.archives?.isNotEmpty() == true) || openedArchives.isNotEmpty()
        val brokenArchive = tileHealth.any {
            it == TilePackStore.Health.CORRUPT || it == TilePackStore.Health.UNREADABLE || it == TilePackStore.Health.INVALID_ENTRY
        }
        val map = when {
            !usableArchive && brokenArchive -> MapTiles.UNUSABLE
            coverage == null || coverage.requiredTiles == 0 -> MapTiles.NOT_INSTALLED
            coverage.missingTiles.isEmpty() -> MapTiles.VERIFIED
            coverage.coveredFraction <= 0.0 -> MapTiles.NOT_INSTALLED
            else -> MapTiles.PARTIAL
        }
        val placesStatus = when {
            placeOpened == null || (placeOpened.indexes.isEmpty() && placeOpened.health.isEmpty()) -> Places.INDEX_ABSENT
            placeOpened.indexes.isNotEmpty() -> Places.INDEX_USABLE
            else -> Places.INDEX_UNUSABLE
        }
        val corridor = corridorOf(geometry)
        val missing = coverage?.missingTiles.orEmpty()
        val reuse = if (geometry != null && previousBounds.isNotEmpty()) reuseOf(geometry, previousBounds) else null
        val fetch = when {
            missing.isEmpty() -> emptyList()
            reuse != null -> reuse.added.parts
            else -> corridor.plan.parts
        }
        val retrieval = Retrieval(
            zoom = zoom,
            stepM = stepM,
            marginM = marginM,
            requiredTiles = coverage?.requiredTiles ?: 0,
            presentTiles = (coverage?.requiredTiles ?: 0) - missing.size,
            missingTileCount = missing.size,
            missingTilesSample = missing.take(TILE_SAMPLE).map { TileRef(it.first, it.second, it.third) },
            corridor = corridor.plan,
            corridorRefused = corridor.refused,
            fetchParts = fetch,
            reuseBounds = reuse?.keep.orEmpty(),
            unusedBounds = reuse?.obsolete.orEmpty(),
        )
        val boundsCovered = boundsManifest?.let { manifest ->
            geometry != null && runCatching { OfflineCoverage.check(manifest, geometry).status }
                .getOrNull()?.let { it == OfflineCoverage.Status.COVERED_SAME_ROUTE || it == OfflineCoverage.Status.COVERED_ROUTE_CHANGED } == true
        }
        val announce = aligned && map == MapTiles.VERIFIED && integrity == Integrity.VALID
        val recalc = recalc(geometry, hold)
        val trace = if (aligned) Trace.ON_DEVICE else Trace.NOT_CURRENT
        val notice = notice(trace, map, placesStatus, recalc, integrity, announce, repeats, boundsCovered, coverage, corridor.refused)
        return Report(
            trace, map, placesStatus, gps, recalc, integrity,
            coverage?.coveredFraction ?: 0.0, announce, boundsCovered, retrieval,
            opened?.attributionsFr.orEmpty(), placeOpened?.attributionsFr.orEmpty(),
            key, hold?.revision, length, repeats, notice,
        )
    }

    /** Géométrie stockée une fois par tronçon. [CoursePlan.repeats] ne duplique pas les tuiles. */
    fun storedOnce(plan: CoursePlan, imported: Boolean = false): RunningRoute? {
        val segments = plan.stages.map { it.geometry }.filter { it.size >= 2 }
        if (segments.isEmpty()) return null
        val meters = segments.sumOf { leg -> leg.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) } }.coerceAtLeast(1.0)
        val first = segments.first()
        return RunningRoute(
            plan.id, plan.name, first.first(), first, meters, null, null,
            mode = RunMode.EASY, computedAt = 0, segments = segments, imported = imported,
            closed = false, travel = TravelMode.WALK, shape = RouteShape.ORDERED, source = "plan-stocke",
        )
    }

    private fun aligned(geometry: RunningRoute?, hold: ItineraryHold?): Boolean {
        if (geometry == null || geometry.points.size < 2) return false
        if (hold == null) return true
        val current = hold.current() ?: return false
        return OfflineCoverage.geometryKey(current) == OfflineCoverage.geometryKey(geometry)
    }

    private fun lengthOf(route: RunningRoute): Double {
        val legs = route.segments.ifEmpty { listOf(route.points) }
        return legs.sumOf { leg -> leg.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) } }
    }

    private data class CorridorAttempt(val plan: OfflineCorridor.Plan, val refused: Boolean)

    private fun corridorOf(geometry: RunningRoute?): CorridorAttempt {
        val legs = legsOf(geometry)
        if (legs.isEmpty()) return CorridorAttempt(OfflineCorridor.Plan(emptyList(), emptyList()), false)
        val parts = mutableListOf<OfflineCorridor.Part>()
        val uncrossable = mutableListOf<Int>()
        var refused = false
        var shift = 0
        for (leg in legs) {
            val planned = runCatching { OfflineCorridor.plan(legRoute(leg), CORRIDOR_MARGIN_M) }.getOrElse {
                refused = true
                null
            }
            if (planned == null) {
                shift += leg.size
                continue
            }
            parts += planned.parts.map { it.copy(fromPoint = it.fromPoint + shift, toPoint = it.toPoint + shift) }
            uncrossable += planned.uncrossableEdges.map { it + shift }
            shift += leg.size
        }
        return CorridorAttempt(OfflineCorridor.Plan(parts, uncrossable), refused)
    }

    /** Chaque tronçon est revu. Une emprise encore utile pour l'un d'eux n'est pas marquée inutile. Rien n'est effacé. */
    private fun reuseOf(geometry: RunningRoute, previous: List<MapBounds>): OfflineCorridor.Update? {
        val legs = legsOf(geometry)
        if (legs.isEmpty()) return null
        val updates = legs.map { leg ->
            runCatching { OfflineCorridor.update(legRoute(leg), previous, CORRIDOR_MARGIN_M) }.getOrNull() ?: return null
        }
        val keep = previous.filter { box -> updates.any { it.keep.any { kept -> kept == box } } }
        val obsolete = previous.filter { it !in keep }
        val added = updates.flatMap { it.added.parts }
        val uncovered = updates.sumOf { it.uncoveredPoints }
        return OfflineCorridor.Update(keep, obsolete, OfflineCorridor.Plan(added, updates.flatMap { it.added.uncrossableEdges }), uncovered)
    }

    private fun legsOf(geometry: RunningRoute?): List<List<GeoPoint>> {
        if (geometry == null) return emptyList()
        return geometry.segments.ifEmpty { listOf(geometry.points) }.filter { it.size >= 2 }
    }

    private fun legRoute(leg: List<GeoPoint>) = RunningRoute(
        "troncon", "troncon", leg.first(), leg, 1.0, null, null,
        mode = RunMode.EASY, computedAt = 0, travel = TravelMode.WALK, imported = true,
    )

    private fun recalc(geometry: RunningRoute?, hold: ItineraryHold?): Recalc = when {
        hold?.status() == ItineraryHold.Status.RECALC_IMPOSSIBLE -> Recalc.REQUEST_IMPOSSIBLE
        hold?.status() == ItineraryHold.Status.IMPORTED_NOT_RECALCULABLE -> Recalc.IMPORTED_NOT_RECALCULABLE
        hold?.current()?.imported == true || (hold == null && geometry?.imported == true) -> Recalc.IMPORTED_NOT_RECALCULABLE
        hold?.status() == ItineraryHold.Status.SOURCE_INSUFFICIENT -> Recalc.SOURCE_UNAVAILABLE
        else -> Recalc.NEEDS_NETWORK
    }

    private fun integrity(
        tiles: TilePackStore?,
        opened: TilePackStore.Opened?,
        places: PlaceIndexStore?,
        placeOpened: PlaceIndexStore.Opened?,
        today: LocalDate,
        maxAgeDays: Long,
        openedExtra: Boolean,
    ): Integrity {
        val tileStates = opened?.health?.values.orEmpty()
        val placeStates = placeOpened?.health?.values.orEmpty()
        val corrupt = tileStates.any { it == TilePackStore.Health.CORRUPT || it == TilePackStore.Health.UNREADABLE || it == TilePackStore.Health.INVALID_ENTRY } ||
            placeStates.any { it == PlaceIndexStore.Health.CORRUPT || it == PlaceIndexStore.Health.UNREADABLE || it == PlaceIndexStore.Health.INVALID_ENTRY }
        val okTile = tileStates.any { it == TilePackStore.Health.OK }
        val okPlace = placeOpened?.indexes?.isNotEmpty() == true
        val staleTile = tiles?.readManifest()?.entries?.values?.any { entry ->
            entry.active.dataDate.plusDays(maxAgeDays).isBefore(today)
        } == true
        val stalePlace = places?.manifest()?.keys?.any { name ->
            places.freshness(name, null, today, maxAgeDays) == PlaceIndexStore.Freshness.STALE
        } == true
        val missing = tileStates.any { it == TilePackStore.Health.MISSING } || placeStates.any { it == PlaceIndexStore.Health.MISSING }
        return when {
            tileStates.isEmpty() && placeStates.isEmpty() && !openedExtra -> Integrity.NONE
            corrupt && (okTile || okPlace || openedExtra) -> Integrity.MIXED
            corrupt -> Integrity.CORRUPT
            missing && !okTile && !okPlace && !openedExtra -> Integrity.MISSING
            staleTile || stalePlace -> Integrity.STALE
            okTile || okPlace || openedExtra -> Integrity.VALID
            else -> Integrity.NONE
        }
    }

    private fun notice(
        trace: Trace,
        map: MapTiles,
        places: Places,
        recalc: Recalc,
        integrity: Integrity,
        announce: Boolean,
        repeats: Int,
        boundsWould: Boolean?,
        coverage: TileCoverage.Result?,
        corridorRefused: Boolean,
    ): String {
        val mapText = when (map) {
            MapTiles.VERIFIED -> "Tuiles lues au zoom ${coverage?.zoom} : aucune manquante le long du tracé."
            MapTiles.PARTIAL -> coverage?.noticeFr ?: "Couverture de tuiles partielle."
            MapTiles.UNUSABLE -> "Fichier de carte présent mais illisible ou corrompu : ce n'est pas une carte prête."
            MapTiles.NOT_INSTALLED -> coverage?.noticeFr ?: "Aucune tuile utilisable pour ce tracé à ce zoom."
        }
        val ready = if (announce) "Le badge carte peut s'afficher." else "Ne pas afficher « carte prête »."
        val bounds = if (boundsWould == true && !announce) " L'emprise seule dirait couvert : ce n'est pas retenu." else ""
        val again = if (repeats > 1) " $repeats répétitions : la géométrie n'est stockée et vérifiée qu'une fois." else ""
        val tilesLeft = if ((coverage?.missingTiles?.size ?: 0) > 0) " Récupérer les tuiles manquantes listées, pas celles déjà lues." else ""
        val refused = if (corridorRefused) " Découpage en emprises refusé pour au moins un tronçon : ne pas inventer de paquet." else ""
        val net = when (recalc) {
            Recalc.NEEDS_NETWORK -> " Recalculer l'itinéraire exige encore IGN ou BRouter."
            Recalc.IMPORTED_NOT_RECALCULABLE -> " Tracé importé : pas recalculable ici."
            Recalc.REQUEST_IMPOSSIBLE -> " Demande impossible : aucun trait de remplacement."
            Recalc.SOURCE_UNAVAILABLE -> " Pas de graphe déclaré : rien n'est calculé hors ligne."
        }
        val where = if (trace == Trace.NOT_CURRENT) "La géométrie fournie n'est pas le parcours courant. " else ""
        val loc = when (places) {
            Places.INDEX_USABLE -> " Un index de lieux local est ouvrable ; chaque lieu du parcours n'est pas garanti."
            Places.INDEX_ABSENT -> " Pas d'index de lieux local."
            Places.INDEX_UNUSABLE -> " Index de lieux illisible."
        }
        val age = if (integrity == Integrity.STALE) " Pack présent mais périmé." else ""
        return where + mapText + " " + ready + bounds + again + tilesLeft + refused + net + loc + age +
            " Le suivi moteur n'utilise pas le réseau ; la permission et le GPS du téléphone ne sont pas vérifiés."
    }
}
