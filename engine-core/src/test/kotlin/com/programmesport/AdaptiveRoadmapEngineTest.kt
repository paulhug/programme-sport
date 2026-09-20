package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class AdaptiveRoadmapEngineTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun input(pain: List<Pain> = emptyList(), activities: List<Activity> = emptyList()) =
        Input(activities, emptyList(), pain, pack.equipment, Settings(easyPace = 390))

    private fun runGoal(id: String = "run_5k") = Goal(
        id = id,
        name = "Courir 5 km en 25 min",
        quality = "run",
        metric = "run_5k_seconds",
        target = 1500.0,
        unit = "s",
        priority = 1.5,
        deadline = now + 60 * day,
        status = GoalStatus.ACTIVE,
        created = now - 30 * day,
        modified = now,
        lowerIsBetter = true,
    )

    private fun pullupGoal(id: String = "pullups") = Goal(
        id = id,
        name = "15 tractions strictes",
        quality = "pull",
        metric = "exercise_pullup_reps",
        target = 15.0,
        unit = "répétitions",
        priority = 1.0,
        deadline = now + 90 * day,
        status = GoalStatus.ACTIVE,
        created = now - 20 * day,
        modified = now,
        lowerIsBetter = false,
        exerciseTarget = ExerciseGoalSpec("pullup", GoalMeasure.REPS),
    )

    @Test
    fun `running goal generates a complete 5-chapter roadmap with adaptive milestones and session families`() {
        val goal = runGoal()
        val roadmap = AdaptiveRoadmapEngine.buildForGoal(pack, goal, input(), emptyList(), emptyList(), null, now)

        assertEquals("roadmap-goal-${goal.id}", roadmap.id)
        assertEquals("goal", roadmap.kind)
        assertEquals(5, roadmap.chapters.size)
        assertEquals("Fondations & Calibrage", roadmap.chapters[0].title)
        assertEquals(RoadmapConfidence.HIGH, roadmap.chapters[0].confidence)
        assertEquals(RoadmapConfidence.INDICATIVE, roadmap.chapters.last().confidence)

        // Session families and exit criteria must be specified
        assertTrue(roadmap.chapters[0].sessionFamilies.isNotEmpty())
        assertTrue(roadmap.chapters[0].exitCriteria.isNotEmpty())
        assertTrue(roadmap.chapters[0].milestones.isNotEmpty())

        // Without records, missing data must be reported and trajectory is DONNEES_INSUFFISANTES
        assertTrue(roadmap.missingOrUnreliableData.isNotEmpty())
        assertEquals(TrajectoryAppreciation.DONNEES_INSUFFISANTES, roadmap.trajectoryAppreciation)
        assertFalse(roadmap.canAdvanceMilestone)
    }

    @Test
    fun `running goal target always carries a numeric pace, never a bare 'course facile'`() {
        val goal = runGoal()
        val roadmap = AdaptiveRoadmapEngine.buildForGoal(pack, goal, input(), emptyList(), emptyList(), null, now)

        // 1 500 s for 5 km = 300 s/km = 5:00/km, matching the user's own 21,1 km/1 h 50 -> 5:13/km example.
        assertTrue("expected a numeric pace, got: ${roadmap.target.description}", roadmap.target.description.contains("5:00/km"))
        // Durations are now formatted by RunningGoals.durationLabel, shared with the assistant
        // review, so "25 min" reads the same wherever it appears.
        assertTrue("expected a readable duration, got: ${roadmap.target.description}",
            roadmap.target.description.contains("25 min"))
    }

    @Test
    fun `custom distance goal also carries a numeric pace target`() {
        val goal = runGoal().copy(metric = "run_custom_21097_seconds", target = 6600.0, name = "Semi-marathon en 1h50")
        val roadmap = AdaptiveRoadmapEngine.buildForGoal(pack, goal, input(), emptyList(), emptyList(), null, now)

        assertTrue("expected 5:13/km, got: ${roadmap.target.description}", roadmap.target.description.contains("5:13/km"))
    }

    @Test
    fun `strength goal adapts milestones and session families to resistance training`() {
        val goal = pullupGoal()
        val roadmap = AdaptiveRoadmapEngine.buildForGoal(pack, goal, input(), emptyList(), emptyList(), null, now)

        assertEquals("15 tractions strictes", roadmap.title)
        assertTrue(roadmap.chapters[0].objective.contains("repères") || roadmap.chapters[0].objective.contains("placements"))
        assertTrue(roadmap.chapters[1].sessionFamilies.any { it.contains("Séries") || it.contains("volume") || it.contains("accessoires") })
    }

    @Test
    fun `active pain generates clear blocker alerts and impacts associated qualities`() {
        val goal = runGoal()
        val pain = listOf(
            Pain(
                id = "p1",
                zone = "knee",
                side = "gauche",
                intensity = 6,
                at = now - day,
                context = "course",
                rules = emptySet(),
                status = "active",
                note = "Gêne sur appuis longs",
                redFlag = false,
                until = null
            )
        )
        val roadmap = AdaptiveRoadmapEngine.buildForGoal(pack, goal, input(pain = pain), emptyList(), emptyList(), null, now)

        assertTrue(roadmap.risksAndBlockers.any { it.contains("Douleur active") && it.contains("knee") })
        val runQualityImpact = roadmap.qualitiesStatus.find { it.qualityId == "run" }
        assertNotNull(runQualityImpact)
        assertEquals(QualityStatus.LIMITING, runQualityImpact?.status)
    }

    @Test
    fun `program roadmap aggregates child goals, risks and synchronizes milestones`() {
        val program = GoalProgram(
            id = "prog_hyrox",
            title = "Préparation Hybride & HYROX",
            defaultPriority = 1.4,
            defaultDeadline = now + 120 * day,
            created = now - 10 * day,
            modified = now,
        )
        val g1 = runGoal("g1").copy(programId = "prog_hyrox")
        val g2 = pullupGoal("g2").copy(programId = "prog_hyrox")
        val goals = listOf(g1, g2)

        val roadmap = AdaptiveRoadmapEngine.buildForProgram(pack, program, goals, input(), emptyList(), emptyList(), null, now)

        assertEquals("roadmap-program-${program.id}", roadmap.id)
        assertEquals("program", roadmap.kind)
        assertEquals(4, roadmap.chapters.size)
        assertEquals("Phase 1 : Mise en place & Repères synchronisés", roadmap.chapters[0].title)
        assertEquals(ProgrammingPriority.HIGH, roadmap.priority)
    }

    @Test
    fun `achieved or ahead target enables early milestone advancement`() {
        val goal = Goal(
            id = "grip_target",
            name = "Suspension à la barre 60s",
            quality = "grip",
            metric = "grip_seconds",
            target = 60.0,
            unit = "s",
            priority = 1.0,
            deadline = now + 60 * day,
            status = GoalStatus.ACTIVE,
            created = now - 30 * day,
            modified = now,
            lowerIsBetter = false,
        )
        // Simulate observations showing target is already achieved
        val obs = listOf(
            Observation("o1", "grip_seconds", 45.0, "s", now - 20 * day, "UTC", Source(Origin.MANUAL, "Saisie", null, now - 20 * day)),
            Observation("o2", "grip_seconds", 55.0, "s", now - 10 * day, "UTC", Source(Origin.MANUAL, "Saisie", null, now - 10 * day)),
            Observation("o3", "grip_seconds", 62.0, "s", now - day, "UTC", Source(Origin.MANUAL, "Saisie", null, now - day)),
        )
        val roadmap = AdaptiveRoadmapEngine.buildForGoal(pack, goal, input(), emptyList(), obs, null, now)

        assertEquals(TrajectoryAppreciation.EN_AVANCE, roadmap.trajectoryAppreciation)
        assertTrue(roadmap.canAdvanceMilestone)
        assertTrue(roadmap.trajectoryExplanation.contains("Cible atteinte") || roadmap.trajectoryExplanation.contains("avance"))
    }
}
