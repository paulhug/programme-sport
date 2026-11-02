package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrickProgramsBudgetTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val goal = Goal(
        "brick-goal", "Objectif course", "run", "run_5k_seconds", null, "s", 1.0,
        null, GoalStatus.ACTIVE, now, now,
    )

    private fun input(
        minutes: Int? = null,
        activities: List<Activity> = emptyList(),
        pain: List<Pain> = emptyList(),
        equipment: List<Equipment> = pack.equipment.map { it.copy(confirmed = true) },
    ) = Input(
        activities = activities,
        goals = listOf(goal),
        pain = pain,
        equipment = equipment,
        settings = Settings(easyPace = 390, coachMaxMinutes = minutes),
    )

    private fun activity(sport: String, minutes: Long, at: Long = now - day) = Activity(
        id = "$sport-$at",
        sport = sport,
        at = at,
        zone = "UTC",
        duration = minutes * 60,
        sources = listOf(Source(Origin.MANUAL, "test", at = at)),
    )

    @Test
    fun `bike run and run bike preserve their declared phases inside 30 45 and 60 minute budgets`() {
        for (minutes in listOf(30, 45, 60)) {
            for ((kind, sequence) in listOf(
                BrickPrograms.Kind.BIKE_RUN to listOf("bike", "run"),
                BrickPrograms.Kind.CUSTOM to listOf("run", "bike"),
            )) {
                val report = BrickPrograms.build(
                    pack, input(minutes), now, goal.id, kind, sequence.takeIf { kind == BrickPrograms.Kind.CUSTOM },
                )

                assertTrue("$minutes min: ${report.blockers}", report.blockers.isEmpty())
                assertEquals(sequence, report.session!!.orderedPhases.map { it.discipline })
                assertTrue(report.session!!.orderedPhases.filter { it.discipline == "run" }.all {
                    it.metrics.paceSecondsPerKm == 390 && it.step.paceLow == 390 && it.step.paceHigh == 410
                })
                assertTrue(
                    "$minutes min budget, estimated ${Coach.estimateMinutes(report.plan!!)}",
                    Coach.estimateMinutes(report.plan!!) <= minutes,
                )
                assertTrue(report.notes.any { it.contains("échauffement et retour compris") })
                assertTrue(report.session!!.transitions.all { it.plannedSeconds == null })
            }
        }
    }

    @Test
    fun `phase volume uses only its own admissible history and prudent defaults otherwise`() {
        val unknown = BrickPrograms.build(pack, input(), now, goal.id).session!!.orderedPhases
        assertEquals(listOf(30 * 60, 30 * 60), unknown.map { it.step.seconds })

        val withBikeHistory = BrickPrograms.build(
            pack, input(activities = listOf(activity("bike", 60))), now, goal.id,
        ).session!!.orderedPhases
        assertEquals(75 * 60, withBikeHistory.single { it.discipline == "bike" }.step.seconds)
        assertEquals(30 * 60, withBikeHistory.single { it.discipline == "run" }.step.seconds)
        assertTrue(withBikeHistory.single { it.discipline == "bike" }.metrics.speedKmh == null)
        assertNull(withBikeHistory.single { it.discipline == "bike" }.metrics.watts)
        val report = BrickPrograms.build(pack, input(activities = listOf(activity("bike", 60))), now, goal.id)
        assertTrue(report.notes.any { it.contains("bike") && it.contains("60 min × 1.25") })
    }

    @Test
    fun `swim bike preserves both phases and refuses unconfirmed discipline equipment`() {
        val swimBike = BrickPrograms.build(
            pack, input(), now, goal.id, BrickPrograms.Kind.CUSTOM, listOf("swim", "bike"),
        )
        assertTrue(swimBike.blockers.toString(), swimBike.blockers.isEmpty())
        assertEquals(listOf("swim", "bike"), swimBike.session!!.orderedPhases.map { it.discipline })
        assertTrue(swimBike.session!!.orderedPhases.all { it.metrics.paceSecondsPer100m == null })
        assertTrue(swimBike.session!!.orderedPhases.all { it.metrics.speedKmh == null && it.metrics.watts == null })

        val noPool = input(equipment = pack.equipment.map { it.copy(confirmed = it.id != "pool") })
        val refusedSwim = BrickPrograms.build(
            pack, noPool, now, goal.id, BrickPrograms.Kind.CUSTOM, listOf("swim", "bike"),
        )
        assertNull(refusedSwim.plan)
        assertTrue(refusedSwim.blockers.any { it.contains("bassin") })

        val pausedSwim = input().copy(settings = Settings(
            easyPace = 390, availability = mapOf("swim" to "paused"),
        ))
        val refusedPause = BrickPrograms.build(
            pack, pausedSwim, now, goal.id, BrickPrograms.Kind.CUSTOM, listOf("swim", "bike"),
        )
        assertNull(refusedPause.plan)
        assertTrue(refusedPause.blockers.any { it.contains("natation") })

        val noBike = input(equipment = pack.equipment.map { it.copy(confirmed = it.id != "bike") })
        val refusedBike = BrickPrograms.build(
            pack, noBike, now, goal.id, BrickPrograms.Kind.CUSTOM, listOf("run", "bike"),
        )
        assertNull(refusedBike.plan)
        assertTrue(refusedBike.blockers.any { it.contains("vélo") })
    }

    @Test
    fun `pain and pause refuse the whole chain without dropping a phase`() {
        val pain = Pain("pain", "genou", "gauche", 3, now, "effort", setOf("no_run"))
        val refusedPain = BrickPrograms.build(pack, input(pain = listOf(pain)), now, goal.id)
        assertNull(refusedPain.plan)
        assertTrue(refusedPain.blockers.any { it.contains("restriction active") })

        val paused = input().copy(settings = Settings(
            easyPace = 390, availability = mapOf("bike" to "paused"),
        ))
        val refusedPause = BrickPrograms.build(pack, paused, now, goal.id)
        assertNull(refusedPause.plan)
        assertTrue(refusedPause.blockers.any { it.contains("vélo") })

        val live = BrickPrograms.build(pack, input().copy(live = true), now, goal.id)
        assertNull(live.plan)
        assertTrue(live.blockers.any { it.contains("séance en cours") })
    }

    @Test
    fun `return after interruption scales only running volume and creates no catch up debt`() {
        val input = input(activities = listOf(activity("run", 40, now - 15 * day)))
        val report = BrickPrograms.build(pack, input, now, goal.id)
        assertTrue(report.blockers.toString(), report.blockers.isEmpty())
        assertEquals(35 * 60, report.session!!.orderedPhases.single { it.discipline == "run" }.step.seconds)
        assertEquals(30 * 60, report.session!!.orderedPhases.single { it.discipline == "bike" }.step.seconds)
        assertTrue(report.notes.any { it.contains("plafonné à 70 %") })
        assertTrue(report.notes.any { it.contains("aucune séance à rattraper") })
    }

    @Test
    fun `too small budget refuses instead of removing a declared phase`() {
        val report = BrickPrograms.build(pack, input(15), now, goal.id)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("budget") })
    }

    @Test
    fun `unequal bike history and short budget refuse when allocation would undercut a phase`() {
        val report = BrickPrograms.build(
            pack,
            input(minutes = 30, activities = listOf(activity("bike", 120))),
            now,
            goal.id,
        )

        assertNull(report.plan)
        assertNull(report.session)
        assertTrue(report.blockers.any { it.contains("chaque phase à au moins 5 minutes") })
    }

    @Test
    fun `run phase refuses when its authorized pace reference is absent`() {
        val noPace = input().copy(settings = Settings(coachMaxMinutes = null))
        val report = BrickPrograms.build(pack, noPace, now, goal.id)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("allure facile actuelle") })
    }
}
