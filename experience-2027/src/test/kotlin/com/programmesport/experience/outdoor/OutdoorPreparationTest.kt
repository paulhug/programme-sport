package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RouteShape
import com.programmesport.RouteTerrain
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** « Avant de partir » : DÉMONSTRATION sur une géométrie synthétique ; horloge et lieu fixés par le test. */
class OutdoorPreparationTest {
    private val paris = ZoneId.of("Europe/Paris")
    private val pts = (0..20).map { k -> GeoPoint(48.85 + k * 0.001, 2.35, 40.0 + k * 3) }
    private val length = pts.zipWithNext { a, b -> RouteMath.distance(a, b) }.sum()
    private val route = RunningRoute("p", "Traversée", pts.first(), pts, length, null, 3600, mode = RunMode.TRAIL, computedAt = 0,
        travel = TravelMode.WALK, closed = false, shape = RouteShape.POINT_TO_POINT,
        terrain = listOf(RouteTerrain("Chemin", length * .5), RouteTerrain("Chemin", length * .5, ford = "yes")))
    private fun at(date: String, time: String) = ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), paris).toInstant()
    private fun prep(now: java.time.Instant, offline: OfflineCoverage = OfflineCoverage.NONE, r: RunningRoute = route): PreparationScene {
        val profile = OutdoorScenes.profile(r)
        return OutdoorPreparation.scene(PrepInputs(OutdoorInputs(r, offline = offline, zone = paris), profile, profile?.let(OutdoorRelief::scene),
            OutdoorConfidence.scene(r, profile?.totalM ?: r.distanceM), now,
            planReading = PlanReading2027(Figure2027(FigureKind2027.MEASURED,r.distanceM,""),
                Figure2027(FigureKind2027.JUSTIFIED_ESTIMATE,60.0,""),
                Figure2027(if(r.durationEstimateSeconds==null) FigureKind2027.NOT_CALCULABLE else FigureKind2027.JUSTIFIED_ESTIMATE,
                    r.durationEstimateSeconds?.toDouble(),if(r.durationEstimateSeconds==null) "Repère d'allure" else ""))))!!
    }

    @Test fun sunsetIsComputedOnThePhoneWithinMinutes() {
        fun minutes(z: ZonedDateTime?, h: Int, m: Int) = abs(z!!.toLocalTime().toSecondOfDay() / 60 - (h * 60 + m))
        assertTrue(minutes(SolarDay.sunset(48.8566, 2.3522, LocalDate.of(2026, 6, 21), paris), 21, 58) <= 4)
        assertTrue(minutes(SolarDay.sunset(48.8566, 2.3522, LocalDate.of(2026, 12, 21), paris), 16, 56) <= 4)
        assertTrue(minutes(SolarDay.sunrise(48.8566, 2.3522, LocalDate.of(2026, 12, 21), paris), 8, 42) <= 4)
        assertNull("jour polaire : pas de coucher", SolarDay.sunset(69.65, 18.96, LocalDate.of(2026, 6, 21), ZoneId.of("Europe/Oslo")))
    }

    @Test fun everyLineComesFromARealFactOrAnAdmittedSilence() {
        val s = prep(at("2026-06-21", "17:00"))
        assertEquals(listOf("offline", "passages", "relief", "daylight", "conditions", "return", "share"), s.items.map { it.key })
        val byKey = s.items.associateBy { it.key }
        assertEquals(PrepAction.DOWNLOAD_OFFLINE, byKey.getValue("offline").action)
        val passages = byKey.getValue("passages")
        assertEquals(PrepState.TODO, passages.state)
        assertEquals(PrepAction.SHOW_AT, passages.action)
        assertTrue(passages.detailFr, passages.detailFr.startsWith("1 passage · le premier km 1,1 → 2,2 : difficile ou atypique."))
        assertEquals(length * .75, passages.atM!!, 2.0)
        assertEquals(PrepState.READY, byKey.getValue("daylight").state)
        assertTrue(byKey.getValue("daylight").detailFr, byKey.getValue("daylight").detailFr.startsWith("Durée estimée ≈ 1 h ; coucher du soleil à 21:5"))
        assertEquals("la météo n'est jamais présumée favorable", PrepState.UNKNOWN, byKey.getValue("conditions").state)
        assertTrue(byKey.getValue("return").detailFr.startsWith("L’arrivée est à 2,2 km du départ"))
        assertEquals(PrepAction.EXPORT_GPX, byKey.getValue("share").action)
        assertEquals("4 choses à faire avant de partir ; le reste se vérifie sur place.", s.headlineFr)
    }

    @Test fun lateStartsAndMissingPaceAreSaid() {
        val late = prep(at("2026-06-21", "21:30")).items.single { it.key == "daylight" }
        assertEquals(PrepState.ATTENTION, late.state)
        assertTrue(late.detailFr, late.detailFr.contains("finirait après le coucher du soleil à 21:5"))
        val night = prep(at("2026-12-21", "18:00")).items.single { it.key == "daylight" }
        assertTrue(night.detailFr, night.detailFr.contains("Le soleil est couché (16:5"))
        val noPace = prep(at("2026-06-21", "10:00"), r = route.copy(durationEstimateSeconds = null)).items.single { it.key == "daylight" }
        assertEquals(PrepAction.SET_PACE, noPace.action)
        assertTrue(noPace.detailFr, noPace.detailFr.startsWith("Durée non estimée : renseignez votre allure. Aujourd’hui, coucher du soleil à 21:5"))
        val ready = prep(at("2026-06-21", "10:00"), OfflineCoverage.CURRENT, route.copy(terrain = listOf(RouteTerrain("Chemin", length)), closed = true, shape = RouteShape.GENERATED_LOOP))
        assertEquals(listOf(PrepState.READY, PrepState.READY, PrepState.READY, PrepState.READY, PrepState.UNKNOWN, PrepState.TODO), ready.items.map { it.state })
        assertEquals("1 chose à faire avant de partir ; le reste se vérifie sur place.", ready.headlineFr)
        assertTrue(ChronoUnit.HOURS.between(at("2026-06-21", "10:00"), at("2026-06-21", "21:00")) == 11L)
    }
}
