package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import com.programmesport.RouteTerrain
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex
import com.programmesport.safety.SegmentVerdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Praticabilité lisible : DÉMONSTRATION sur une géométrie synthétique (0,001° ≈ 111 m), aucune position réelle. */
class OutdoorConfidenceTest {
    private val points = (0..20).map { k -> GeoPoint(45.0 + k * 0.001, 6.0, 1000.0 + k * 2) }
    private fun route(terrain: (Double) -> List<RouteTerrain>, travel: TravelMode = TravelMode.WALK, mode: RunMode = RunMode.TRAIL): RunningRoute {
        val bare = RunningRoute("r", "Boucle des crêtes", points.first(), points, 0.0, null, null, mode = mode, computedAt = 0, travel = travel)
        val length = RouteIndex(bare).lengthM
        return bare.copy(distanceM = length, terrain = terrain(length))
    }
    private fun words(s: ConfidenceScene) = listOf(s.headlineFr, s.bodyFr) + s.shares.map { it.labelFr } + s.bands.map { it.labelFr } +
        s.passages.flatMap { listOf(it.titleFr) + it.whyFr } + s.unknowns.map { it.textFr }

    @Test fun aTrailIsNeverPresentedAsSafeAndItsSilenceIsSaid() {
        val r = route({ l -> listOf(RouteTerrain("Sentier", l)) })
        val s = OutdoorConfidence.scene(r)!!
        assertTrue(s.placed)
        // Sentier avec relief connu : le moteur dit « probablement adapté »… l'Experience dit « sans obstacle connu ».
        assertEquals(listOf(SegmentVerdict.LIKELY_SUITABLE), s.shares.map { it.verdict })
        assertEquals("Sans obstacle connu", s.shares.single().labelFr)
        assertEquals("Aucun obstacle connu dans les données — ce n’est pas une garantie.", s.headlineFr)
        assertTrue("la cotation absente est dite", s.unknowns.any { it.textFr == "Difficulté technique du sentier non renseignée par l’IGN" })
        assertTrue(words(s).none { Regex("\\bsûr|sécurisé|sans danger", RegexOption.IGNORE_CASE).containsMatchIn(it) })
        assertEquals("pour la marche", s.modeFr)
        assertTrue(s.disclaimerFr.contains("pas une garantie"))
    }

    @Test fun aRoadIsNeverPresumedImpassableOnFoot() {
        val r = route({ l -> listOf(RouteTerrain("Route à 1 chaussée", l)) }, TravelMode.RUN, RunMode.EASY)
        val s = OutdoorConfidence.scene(r)!!
        assertTrue(s.passages.isEmpty())
        assertTrue(s.shares.none { it.tone == ConfidenceTone.BLOCKED || it.tone == ConfidenceTone.CAUTION })
        assertTrue("trafic et trottoir inconnus : dits, pas punis", s.unknowns.any { it.textFr == "Trafic et trottoir non renseignés" })
    }

