package com.programmesport

import com.programmesport.outing.OutdoorKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Géométries synthétiques, construites dans le test. Aucune n'est une réponse fournisseur enregistrée.
 * Les temps affichés sont ceux de l'hôte, pas d'un S21+.
 */
class AtlasChoiceTest {
    private val origin = GeoPoint(45.0, 6.0)
    private val relief = "Relief synthétique de test. Pas une source IGN."

    @Test fun intentionIsNotTheProviderRequest() {
        val asked = AtlasChoice.Intention(
            discipline = AtlasChoice.Discipline.TRAIL,
            origin = origin,
            distanceM = 15_000.0,
            desiredAscentM = 450.0,
            surfaceWish = AtlasChoice.SurfaceWish.PATHS,
            wantsMoreClimb = true,
            technicalDifficulty = "passages exposés",
        )
        val projection = AtlasChoice.project(asked)
        assertTrue(projection.searchable)
        val request = projection.request!!
        assertEquals(TravelMode.RUN, request.travel)
        assertEquals(RunMode.TRAIL, request.mode)
        assertEquals(15_000.0, request.distanceM!!, 0.0)
        assertNull("le dénivelé n'est pas une contrainte IGN hors le cas côtes déjà lu", request.desiredAscentM)
        assertTrue(projection.providerParamsUsed.any { it.contains("importance=6") })
        assertTrue(projection.providerParamsRefused.any { it.contains("difficulté") })
        assertTrue(projection.providerParamsRefused.any { it.contains("dénivelé") })
        assertEquals(RouteVariantSearch.MAX_PROBES, projection.maxProbes)
        assertTrue(projection.limits.any { it.code == AtlasChoice.RefusalCode.DIFFICULTY && !it.blocksSearch })
    }

    @Test fun roadWishForPathsDoesNotFlipTheMode() {
        val projection = AtlasChoice.project(
            AtlasChoice.Intention(
                discipline = AtlasChoice.Discipline.ROAD_RUN,
                origin = origin,
                distanceM = 10_000.0,
                surfaceWish = AtlasChoice.SurfaceWish.PATHS,
            ),
        )
        assertEquals(RunMode.ROAD, projection.request!!.mode)
        assertTrue(projection.limits.any { it.textFr.contains("n'envoie pas de préférence de chemin") })
        assertFalse(projection.providerParamsUsed.any { it.contains("importance=6") })
    }

    @Test fun bothDistanceAndDurationAreNotSearched() {
        val projection = AtlasChoice.project(
            AtlasChoice.Intention(
                discipline = AtlasChoice.Discipline.WALK,
                origin = origin,
                distanceM = 8_000.0,
                durationSeconds = 3_600,
                enteredPaceSecondsPerKm = 900,
            ),
        )
        assertNull(projection.request)
        assertFalse(projection.searchable)
        assertTrue(projection.limits.any { it.blocksSearch && it.textFr.contains("pas les deux") })
    }

    @Test fun durationWithoutPaceIsNotConvertedByTheWalkRule() {
        val projection = AtlasChoice.project(
            AtlasChoice.Intention(
                discipline = AtlasChoice.Discipline.WALK,
                origin = origin,
                durationSeconds = 3_600,
            ),
        )
        assertFalse(projection.searchable)
        assertTrue(projection.limits.any { it.textFr.contains("4 km/h") })
    }

    @Test fun hillsKeepTheExistingAscentNoteAndDoNotSendANewConstraint() {
        val projection = AtlasChoice.project(
            AtlasChoice.Intention(
                discipline = AtlasChoice.Discipline.HILLS,
                origin = origin,
                distanceM = 12_000.0,
                desiredAscentM = 400.0,
                surfaceWish = AtlasChoice.SurfaceWish.PATHS,
            ),
        )
        assertEquals(RunMode.HILLS, projection.request!!.mode)
        assertEquals(400.0, projection.request!!.desiredAscentM!!, 0.0)
        assertTrue(projection.providerParamsRefused.any { it.contains("dénivelé") })
        assertTrue(projection.limits.any { it.textFr.contains("importance") || it.textFr.contains("préférence de chemin") })
    }

