package com.programmesport

import com.programmesport.outing.OutdoorKind
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fixtures synthétiques, sauf le lot IGN lu depuis la ressource de test déjà enregistrée.
 * Les temps et le tas sont ceux de l'hôte, pas d'un S21+.
 */
class AtlasRunTest {
    private val origin = GeoPoint(45.9, 6.12)
    private val relief = "Relief synthétique de test. Pas une source IGN."

    @Test fun blockedIntentionNeverCallsTheSearch() {
        val calls = AtomicInteger()
        val publication = AtlasRun.Desk().pursue(
            AtlasChoice.Intention(
                discipline = AtlasChoice.Discipline.WALK,
                origin = origin,
                distanceM = 8_000.0,
                durationSeconds = 3_600,
                enteredPaceSecondsPerKm = 900,
            ),
            AtlasChoice.GeometryOrigin.SYNTHETIC,
            relief,
        ) {
            calls.incrementAndGet()
            error("la recherche ne doit pas partir")
        }
        assertEquals(0, calls.get())
        assertEquals(0, publication.probesOpened)
        assertFalse(publication.projection.searchable)
        assertNull(publication.projection.request)
        assertEquals(AtlasChoice.Decision.REFUSED, publication.report!!.decision)
        assertEquals(AtlasRun.Phase.REFUSED, publication.phase)
        assertTrue(publication.finished)
        assertFalse(publication.writesJournal)
        assertFalse(publication.geometryInvented)
    }

    @Test fun recordedFixtureKeepsTheParsedGeometryAndTheSameDecision() {
        val text = javaClass.getResourceAsStream("/ign-public-loop.json")!!.bufferedReader().readText()
        val start = GeoPoint(48.867478, 2.363498)
        val request = RouteRequest(start, distanceM = 2500.0, seed = 8)
        val parsed = RouteMath.parseRoute(text, request, 1_700_000_000_000)
        val intention = AtlasChoice.Intention(
            discipline = AtlasChoice.Discipline.ROAD_RUN,
            origin = start,
            distanceM = 2500.0,
        )
        val publication = agree(
            intention,
            listOf(parsed),
            AtlasChoice.GeometryOrigin.RECORDED_PROVIDER_FIXTURE,
            elevation = null,
        )
        assertSame(parsed.points, publication.routes.single().points)
        assertEquals(parsed.points.size, publication.routes.single().points.size)
        assertEquals(AtlasChoice.GeometryOrigin.RECORDED_PROVIDER_FIXTURE, publication.geometryOrigin)
        assertTrue(publication.report!!.options.single().pointsUnchanged)
        assertFalse(publication.geometryInvented)
    }

    @Test fun oneReceivedLoopCanBeChosen() {
        val route = loop("seule", 15_000.0, 700.0, "sentier")
        val publication = agree(trailIntent(), listOf(route))
        assertEquals(AtlasChoice.Decision.CHOSEN, publication.report!!.decision)
        assertEquals("seule", publication.selectedId)
        assertTrue(publication.finished)
        assertEquals(AtlasRun.Phase.PUBLISHED, publication.phase)
    }

    @Test fun severalFittingLoopsStayUnscored() {
        val north = loop("nord", 15_000.0, 700.0, "sentier")
        val east = loop("est", 15_200.0, 720.0, "sentier", bearing = 90.0)
        val publication = agree(trailIntent(), listOf(north, east))
        assertEquals(AtlasChoice.Decision.SEVERAL, publication.report!!.decision)
        assertNull(publication.selectedId)
        assertNull(publication.copilot!!.chosenId)
        assertTrue(publication.copilot.differences.any { it.contains("Dénivelé") || it.contains("m") })
        assertTrue(publication.copilot.climbsFr.contains("Aucun score"))
    }

    @Test fun identicalTracesAreNotTwoChoices() {
        val first = loop("a", 15_000.0, 700.0, "sentier")
        val copy = first.copy(id = "b", name = "b")
        val publication = agree(trailIntent(), listOf(first, copy))
        assertEquals(AtlasChoice.Decision.IDENTICAL, publication.report!!.decision)
        assertEquals(listOf("b"), publication.report.droppedIds)
        assertNull(publication.selectedId)
    }

    @Test fun differentEndsAreNotCompared() {
        val here = loop("ici", 15_000.0, 400.0, "sentier")
        val elsewhere = loop("ailleurs", 15_000.0, 400.0, "sentier", from = GeoPoint(48.8, 2.3))
        val publication = agree(trailIntent(), listOf(here, elsewhere))
        assertEquals(AtlasChoice.Decision.NOT_COMPARABLE, publication.report!!.decision)
        assertEquals(RouteNetworkRank.Case.NOT_SAME_CORRIDOR, publication.experience!!.networkCase)
        assertNull(publication.selectedId)
    }

