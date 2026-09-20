package com.programmesport

import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

/**
 * Non-regression for the Galaxy report of 20 September 2026, points 5 and 6: "je veux un
 * programme d'entraînement pour courir 23 km en 1 h 45" was understood as "Course prévue", and
 * no training plan was reachable afterwards.
 *
 * The chain verified here is the one that was broken in two places: understanding the sentence
 * at all, and materialising a goal whose metric the roadmap engine can resolve. A goal created
 * with `metric = "custom_progress"` — what the assistant produced until 0.33 — passes neither.
 */
class RunningGoalFromConversationTest {
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = 1_758_000_000_000L

    private fun runningGoal(text: String): AssistantIntent.RunningGoal {
        val proposal = AssistantIntake.parse(text, now, zone)
        return proposal.intents.filterIsInstance<AssistantIntent.RunningGoal>().single()
    }

    @Test fun `the exact recette sentence yields distance, target time, pace and a plan request`() {
        val intent = runningGoal("Bonjour, je veux un programme d'entraînement pour courir 23 km en 1 h 45.")
        assertEquals(23_000.0, intent.request.distanceM, 0.0)
        assertEquals(6_300.0, intent.request.targetSeconds!!, 0.0)
        assertEquals("4:34/km", RunningGoals.paceLabel(intent.request.secondsPerKm!!))
        assertTrue("the user asked for a programme, not just a goal", intent.planRequested)
    }

    @Test fun `it is no longer read as a planned outing`() {
        val proposal = AssistantIntake.parse("je veux un programme pour courir 23 km en 1 h 45", now, zone)
        assertTrue(
            "\"Course prévue\" was the 0.33 behaviour",
            proposal.intents.none { it is AssistantIntent.PlannedActivity },
        )
    }

    @Test fun `the materialised goal is resolvable by the roadmap, unlike a custom_progress goal`() {
        val intent = runningGoal("je veux un plan pour courir 23 km en 1 h 45")
        val goal = AssistantIntake.materialize(
            AssistantProposal("x", listOf(intent), emptyList()), now, zone, pack,
        ).single() as Goal
        assertEquals("run_custom_23000_seconds", goal.metric)
        assertEquals("s", goal.unit)
        assertEquals(6_300.0, goal.target!!, 0.0)
        assertEquals(true, goal.lowerIsBetter)
        assertNotNull("the roadmap must be able to resolve the protocol", RunningGoals.protocol(pack, goal))

        val free = Goal("g", "Courir 23 km", null, "custom_progress", 6300.0, "s", 1.0, null, GoalStatus.ACTIVE, now, now)
        assertNull("this is what the assistant produced until 0.33", RunningGoals.protocol(pack, free))
    }

    @Test fun `a named distance resolves to the catalogue protocol rather than a custom one`() {
        val intent = runningGoal("objectif semi-marathon en 1h50")
        assertEquals(21_000.0, intent.request.distanceM, 0.0)
        val goal = AssistantIntake.materialize(
            AssistantProposal("x", listOf(intent), emptyList()), now, zone, pack,
        ).single() as Goal
        assertEquals("run_21k_seconds", goal.metric)
        assertEquals("5:14/km", RunningGoals.paceLabel(intent.request.secondsPerKm!!))
    }

    @Test fun `h mm ss is not read as mm ss`() {
        val intent = runningGoal("je voudrais préparer un marathon en 3:30:00")
        assertEquals(12_600.0, intent.request.targetSeconds!!, 0.0)
        assertEquals("5:00/km", RunningGoals.paceLabel(intent.request.secondsPerKm!!))
    }

    @Test fun `the rule is generic, not keyed on the sentence of the report`() {
        listOf(
            "je veux courir 5 km en 22 min" to 5_000.0,
            "objectif 10 km en 45 min" to 10_000.0,
            "j'aimerais préparer un marathon en 3 h 30" to 42_000.0,
            "je vise 1500 m en 5 min" to 1_500.0,
        ).forEach { (text, metres) ->
            assertEquals(text, metres, runningGoal(text).request.distanceM, 0.0)
        }
    }

    @Test fun `a future outing is still a planned activity, not a goal`() {
        val proposal = AssistantIntake.parse("je compte courir demain à 18h", now, zone)
        assertTrue(proposal.intents.any { it is AssistantIntent.PlannedActivity })
        assertTrue(proposal.intents.none { it is AssistantIntent.RunningGoal })
    }

    @Test fun `a completed run stays a completed activity`() {
        val proposal = AssistantIntake.parse("j'ai couru 8 km hier", now, zone)
        assertTrue(proposal.intents.any { it is AssistantIntent.CompletedActivity })
        assertTrue(proposal.intents.none { it is AssistantIntent.RunningGoal })
    }

    @Test fun `a goal without a target time asks for the chrono instead of inventing one`() {
        val proposal = AssistantIntake.parse("je veux un programme pour courir 23 km", now, zone)
        val intent = proposal.intents.filterIsInstance<AssistantIntent.RunningGoal>().single()
        assertNull(intent.request.targetSeconds)
        assertTrue(proposal.issues.any { it.contains("Temps cible non précisé") })
    }

