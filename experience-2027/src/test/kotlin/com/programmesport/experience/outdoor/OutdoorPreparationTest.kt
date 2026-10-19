package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RouteShape
import com.programmesport.RouteTerrain
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    /** La lecture G49 d'une marche justifiée (mots du moteur recopiés de `OutingFigures`, branche Work). */
    private fun justified(r: RunningRoute) = PlanReading2027(
        Figure2027(FigureKind2027.MEASURED, r.distanceM, "Somme des segments reçus."),
        Figure2027(FigureKind2027.JUSTIFIED_ESTIMATE, 60.0, "Hystérésis de 3 m sur les altitudes reçues. Ce n'est pas un levé du sentier."),
        Figure2027(FigureKind2027.JUSTIFIED_ESTIMATE, r.durationEstimateSeconds?.toDouble(), "Règle de marche : 4 km/h ou allure saisie, plus 1 min par 10 m montés."))
    private fun prep(now: java.time.Instant, offline: OfflineCoverage = OfflineCoverage.NONE, r: RunningRoute = route,
                     reading: PlanReading2027? = justified(r)): PreparationScene {
        val profile = OutdoorScenes.profile(r)
        return OutdoorPreparation.scene(PrepInputs(OutdoorInputs(r, offline = offline, zone = paris), profile, profile?.let(OutdoorRelief::scene),
            OutdoorConfidence.scene(r, profile?.totalM ?: r.distanceM), now, reading))!!
    }
    private fun light(now: java.time.Instant, r: RunningRoute = route, reading: PlanReading2027?) =
        prep(now, r = r, reading = reading).items.single { it.key == "daylight" }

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
        val noPace = light(at("2026-06-21", "10:00"), route.copy(durationEstimateSeconds = null), reading = null)
        assertEquals(PrepAction.SET_PACE, noPace.action)
        assertTrue(noPace.detailFr, noPace.detailFr.startsWith("Durée non estimée : renseignez votre allure. Aujourd’hui, coucher du soleil à 21:5"))
        val ready = prep(at("2026-06-21", "10:00"), OfflineCoverage.CURRENT, route.copy(terrain = listOf(RouteTerrain("Chemin", length)), closed = true, shape = RouteShape.GENERATED_LOOP))
        assertEquals(listOf(PrepState.READY, PrepState.READY, PrepState.READY, PrepState.READY, PrepState.UNKNOWN, PrepState.TODO), ready.items.map { it.state })
        assertEquals("1 chose à faire avant de partir ; le reste se vérifie sur place.", ready.headlineFr)
        assertTrue(ChronoUnit.HOURS.between(at("2026-06-21", "10:00"), at("2026-06-21", "21:00")) == 11L)
    }

    /** CV-OUTDOOR-5 : une heure de départ limite sur une durée incertaine est un sujet de sécurité. */
    @Test fun anUncertainDurationNeverGivesADepartureLimit() {
        val morning = at("2026-06-21", "10:00")
        val run = route.copy(travel = TravelMode.RUN, durationEstimateSeconds = 8 * 3600)
        val flat = justified(run).copy(duration = Figure2027(FigureKind2027.UNCERTAIN, 8 * 3600.0,
            "Repère d'allure sur le plat. La montée, si elle existe, n'est pas dans ce nombre."))
        val uncertain = light(morning, run, flat)
        assertEquals(PrepState.ATTENTION, uncertain.state)
        assertTrue(uncertain.detailFr, Regex("Durée approximative \\(≈ 8 h, sans la montée\\) : impossible de dire à quelle heure vous finirez\\. " +
            "Coucher du soleil à \\d\\d:\\d\\d\\.").matches(uncertain.detailFr))
        assertEquals(PrepAction.NONE, uncertain.action)
        // Sans lecture, la nature de la durée n'est pas connue : approximative, jamais une heure limite.
        val unread = light(morning, reading = null)
        assertEquals(PrepState.ATTENTION, unread.state)
        assertTrue(unread.detailFr, unread.detailFr.startsWith("Durée approximative (≈ 1 h) : impossible de dire à quelle heure vous finirez. Coucher du soleil à 21:5"))
        // La nuit reste dite, même sur une durée approximative.
        val night = light(at("2026-12-21", "18:00"), run, flat).detailFr
        assertTrue(night, night.startsWith("Durée approximative (≈ 8 h, sans la montée)") && night.contains("Le soleil est couché (16:5"))
        // Seules une durée justifiée ou mesurée donnent « partez avant ».
        FigureKind2027.values().forEach { k -> FigureCause2027.values().forEach { c ->
            val item = OutdoorPreparation.daylight(PlanDuration2027(3600.0, k, c), 48.85, 2.35, morning, paris)
            val limit = item.detailFr.contains("partez avant")
            assertEquals("$k $c : ${item.detailFr}", k == FigureKind2027.JUSTIFIED_ESTIMATE || k == FigureKind2027.MEASURED, limit)
            if (!limit) assertTrue("$k $c", item.state != PrepState.READY)
        } }
    }

    @Test fun aMissingDurationSaysWhyAndOffersTheActionThatUnblocksIt() {
        fun missing(text: String) = light(at("2026-06-21", "10:00"), route.copy(durationEstimateSeconds = null),
            justified(route).copy(duration = Figure2027(FigureKind2027.NOT_CALCULABLE, null, text)))
        val steep = missing("Durée indicative de course non calculée : l’allure sur le plat ne suffit pas pour ce relief. Pour un trek, choisissez Marche.")
        assertEquals(PrepState.TODO, steep.state)
        assertEquals(PrepAction.ESTIMATE_AS_WALK, steep.action); assertEquals("Estimer en marche", steep.actionFr)
        assertTrue(steep.detailFr, steep.detailFr.startsWith("Durée non estimée : la montée compte trop pour une allure de plat. Aujourd’hui, coucher du soleil à 21:5"))
        listOf("Durée indicative non calculée : le dénivelé reste inconnu.",
            "Durée indicative non calculée : la géométrie ou le relief est trop discontinu.").forEach { text ->
            val relief = missing(text)
            assertEquals(text, PrepState.UNKNOWN, relief.state); assertEquals(text, PrepAction.NONE, relief.action)
            assertTrue(relief.detailFr, relief.detailFr.startsWith("Durée non estimée : relief inconnu sur ce tracé."))
        }
        val pace = missing("Repère de vitesse à vélo : hors relief, difficulté, circulation et pauses.")
        assertEquals(PrepAction.SET_PACE, pace.action); assertEquals("Renseigner l’allure", pace.actionFr)
        assertTrue(pace.detailFr.startsWith("Durée non estimée : renseignez votre allure."))
        // Une phrase inconnue est citée, jamais traduite en cause ; un mot de laboratoire reste au diagnostic.
        val unknown = missing("Durée indicative en attente du relais.")
        assertEquals(PrepAction.NONE, unknown.action)
        assertTrue(unknown.detailFr, unknown.detailFr.startsWith("Durée non estimée. Le moteur indique : « Durée indicative en attente du relais. » Aujourd’hui"))
        val lab = missing("Somme des cordes reçues : durée non calculée.")
        assertTrue(lab.detailFr, lab.detailFr.startsWith("Durée non estimée. Aujourd’hui, coucher du soleil à 21:5"))
        RouteFigures.LAB_WORDS.forEach { w -> assertFalse(w, lab.detailFr.contains(w, ignoreCase = true)) }
    }
}