    @Test fun openLoopIsNotClosed() {
        val points = outAndBack(origin, 15_000.0, 200.0).dropLast(30)
        val route = route("ouverte", points, "sentier")
        val publication = agree(trailIntent(), listOf(route))
        assertEquals(AtlasChoice.Decision.REFUSED, publication.report!!.decision)
        assertTrue(publication.report.options.single().criteria.any {
            it.code == AtlasChoice.Code.LOOP && it.status == AtlasChoice.Status.MISSED
        })
        assertEquals(points, publication.routes.single().points)
    }

    @Test fun aGapBetweenLegsIsNotBridged() {
        val first = outAndBack(origin, 4_000.0, 80.0, steps = 40)
        val second = outAndBack(RouteMath.destination(first.last(), 80.0, 40.0), 4_000.0, 80.0, steps = 40, bearing = 40.0)
        val route = route("trou", first + second, "chemin", segments = listOf(first, second))
        val before = route.points.size
        val publication = agree(trailIntent(distance = 8_000.0), listOf(route))
        assertEquals(before, publication.routes.single().points.size)
        assertEquals(2, publication.routes.single().segments.size)
        assertTrue(publication.report!!.options.single().criteria.any {
            it.code == AtlasChoice.Code.CONTINUITY && it.status == AtlasChoice.Status.MISSED
        })
        assertNull(publication.selectedId)
    }

    @Test fun restrictedAccessIsNotPresentedAsAvailable() {
        val route = loop("privé", 15_000.0, 700.0, "sentier", access = "restreint")
        val publication = agree(trailIntent(), listOf(route))
        assertEquals(AtlasChoice.Decision.REFUSED, publication.report!!.decision)
        assertTrue(publication.report.refusals.any { it.code == AtlasChoice.RefusalCode.ACCESS || it.code == AtlasChoice.RefusalCode.PATHS })
        assertTrue(publication.copilot!!.refusedFr.contains("privé"))
        assertNull(publication.selectedId)
    }

    @Test fun thePathIsKeptOverTheShorterRoad() {
        val path = loop("chemins", 15_000.0, 700.0, "sentier")
        val short = loop("courte", 8_000.0, 40.0, "route_à_1_chaussée", bearing = 70.0)
        val publication = agree(trailIntent(), listOf(short, path))
        assertEquals("chemins", publication.selectedId)
        assertTrue(publication.copilot!!.differences.isNotEmpty())
        assertTrue(publication.report!!.tradeoffs.any { it.leftId == "courte" || it.rightId == "courte" })
        assertFalse(publication.report.options.first { it.id == "courte" }.criteria.any {
            it.code == AtlasChoice.Code.DISTANCE && it.status == AtlasChoice.Status.MET
        })
    }

    @Test fun unknownElevationIsNotCountedAsMetAndAFileNeverBecomesASource() {
        val flat = route("plat", outAndBack(origin, 15_000.0, null), "sentier")
        val desk = AtlasRun.Desk()
        val first = desk.pursue(trailIntent(), AtlasChoice.GeometryOrigin.SYNTHETIC, "sortie.gpx") {
            AtlasRun.Reply(routes = listOf(flat), stop = RouteVariantSearch.Stop.COMPLETE)
        }
        val ascent = first.report!!.options.single().criteria.first { it.code == AtlasChoice.Code.ASCENT || it.code == AtlasChoice.Code.CLIMBS }
        assertTrue(ascent.status == AtlasChoice.Status.UNKNOWN || ascent.status == AtlasChoice.Status.MISSED)
        assertFalse(AtlasProvenance.establishes("sortie.gpx"))
        assertTrue(first.report.options.single().altitude.standing != AtlasProvenance.Standing.ESTABLISHED)
        val second = desk.pursue(trailIntent(), AtlasChoice.GeometryOrigin.SYNTHETIC, "sortie.gpx") {
            AtlasRun.Reply(routes = listOf(flat), stop = RouteVariantSearch.Stop.COMPLETE)
        }
        assertEquals(0, second.report!!.costs.profileMisses)
        assertTrue(second.report.options.single().altitude.standing != AtlasProvenance.Standing.ESTABLISHED)
        assertNull(second.selectedId)
    }

