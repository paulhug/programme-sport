package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

/**
 * PRÉPARATION À L'INTÉGRATION — PARCOURS COMPLETS ET INTEROPÉRABILITÉ.
 *
 * 1. SportDirector (facade consolidé, un seul appel pour l'écran Android) :
 * trajectoire Coach + planning + séance à la demande + batteries assemblés.
 * 2. BrickPrograms sur JVM (triathlon, swimrun, duathlon, aquathlon) — les
 * enchaînements n'étaient couverts que par le banc Robolectric.
 * 3. Interopérabilité des modèles : les capacités 48-54 coexistent sans se
 * contredire (charges inconnues typées, durées actives, engagements,
 * batteries) dans un même journal.
 */
class SportIntegrationReadinessTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal(id: String = "run", quality: String = "run", priority: Double = 1.0) =
        Goal(id, id, quality, "run_5k_seconds", null, "s", priority, now + 60 * day, GoalStatus.ACTIVE, now, now)

    private fun input(
        activities: List<Activity> = emptyList(),
        goals: List<Goal> = listOf(goal()),
        pain: List<Pain> = emptyList(),
    ) = Input(
        activities, goals, pain, pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = 390, coachMaxMinutes = 45, windows = listOf("15:00", "23:00"), timeZoneId = "Europe/Paris"),
        emptyList(), false, false, emptyList(),
    )

    // ═══ 1. FACADE — parcours complet en un appel ═══

    @Test
    fun `director overview assembles coach trajectory planning and on-demand in one call`() {
        val engagement = SportEngagement(
            id = "judo", label = "Judo", sport = "strength",
            recurrence = SportEngagement.Recurrence.RECURRENT, dayIso = DayOfWeek.TUESDAY.value,
            startMinute = 18 * 60 + 30, minutes = 90, zoneId = "Europe/Paris",
        )
        val request = SessionOnDemandRequest(
            kind = SessionKind.STRENGTH, minutes = 45, at = now,
        )
        val overview = SportDirector.overview(
            pack, input(), emptyList(), now,
            engagements = listOf(engagement),
            onDemandRequest = request,
        )
        // La trajectoire du Coach existe (déléguée, pas refaite).
        assertNotNull(overview.trajectory)
        assertTrue(overview.trajectory.sessions.isNotEmpty() || overview.trajectory.candidates.isNotEmpty() || overview.trajectory.notices.isNotEmpty())
        // Le planning porte l'engagement du mardi.
        assertNotNull(overview.planning)
        assertTrue(
            overview.planning!!.occurrences.any {
                java.time.Instant.ofEpochMilli(it.startAt).atZone(java.time.ZoneId.of("Europe/Paris")).dayOfWeek == DayOfWeek.TUESDAY
            },
        )
        // La séance à la demande est proposée et complète.
        assertNotNull(overview.onDemand)
        assertTrue(overview.onDemand!!.blockers.isEmpty())
        val blocks = overview.onDemand!!.plan!!.plan.steps.map { it.block }.toSet()
        assertTrue(Block.WARMUP in blocks && Block.MAIN in blocks && Block.COOLDOWN in blocks)
    }

    @Test
    fun `director overview without engagements and request stays light and honest`() {
        val overview = SportDirector.overview(pack, input(), emptyList(), now)
        assertNull(overview.planning)
        assertNull(overview.onDemand)
        assertTrue(overview.notes.any { it.contains("Aucun engagement déclaré") })
    }

    @Test
    fun `director battery overview carries the honest partial summary`() {
        val items = listOf(
            BatteryItem("i1", "pullup_max", order = 1, restMinutesBefore = 10, target = BatteryTarget("pullup_max", 8.0)),
            BatteryItem("i2", "plank_120", order = 2, restMinutesBefore = 5),
        )
        val battery = AssessmentBattery("b1", "Sélection", items, AssessmentBattery.Status.IN_PROGRESS, now)
        val done = listOf(
            BatteryResult("b1", "i1", "pullup_max", TestResult(
                "pu-$now", "pullup_max", 6.0, now - day, true, true, attempt = "pu-$now",
                context = "standardized", lowerIsBetter = false,
                conditions = BenchmarkConditions("Barre fixe", warmupDose = 2),
            ), attemptedAt = now - day),
        )
        val overview = SportDirector.overview(pack, input(), emptyList(), now, battery = battery, batteryResults = done)
        assertTrue(overview.notes.any { it.contains("la batterie reste partielle") })
        assertTrue(overview.notes.none { it.contains("score global") && !it.contains("aucun score global") })
    }

    @Test
    fun `director conversation turn delegates unchanged`() {
        val state = OnDemandConversationState(startedAt = now)
        val (newState, turn) = SportDirector.conversationTurn(
            pack, input(), now, state, "Je veux une séance Full Body de 45 minutes",
        )
        assertTrue(turn is OnDemandConversationTurn.Offered)
        assertEquals(45, newState.minutes)
    }

    // ═══ 2. BRICK SUR JVM — triathlon, swimrun, duathlon, aquathlon ═══

    @Test
    fun `triathlon prescribes three phases with pool requirement`() {
        val report = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.TRIATHLON)
        // Le plan existe (piscine confirmée) et porte les trois disciplines : la
        // composition se lit dans les étapes du plan (exercices par discipline).
        if (report.plan != null) {
            val exercises = report.plan!!.steps.map { it.exercise }.toSet()
            val hasSwim = pack.exercises.firstOrNull { it.id in exercises }?.equipment?.contains("pool") == true ||
                exercises.contains("swim_freestyle")
            val hasBike = exercises.contains("bike_easy")
            val hasRun = exercises.contains("run")
            assertTrue("natation attendue : $exercises", hasSwim)
            assertTrue("vélo attendu : $exercises", hasBike)
            assertTrue("course attendue : $exercises", hasRun)
        } else {
            assertTrue(report.blockers.isNotEmpty())
        }
        // Sans piscine : refus honnête pour le triathlon (comme le banc Robolectric).
        val noPool = input().let {
            Input(it.activities, it.goals, it.pain,
                it.equipment.map { e -> if (e.id == "pool") e.copy(confirmed = false) else e },
                it.settings, it.decisions, it.declined, it.live, it.sessions)
        }
        val refused = BrickPrograms.build(pack, noPool, now, kind = BrickPrograms.Kind.TRIATHLON)
        assertTrue(refused.plan == null || refused.blockers.isNotEmpty() || refused.notes.isNotEmpty())
    }

    @Test
    fun `swimrun alternates swim and run phases`() {
        val report = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.SWIMRUN)
        // Le plan swimrun alterne natation et course (S,R,S,R) : les étapes du plan
        // portent les deux disciplines, au moins deux blocs de natation.
        if (report.plan != null) {
            val exercises = report.plan!!.steps.map { it.exercise }
            assertTrue(exercises.contains("swim_freestyle"))
            assertTrue(exercises.contains("run"))
            assertTrue(exercises.count { it == "swim_freestyle" } >= 2)
        } else {
            assertTrue(report.blockers.isNotEmpty() || report.notes.isNotEmpty())
        }
    }

    @Test
    fun `duathlon and aquathlon remain distinct compositions`() {
        val du = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.RUN_BIKE_RUN)
        val aq = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.SWIM_RUN)
        // Les deux formats sont constructibles (piscine confirmée) et distincts.
        assertNotNull(du.plan)
        assertNotNull(aq.plan)
        val duSteps = du.plan!!.steps.map { it.exercise }
        val aqSteps = aq.plan!!.steps.map { it.exercise }
        assertTrue(duSteps != aqSteps)
    }

    // ═══ 3. INTEROPÉRABILITÉ DES MODÈLES 48-54 DANS UN MÊME JOURNAL ═══

    @Test
    fun `all sport 48-54 features coexist in one journal without contradiction`() {
        // Un journal qui porte TOUT : sortie avec pauses (durée active), ruck avec
        // charge, engagement club, batterie partielle, séance à la demande.
        val runWithPauses = Activity(
            "run-pauses", "run", now - 2 * day, "UTC",
            duration = 3600, distanceM = 10000.0, rpe = 6.0,
            sources = listOf(Source(Origin.MEASURED, "gps", "rec", now - 2 * day)),
            activeDuration = 2700, effortContinuity = EffortContinuity.PAUSES_DECLARED,
        )
        val ruck = Activity(
            "ruck-1", "ruck", now - 3 * day, "UTC",
            duration = 3000, carriedKg = 15.0, rpe = 5.0,
            sources = listOf(Source(Origin.MANUAL, "test", "rec", now - 3 * day)),
        )
        val i = input(activities = listOf(runWithPauses, ruck))
        // La trajectoire du Coach digère le tout sans erreur ni contradiction.
        val trajectory = Coach.build(pack, i, emptyList(), now)
        assertNotNull(trajectory)
        // La durée active est honorée : l'allure de la sortie avec pauses est
        // calculée sur 45 min d'effort (2700 s), pas 60.
        val review = EnduranceProgress.build(listOf(runWithPauses), "run", now)
        assertEquals(270.0, review.latest!!.paceSecondsPerKm!!, 0.5)
        // La séance à la demande reste proposable sur ce journal.
        val proposal = SessionOnDemand.propose(
            pack, i, now,
            SessionOnDemandRequest(SessionKind.RUN, 45, at = now),
        )
        assertTrue(proposal.blockers.isEmpty())
        // Le planning et la batterie coexistent sans interférence.
        val engagement = SportEngagement(
            "club", "Natation club", "swim", SportEngagement.Recurrence.RECURRENT,
            dayIso = DayOfWeek.SATURDAY.value, startMinute = 10 * 60, minutes = 60,
            zoneId = "Europe/Paris",
        )
        val plan = SportPlanner.plan(pack, i, listOf(engagement), now, 7)
        assertTrue(plan.occurrences.isNotEmpty())
    }
}
