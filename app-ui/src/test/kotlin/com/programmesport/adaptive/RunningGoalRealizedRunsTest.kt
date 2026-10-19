package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

/**
 * Contre-épreuves du raccord « objectif libre → course admissible → Mes objectifs de course »,
 * sur le chemin réel : série `GoalProgress.series(...)` `realized:run` + journal filtré comme
 * `Snapshot.input` (ActivityFacts.isTrainingInput). Aucune règle n'est simulée ici.
 */
class RunningGoalRealizedRunsTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal174() = RunningGoals.timedGoal(pack, RunningGoalRequest(distanceM = 17400.0, targetSeconds = 5400.0), now, "goal-17-4")
    private fun run(id: String, daysAgo: Long, distanceM: Double, active: Long?, elapsed: Long = active ?: 7200,
                    continuity: EffortContinuity = EffortContinuity.CONTINUOUS, state: ActivityState = ActivityState.COMPLETED,
                    review: ReviewState = ReviewState.VERIFIED, origin: Origin = Origin.MEASURED) =
        Activity(id, "run", now - daysAgo * day, "UTC", duration = elapsed, distanceM = distanceM, rpe = 5.0,
            sources = listOf(Source(origin, "Montre", id, now - daysAgo * day)), activeDuration = active,
            effortContinuity = continuity, state = state, reviewState = review)
    /** Même filtre que Snapshot.input : le journal d'entraînement réel. */
    private fun journal(vararg a: Activity) = Input(a.filter { ActivityFacts.isTrainingInput(it) }, emptyList(), emptyList(), emptyList(),
        Settings(easyPace = 390), emptyList(), false, false, emptyList())
    private fun view(goal: Goal, vararg a: Activity) = RunningGoalRealizedRuns.of(pack, goal, journal(*a), emptyList(), now)!!

    // 1. Parcours : objectif libre 17,4 km + course admissible 17,4 km → dernière course comparable.
    @Test fun `1 objectif libre 17,4 km et course admissible donnent la derniere course comparable`() {
        val v = view(goal174(), run("r1", 3, 17400.0, 6300))
        assertEquals(5400.0, v.targetSeconds!!, 0.0)
        assertEquals("r1", v.latest!!.activityId)
        assertEquals(6300.0, v.latest!!.seconds, 0.0)
        assertTrue(v.previous.isEmpty())
    }

    // 2. 17,0 km n'est pas comparable à 17,4 km.
    @Test fun `2 une course de 17,0 km n'est pas comparable`() {
        val v = view(goal174(), run("r17", 3, 17000.0, 6100))
        assertNull(v.latest); assertTrue(v.previous.isEmpty())
        assertTrue(RunningGoalRealizedRuns.absence(v.distanceM).contains("exactement 17,4 km"))
    }

    // 3. Une course ordinaire n'est pas un test standardisé.
    @Test fun `3 une course ordinaire n'est jamais un test standardise`() {
        val goal = goal174()
        val v = view(goal, run("r1", 3, 17400.0, 6300))
        assertNotNull(v.latest)
        val review = RunningGoals.review(pack, goal, emptyList(), now)
        assertNull("aucun résultat standardisé fabriqué", review.latest)
        assertEquals(0, review.comparableCount)
        val ids = GoalProgress.series(pack, goal, journal(run("r1", 3, 17400.0, 6300)), emptyList(), emptyList(), now).map { it.id }
        assertEquals(listOf(RunningGoalRealizedRuns.SERIES_ID), ids.filter { it.startsWith("realized") })
        assertTrue("aucune série de test standardisé créée", ids.none { it.startsWith("test:") })
        assertTrue(RunningGoalRealizedRuns.NOT_A_TEST.contains("pas un test standardisé"))
    }

    // 4. Allure = durée ADMISSIBLE / distance mesurée, avec provenance.
    @Test fun `4 allure depuis la duree admissible et la distance, provenance conservee`() {
        // Pauses déclarées, durée active mesurée 6300 s sur 7200 s écoulées : l'allure suit 6300 s.
        val v = view(goal174(), run("r1", 3, 17400.0, 6300, elapsed = 7200, continuity = EffortContinuity.PAUSES_DECLARED))
        val r = v.latest!!
        assertEquals(6300.0 / 17.4, r.paceSecondsPerKm!!, 1e-9)
        assertEquals("1:45:00 · 6:02/km", RunningGoalRealizedRuns.line(r).substringBefore(" · " + date(r.at)))
        assertEquals("Mesure enregistrée", r.provenance)
        assertTrue(RunningGoalRealizedRuns.line(r).endsWith("Mesure enregistrée"))
    }

    // 5. Durée non admissible (pauses sans durée active, coupure, non vérifiée) : aucun repère.
    @Test fun `5 une duree non admissible ne produit aucun repere`() {
        val g = goal174()
        assertNull(view(g, run("p", 3, 17400.0, null, elapsed = 7200, continuity = EffortContinuity.PAUSES_DECLARED)).latest)
        assertNull(view(g, run("d", 3, 17400.0, null, elapsed = 7000, continuity = EffortContinuity.DATA_GAPS)).latest)
        assertNull(view(g, run("u", 3, 17400.0, 6300, review = ReviewState.entries.first { it != ReviewState.VERIFIED })).latest)
    }

    // 6. Un itinéraire planifié / une activité non complétée n'est pas une performance.
    @Test fun `6 une course prevue ou abandonnee n'est pas une performance`() {
        val g = goal174()
        for (s in listOf(ActivityState.PLANNED, ActivityState.PROPOSED, ActivityState.CANCELLED, ActivityState.ABANDONED))
            assertNull(s.name, view(g, run("x", 3, 17400.0, 6300, state = s)).latest)
    }

    // 7. Correction du journal : la version courante remplace l'ancienne, sans double comptage.
    @Test fun `7 correction du journal sans double comptage`() {
        val g = goal174()
        val before = view(g, run("r1", 3, 17400.0, 6600))
        assertEquals(6600.0, before.latest!!.seconds, 0.0)
        // Le journal ne garde que la version courante de l'entité (même id).
        val after = view(g, run("r1", 3, 17400.0, 6500))
        assertEquals(6500.0, after.latest!!.seconds, 0.0)
        assertTrue(after.previous.isEmpty())
    }

    // 8. Évolution affichée seulement si le moteur l'établit.
    @Test fun `8 evolution seulement si justifiee`() {
        val g = goal174()
        val two = view(g, run("a", 10, 17400.0, 6600), run("b", 3, 17400.0, 6400))
        assertEquals("a", two.previous.single().activityId)
        assertNull("deux courses : aucune évolution affirmée", two.evolution)
        val three = view(g, run("a", 20, 17400.0, 6600), run("b", 10, 17400.0, 6500), run("c", 3, 17400.0, 6400))
        assertEquals(listOf("b", "a"), three.previous.map { it.activityId })
        assertEquals("Évolution favorable observée", three.evolution)
        val stale = view(g, run("a", 80, 17400.0, 6600), run("b", 70, 17400.0, 6500), run("c", 60, 17400.0, 6400))
        assertNull("relevés anciens : aucune évolution affirmée", stale.evolution)
    }

    // 9. Aucune référence : absence dite, aucune prédiction.
    @Test fun `9 sans reference aucune prediction`() {
        val v = view(goal174())
        assertNull(v.latest); assertNull(v.evolution); assertTrue(v.previous.isEmpty())
        val text = RunningGoalRealizedRuns.absence(v.distanceM)
        assertTrue(text.contains("Aucun temps n’est prédit"))
        assertFalse(text.contains("projection", ignoreCase = true))
    }

    // 10. Objectif catalogue (10 km) : tests standardisés intacts, courses réalisées affichées à part.
    @Test fun `10 objectif 10 km catalogue - standardise intact, course realisee distincte`() {
        val g = RunningGoals.timedGoal(pack, RunningGoalRequest(distanceM = 10000.0, targetSeconds = 2700.0), now, "goal-10k")
        val v = view(g, run("r10", 3, 10000.0, 2900))
        assertEquals("r10", v.latest!!.activityId)
        assertNull("une course ordinaire n'entre pas dans les résultats standardisés", RunningGoals.review(pack, g, emptyList(), now).latest)
        assertNull("Cooper/Léger : pas de vue de courses chronométrées",
            RunningGoalRealizedRuns.of(pack, pack.tests.first { it.id == "cooper_720" }.let { c -> goal174().copy(metric = c.metric, unit = RunningGoals.unit(c), target = null) }, journal(), emptyList(), now))
    }
}