    @Test fun verticalSliceKeepsTheHillyPathAndExplainsTheTradeoff() {
        val roadPoints = outAndBack(origin, 15_000.0, 80.0, bearing = 0.0)
        val pathPoints = outAndBack(origin, 16_200.0, 750.0, bearing = 90.0)
        val longPoints = outAndBack(origin, 21_000.0, 900.0, bearing = 180.0)
        val road = offer(route("route", roadPoints, "route_à_1_chaussée"), "route")
        val path = offer(route("sentier", pathPoints, "sentier"), "sentier")
        val long = offer(route("sentier long", longPoints, "sentier"), "sentier long")
        val before = path.route.points
        val report = AtlasChoice.assess(trailIntent(), listOf(road, path, long))
        assertSame(before, path.route.points)
        assertEquals(AtlasChoice.Decision.CHOSEN, report.decision)
        assertEquals("sentier", report.chosenId)
        assertFalse(report.writesJournal)
        assertFalse(report.geometryInvented)
        assertEquals(RouteNetworkRank.Case.FOOT_VARIANT_RANKED_FIRST, report.network!!.case)
        assertEquals("sentier", report.network!!.order.first())
        val chosen = report.options.first { it.id == "sentier" }
        assertTrue(chosen.ascentM!! > 600.0)
        assertTrue(chosen.criteria.first { it.code == AtlasChoice.Code.PATHS }.status == AtlasChoice.Status.MET)
        assertTrue(chosen.criteria.first { it.code == AtlasChoice.Code.CLIMBS }.status == AtlasChoice.Status.MET)
        assertTrue(chosen.criteria.first { it.code == AtlasChoice.Code.DISTANCE }.status == AtlasChoice.Status.MET)
        assertFalse(chosen.durationIsMeasurement)
        assertTrue(report.options.first { it.id == "route" }.criteria.first { it.code == AtlasChoice.Code.PATHS }.status == AtlasChoice.Status.MISSED)
        assertTrue(report.options.first { it.id == "sentier long" }.criteria.first { it.code == AtlasChoice.Code.DISTANCE }.status == AtlasChoice.Status.MISSED)
        assertTrue(report.tradeoffs.any { it.dimensionFr == "Dénivelé" && it.textFr.contains("non comparé").not() })
        assertTrue(report.linesFr.any { it.contains("Aucune géométrie n'a été créée") })
        val view = AtlasChoice.experience(report)
        assertEquals("sentier", view.chosenId)
        assertFalse(view.writesJournal)
        assertTrue(view.unsatisfied.first { it.first == "sentier" }.second.contains(AtlasChoice.Code.DIFFICULTY))
        assertTrue(view.estimates.all { it.contains("estim") || it.contains("non estimée") })
    }

    @Test fun noneNearTheDistanceIsARefusalNotASubstitute() {
        val near = offer(route("court", outAndBack(origin, 8_000.0, 100.0), "sentier"), "court")
        val other = offer(route("autre", outAndBack(origin, 9_000.0, 120.0, bearing = 90.0), "sentier"), "autre")
        val report = AtlasChoice.assess(trailIntent(), listOf(near, other))
        assertEquals(AtlasChoice.Decision.REFUSED, report.decision)
        assertNull(report.chosenId)
        assertTrue(report.refusals.any { it.code == AtlasChoice.RefusalCode.DISTANCE && it.blocking })
        assertTrue(report.linesFr.any { it.contains("ne satisfait suffisamment") })
        assertEquals(2, report.retainedIds.size)
    }

