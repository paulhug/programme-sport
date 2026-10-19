package com.programmesport.adaptive

import com.programmesport.BodyLocation
import com.programmesport.ContentPack
import com.programmesport.Goal
import com.programmesport.GoalStatus
import com.programmesport.OnDemandLocalFacts
import com.programmesport.Pain
import com.programmesport.SessionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionChangeTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal() = Goal(
        "run", "Course", "run", "run_5k_seconds",
        null, "s", 1.0, now + 60 * day, GoalStatus.ACTIVE, now, now,
    )

    @Test fun onlyEngineSportsAreSelectableAndTheOthersStayVisible() {
        val rows = sessionChangeSports()
        assertEquals(listOf("strength", "run", "hyrox", "swim", "bike", "climb", "walk", "ruck", "mobility"), rows.filter { it.enabled }.map { it.id })
        assertEquals(listOf(SessionKind.STRENGTH, SessionKind.CALISTHENICS), rows.first { it.id == "strength" }.kinds)
        assertEquals(listOf(SessionKind.RUN), rows.first { it.id == "run" }.kinds)
        listOf("other", "trail", "hike", "mtb", "row").forEach { id ->
            val row = rows.first { it.id == id }
            assertFalse(row.enabled)
            assertEquals(SESSION_CHANGE_UNSUPPORTED, row.disabledReason)
        }
    }

    @Test fun editorialNamesFollowTheAcceptedSessionWithoutChangingItsPrescription() {
        val facts = OnDemandLocalFacts(goals = listOf(goal()))
        val proposed = SessionChange.consult(pack, facts, now, SessionKind.STRENGTH, 45, false)
        val accepted = SessionChange.accept(proposed, now + 1)
        val started = requireNotNull(SessionChange.sessionToStart(accepted))
        val offered = requireNotNull(proposed.consultation.proposal.plan).plan
        assertEquals(offered.steps, started.plan.steps)
        assertEquals(offered.id, started.plan.id)
        assertEquals("Musculation · Full Body", started.plan.name)
        assertEquals(started.plan.name, requireNotNull(SessionChange.preview(pack, proposed)).title)
        assertTrue(started.actual.isEmpty());assertTrue(started.done.isEmpty())
    }

    @Test fun shortcutsDoNotDefineTheAllowedRange() {
        assertEquals(listOf(20, 45, 60, 90), sessionChangeShortcuts)
        val facts = OnDemandLocalFacts(goals = listOf(goal()))
        val short = SessionChange.consult(pack, facts, now, SessionKind.STRENGTH, 16, false)
        val long = SessionChange.consult(pack, facts, now, SessionKind.STRENGTH, 150, false)
        assertTrue(short.blockers.joinToString(), short.canAccept)
        assertTrue(long.blockers.joinToString(), long.canAccept)
        assertTrue(short.estimatedMinutes!! <= 16)
        assertTrue(long.estimatedMinutes!! < 150)
        assertTrue(long.notices.any { it.contains("${long.estimatedMinutes}") && it.contains("150") && it.contains("plafonnent") })
    }

    @Test fun fortyFiveWithoutHistoryNamesTheEstimatedDurationTheBudgetAndTheReason() {
        val facts = OnDemandLocalFacts(goals = listOf(goal()))
        val before = facts.goals.map { it.id to it.priority to it.status } to facts.activities.size to facts.programs.size to facts.decisions.size
        val view = SessionChange.consult(pack, facts, now, SessionKind.STRENGTH, 45, false)
        val estimated = view.estimatedMinutes
        assertTrue(view.blockers.joinToString(), view.canAccept)
        assertTrue(estimated != null && estimated < 45)
        assertTrue(view.notices.any {
            it.contains("$estimated") && it.contains("45") &&
                (it.contains("plafonnent") || it.contains("n'est pas comblé") || it.contains("prescriptions sûres"))
        })
        assertNull(SessionChange.sessionToStart(view))
        val accepted = SessionChange.accept(view, now + 1)
        val session = SessionChange.sessionToStart(accepted)
        assertTrue(session!!.actual.isEmpty() && session.finished == null)
        assertFalse(onDemandStartAllowed(session.copy(finished = now)))
        assertFalse(onDemandStartAllowed(session.copy(id = "autre")))
        val refused = SessionChange.refuse(view)
        assertNull(SessionChange.sessionToStart(refused))
        assertEquals(before, facts.goals.map { it.id to it.priority to it.status } to facts.activities.size to facts.programs.size to facts.decisions.size)
    }

    @Test fun unrealisticDurationsAreRefusedAndDoNotBecomeASession() {
        val facts = OnDemandLocalFacts()
        listOf(5, 200).forEach { minutes ->
            val view = SessionChange.consult(pack, facts, now, SessionKind.STRENGTH, minutes, false)
            assertTrue("$minutes : ${view.blockers}", view.blockers.isNotEmpty())
            assertFalse(view.canAccept)
            assertNull(SessionChange.sessionToStart(SessionChange.accept(view, now)))
        }
        assertTrue(facts.activities.isEmpty() && facts.decisions.isEmpty() && facts.sessions.isEmpty())
    }

    @Test fun aLiveContextAndShoulderPainDoNotInventASessionOrReintroduceTheShoulder() {
        val live = SessionChange.consult(pack, OnDemandLocalFacts(liveBenchmark = true), now, SessionKind.STRENGTH, 45, false)
        assertTrue(live.blockers.isNotEmpty())
        assertNull(SessionChange.sessionToStart(live))
        val pain = OnDemandLocalFacts(pain = listOf(Pain("p1", "epaule", "central", 3, now, "contexte", setOf("zone"))))
        val view = SessionChange.consult(pack, pain, now, SessionKind.STRENGTH, 45, false)
        assertTrue(view.blockers.joinToString(), view.canAccept)
        view.consultation.proposal.plan!!.plan.steps.forEach { step ->
            val zones = pack.exercises.firstOrNull { it.id == step.exercise }?.zones.orEmpty()
            assertFalse(step.exercise, BodyLocation.affects("epaule", zones))
        }
        assertTrue(pain.pain.single().zone == "epaule")
    }
}
