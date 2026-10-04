package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The taxonomy is the point: the 0.37 recette asked for one PROGRAMMES family with three
 * legible usages, and for functional duplication to be removed. Both are properties of this
 * function, so they are pinned here rather than re-decided screen by screen — which is how two
 * destinations came to look alike while doing different things.
 */
class TrainingProgramsTest {

    private val now = 1_700_000_000_000L
    private val day = 86_400_000L

    private fun goal(
        id: String,
        name: String = id,
        target: Double? = 1080.0,
        deadline: Long? = now + 60 * day,
        status: GoalStatus = GoalStatus.ACTIVE,
        priority: Double = 1.0,
        programId: String? = null,
        unit: String = "s",
    ) = Goal(id, name, "run", "run_5k_seconds", target, unit, priority, deadline, status, now, now, programId = programId)

    private fun program(id: String, title: String = id, status: GoalProgramStatus = GoalProgramStatus.ACTIVE) =
        GoalProgram(id, title, status = status, created = now, modified = now)

    @Test fun `the adaptive plan is always offered, even with nothing recorded yet`() {
        val entries = TrainingPrograms.overview(emptyList(), emptyList(), now)
        val adaptive = entries.filter { it.family == ProgramFamily.ADAPTIVE_PLAN }
        assertEquals(1, adaptive.size)
        assertEquals("coach", adaptive.single().destination)
        assertTrue(adaptive.single().subtitle.contains("premières séances"))
    }

    @Test fun `a goal carried by a programme is listed once, through that programme`() {
        val entries = TrainingPrograms.overview(
            listOf(goal("g1", programId = "p1"), goal("g2", programId = "p1")),
            listOf(program("p1", "Préparation HYROX")),
            now,
        )
        val plans = entries.filter { it.family == ProgramFamily.GOAL_PLAN }
        assertEquals(1, plans.size)
        assertEquals("Préparation HYROX", plans.single().title)
        assertTrue(plans.single().subtitle.startsWith("2 objectifs"))
    }

    @Test fun `a goal outside any programme gets its own plan entry`() {
        val entries = TrainingPrograms.overview(listOf(goal("g1", "Mon 5 km")), emptyList(), now)
        val plans = entries.filter { it.family == ProgramFamily.GOAL_PLAN }
        assertEquals(listOf("Mon 5 km"), plans.map { it.title })
        assertEquals("roadmap", plans.single().destination)
        assertEquals("g1", plans.single().destinationId)
    }

    @Test fun `a goal in an archived programme is not hidden with it`() {
        val entries = TrainingPrograms.overview(
            listOf(goal("g1", "Mon 5 km", programId = "p1")),
            listOf(program("p1", status = GoalProgramStatus.ARCHIVED)),
            now,
        )
        val plans = entries.filter { it.family == ProgramFamily.GOAL_PLAN }
        assertEquals(setOf("saved-programs", "g1"), plans.map { it.id }.toSet())
        val goalPlan = plans.single { it.id == "g1" }
        assertEquals("Mon 5 km", goalPlan.title)
        assertEquals("roadmap", goalPlan.destination)
        assertEquals("g1", goalPlan.destinationId)
        val library = plans.single { it.id == "saved-programs" }
        assertEquals("goal-projects", library.destination)
        assertEquals(null, library.destinationId)
    }

    @Test fun `a direction without a result is served by the adaptive plan, never duplicated`() {
        val vague = goal("g1", "Être plus en forme", target = null, deadline = null)
        assertFalse(TrainingPrograms.isGoalPlan(vague))
        val entries = TrainingPrograms.overview(listOf(vague), emptyList(), now)
        assertTrue(entries.none { it.family == ProgramFamily.GOAL_PLAN })
    }

    @Test fun `a deadline alone is enough to make a plan d'objectif`() {
        assertTrue(TrainingPrograms.isGoalPlan(goal("g1", target = null, deadline = now + 30 * day)))
    }

    @Test fun `paused and archived goals do not appear`() {
        val entries = TrainingPrograms.overview(
            listOf(goal("g1", status = GoalStatus.PAUSED), goal("g2", status = GoalStatus.ARCHIVED)),
            emptyList(),
            now,
        )
        assertTrue(entries.none { it.family == ProgramFamily.GOAL_PLAN })
    }

    @Test fun `the running sessions view stays one tap away when a running goal is live`() {
        val withRunning = TrainingPrograms.overview(listOf(goal("g1")), emptyList(), now)
        assertEquals(
            listOf("coach", "running-program"),
            withRunning.filter { it.family == ProgramFamily.ADAPTIVE_PLAN }.map { it.destination },
        )
    }

    @Test fun `it is not offered when no running goal is live`() {
        val strengthGoal = goal("g1").copy(metric = "pullups_reps", quality = "strength")
        val entries = TrainingPrograms.overview(listOf(strengthGoal), emptyList(), now)
        assertEquals(
            listOf("coach"),
            entries.filter { it.family == ProgramFamily.ADAPTIVE_PLAN }.map { it.destination },
        )
    }

    @Test fun `free sessions are always available, plan or no plan`() {
        val free = TrainingPrograms.overview(emptyList(), emptyList(), now)
            .filter { it.family == ProgramFamily.FREE_SESSION }
        assertEquals(listOf("builder", "assistant"), free.map { it.destination })
    }

    @Test fun `plans are ordered by priority, then by how soon they fall due`() {
        val entries = TrainingPrograms.overview(
            listOf(
                goal("far", "Lointain", priority = 1.0, deadline = now + 200 * day),
                goal("soon", "Proche", priority = 1.0, deadline = now + 10 * day),
                goal("top", "Prioritaire", priority = 1.5, deadline = now + 300 * day),
            ),
            emptyList(),
            now,
        )
        assertEquals(
            listOf("Prioritaire", "Proche", "Lointain"),
            entries.filter { it.family == ProgramFamily.GOAL_PLAN }.map { it.title },
        )
    }

    @Test fun `a passed deadline is stated plainly rather than as a negative countdown`() {
        val entries = TrainingPrograms.overview(listOf(goal("g1", deadline = now - 5 * day)), emptyList(), now)
        assertTrue(entries.single { it.family == ProgramFamily.GOAL_PLAN }.subtitle.contains("échéance dépassée"))
    }

    @Test fun `distant deadlines are counted in weeks, close ones in days`() {
        val close = TrainingPrograms.overview(listOf(goal("g1", deadline = now + 9 * day)), emptyList(), now)
        assertTrue(close.single { it.family == ProgramFamily.GOAL_PLAN }.subtitle.contains("dans 9 jours"))
        val far = TrainingPrograms.overview(listOf(goal("g1", deadline = now + 70 * day)), emptyList(), now)
        assertTrue(far.single { it.family == ProgramFamily.GOAL_PLAN }.subtitle.contains("dans 10 semaines"))
    }

    @Test fun `grouping preserves every entry and every family`() {
        val entries = TrainingPrograms.overview(listOf(goal("g1")), listOf(program("p1")), now)
        val grouped = TrainingPrograms.byFamily(entries)
        assertEquals(ProgramFamily.entries.toSet(), grouped.keys)
        assertEquals(entries.size, grouped.values.sumOf { it.size })
    }
}