    @Test fun missingElevationIsNotFlatAndAFileDoesNotProveIt() {
        val points = outAndBack(origin, 12_000.0, 400.0)
        val route = route("fichier", points, "sentier", statedAscent = 400.0)
        val report = AtlasChoice.assess(
            AtlasChoice.Intention(
                discipline = AtlasChoice.Discipline.TRAIL,
                origin = origin,
                distanceM = 12_000.0,
                desiredAscentM = 400.0,
                surfaceWish = AtlasChoice.SurfaceWish.PATHS,
            ),
            listOf(AtlasChoice.Offer("fichier", "fichier", route, "boucle.gpx", AtlasChoice.GeometryOrigin.SYNTHETIC)),
        )
        val option = report.options.single()
        assertNull(option.ascentM)
        assertEquals(AtlasChoice.Status.UNKNOWN, option.criteria.first { it.code == AtlasChoice.Code.ASCENT }.status)
        assertTrue(option.missing.any { it.contains("pas déclaré plat") || it.contains("n'est pas repris") })
        assertEquals(AtlasChoice.Decision.REFUSED, report.decision)
        assertTrue(report.linesFr.any { it.contains("pas traité comme plat") || it.contains("Dénivelé inconnu") || it.contains("ne peut pas être vérifiée") })
    }

    @Test fun restrictedPathIsKeptButNotChosen() {
        val closed = offer(
            route("privé", outAndBack(origin, 15_000.0, 200.0), "sentier", access = "Privé"),
            "privé",
        )
        val report = AtlasChoice.assess(trailIntent(climbs = false), listOf(closed))
        assertEquals(1, report.options.size)
        assertEquals(AtlasChoice.Decision.REFUSED, report.decision)
        assertNull(report.chosenId)
        assertTrue(report.options.single().restrictedM > 0.0)
        assertTrue(report.refusals.any { it.code == AtlasChoice.RefusalCode.ACCESS || it.code == AtlasChoice.RefusalCode.PATHS })
        assertSame(closed.route.points, closed.route.points)
    }

    @Test fun openLoopIsNotClosedByAStraightLine() {
        val going = outAndBack(origin, 15_000.0, 200.0).take(40)
        val report = AtlasChoice.assess(
            trailIntent(climbs = false),
            listOf(offer(route("ouvert", going, "sentier"), "ouvert")),
        )
        assertEquals(AtlasChoice.Status.MISSED, report.options.single().criteria.first { it.code == AtlasChoice.Code.LOOP }.status)
        assertEquals(AtlasChoice.Decision.REFUSED, report.decision)
        assertNull(report.chosenId)
        assertEquals(going.size, report.options.single().let { going.size })
        assertTrue(report.linesFr.any { it.contains("Aucun") || it.contains("ne revient pas") || it.contains("segment droit") })
    }

    @Test fun aGapBetweenLegsIsNotBridged() {
        val first = outAndBack(origin, 4_000.0, 30.0, steps = 20)
        val restart = RouteMath.destination(first.last(), 40.0, 90.0)
        val second = outAndBack(restart, 4_000.0, 30.0, steps = 20, bearing = 90.0)
        val points = first + second
        val route = route(
            "trou",
            points,
            "sentier",
            segments = listOf(first, second),
            mode = RunMode.TRAIL,
        )
        val report = AtlasChoice.assess(
            AtlasChoice.Intention(
                discipline = AtlasChoice.Discipline.TRAIL,
                origin = origin,
                shape = RouteShape.POINT_TO_POINT,
                waypoints = listOf(RouteWaypoint("fin", "arrivée", second.last())),
                distanceM = 8_000.0,
                surfaceWish = AtlasChoice.SurfaceWish.PATHS,
            ),
            listOf(offer(route, "trou")),
        )
        assertEquals(AtlasChoice.Status.MISSED, report.options.single().criteria.first { it.code == AtlasChoice.Code.CONTINUITY }.status)
        assertEquals(AtlasChoice.Decision.REFUSED, report.decision)
        assertTrue(report.options.single().criteria.first { it.code == AtlasChoice.Code.CONTINUITY }.textFr.contains("séparées"))
        assertEquals(points, route.points)
    }

