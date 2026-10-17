package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class RunSessionHostTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private fun facts(): OnDemandLocalFacts {
        val protocol = pack.tests.first { it.id == "leger_20m" }
        val score = ShuttleBenchmark.result(8, ShuttleBenchmark.count(8))
        val result = TestResult("real-test", protocol.id, score.total.toDouble(), now - 86400000,
            true, true, attempt = "real-test", context = "standardized", version = protocol.version,
            seconds = ShuttleBenchmark.legs[score.total - 1].endMs / 1000.0,
            distanceM = score.total * 20.0, shuttle = score, audio = ShuttleBenchmark.VERSION,
            conditions = BenchmarkConditions("Piste synthétique", warmupDose = 2, sound = true, audioVersion = ShuttleBenchmark.VERSION))
        return OnDemandLocalFacts(tests = listOf(result))
    }

    @Test fun hostPassesTheMeasuredReferenceAndAcceptsOnlyTheDisplayedType() {
        val facts = facts()
        val tempo = SessionChange.consult(pack, facts, now, SessionKind.RUN, 45, false, runKind = RunSessionsOnDemand.Kind.TEMPO)
        assertTrue(tempo.blockers.joinToString(), tempo.canAccept)
        val work = tempo.consultation.proposal.plan!!.plan.steps.single { it.block == Block.MAIN }
        assertEquals(366, work.paceLow)
        assertEquals(417, work.paceHigh)
        val controller = SessionChangeController()
        val demand = SessionDemand(SessionKind.RUN, 45, false, runKind = RunSessionsOnDemand.Kind.TEMPO)
        controller.receive(controller.begin(demand), demand, Result.success(tempo))
        assertTrue(controller.canStart(demand))
        assertFalse(controller.canStart(demand.copy(runKind = RunSessionsOnDemand.Kind.SHORT_INTERVALS)))
        val accepted = SessionChange.accept(tempo, now)
        val session = requireNotNull(SessionChange.sessionToStart(accepted))
        assertNull(SessionChange.startRefusal(pack, facts, accepted, session, false))
        assertNotNull(SessionChange.startRefusal(pack, facts.copy(tests = emptyList()), accepted, session, false))
        assertTrue(session.actual.isEmpty())
        assertTrue(session.done.isEmpty())
    }

    @Test fun unknownReferenceIsAnExplicitRefusalAndInvalidatesTheContext() {
        val known = facts()
        assertNotEquals(sessionContextFingerprint(known, false), sessionContextFingerprint(known.copy(tests = emptyList()), false))
        val refused = SessionChange.consult(pack, OnDemandLocalFacts(), now, SessionKind.RUN, 37, false,
            runKind = RunSessionsOnDemand.Kind.SHORT_INTERVALS)
        assertFalse(refused.canAccept)
        assertTrue(refused.blockers.isNotEmpty())
        val easy = SessionChange.consult(pack, OnDemandLocalFacts(), now, SessionKind.RUN, 37, false,
            runKind = RunSessionsOnDemand.Kind.EASY)
        assertTrue(easy.blockers.joinToString(), easy.canAccept)
        assertEquals(37, easy.requestedMinutes)
    }
}
