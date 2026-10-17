package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class SportLab46IntegrationTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val machines = setOf("lat_machine", "cable", "chest_press_machine", "leg_press_machine", "leg_curl_machine")

    @Test fun sessionEquipmentDoesNotRewriteProfileAndAcceptanceHasNoResults() {
        val facts = OnDemandLocalFacts(sessionEquipmentIds = machines)
        for (minutes in listOf(20, 45, 60, 90)) {
            val request = SessionOnDemandBridge.request(SessionKind.STRENGTH, minutes, at = now, gymSetup = true)
            val offered = SessionOnDemandBridge.propose(pack, facts, now, request)
            assertTrue("$minutes: ${offered.proposal.blockers}", offered.canAccept())
            val plan = offered.proposal.plan!!.plan
            val unknown = plan.steps.filter { it.load.kind == LoadKind.EQUIPMENT_UNKNOWN }
            assertTrue(unknown.isNotEmpty())
            assertTrue(unknown.all { it.load.kg == null && it.load.equipment in machines && !it.hard })
            val started = SessionOnDemandBridge.accept(offered, now).started!!
            assertEquals(plan, started.plan)
            assertTrue(started.actual.isEmpty())
            assertTrue(facts.storedEquipment.isEmpty())
            assertTrue(facts.activities.isEmpty())
        }
    }

    @Test fun unconfirmedMachinesAreNeverAdded() {
        val facts = OnDemandLocalFacts(sessionEquipmentIds = emptySet())
        val offered = SessionOnDemandBridge.propose(pack, facts, now,
            SessionOnDemandBridge.request(SessionKind.STRENGTH, 45, at = now, gymSetup = true))
        assertTrue(offered.proposal.plan?.plan?.steps.orEmpty().none { it.load.kind == LoadKind.EQUIPMENT_UNKNOWN })
    }

    @Test fun anUnknownPrescriptionIsNotARealizedLoad() {
        val unknown = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "chest_press_machine")
        assertTrue(unknown.valid())
        val result = SetResult("r", "s", "chest_press", Block.MAIN, 1, now, unknown, reps = 8)
        assertFalse(ResultValidation.valid(result))
        assertTrue(ResultValidation.valid(result.copy(load = Load(LoadKind.MACHINE, 12.5, "chest_press_machine"))))
    }

    @Test fun firstAssessmentWithoutHistoryDoesNotUnlockMaximalTest() {
        val facts = OnDemandLocalFacts(sessionEquipmentIds = setOf("pullbar"))
        val input = SessionOnDemandBridge.input(pack, facts)
        val report = FirstAssessment.build(pack, input, now,
            FirstAssessment.GripWidth(FirstAssessment.GripCategory.WIDER), FirstAssessment.DeclaredTechnique(true))
        assertNotNull(report.blockers.joinToString(), report.plan)
        assertTrue(report.plan!!.steps.none { it.hard })
        val strict = pack.tests.first { it.id == "pullup_max" }
        assertTrue(BenchmarkPlanning(pack, now).errors(strict, input, emptyList()).isNotEmpty())
        assertTrue(facts.activities.isEmpty())
    }
}