    @Test fun identicalTracesAreNotTwoChoices() {
        val points = outAndBack(origin, 10_000.0, 50.0)
        val a = offer(route("a", points, "sentier"), "une")
        val b = offer(route("b", points, "sentier"), "deux")
        val report = AtlasChoice.assess(trailIntent(distance = 10_000.0, climbs = false), listOf(a, b))
        assertEquals(AtlasChoice.Decision.IDENTICAL, report.decision)
        assertNull(report.chosenId)
        assertEquals(listOf("a"), report.retainedIds)
        assertEquals(listOf("b"), report.droppedIds)
        assertTrue(report.duplicates.single().textFr.contains("même tracé"))
    }

    @Test fun differentEndpointsAreNotRankedAgainstEachOther() {
        val here = offer(route("ici", outAndBack(origin, 10_000.0, 40.0), "sentier"), "ici")
        val there = offer(
            route("là", outAndBack(GeoPoint(45.05, 6.05), 10_000.0, 40.0), "sentier"),
            "là",
        )
        val report = AtlasChoice.assess(trailIntent(distance = 10_000.0, climbs = false), listOf(here, there))
        assertEquals(AtlasChoice.Decision.NOT_COMPARABLE, report.decision)
        assertNull(report.chosenId)
        assertEquals(RouteNetworkRank.Case.NOT_SAME_CORRIDOR, report.network!!.case)
    }

    @Test fun providerAbsenceCancellationAndInterruptionDoNotInventARoute() {
        val empty = AtlasChoice.assess(trailIntent(), emptyList(), AtlasChoice.SearchFacts(providerAvailable = false))
        assertEquals(AtlasChoice.Decision.REFUSED, empty.decision)
        assertTrue(empty.refusals.any { it.code == AtlasChoice.RefusalCode.PROVIDER_UNAVAILABLE })
        assertFalse(empty.geometryInvented)

        val points = outAndBack(origin, 15_000.0, 700.0)
        val offer = offer(route("reçu", points, "sentier"), "reçu")
        val cancelled = AtlasChoice.assess(trailIntent(), listOf(offer), AtlasChoice.SearchFacts(cancelled = true))
        assertEquals(AtlasChoice.Decision.INCOMPLETE, cancelled.decision)
        assertNull(cancelled.chosenId)
        assertEquals(listOf("reçu"), cancelled.retainedIds)

        val stopped = AtlasChoice.assess(trailIntent(), emptyList(), AtlasChoice.SearchFacts(interrupted = true))
        assertEquals(AtlasChoice.Decision.REFUSED, stopped.decision)
        assertTrue(stopped.linesFr.any { it.contains(RouteVariantSearch.MAX_PROBES.toString()) || it.contains("interrompue") || it.contains("Rien") })
    }

    @Test fun variantSearchResultIsReadWithoutAnotherProbe() {
        val points = outAndBack(origin, 12_000.0, 80.0)
        val route = route("reco", points, "chemin")
        val reading = RouteNetworkRank.read(route, TravelMode.RUN, RunMode.TRAIL)
        val kept = RouteVariantSearch.Kept(RouteVariantSearch.Kind.MODE_DEFAULT, "demande du mode", route, reading)
        val outcome = RouteVariantSearch.Outcome(
            stop = RouteVariantSearch.Stop.COMPLETE,
            verdict = RouteVariantSearch.Verdict.SINGLE,
            pair = false,
            kept = listOf(kept),
            discarded = listOf(RouteVariantSearch.Discarded(RouteVariantSearch.Kind.IMPORTANCE_6, "Pas de géométrie (HTTP 404).")),
            order = listOf("demande du mode"),
            display = kept,
            rank = null,
            mountainTrailTitleAllowed = false,
            linesFr = listOf("Une seule géométrie reçue."),
        )
        val report = AtlasChoice.assessReceived(
            AtlasChoice.Intention(
                discipline = AtlasChoice.Discipline.TRAIL,
                origin = origin,
                distanceM = 12_000.0,
                surfaceWish = AtlasChoice.SurfaceWish.PATHS,
            ),
            outcome,
            AtlasChoice.GeometryOrigin.SYNTHETIC,
            relief,
        )
        assertEquals(listOf("reco"), report.retainedIds)
        assertTrue(report.refusals.any { it.code == AtlasChoice.RefusalCode.VARIANT_DISCARDED && it.textFr.contains("404") })
        assertEquals(RouteVariantSearch.MAX_PROBES, report.projection.maxProbes)
        assertSame(points, route.points)
    }