    @Test fun passagesSayWhereWhyWhatToCheckAndOnWhichEvidence() {
        val r = route({ l -> listOf(RouteTerrain("Chemin", l * .4), RouteTerrain("Chemin", l * .2, ford = "yes"), RouteTerrain("Escalier", l * .1, barrier = "gate"),
            RouteTerrain("Route à 1 chaussée", l * .3, access = "Interdit")) })
        val s = OutdoorConfidence.scene(r)!!
        assertEquals(listOf(ConfidenceTone.CAUTION, ConfidenceTone.BLOCKED), s.passages.map { it.tone })
        val ford = s.passages.first()
        assertEquals("Difficile ou atypique", ford.titleFr)
        assertEquals("km 0,9 → 1,3 · 445 m", ford.whereFr)
        assertEquals("Gué : impraticable en crue", ford.whyFr.first())
        assertEquals("renoncez au gué si l’eau est haute ou rapide.", ford.checkFr)
        assertTrue(ford.evidenceFr, ford.evidenceFr.startsWith("Résumé de terrain de l'itinéraire"))
        assertTrue("une pente sans alerte n'est pas une raison", ford.whyFr.none { it.startsWith("Pente") })
        assertTrue(s.bodyFr, s.bodyFr.startsWith("Lecture pour la marche, d’après le résumé de terrain reçu avec l’itinéraire"))
        val access = s.passages.last()
        assertEquals("Restreint ou interdit", access.titleFr)
        assertEquals("la signalisation fait foi ; prévoyez un autre passage.", access.checkFr)
        assertEquals("1 passage restreint ou incompatible selon les données : à regarder avant de partir.", s.headlineFr)
        // Le portail : un silence (ouverture non garantie), pas un verdict, et son attribut brut reste une preuve, pas la phrase.
        assertTrue(s.unknowns.any { it.textFr == "Barrière ou portail : ouverture non garantie" })
        // Ruban continu, sans trou ni chevauchement, sur l'axe du profil.
        assertEquals(0.0, s.bands.first().fromM, 1e-6)
        assertEquals(r.distanceM, s.bands.last().toM, 1e-6)
        s.bands.zipWithNext().forEach { (a, b) -> assertEquals(a.toM, b.fromM, 1e-6) }
        assertEquals(ConfidenceTone.BLOCKED, s.worst)
        assertEquals(ConfidenceTone.CAUTION, s.at(ford.midM)!!.tone)
        assertEquals(1.0, s.shares.sumOf { it.fraction }, 1e-6)
        // Dehors, depuis une position fiable : ce qui vient, puis ce qu'on traverse, puis plus rien.
        assertEquals("Dans 445 m — Gué : impraticable en crue.", OutdoorConfidence.ahead(s, ford.fromM - 445))
        assertEquals("Passage en cours jusqu’à km 1,3 — Gué : impraticable en crue.", OutdoorConfidence.ahead(s, ford.midM))
        assertNull(OutdoorConfidence.ahead(s, r.distanceM))
    }

    @Test fun withoutAnyWayDataTheRouteIsUnknownNotDangerous() {
        val gpx = route({ emptyList() }).copy(imported = true)
        val s = OutdoorConfidence.scene(gpx)!!
        assertEquals("Aucune donnée de voie pour ce tracé : on ne sait pas s’il est praticable.", s.headlineFr)
        assertEquals(listOf(ConfidenceTone.UNKNOWN), s.shares.map { it.tone })
        assertTrue(s.passages.isEmpty())
        assertEquals("Aucune donnée de voie", s.unknowns.single().textFr)
        assertEquals("Aucune source de voie", s.sourcesFr)
    }

    @Test fun unplacedDataGivesProportionsButNoRibbon() {
        // L'IGN omet des étapes : la somme ne retombe pas sur la longueur, rien n'est situé.
        val r = route({ l -> listOf(RouteTerrain("Sentier", l * .3), RouteTerrain("Route à 1 chaussée", l * .2)) })
        val s = OutdoorConfidence.scene(r)!!
        assertFalse(s.placed)
        assertTrue(s.bands.isEmpty() && s.passages.isEmpty())
        assertEquals("Données de voie non situées le long du tracé : seules des proportions sont connues.", s.headlineFr)
        assertEquals(0.5, s.shares.single { it.tone == ConfidenceTone.UNKNOWN }.fraction, 0.01)
        assertEquals(1.0, s.shares.sumOf { it.fraction }, 1e-6)
    }

    @Test fun aPassageCanBeShownOnTheMapWithoutAProfile() {
        val r = route({ emptyList() })
        val mid = OutdoorConfidence.pointAt(r, r.distanceM / 2)
        assertNotNull(mid)
        assertEquals(45.010, mid!!.lat, 0.0005)
        assertNull(OutdoorConfidence.scene(r.copy(points = listOf(points.first()), segments = emptyList())))
    }
}