    @Test fun `an impossible pace is reported for confirmation, never stored silently`() {
        val proposal = AssistantIntake.parse("je veux un programme pour courir 42 km en 30 min", now, zone)
        assertTrue(proposal.issues.any { it.contains("record du monde") })
    }

    @Test fun `a bare distance without running context is not turned into a running goal`() {
        val proposal = AssistantIntake.parse("je veux un programme de 23 km de vélo", now, zone)
        assertTrue(proposal.intents.none { it is AssistantIntent.RunningGoal })
    }
}

/**
 * Point 6 of the Galaxy report: after understanding the request, a real plan must be
 * reachable — objective, distance, chrono, pace, phases, upcoming sessions, "pourquoi".
 * This walks the whole chain in one test: sentence → intent → canonical goal → roadmap.
 */
class ConversationToRoadmapTest {
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = 1_800_000_000_000L

    @Test fun `the recette sentence produces a roadmap with a figured pace and phases`() {
        val proposal = AssistantIntake.parse(
            "je veux un programme d'entraînement pour courir 23 km en 1 h 45", now, zone,
        )
        val goal = AssistantIntake.materialize(
            AssistantProposal("x", proposal.intents, emptyList()), now, zone, pack,
        ).filterIsInstance<Goal>().single()

        val roadmap = AdaptiveRoadmapEngine.buildForGoal(
            pack, goal,
            Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings(easyPace = 390)),
            emptyList(), emptyList(), null, now,
        )

        assertTrue("the target must carry the distance", roadmap.target.description.contains("23 km"))
        assertTrue("the target must carry the chrono", roadmap.target.description.contains("1 h 45"))
        assertTrue(
            "the target must carry a figured pace, never just \"course facile\"",
            roadmap.target.description.contains("4:34/km"),
        )
        assertTrue("a roadmap must have phases", roadmap.chapters.isNotEmpty())
        assertTrue(roadmap.chapters.all { it.objective.isNotBlank() })
        assertNotNull("a roadmap must name the next milestone", roadmap.nextMilestone)
        assertEquals("roadmap-goal-${goal.id}", roadmap.id)
    }
}

/**
 * The model-driven path. Until 0.33 the tool vocabulary had no way to express a timed running
 * target, so even a perfectly behaving model could only answer `plan_activity` — which is what
 * produced "Course prévue" on the device.
 */
class RunningGoalToolTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val utc = java.time.ZoneOffset.UTC

    private fun bind(json: String, text: String) = AssistantOrchestrator.bind(
        text, AssistantOrchestrator.decode(json), now, utc, emptyList(), emptyList(), emptyList(), "fixture",
    )

    @Test fun `create_running_goal binds distance, chrono and plan request`() {
        val result = bind(
            """{"tools":[{"name":"create_running_goal","arguments":{"distance_m":"23000","target_time":"1:45:00","wants_plan":"true"}}],"answer":"ok"}""",
            "je veux un programme pour courir 23 km en 1 h 45",
        )
        val intent = result.proposal.intents.filterIsInstance<AssistantIntent.RunningGoal>().single()
        assertEquals(23_000.0, intent.request.distanceM, 0.0)
        assertEquals(6_300.0, intent.request.targetSeconds!!, 0.0)
        assertTrue(intent.planRequested)
        assertTrue(result.proposal.issues.isEmpty())

        val goal = AssistantIntake.materialize(result.proposal, now, utc, pack).filterIsInstance<Goal>().single()
        assertNotNull(RunningGoals.protocol(pack, goal))
    }

    @Test fun `a missing chrono is reported rather than invented`() {
        val result = bind(
            """{"tools":[{"name":"create_running_goal","arguments":{"distance_m":"23000"}}],"answer":"ok"}""",
            "je veux un programme pour courir 23 km",
        )
        val intent = result.proposal.intents.filterIsInstance<AssistantIntent.RunningGoal>().single()
        assertNull("no target time may be fabricated", intent.request.targetSeconds)
        assertTrue(result.proposal.issues.any { it.contains("Temps cible non précisé") })
    }

    @Test fun `an out-of-range distance is refused without executing anything`() {
        val result = bind(
            """{"tools":[{"name":"create_running_goal","arguments":{"distance_m":"900000","target_time":"1:45:00"}}],"answer":"ok"}""",
            "objectif absurde",
        )
        assertTrue(result.proposal.intents.isEmpty())
        assertTrue(result.proposal.issues.any { it.contains("create_running_goal") })
    }

    @Test fun `an unknown argument is rejected by the schema`() {
        assertThrows(IllegalArgumentException::class.java) {
            AssistantOrchestrator.decode(
                """{"tools":[{"name":"create_running_goal","arguments":{"distance_m":"5000","sport":"bike"}}]}"""
            )
        }
    }
}