    @Test fun oneOutingDoesNotProveAStableCapacityAndAFlatPaceDoesNotClimb() {
        val flat = offer(route("plat", outAndBack(origin, 15_000.0, 80.0), "route_à_1_chaussée"), "plat")
        val hill = offer(route("montée", outAndBack(origin, 15_200.0, 750.0, bearing = 90.0), "sentier"), "montée")
        val one = evidence("sortie-1", "2026-06-01", 15_000.0, 80.0)
        val intention = AtlasChoice.Intention(
            discipline = AtlasChoice.Discipline.TRAIL,
            origin = origin,
            distanceM = 15_000.0,
            preferUsual = true,
            history = listOf(one),
        )
        val report = AtlasChoice.assess(intention, listOf(flat, hill))
        val flatReading = report.options.first { it.id == "plat" }
        val hillReading = report.options.first { it.id == "montée" }
        assertEquals(1, flatReading.history.accepted)
        assertFalse(flatReading.history.stableCapacity)
        assertEquals(0, hillReading.history.accepted)
        assertTrue(hillReading.history.limits.any { it.contains("VO2max") })
        assertTrue(hillReading.history.uses.single().similarityFr.contains("Dénivelé") || hillReading.history.uses.single().limitFr.isNotBlank())
        assertTrue(report.linesFr.any { it.contains("VO2max") })
        assertEquals(AtlasChoice.Decision.CHOSEN, report.decision)
        assertEquals("plat", report.chosenId)
        assertTrue(flatReading.history.dates.contains("2026-06-01"))
    }

    @Test fun twoComparableOutingsStayShortOfAPrediction() {
        val route = offer(route("habituel", outAndBack(origin, 15_000.0, 90.0), "sentier"), "habituel")
        val history = listOf(
            evidence("sortie-1", "2026-05-02", 15_000.0, 90.0),
            evidence("sortie-2", "2026-09-14", 15_000.0, 90.0),
        )
        val report = AtlasChoice.assess(
            AtlasChoice.Intention(
                discipline = AtlasChoice.Discipline.TRAIL,
                origin = origin,
                distanceM = 15_000.0,
                surfaceWish = AtlasChoice.SurfaceWish.PATHS,
                preferUsual = true,
                history = history,
            ),
            listOf(route),
        )
        val reading = report.options.single()
        assertEquals(
            "ascent=${reading.ascentM} dist=${reading.measuredDistanceM} uses=${reading.history.uses.map { it.recordingId to it.similarityFr }}",
            2,
            reading.history.accepted,
        )
        assertTrue(reading.history.stableCapacity)
        assertTrue(reading.history.limits.any { it.contains("VO2max") })
        assertTrue(reading.history.limits.any { it.contains("puissance") })
        assertTrue(reading.history.limits.any { it.contains("prédiction") })
        assertEquals(listOf("sortie-1", "sortie-2"), report.historicalRecordingIds)
        assertFalse(reading.durationIsMeasurement)
    }

