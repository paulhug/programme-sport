package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SPORT 50 — DURÉE ACTIVE, PAUSES ET PROGRESSION MULTISPORT RÉELLE.
 *
 * Cas limites du contrat : temps écoulé vs durée d'effort mesurée, pauses
 * volontaires, périodes sans données, effort continu démontré seulement quand
 * la conclusion est justifiée, admissibilité par discipline — et une sortie
 * avec pause ne devient JAMAIS automatiquement une course continue démontrée.
 */
class ActiveDurationTest {
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal() =
        Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, now + 60 * day, GoalStatus.ACTIVE, now, now)

    private val pack = ContentPack.load()

    private fun input(activities: List<Activity>, goals: List<Goal> = listOf(goal())) = Input(
        activities, goals, emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = 390, coachMaxMinutes = null), emptyList(), false, false, emptyList(),
    )

    private fun activity(
        sport: String,
        elapsedSeconds: Long?,
        distanceM: Double? = null,
        activeSeconds: Long? = null,
        continuity: EffortContinuity = EffortContinuity.PAR_DEFAULT,
        at: Long = now - 2 * day,
    ) = Activity(
        "a-$sport-$elapsedSeconds-$activeSeconds-$continuity-$at", sport, at, "UTC",
        duration = elapsedSeconds, distanceM = distanceM, rpe = 4.0,
        sources = listOf(Source(Origin.MEASURED, "gps", "rec", at)),
        activeDuration = activeSeconds, effortContinuity = continuity,
    )

    // — 1. Verdicts explicites par configuration —
    @Test
    fun `continuous run with measured active duration is fully admitted`() {
        val v = ActiveDuration.verdict(activity("run", 3600, 10000.0, 3500, EffortContinuity.CONTINUOUS))
        assertEquals(ActiveDuration.Admissibility.ADMITTED_CONTINUOUS, v.admissibility)
        assertEquals(3500L, v.admissibleSeconds)
        assertTrue(v.continuousEffortDemonstrated)
        assertTrue(ActiveDuration.demonstratesContinuousRun(
            activity("run", 3600, 10000.0, 3500, EffortContinuity.CONTINUOUS)))
    }

    @Test
    fun `run with pauses and measured active duration is effort volume never continuous run`() {
        val a = activity("run", 5400, 10000.0, 3300, EffortContinuity.PAUSES_DECLARED)
        val v = ActiveDuration.verdict(a)
        assertEquals(ActiveDuration.Admissibility.ADMITTED_EFFORT_VOLUME, v.admissibility)
        assertEquals(3300L, v.admissibleSeconds)
        // La conclusion clé : PAS une course continue démontrée.
        assertFalse(v.continuousEffortDemonstrated)
        assertFalse(ActiveDuration.demonstratesContinuousRun(a))
        assertTrue(v.reason.contains("N'EST PAS une course continue démontrée"))
    }

    @Test
    fun `run with pauses but no active duration is rejected from references`() {
        val a = activity("run", 5400, 10000.0, null, EffortContinuity.PAUSES_DECLARED)
        val v = ActiveDuration.verdict(a)
        assertEquals(ActiveDuration.Admissibility.REJECTED, v.admissibility)
        assertNull(v.admissibleSeconds)
        assertTrue(v.reason.contains("ne prouve ni allure ni effort continu"))
    }

    @Test
    fun `data gaps reject the outing from any automatic reference`() {
        val a = activity("run", 3600, 10000.0, 3500, EffortContinuity.DATA_GAPS)
        val v = ActiveDuration.verdict(a)
        assertEquals(ActiveDuration.Admissibility.REJECTED, v.admissibility)
        assertTrue(v.reason.contains("Périodes sans données"))
        // Marche et vélo aussi : aucune conclusion d'effort possible.
        assertEquals(ActiveDuration.Admissibility.REJECTED, ActiveDuration.verdict(
            activity("walk", 3600, null, null, EffortContinuity.DATA_GAPS)).admissibility)
    }

    @Test
    fun `incoherent active duration above elapsed is rejected never silently corrected`() {
        val a = activity("run", 3000, 10000.0, 4000, EffortContinuity.CONTINUOUS)
        val v = ActiveDuration.verdict(a)
        assertEquals(ActiveDuration.Admissibility.REJECTED, v.admissibility)
        assertTrue(v.reason.contains("incohérente"))
    }

    @Test
    fun `undocumented continuity keeps the exact historical behaviour`() {
        // PAR_DEFAULT : durée écoulée admissible en volume — rétrocompatibilité.
        val v = ActiveDuration.verdict(activity("run", 1800, 5000.0))
        assertEquals(ActiveDuration.Admissibility.ADMITTED_ELAPSED_VOLUME, v.admissibility)
        assertEquals(1800L, v.admissibleSeconds)
        assertFalse(v.continuousEffortDemonstrated)
    }

    @Test
    fun `walk and bike admit elapsed volume with pauses continuity not pretended`() {
        // Marche avec pauses déclarées, sans durée active : le volume écoulé reste
        // admissible (les pauses y sont naturelles), la continuité n'est pas prétendue.
        val walk = ActiveDuration.verdict(activity("walk", 5400, null, null, EffortContinuity.PAUSES_DECLARED))
        assertEquals(ActiveDuration.Admissibility.ADMITTED_ELAPSED_VOLUME, walk.admissibility)
        assertEquals(5400L, walk.admissibleSeconds)
        assertFalse(walk.continuousEffortDemonstrated)
        // Vélo : mêmes règles.
        val bike = ActiveDuration.verdict(activity("bike", 4800, 25000.0, null, EffortContinuity.PAUSES_DECLARED))
        assertEquals(ActiveDuration.Admissibility.ADMITTED_ELAPSED_VOLUME, bike.admissibility)
        // Avec durée active mesurée : elle PRIME (le temps de pause n'entre plus).
        val bikeActive = ActiveDuration.verdict(activity("bike", 4800, 25000.0, 4200, EffortContinuity.PAUSES_DECLARED))
        assertEquals(4200L, bikeActive.admissibleSeconds)
    }

    // — 2. La sortie longue exige un effort réellement démontrable —
    @Test
    fun `long run base requires admissible effort not pause inflated elapsed time`() {
        // Dernière sortie : 60 min ÉCOULÉES dont 20 min de pauses, durée active 40 min.
        // La base démontrée est 40 min — PAS 60.
        val run = listOf(activity("run", 3600, 9000.0, 2400, EffortContinuity.PAUSES_DECLARED))
        val p = SessionOnDemand.propose(
            pack, input(run), now,
            SessionOnDemandRequest(kind = SessionKind.RUN, minutes = 60, runKind = RunSessionsOnDemand.Kind.LONG_RUN, at = now),
        )
        assertNull("Un volume avec pauses ne prouve pas une course continue", p.plan)
        assertTrue(p.blockers.any { it.contains("Sortie longue") })
        val continuous = run.single().copy(effortContinuity = EffortContinuity.CONTINUOUS)
        val admitted = SessionOnDemand.propose(pack, input(listOf(continuous)), now,
            SessionOnDemandRequest(kind = SessionKind.RUN, minutes = 60,
                runKind = RunSessionsOnDemand.Kind.LONG_RUN, at = now))
        assertTrue(admitted.blockers.joinToString(" | "), admitted.blockers.isEmpty())
        assertEquals(42 * 60, admitted.plan!!.plan.steps.first { it.block == Block.MAIN }.seconds!!)

    }

    @Test
    fun `long run with only pause inflated elapsed time and no active duration is refused`() {
        // 60 min écoulées, pauses déclarées, AUCUNE durée active : inadmissible —
        // la sortie ne prouve pas 40 min d'effort continu.
        val run = listOf(activity("run", 3600, 9000.0, null, EffortContinuity.PAUSES_DECLARED))
        val p = SessionOnDemand.propose(
            pack, input(run), now,
            SessionOnDemandRequest(kind = SessionKind.RUN, minutes = 90, runKind = RunSessionsOnDemand.Kind.LONG_RUN, at = now),
        )
        assertNull(p.plan)
        assertTrue(
            "refus sortie longue attendu : ${p.blockers}",
            p.blockers.any { it.contains("Sortie longue") && (it.contains("allongez") || it.contains("commencez par une course facile")) },
        )
    }

    // — 3. Allure honnête : la durée active prime dans EnduranceProgress —
    @Test
    fun `endurance pace uses active duration not pause inflated elapsed time`() {
        // 10 km en 60 min écoulées dont 15 min de pauses → allure sur 45 min actives.
        val run = listOf(activity("run", 3600, 10000.0, 2700, EffortContinuity.PAUSES_DECLARED))
        val review = EnduranceProgress.build(run, "run", now)
        val latest = review.latest
        assertNotNull(latest)
        assertEquals(2700L, latest!!.durationSeconds)
        // Allure = 2700 s / 10 km = 270 s/km — PAS 360 s/km (gonflée par les pauses).
        assertEquals(270.0, latest.paceSecondsPerKm!!, 0.5)
    }

    @Test
    fun `rejected outing does not feed endurance references`() {
        // Sortie avec pauses sans durée active : rejetée — l'allure n'est pas calculée.
        val run = listOf(activity("run", 3600, 10000.0, null, EffortContinuity.PAUSES_DECLARED))
        val review = EnduranceProgress.build(run, "run", now)
        val latest = review.latest
        assertNotNull(latest)
        assertNull("une sortie rejetée ne nourrit pas l'allure", latest!!.paceSecondsPerKm)
    }

    // — 4. Volumes multisport : la durée active prime —
    @Test
    fun `multisport demonstrated volume uses active duration`() {
        // Vélo : 60 min écoulées, 45 min actives → borne démontrée 45 × 1,25 = 56,25,
        // plafonnée par le budget (60 - 12 = 48).
        val bike = listOf(activity("bike", 3600, 25000.0, 2700, EffortContinuity.PAUSES_DECLARED))
        val p = SessionOnDemand.propose(
            pack, input(bike), now,
            SessionOnDemandRequest(kind = SessionKind.BIKE, minutes = 60, sessionEquipment = emptySet(), at = now),
        )
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val main = p.plan!!.plan.steps.first { it.block == Block.MAIN }
        assertEquals(48 * 60, main.seconds!!)
    }

    @Test
    fun `rejected multisport outing does not inflate demonstrated level`() {
        // Sortie vélo avec périodes sans données : rejetée — le volume retombe sur
        // le prudent (30 min), PAS sur le temps écoulé gonflé.
        val bike = listOf(activity("bike", 5400, 30000.0, null, EffortContinuity.DATA_GAPS))
        val p = SessionOnDemand.propose(
            pack, input(bike), now,
            SessionOnDemandRequest(kind = SessionKind.BIKE, minutes = 60, sessionEquipment = emptySet(), at = now),
        )
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val main = p.plan!!.plan.steps.first { it.block == Block.MAIN }
        assertEquals("le rejet retombe sur le volume prudent", 30 * 60, main.seconds!!)
        assertTrue(p.notices.any { it.contains("volume prudent de démarrage") })
    }

    // — 5. Ruck : la charge démontrée exige une durée admissible suffisante —
    @Test
    fun `ruck demonstrated carried load requires admissible effort duration`() {
        // Ruck 50 min écoulées dont 25 de pauses (25 min actives < 30 requises) :
        // la charge n'est PAS reprise comme démontrée — inconnue dite.
        val ruck = listOf(activity("ruck", 3000, 4000.0, 1500, EffortContinuity.PAUSES_DECLARED).let {
            it.copy(carriedKg = 15.0)
        })
        val p = SessionOnDemand.propose(
            pack, input(ruck), now,
            SessionOnDemandRequest(kind = SessionKind.RUCK, minutes = 45, sessionEquipment = emptySet(), at = now),
        )
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val main = p.plan!!.plan.steps.first { it.block == Block.MAIN }
        assertTrue("charge inconnue attendue", main.instruction.contains("Poids porté INCONNU"))
        // Avec 35 min actives ≥ 30 : la charge démontrée est reprise.
        val ruckOk = listOf(activity("ruck", 3000, 4000.0, 2100, EffortContinuity.PAUSES_DECLARED).let {
            it.copy(carriedKg = 15.0)
        })
        val p2 = SessionOnDemand.propose(
            pack, input(ruckOk), now,
            SessionOnDemandRequest(kind = SessionKind.RUCK, minutes = 45, sessionEquipment = emptySet(), at = now),
        )
        assertTrue(p2.blockers.isEmpty())
        val main2 = p2.plan!!.plan.steps.first { it.block == Block.MAIN }
        assertTrue("charge démontrée attendue", main2.instruction.contains("Poids porté : 15.0 kg, repris de votre dernier ruck démontré"))
    }

    // — 6. Rétrocompatibilité : sorties historiques sans nouveaux champs —
    @Test
    fun `historical outings without new fields keep the exact previous behaviour`() {
        // Sortie cp46-49B classique : PAR_DEFAULT, durée écoulée — tout inchangé.
        val run = listOf(activity("run", 2400, 8000.0))
        val p = SessionOnDemand.propose(
            pack, input(run), now,
            SessionOnDemandRequest(kind = SessionKind.RUN, minutes = 45, runKind = RunSessionsOnDemand.Kind.EASY, at = now),
        )
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        // 40 min écoulées × 1,25 = 50 → budget (45 - 18 = 27 min).
        val main = p.plan!!.plan.steps.first { it.block == Block.MAIN }
        assertEquals(27 * 60, main.seconds!!)
        val v = ActiveDuration.verdict(run.single())
        assertEquals(ActiveDuration.Admissibility.ADMITTED_ELAPSED_VOLUME, v.admissibility)
    }

    // — 7. Natation : durée active prime, aucune distance inventée —
    @Test
    fun `swim uses active duration when measured`() {
        val swim = listOf(activity("swim", 2400, null, 1500, EffortContinuity.PAUSES_DECLARED))
        val p = SessionOnDemand.propose(
            pack, input(swim), now,
            SessionOnDemandRequest(kind = SessionKind.SWIM, minutes = 45, sessionEquipment = setOf("pool"), at = now),
        )
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val main = p.plan!!.plan.steps.first { it.block == Block.MAIN }
        // 25 min actives × 1,25 = 31,25 min = 1875 s, sous le plafond budget (35 min).
        assertEquals(1875, main.seconds!!)
    }
}
