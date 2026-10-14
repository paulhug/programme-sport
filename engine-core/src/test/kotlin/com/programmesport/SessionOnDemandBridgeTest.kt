package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Raccord Android de la séance à la demande.
 *
 * La recette centrale est exécutée telle que le moteur produit aujourd'hui
 * sur le pack du produit. Le résultat observé est un refus de sécurité,
 * pas une séance Full Body. Les invariants d'hôte sont quand même exigés :
 * la course prévue, les objectifs et le journal ne bougent pas.
 */
class SessionOnDemandBridgeTest {

    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun runGoal() = Goal(
        "run", "Course", "run", "run_5k_seconds",
        null, "s", 1.0, now + 60 * day, GoalStatus.ACTIVE, now, now,
    )

    private fun plannedRun() = Activity(
        "planned-run", "run", now, "outdoor",
        sources = listOf(Source(Origin.MANUAL, "agenda", at = now)),
        state = ActivityState.PLANNED,
    )

    private fun facts(
        activities: List<Activity> = listOf(plannedRun()),
        goals: List<Goal> = listOf(runGoal()),
        programs: List<GoalProgram> = emptyList(),
        equipment: List<Equipment> = emptyList(),
        sessions: List<Session> = emptyList(),
        declinedToday: Boolean = false,
        liveBenchmark: Boolean = false,
    ) = OnDemandLocalFacts(
        activities = activities,
        goals = goals,
        programs = programs,
        storedEquipment = equipment,
        sessions = sessions,
        declinedToday = declinedToday,
        liveBenchmark = liveBenchmark,
    )

    @Test
    fun `local facts become an input without treating a planned run as observed`() {
        val done = plannedRun().copy(id = "done-run", state = ActivityState.COMPLETED)
        val paused = GoalProgram("p", "Pause", status = GoalProgramStatus.PAUSED, created = now, modified = now)
        val parked = runGoal().copy(id = "parked", programId = "p")
        val bar = pack.equipment.first { it.id == "pullbar" }.copy(confirmed = true)
        val open = Session(
            id = "open",
            plan = pack.templates.first { it.id == "mobility" },
            started = now,
            current = null,
        )
        val local = facts(
            activities = listOf(plannedRun(), done),
            goals = listOf(runGoal(), parked),
            programs = listOf(paused),
            equipment = listOf(bar),
            sessions = listOf(open),
            declinedToday = true,
        )
        val input = SessionOnDemandBridge.input(pack, local)
        assertEquals(listOf("done-run"), input.activities.map { it.id })
        assertEquals(listOf("run"), input.goals.map { it.id })
        assertEquals(1.0, local.goals.first { it.id == "parked" }.priority, 0.0)
        assertTrue(input.equipment.first { it.id == "pullbar" }.confirmed)
        assertTrue(input.equipment.filter { it.id != "pullbar" }.none { it.confirmed })
        assertTrue(input.declined)
        assertTrue(input.live)
        assertEquals(ActivityState.PLANNED, local.activities.first { it.id == "planned-run" }.state)
    }

    @Test
    fun `planned run today requesting full body for 45 minutes does not write or invent a performance`() {
        val local = facts(equipment = pack.equipment.map { it.copy(confirmed = true) })
        val goalsBefore = local.goals.map { it.id to it.priority to it.status to it.deadline }
        val request = SessionOnDemandBridge.request(SessionKind.STRENGTH, 45, at = now)
        val consultation = SessionOnDemandBridge.propose(pack, local, now, request)

        assertEquals(OnDemandHostState.PROPOSED, consultation.hostState)
        assertEquals(SessionProposalState.PROPOSED, consultation.proposal.state)
        assertTrue(consultation.proposal.blockers.isEmpty())
        assertTrue(consultation.canAccept())
        val offered = consultation.proposal.plan!!.plan
        assertTrue(offered.steps.none { it.hard })
        assertTrue(offered.steps.any { it.block == Block.MAIN && it.exercise == "squat" })

        val attempted = SessionOnDemandBridge.accept(consultation, now + 1000)
        assertEquals(OnDemandHostState.ACCEPTED, attempted.hostState)
        assertEquals(SessionProposalState.PROPOSED, consultation.proposal.state)
        assertEquals(Stage.WARMUP, attempted.started!!.stage)
        assertTrue(attempted.started!!.actual.isEmpty())
        assertNull(attempted.started!!.finished)

        val refused = SessionOnDemandBridge.refuse(consultation)
        assertEquals(OnDemandHostState.REFUSED, refused.hostState)
        assertEquals(SessionProposalState.REFUSED, refused.proposal.state)
        assertNull(refused.started)
        assertFalse(SessionOnDemandBridge.accept(refused, now + 2000).hostState == OnDemandHostState.ACCEPTED)

        assertEquals(listOf("planned-run"), local.activities.map { it.id })
        assertEquals(ActivityState.PLANNED, local.activities.single().state)
        assertTrue(local.activities.single().sets.isEmpty())
        assertEquals(goalsBefore, local.goals.map { it.id to it.priority to it.status to it.deadline })
        assertTrue(local.sessions.isEmpty())
        assertTrue(local.decisions.isEmpty())
    }

    @Test
    fun `a proposal the engine can complete is consulted then accepted or refused without a journal entry`() {
        val local = facts()
        val request = SessionOnDemandBridge.request(SessionKind.MOBILITY, 20, at = now)
        val consultation = SessionOnDemandBridge.propose(pack, local, now, request)
        assertEquals(OnDemandHostState.PROPOSED, consultation.hostState)
        assertEquals(SessionProposalState.PROPOSED, consultation.proposal.state)
        assertTrue(consultation.canAccept())
        assertNull(consultation.started)

        val accepted = SessionOnDemandBridge.accept(consultation, now + 1000)
        assertEquals(OnDemandHostState.ACCEPTED, accepted.hostState)
        assertEquals(SessionProposalState.PROPOSED, consultation.proposal.state)
        assertEquals(SessionProposalState.PROPOSED, accepted.proposal.state)
        val started = accepted.started
        assertEquals(Stage.WARMUP, started!!.stage)
        assertTrue(started.actual.isEmpty())
        assertNull(started.finished)
        assertTrue(started.actual.none { it.reps != null })
        assertEquals(OnDemandHostState.ACCEPTED, SessionOnDemandBridge.accept(accepted, now + 3000).hostState)
        assertEquals(started.id, SessionOnDemandBridge.accept(accepted, now + 3000).started!!.id)

        val refused = SessionOnDemandBridge.refuse(consultation)
        assertEquals(OnDemandHostState.REFUSED, refused.hostState)
        assertEquals(SessionProposalState.REFUSED, refused.proposal.state)
        assertNull(refused.started)
        assertEquals(OnDemandHostState.REFUSED, SessionOnDemandBridge.accept(refused, now + 4000).hostState)

        assertEquals(ActivityState.PLANNED, local.activities.single().state)
        assertEquals(GoalStatus.ACTIVE, local.goals.single().status)
        assertEquals(1.0, local.goals.single().priority, 0.0)
        assertTrue(local.sessions.isEmpty())
    }
}