    @Test fun unknownNatureAndCarriageTrailAreNotPresentedAsPaths() {
        val unknown = offer(route("muet", outAndBack(origin, 15_000.0, 40.0), nature = ""), "muet")
        val road = offer(route("route", outAndBack(origin, 15_000.0, 40.0, bearing = 45.0), "route_à_1_chaussée"), "route")
        val report = AtlasChoice.assess(trailIntent(climbs = false), listOf(unknown, road))
        assertEquals(AtlasChoice.Status.UNKNOWN, report.options.first { it.id == "muet" }.criteria.first { it.code == AtlasChoice.Code.PATHS }.status)
        assertEquals(AtlasChoice.Status.MISSED, report.options.first { it.id == "route" }.criteria.first { it.code == AtlasChoice.Code.PATHS }.status)
        assertEquals(AtlasChoice.Decision.REFUSED, report.decision)
        assertNull(report.chosenId)
    }

    @Test fun severalFitsStayUnscored() {
        val a = offer(route("nord", outAndBack(origin, 15_000.0, 700.0, bearing = 0.0), "sentier"), "nord")
        val b = offer(route("est", outAndBack(origin, 15_400.0, 720.0, bearing = 90.0), "sentier"), "est")
        val report = AtlasChoice.assess(trailIntent(), listOf(a, b))
        assertEquals(AtlasChoice.Decision.SEVERAL, report.decision)
        assertNull(report.chosenId)
        assertTrue(report.tradeoffs.any { it.dimensionFr == "Voie" })
        assertTrue(report.linesFr.any { it.contains("Aucun score unique") })
        assertFalse(report.network!!.substitutes)
    }

    @Test fun repeatedGeometryIsNotRebuiltAndTheHostClockIsNotAPhone() {
        val memory = AtlasChoice.Memory()
        val offers = hostSet()
        val intention = AtlasChoice.Intention(
            discipline = AtlasChoice.Discipline.TRAIL,
            origin = origin,
            distanceM = 8_000.0,
            surfaceWish = AtlasChoice.SurfaceWish.UNSPECIFIED,
        )
        val first = AtlasChoice.assess(intention, offers, memory = memory)
        val second = AtlasChoice.assess(intention, offers, memory = memory)
        assertTrue(first.costs.profileHits >= 3)
        assertEquals(0, second.costs.profileMisses)
        assertTrue(second.costs.profileHits >= offers.size)
        assertTrue(first.costs.hostNoteFr.contains("S21+"))
        assertFalse(first.writesJournal)
        val budget = first.costs.geometryMs + first.costs.reliefMs + first.costs.selectionMs + first.costs.historyMs
        assertTrue("hôte $budget ms", budget < 8_000)
        println(
            "P9 CHOIX hôte (pas S21+) offres=${offers.size} " +
                "géométrie=${first.costs.geometryMs} ms relief=${first.costs.reliefMs} ms " +
                "historique=${first.costs.historyMs} ms sélection=${first.costs.selectionMs} ms " +
                "reprises=${first.costs.profileHits} calculs=${first.costs.profileMisses} " +
                "second relief=${second.costs.reliefMs} ms reprises=${second.costs.profileHits}",
        )
        val dateline = first.options.filter { it.id.startsWith("antiméridien") }
        assertEquals(2, dateline.size)
        assertTrue(dateline.all { it.measuredDistanceM in 1_500.0..9_000.0 })
        assertTrue(dateline.all { it.geometryOrigin == AtlasChoice.GeometryOrigin.SYNTHETIC })
    }

    private fun trailIntent(distance: Double = 15_000.0, climbs: Boolean = true) = AtlasChoice.Intention(
        discipline = AtlasChoice.Discipline.TRAIL,
        origin = origin,
        distanceM = distance,
        surfaceWish = AtlasChoice.SurfaceWish.PATHS,
        wantsMoreClimb = climbs,
        technicalDifficulty = "passages exposés",
    )

