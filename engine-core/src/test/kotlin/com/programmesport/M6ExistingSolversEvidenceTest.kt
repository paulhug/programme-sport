package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/** Narrow evidence for existing behavior; no qualification/approval or prescription changes. */
class M6ExistingSolversEvidenceTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private fun input() = Input(emptyList(), listOf(
        Goal("m6-run", "SYNTHETIC run", "run", "run_5k_seconds", null, "s", 1.0,
            null, GoalStatus.ACTIVE, now, now)
    ), emptyList(), pack.equipment.map { it.copy(confirmed = true) }, Settings(easyPace = 390))

    @Test fun triathlonBuildIsNonVacuousOrderedAndDoesNotInventTransitionTimes() {
        val result = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.TRIATHLON)
        assertTrue(result.blockers.joinToString(), result.blockers.isEmpty())
        assertNotNull(result.plan); assertNotNull(result.session)
        val session = result.session!!
        assertEquals(listOf("swim", "bike", "run"), session.phases.map { it.discipline })
        assertEquals(listOf(1, 2, 3), session.phases.map { it.order })
        assertEquals(2, session.transitions.size)
        session.transitions.forEachIndexed { i, t ->
            assertEquals(session.phases[i].phaseId, t.fromPhaseId)
            assertEquals(session.phases[i + 1].phaseId, t.toPhaseId)
            assertNull(t.plannedSeconds)
        }
        assertNotNull(session.phases.last().metrics.paceSecondsPerKm)
        assertNull(session.phases.first().metrics.paceSecondsPer100m)
        assertNull(session.phases[1].metrics.watts)
        assertTrue(Validator(pack).errors(result.plan!!, input().equipment).isEmpty())
    }

    @Test fun swimrunKeepsRepeatedPhasesDistinctAndUnknownCompositionIsRefused() {
        val result = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.SWIMRUN)
        assertTrue(result.blockers.joinToString(), result.blockers.isEmpty())
        assertNotNull(result.plan); assertNotNull(result.session)
        val phases = result.session!!.phases
        assertEquals(listOf("swim", "run", "swim", "run"), phases.map { it.discipline })
        assertEquals(4, phases.map { it.phaseId }.distinct().size)
        assertEquals(3, result.session!!.transitions.size)
        val refused = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.CUSTOM,
            customPhases = listOf("run", "SYNTHETIC-unknown"))
        assertNull(refused.plan); assertNull(refused.session); assertTrue(refused.blockers.isNotEmpty())
    }

    @Test fun gripUsesLatestEligibleProtocolAndRefusesStaleOrWrongProtocolWithoutChangingInput() {
        val g = Goal("m6-grip", "SYNTHETIC hang", "grip", "hang_max", 90.0, "s", 1.0,
            null, GoalStatus.ACTIVE, now, now)
        val i = input().copy(goals = listOf(g))
        val protocol = pack.tests.single { it.id == "hang_max" }
        val ref = TestResult("m6-hang", protocol.id, 44.0, now - 86_400_000L, true, true,
            context = "standardized", version = protocol.version, seconds = 44.0)
        val older = ref.copy(id = "m6-older", value = 88.0, seconds = 88.0, at = now - 2 * 86_400_000L)
        val newerInvalid = ref.copy(id = "m6-invalid", protocol = "run_5k", at = now - 1000L)
        val served = GripPrograms.build(pack, i, listOf(older, ref, newerInvalid), now)
        assertNotNull(served.plan)
        val hang = served.plan!!.steps.single { it.exercise == "dead_hang" }
        assertEquals(22, hang.seconds); assertEquals(LoadKind.BODYWEIGHT, hang.load.kind)
        assertNull(hang.load.kg)
        for (bad in listOf(ref.copy(at = now - 28L * 86_400_000L), ref.copy(protocol = "run_5k"))) {
            val refused = GripPrograms.build(pack, i, listOf(bad), now)
            assertNull(refused.plan); assertTrue(refused.blockers.isNotEmpty())
        }
        assertEquals(listOf(g), i.goals); assertTrue(i.activities.isEmpty())
    }
}