    @Test fun providerFailureAndUndecodableBodyDoNotInventGeometry() {
        val down = AtlasRun.Desk().pursue(trailIntent(), AtlasChoice.GeometryOrigin.SYNTHETIC, relief) {
            throw IOException("service indisponible")
        }
        assertTrue(down.routes.isEmpty())
        assertFalse(down.finished)
        assertEquals(AtlasChoice.Decision.REFUSED, down.report!!.decision)
        assertTrue(down.report.refusals.any { it.code == AtlasChoice.RefusalCode.PROVIDER_UNAVAILABLE })
        assertFalse(down.geometryInvented)

        val broken = AtlasRun.Desk().pursue(trailIntent(), AtlasChoice.GeometryOrigin.SYNTHETIC, relief) {
            throw IllegalStateException("Le service n'a pas renvoyé de tracé")
        }
        assertTrue(broken.routes.isEmpty())
        assertFalse(broken.finished)
        assertTrue(broken.report!!.refusals.any { it.code == AtlasChoice.RefusalCode.INTERRUPTED })
        assertEquals(AtlasRun.Phase.INCOMPLETE, broken.phase)
    }

    @Test fun cancelRejectsTheLateSuccess() {
        val desk = AtlasRun.Desk()
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val result = AtomicReference<AtlasRun.Publication>()
        val thread = Thread {
            result.set(
                desk.pursue(trailIntent(), AtlasChoice.GeometryOrigin.SYNTHETIC, relief) {
                    started.countDown()
                    check(release.await(5, TimeUnit.SECONDS))
                    AtlasRun.Reply(routes = listOf(loop("tardive", 15_000.0, 700.0, "sentier")), stop = RouteVariantSearch.Stop.COMPLETE)
                },
            )
        }
        thread.start()
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS))
            val id = desk.current()!!.id
            val cancelled = desk.cancel(id)
            release.countDown()
            thread.join(5_000)
            assertFalse(thread.isAlive)
            assertEquals(AtlasRun.Phase.CANCELLED, cancelled!!.phase)
            assertFalse(cancelled.finished)
            assertEquals(RouteVariantSearch.Stop.CANCELLED, cancelled.stop)
            assertEquals(cancelled.id, result.get().id)
            assertNull(result.get().selectedId)
            assertFalse(result.get().routes.any { it.id == "tardive" })
        } finally {
            release.countDown()
            thread.join(5_000)
        }
    }

    @Test fun anOlderReplyDoesNotReplaceTheNewerSearch() {
        val desk = AtlasRun.Desk()
        val first = desk.open(trailIntent(), AtlasChoice.GeometryOrigin.SYNTHETIC, relief)
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val result = AtomicReference<AtlasRun.Publication>()
        val thread = Thread {
            result.set(
                desk.pursue(trailIntent(distance = 8_000.0), AtlasChoice.GeometryOrigin.SYNTHETIC, relief) {
                    started.countDown()
                    check(release.await(5, TimeUnit.SECONDS))
                    AtlasRun.Reply(routes = listOf(loop("récente", 8_000.0, 400.0, "sentier")), stop = RouteVariantSearch.Stop.COMPLETE)
                },
            )
        }
        thread.start()
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS))
            val late = desk.receive(
                first.id,
                AtlasRun.Reply(routes = listOf(loop("ancienne", 15_000.0, 700.0, "sentier")), stop = RouteVariantSearch.Stop.COMPLETE),
            )
            assertFalse(late.accepted)
            assertTrue(late.reasonFr!!.contains(first.id.toString()))
            release.countDown()
            thread.join(5_000)
            assertEquals("récente", result.get().routes.single().id)
            assertEquals(result.get().id, desk.current()!!.id)
            assertFalse(desk.current()!!.routes.any { it.id == "ancienne" })
        } finally {
            release.countDown()
            thread.join(5_000)
        }
    }

    @Test fun partialResultsStayUnfinishedUntilTheSameRequestCloses() {
        val fitting = loop("partielle", 15_000.0, 700.0, "sentier")
        val desk = AtlasRun.Desk()
        val opened = desk.open(trailIntent(), AtlasChoice.GeometryOrigin.SYNTHETIC, relief)
        val mid = desk.receive(opened.id, AtlasRun.Reply(routes = listOf(fitting), partial = true))
        assertTrue(mid.accepted)
        assertEquals(AtlasRun.Phase.SEARCHING, mid.publication.phase)
        assertFalse(mid.publication.finished)
        assertNull(mid.publication.selectedId)
        assertTrue(mid.publication.copilot!!.climbsFr.contains("n'est pas terminée"))
        val done = desk.receive(opened.id, AtlasRun.Reply(routes = listOf(fitting), stop = RouteVariantSearch.Stop.COMPLETE))
        assertTrue(done.publication.finished)
        assertEquals("partielle", done.publication.selectedId)
        val newer = desk.open(trailIntent(distance = 8_000.0), AtlasChoice.GeometryOrigin.SYNTHETIC, relief)
        val stale = desk.receive(opened.id, AtlasRun.Reply(routes = listOf(fitting), partial = true))
        assertFalse(stale.accepted)
        assertEquals(newer.id, desk.current()!!.id)
        assertTrue(desk.current()!!.routes.isEmpty())
    }

    @Test fun variantSearchStopsAtTheExistingProbeCap() {
        val calls = AtomicInteger()
        var probes = 0
        val arrival = RouteMath.destination(origin, 1_200.0, 90.0)
        val intention = AtlasChoice.Intention(
            discipline = AtlasChoice.Discipline.WALK,
            origin = origin,
            shape = RouteShape.POINT_TO_POINT,
            waypoints = listOf(RouteWaypoint("arrivée", "Arrivée", arrival)),
        )
        val publication = AtlasRun.Desk().pursue(intention, AtlasChoice.GeometryOrigin.SYNTHETIC, null) { request ->
            calls.incrementAndGet()
            val points = listOf(request.origin) + request.waypoints.map { it.point }
            val plan = RouteVariantSearch.plan(request, points, 1)
            assertTrue(plan.probes.size <= RouteVariantSearch.MAX_PROBES)
            val replies = mutableListOf<RouteVariantSearch.Raw>()
            var stop = RouteVariantSearch.Stop.COMPLETE
            while (true) {
                when (val next = RouteVariantSearch.next(plan, replies, 0, false)) {
                    is RouteVariantSearch.Next.Halt -> {
                        stop = next.stop
                        break
                    }
                    is RouteVariantSearch.Next.Ask -> {
                        probes += 1
                        replies += RouteVariantSearch.Raw(next.probe.kind, 204, null, 5)
                    }
                }
            }
            assertEquals(plan.probes.size, probes)
            val outcome = RouteVariantSearch.interpret(request, plan, replies, 0, stop)
            AtlasRun.Reply(
                routes = outcome.kept.map { it.route },
                probesOpened = probes,
                stop = outcome.stop,
                discarded = outcome.discarded.map { "${it.probe.name} : ${it.reasonFr}" },
            )
        }
        assertEquals(1, calls.get())
        assertTrue(probes in 1..RouteVariantSearch.MAX_PROBES)
        assertEquals(probes, publication.probesOpened)
        assertFalse(publication.geometryInvented)
    }

    @Test fun profilesAreReusedUntilTheReliefPhraseChanges() {
        val route = loop("mémoire", 12_000.0, 500.0, "sentier")
        val desk = AtlasRun.Desk()
        val first = desk.pursue(trailIntent(distance = 12_000.0), AtlasChoice.GeometryOrigin.SYNTHETIC, relief) {
            AtlasRun.Reply(routes = listOf(route), stop = RouteVariantSearch.Stop.COMPLETE)
        }
        val second = desk.pursue(trailIntent(distance = 12_000.0), AtlasChoice.GeometryOrigin.SYNTHETIC, relief) {
            AtlasRun.Reply(routes = listOf(route), stop = RouteVariantSearch.Stop.COMPLETE)
        }
        assertTrue(first.report!!.costs.profileMisses >= 1)
        assertEquals(0, second.report!!.costs.profileMisses)
        assertTrue(second.report.costs.profileHits >= 1)
        val otherRelief = desk.pursue(trailIntent(distance = 12_000.0), AtlasChoice.GeometryOrigin.SYNTHETIC, "Autre relief déclaré pour le test.") {
            AtlasRun.Reply(routes = listOf(route), stop = RouteVariantSearch.Stop.COMPLETE)
        }
        assertTrue(otherRelief.report!!.costs.profileMisses >= 1)
        val moved = route.copy(id = "mémoire-2", name = "mémoire-2", points = outAndBack(origin, 12_000.0, 500.0, bearing = 20.0))
        val changed = desk.pursue(trailIntent(distance = 12_000.0), AtlasChoice.GeometryOrigin.SYNTHETIC, relief) {
            AtlasRun.Reply(routes = listOf(moved), stop = RouteVariantSearch.Stop.COMPLETE)
        }
        assertTrue(changed.report!!.costs.profileMisses >= 1)
        val budget = first.report.costs.geometryMs + first.report.costs.reliefMs +
            first.report.costs.selectionMs + first.report.costs.historyMs
        assertTrue("hôte $budget ms", budget < 8_000)
        assertNotNull(first.retainedBytes)
        assertTrue(first.hostNoteFr.contains("S21+"))
        println(
            "P9 BOUT-EN-BOUT hôte (pas S21+) géométrie=${first.report.costs.geometryMs} ms " +
                "relief=${first.report.costs.reliefMs} ms historique=${first.report.costs.historyMs} ms " +
                "sélection=${first.report.costs.selectionMs} ms reprises=${second.report.costs.profileHits} " +
                "tas=${first.retainedBytes}",
        )
    }

    @Test fun copilotQuotesHistoryWithoutInventingACapacity() {
        val route = loop("habitude", 15_000.0, 700.0, "sentier")
        val other = loop("autre", 15_100.0, 690.0, "sentier", bearing = 80.0)
        val intention = trailIntent().copy(
            preferUsual = true,
            history = listOf(
                evidence("sortie-1", "2026-04-02", 15_000.0, 700.0),
                evidence("sortie-2", "2026-05-11", 15_200.0, 710.0),
            ),
        )
        val publication = agree(intention, listOf(route, other))
        val text = publication.copilot!!.historyFr
        assertTrue(text.contains("sortie-1"))
        assertTrue(text.contains("sortie-2"))
        assertTrue(text.contains("Pas de VO2max"))
        assertTrue(text.contains("pas de puissance"))
        assertFalse(Regex("\\d+\\s*W").containsMatchIn(text))
        assertEquals(publication.experience!!.historicalRecordingIds.toSet(), publication.report!!.historicalRecordingIds.toSet())
        assertTrue(publication.copilot.estimates.all { it.contains("Pas une mesure") || it.contains("estim") || it.contains("durée") })
        assertTrue(publication.copilot.provenance.any { it.contains("habitude") })
    }

    private fun agree(
        intention: AtlasChoice.Intention,
        routes: List<RunningRoute>,
        origin: AtlasChoice.GeometryOrigin = AtlasChoice.GeometryOrigin.SYNTHETIC,
        elevation: String? = relief,
    ): AtlasRun.Publication {
        val reply = AtlasRun.Reply(routes = routes, stop = RouteVariantSearch.Stop.COMPLETE)
        val publication = AtlasRun.Desk().pursue(intention, origin, elevation) { reply }
        val direct = AtlasChoice.assess(
            intention,
            AtlasRun.offersOf(routes, origin, elevation),
            AtlasChoice.SearchFacts(variantStop = RouteVariantSearch.Stop.COMPLETE),
        )
        assertEquals(direct.decision, publication.report!!.decision)
        assertEquals(direct.chosenId, publication.report.chosenId)
        assertEquals(direct.retainedIds, publication.report.retainedIds)
        assertEquals(direct.refusals.map { it.code to it.textFr }, publication.report.refusals.map { it.code to it.textFr })
        assertFalse(publication.geometryInvented)
        assertFalse(publication.writesJournal)
        return publication
    }

    private fun trailIntent(distance: Double = 15_000.0) = AtlasChoice.Intention(
        discipline = AtlasChoice.Discipline.TRAIL,
        origin = origin,
        distanceM = distance,
        surfaceWish = AtlasChoice.SurfaceWish.PATHS,
        wantsMoreClimb = true,
        technicalDifficulty = "passages exposés",
    )

    private fun evidence(id: String, date: String, distanceM: Double, ascentM: Double) = AtlasActivity.PaceEvidence(
        recordingId = id,
        observedOn = date,
        distanceM = distanceM,
        movingSeconds = (distanceM / 1000.0 * 360).toInt(),
        ascentM = ascentM,
        kind = OutdoorKind.TRAIL,
    )

    private fun loop(
        id: String,
        distanceM: Double,
        ascentM: Double?,
        nature: String,
        bearing: Double = 0.0,
        from: GeoPoint = origin,
        access: String? = null,
    ) = route(id, outAndBack(from, distanceM, ascentM, bearing = bearing), nature, access)

    private fun route(
        id: String,
        points: List<GeoPoint>,
        nature: String,
        access: String? = null,
        segments: List<List<GeoPoint>> = emptyList(),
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
            ascentM = null,
            mode = RunMode.TRAIL,
            source = "géométrie synthétique de test",
            computedAt = 0L,
            travel = TravelMode.RUN,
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
            val elevation = ascentM?.let { 200.0 + it * index / half }
            RouteMath.destination(from, step * index, bearing).copy(elevation = elevation)
        }
        return going + (half - 1 downTo 0).map { index -> going[index] }
    }
}