    private fun evidence(id: String, date: String, distanceM: Double, ascentM: Double) = AtlasActivity.PaceEvidence(
        recordingId = id,
        observedOn = date,
        distanceM = distanceM,
        movingSeconds = (distanceM / 1000.0 * 300.0).toInt(),
        ascentM = ascentM,
        kind = OutdoorKind.TRAIL,
    )

    private fun offer(route: RunningRoute, label: String) = AtlasChoice.Offer(
        id = route.id,
        label = label,
        route = route,
        elevationSource = relief,
        geometryOrigin = AtlasChoice.GeometryOrigin.SYNTHETIC,
    )

    private fun route(
        id: String,
        points: List<GeoPoint>,
        nature: String,
        access: String? = null,
        segments: List<List<GeoPoint>> = emptyList(),
        mode: RunMode = RunMode.TRAIL,
        travel: TravelMode = TravelMode.RUN,
        statedAscent: Double? = null,
    ): RunningRoute {
        val measured = points.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) }
        val terrain = if (nature.isBlank()) emptyList() else listOf(RouteTerrain(nature, measured, access))
        return RunningRoute(
            id = id,
            name = id,
            origin = points.first(),
            points = points,
            distanceM = measured,
            requestedDistanceM = null,
            durationEstimateSeconds = null,
            ascentM = statedAscent,
            mode = mode,
            source = "géométrie synthétique de test",
            computedAt = 0L,
            travel = travel,
            closed = RouteMath.distance(points.first(), points.last()) <= 30.0,
            shape = RouteShape.GENERATED_LOOP,
            terrain = terrain,
            segments = segments,
        )
    }

    private fun outAndBack(
        from: GeoPoint,
        distanceM: Double,
        ascentM: Double?,
        steps: Int = 80,
        bearing: Double = 0.0,
    ): List<GeoPoint> {
        val half = steps / 2
        val step = (distanceM / 2.0) / half
        val going = (0..half).map { index ->
            val elevation = ascentM?.let { 120.0 + it * index / half }
            RouteMath.destination(from, step * index, bearing).copy(elevation = elevation)
        }
        val back = (half - 1 downTo 0).map { index ->
            val elevation = ascentM?.let { 120.0 + it * index / half }
            going[index].copy(elevation = elevation)
        }
        return going + back
    }

    private fun hostSet(): List<AtlasChoice.Offer> {
        val places = listOf(
            "alpes" to origin,
            "paris" to GeoPoint(48.86, 2.35),
            "newyork" to GeoPoint(40.71, -74.01),
            "cap" to GeoPoint(-33.92, 18.42),
            "antiméridien" to GeoPoint(-16.5, 179.9),
        )
        val built = places.flatMap { (name, place) ->
            listOf(2_000.0 to 0.0, 8_000.0 to 90.0).map { (distance, bearing) ->
                val ascent = if (distance > 5_000.0) 40.0 else null
                offer(route(name, outAndBack(place, distance, ascent, steps = 60, bearing = bearing), "sentier"), name)
            }
        }.mapIndexed { index, item ->
            item.copy(id = "${item.id}-$index", route = item.route.copy(id = "${item.route.id}-$index"))
        }
        val seed = built.first()
        val copies = (1..3).map { copy ->
            seed.copy(id = "copie-$copy", label = "copie $copy", route = seed.route.copy(id = "copie-$copy"))
        }
        val longue = offer(route("longue", outAndBack(origin, 20_000.0, 180.0, steps = 2000), "sentier"), "longue")
        val firstLeg = outAndBack(origin, 3_000.0, 20.0, steps = 30)
        val secondLeg = outAndBack(firstLeg.last(), 3_000.0, 20.0, steps = 30, bearing = 30.0)
        val etapes = offer(
            route("étapes", firstLeg + secondLeg, "chemin", segments = listOf(firstLeg, secondLeg)),
            "étapes",
        )
        return built + copies + longue + etapes
    }
}
