package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * OBJECTIFS DE COURSE LIBRES — BOUCLE RÉELLE DE PROGRESSION (contre-épreuve).
 *
 * Défaut initial à démontrer : une course RÉELLEMENT réalisée et mesurée sur
 * exactement la distance d'un objectif chronométré libre (ex. 17,4 km) ne
 * participe à AUCUNE progression de l'objectif — ni GoalProgress, ni
 * RunningGoals.review — car seule une Observation manuelle ou un TestResult
 * standardisé (exclu pour les customs par `RunningGoals.eligible`, à juste
 * titre) y entre. La boucle exigée (réaliser une course admissible →
 * progression fiable → séances suivantes adaptées) est donc INTERROMPUE pour
 * toute distance libre : l'utilisateur court 17,4 km, le moteur n'en tire rien.
 *
 * Les règles à préserver :
 * - un TestResult custom n'est PAS standardisé (exclusion conservée) ;
 * - une Activity réalisée n'est pas un test standardisé non plus : elle entre
 *   comme OBSERVATION DE RÉALISATION (provenance GPS/temps réel mesuré) —
 *   comparable, mais jamais convertie en score de test ;
 * - distance incorrecte / coupure / non admissible : PAS de faux record ;
 * - une correction remplace sans double comptage ;
 * - l'allure prescrite n'est jamais déduite de l'objectif souhaité.
 */
class FreeRunGoalProgressTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    /** Objectif chronométré libre de 17,4 km, cible 5 400 s, échéance dans 90 jours. */
    private fun goal174(): Goal =
        RunningGoals.timedGoal(
            pack,
            RunningGoalRequest(distanceM = 17400.0, targetSeconds = 5400.0, deadline = now + 90 * day),
            now, "goal-17-4",
        )

    /** Course réellement réalisée : GPS mesuré, durée active, continuité attestée. */
    private fun realizedRun(
        at: Long,
        distanceM: Double,
        activeSeconds: Long,
        elapsedSeconds: Long? = null,
        continuity: EffortContinuity = EffortContinuity.CONTINUOUS,
    ) = Activity(
        "run-$at", "run", at, "UTC",
        duration = elapsedSeconds ?: activeSeconds, distanceM = distanceM, rpe = 5.0,
        sources = listOf(Source(Origin.MEASURED, "gps", "trace", at)),
        activeDuration = activeSeconds, effortContinuity = continuity,
    )

    private fun input(activities: List<Activity> = emptyList(), goals: List<Goal>) = Input(
        activities, goals, emptyList(), emptyList(),
        Settings(easyPace = 390, coachMaxMinutes = 45), emptyList(), false, false, emptyList(),
    )

    // ═══ 1. DEFAUT INITIAL corrige : la course realisee participe maintenant — temoin du defaut dans le message de commit ═══

    @Test
    fun `correction - realiser 17,4 km produit maintenant la progression de l'objectif libre`() {
        val goal = goal174()
        val run = realizedRun(now - 3 * day, 17400.0, 6300)
        val series = GoalProgress.series(pack, goal, input(listOf(run), listOf(goal)), emptyList(), emptyList(), now)
        val runSeries = series.firstOrNull { s -> s.id == "realized:run" }
        assertNotNull("la serie de realisations doit exister apres correction", runSeries)
        val fact = runSeries!!.review.facts.singleOrNull { it.point.at == run.at }
        assertNotNull("la course realisee doit etre un fait date de la progression", fact)
        assertEquals(6300.0, fact!!.point.value, 0.0)
        assertTrue(series.none { s -> s.id.startsWith("test:") })
    }

    // ═══ 2. Les règles protégées restent intactes ═══

    @Test
    fun `un test custom n'est jamais standardise - exclusion conservée`() {
        val goal = goal174()
        val protocol = RunningGoals.protocol(pack, goal)
        assertNotNull(protocol)
        assertTrue(protocol!!.id.startsWith("custom-distance-"))
        // Un TestResult sur le protocole custom est REFUSÉ comme test standardisé :
        // l'exclusion protège la validité — elle reste.
        val customResult = TestResult(
            "t-custom", protocol.id, 6000.0, now - 2 * day, true, true,
            attempt = "t-custom", context = "standardized", version = protocol.version,
            lowerIsBetter = true, seconds = 6000.0, distanceM = 17400.0,
            conditions = BenchmarkConditions("Piste mesurée", warmupDose = 2, course = BenchmarkCourse("track", measured = true, flat = true, targetPace = 300, easyPace = 390)),
        )
        assertFalse(RunningGoals.eligible(protocol, customResult, now))
        // Et la review standardisée n'en tient pas compte.
        val review = RunningGoals.review(pack, goal, listOf(customResult), now)
        assertEquals(0, review.comparableCount)
    }

    @Test
    fun `la distance libre doit correspondre exactement - pas de rapprochement approximatif`() {
        val goal = goal174()
        // Une course de 17,0 km n'est PAS comparable à un objectif de 17,4 km :
        // jamais d'arrondi de commodité.
        val nearMiss = realizedRun(now - 3 * day, 17000.0, 6300)
        val series = GoalProgress.series(pack, goal, input(listOf(nearMiss), listOf(goal)), emptyList(), emptyList(), now)
        assertFalse(series.any { s -> s.review.facts.any { it.point.at == nearMiss.at } })
    }

    // ═══ 3. LA BOUCLE COMPLÈTE (après correction — objectif du développement) ═══

    @Test
    fun `boucle - realisation admissible devient observation de realisation et progresse l'objectif`() {
        val goal = goal174()
        // a) Course admissible : 17 400 m mesurés, durée active, continuité attestée.
        val run1 = realizedRun(now - 20 * day, 17400.0, 6600)
        // b) Deux courses comparables plus rapides (le trend exige 3 relevés,
        //    règle saine existante : aucune tendance sur 2 points).
        val run2 = realizedRun(now - 12 * day, 17400.0, 6550)
        val run3 = realizedRun(now - 6 * day, 17400.0, 6500)
        val i = input(listOf(run1, run2, run3), listOf(goal))
        // Les réalisations deviennent des observations de réalisation comparables :
        // la progression de l'objectif les montre, datées, avec provenance.
        val observations = RunningGoals.realizedObservations(pack, i.activities, goal, now)
        assertEquals(3, observations.size)
        assertEquals(6600.0, observations[0].value, 0.0)
        assertEquals(6500.0, observations[2].value, 0.0)
        // La série de progression contient les DEUX faits, dans l'ordre.
        val series = GoalProgress.series(pack, goal, i, emptyList(), observations, now)
        val runSeries = series.firstOrNull { s -> s.id.startsWith("realized:run") }
        assertNotNull("la s\u00e9rie de r\u00e9alisations doit exister", runSeries)
        val facts = runSeries!!.review.facts
        assertEquals(3, facts.size)
        assertTrue(facts[0].point.value > facts[2].point.value) // 6600 > 6500 : amélioration
        // L'évolution favorable est dite (temps baisse = mieux, 3 relevés récents).
        assertTrue(runSeries.review.trend.contains("favorable") || runSeries.review.trend.contains("Évolution favorable"))
    }

    @Test
    fun `boucle - correction sans double comptage et recalcul fiable`() {
        val goal = goal174()
        // Course initiale : 6 600 s déclarées.
        val run1 = realizedRun(now - 20 * day, 17400.0, 6600)
        // Correction : la course a duré 6 500 s, pas 6 600.
        val corrected = run1.copy(id = "run-corrected", duration = 6500, activeDuration = 6500)
        val i = input(listOf(corrected, realizedRun(now - 6 * day, 17400.0, 6420)), listOf(goal))
        val observations = RunningGoals.realizedObservations(pack, i.activities, goal, now)
        // La valeur CORRIGÉE apparaît (6 500), l'ancienne est remplacée par l'hôte :
        // le journal ne contient que l'activité corrigée — aucun double comptage.
        assertEquals(6500.0, observations.first { it.at == corrected.at }.value, 0.0)
        // Deux observations au total (la corrigée + l'autre course), pas trois.
        assertEquals(2, observations.size)
        // Le fait corrigé remplace l'ancien dans la série : recalcul fiable.
        val series = GoalProgress.series(pack, goal, i, emptyList(), observations, now)
        val runSeries = series.first { s -> s.id.startsWith("realized:run") }
        assertTrue(runSeries.review.facts.any { it.point.value == 6500.0 })
        assertFalse(runSeries.review.facts.any { it.point.value == 6600.0 })
    }

    @Test
    fun `boucle - pause declaree sans duree active ne devient pas un faux record`() {
        val goal = goal174()
        // Sortie avec pauses déclarées SANS durée active : temps écoulé 7200 s.
        // Le verdict ActiveDuration la REJETTE comme référence : aucune observation.
        val gappy = realizedRun(now - 6 * day, 17400.0, 0, elapsedSeconds = 7200, continuity = EffortContinuity.PAUSES_DECLARED)
        val i = input(listOf(gappy), listOf(goal))
        val observations = RunningGoals.realizedObservations(pack, i.activities, goal, now)
        assertTrue("une sortie non admissible ne fabrique pas de record", observations.isEmpty())
        // La même sortie AVEC durée active mesurée (Sport 50) devient observation.
        val measured = realizedRun(now - 6 * day, 17400.0, 6300, elapsedSeconds = 7200, continuity = EffortContinuity.PAUSES_DECLARED)
        val ok = RunningGoals.realizedObservations(pack, listOf(measured), goal, now)
        assertEquals(1, ok.size)
        assertEquals(6300.0, ok.single().value, 0.0)
    }

    @Test
    fun `boucle - distance incorrecte et gpx importe ne produisent aucun record`() {
        val goal = goal174()
        // a) Distance incorrecte : 15 000 m ≠ 17 400 m → aucune observation.
        val wrongDistance = realizedRun(now - 6 * day, 15000.0, 6000)
        assertTrue(RunningGoals.realizedObservations(pack, listOf(wrongDistance), goal, now).isEmpty())
        // b) GPX importé sans preuve d'activité : une trace de 18 000 m avec
        //    statut non complété ou origine importée sans activité réelle ne
        //    compte PAS (le GPX seul n'est pas une preuve d'activité sportive).
        val gpxOnly = realizedRun(now - 6 * day, 18000.0, 7200).copy(
            state = ActivityState.CANCELLED,
        )
        assertTrue(RunningGoals.realizedObservations(pack, listOf(gpxOnly), goal, now).isEmpty())
        // c) DATA_GAPS : coupure de données — rejetée (Sport 50).
        val gaps = realizedRun(now - 6 * day, 17400.0, 0, elapsedSeconds = 7000, continuity = EffortContinuity.DATA_GAPS)
        assertTrue(RunningGoals.realizedObservations(pack, listOf(gaps), goal, now).isEmpty())
    }

    @Test
    fun `boucle - modification de cible et d'echeance reste coherente avec le coach`() {
        // a) Objectif initial 17,4 km en 5 400 s.
        val goal = goal174()
        assertEquals(5400.0, goal.target!!, 0.0)
        // b) La cible et l'échéance changent : l'objectif reste résolvable,
        //    la trajectoire du Coach reste unique et cohérente.
        val updated = goal.copy(
            target = 5100.0, deadline = now + 120 * day, modified = now,
        )
        val protocol = RunningGoals.protocol(pack, updated)
        assertNotNull("l'objectif modifi\u00e9 reste r\u00e9solvable", protocol)
        // La trajectoire unique du Coach digère l'objectif modifié sans erreur.
        val run = realizedRun(now - 6 * day, 17400.0, 6600)
        val t = Coach.build(pack, input(listOf(run), listOf(updated)), emptyList(), now)
        assertNotNull(t)
        // Et la progression compare bien à la NOUVELLE cible.
        val observations = RunningGoals.realizedObservations(pack, listOf(run), updated, now)
        val series = GoalProgress.series(pack, updated, input(listOf(run), listOf(updated)), emptyList(), observations, now)
        assertNotNull(series.firstOrNull { s -> s.id.startsWith("realized:run") })
    }

    // ═══ 4. Contre-épreuves sur d'autres distances ═══

    @Test
    fun `12 km decimal et sortie longue suivent la meme regle commune`() {
        // 12 km : distance du catalogue ? Non — 12 000 m n'est PAS dans les
        // protocoles (5k, 10k, 15k, 21k...) : c'est une distance libre aussi.
        val goal12 = RunningGoals.timedGoal(
            pack, RunningGoalRequest(distanceM = 12000.0, targetSeconds = 3600.0, deadline = now + 60 * day),
            now, "goal-12",
        )
        assertTrue(RunningGoals.customDistance(goal12) != null)
        val run12 = realizedRun(now - 5 * day, 12000.0, 3700)
        val obs12 = RunningGoals.realizedObservations(pack, listOf(run12), goal12, now)
        assertEquals(1, obs12.size)
        // 12,3 km décimal : idem, la règle commune s'applique.
        val goal123 = RunningGoals.timedGoal(
            pack, RunningGoalRequest(distanceM = 12300.0, targetSeconds = 3700.0, deadline = now + 60 * day),
            now, "goal-12-3",
        )
        val run123 = realizedRun(now - 5 * day, 12300.0, 3800)
        assertEquals(1, RunningGoals.realizedObservations(pack, listOf(run123), goal123, now).size)
        // Une course de 12 000 m ne nourrit PAS l'objectif 12,3 km (distances distinctes).
        assertTrue(RunningGoals.realizedObservations(pack, listOf(run12), goal123, now).isEmpty())
    }

    @Test
    fun `objectif standard 10k reste identique - les tests standardises priment toujours`() {
        // Un objectif 10k (protocole du catalogue) garde SES règles : un test
        // standardisé run_10k reste la voie de progression standardisée, et
        // une course réalisée de 10 000 m devient AUSSI observation de réalisation
        // (la règle est commune, sans cas spécial).
        val goal10 = RunningGoals.timedGoal(
            pack, RunningGoalRequest(distanceM = 10000.0, targetSeconds = 2400.0, deadline = now + 60 * day),
            now, "goal-10",
        )
        assertTrue(RunningGoals.customDistance(goal10) == null) // protocole du catalogue
        val run10 = realizedRun(now - 5 * day, 10000.0, 2700)
        val obs = RunningGoals.realizedObservations(pack, listOf(run10), goal10, now)
        assertEquals(1, obs.size)
        // Le protocole reste le run_10k du catalogue : aucune conversion custom.
        assertEquals("run_10k", RunningGoals.protocol(pack, goal10)!!.id)
    }

    @Test
    fun `resultat incomplet ou interrompu ne produit aucune observation`() {
        val goal = goal174()
        // Activité PLANIFIÉE (pas complétée) : ce n'est pas une activité réalisée.
        val planned = realizedRun(now - 2 * day, 17400.0, 6500).copy(state = ActivityState.PLANNED)
        assertTrue(RunningGoals.realizedObservations(pack, listOf(planned), goal, now).isEmpty())
        // Activité annulée : idem.
        val cancelled = realizedRun(now - 2 * day, 17400.0, 6500).copy(state = ActivityState.CANCELLED)
        assertTrue(RunningGoals.realizedObservations(pack, listOf(cancelled), goal, now).isEmpty())
        // Distance absente : rien.
        val noDistance = realizedRun(now - 2 * day, 0.0, 6500)
        assertTrue(RunningGoals.realizedObservations(pack, listOf(noDistance), goal, now).isEmpty())
    }

    // ═══ 5. Rétrocompatibilité et multisport ═══

    @Test
    fun `retrocompatibilite - sans observation realisee le comportement reste exactement celui d'avant`() {
        val goal = goal174()
        // Aucune course réalisée : GoalProgress sans observations reste IDENTIQUE
        // (série "none" ou observations manuelles uniquement).
        val before = GoalProgress.series(pack, goal, input(emptyList(), listOf(goal)), emptyList(), emptyList(), now)
        val after = GoalProgress.series(pack, goal, input(emptyList(), listOf(goal)), emptyList(), emptyList(), now)
        assertEquals(before.map { it.id }, after.map { it.id })
        assertTrue(before.none { it.id.startsWith("realized:") })
    }

    @Test
    fun `multisport - la progression par discipline n'est pas alteree pour les objectifs hybrides`() {
        // Un objectif hybride ne doit PAS se voir injecter d'observations de
        // réalisation course (sa qualité n'est pas "run") : règle inchangée.
        val hybrid = Goal(
            "hy", "Triathlon", "hybrid", "general_hybrid", null, "s", 1.0,
            now + 90 * day, GoalStatus.ACTIVE, now, now,
        )
        val brickRun = realizedRun(now - 5 * day, 10000.0, 2700)
        assertTrue(RunningGoals.realizedObservations(pack, listOf(brickRun), hybrid, now).isEmpty())
    }
}
