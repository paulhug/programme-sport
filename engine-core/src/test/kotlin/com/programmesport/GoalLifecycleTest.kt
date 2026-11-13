package com.programmesport

import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class GoalLifecycleTest {
    val pack=ContentPack.load()
    val now=GoalDates.parse("17/09/2026")!!
    fun goal(p: TestProtocol, due: Long? = null) = Goal("g",p.name,"run",p.metric,null,"s",1.0,due,GoalStatus.ACTIVE,now,now)
    fun report(g: Goal) = RunningPrograms.build(pack,Input(emptyList(),listOf(g),emptyList(),pack.equipment,Settings(easyPace=390)),emptyList(),now)
    @Test fun FrenchDatesAreStrictAndCalendarBasedAcrossDst() {
        val zone=ZoneId.of("Europe/Paris")
        val date=GoalDates.parse("29/03/2026",zone)!!
        assertEquals("29/03/2026",GoalDates.display(date,zone))
        assertEquals(1L,GoalDates.days(GoalDates.parse("30/03/2026",zone)!!,date,zone))
        assertNull(GoalDates.parse(""))
        for(s in listOf("31/02/2026","29/02/2025","2026-11-25","25/13/2026")) {
            assertTrue(s,runCatching { GoalDates.parse(s) }.isFailure)
        }
    }
    @Test fun FreeDistancePreservesExactMetresWithoutBecomingAStandardizedTest() {
        for(d in listOf(7500.0,21097.5,42195.0)) {
            val p=RunningGoals.customProtocol(pack,d);val g=goal(p)
            assertEquals(d,RunningGoals.customDistance(g)!!,0.0)
            assertEquals(p,RunningGoals.protocol(pack,g))
            assertEquals(10,RunningGoals.protocols(pack).size)
            assertEquals(2,report(g).plans.size)
            assertNull(report(g).reference)
        }
        for(d in listOf(Double.NaN,0.0,Double.POSITIVE_INFINITY,200001.0)) assertTrue(runCatching { RunningGoals.customProtocol(pack,d) }.isFailure)
    }
    @Test fun DueDateChangesVolumeButNeverCreatesCatchUpAndPauseBlocksAllPlans() {
        val p=pack.tests.first{it.id=="run_5k"}
        val g=goal(p)
        val ordinary=report(g).plans.first().steps.single{it.block==Block.MAIN}.seconds!!
        val near=report(g.copy(deadline=GoalDates.parse("19/09/2026")))
        assertEquals(ordinary/2,near.plans.first().steps.single{it.block==Block.MAIN}.seconds)
        assertTrue(near.blockers.any{it.contains("proche")})
        assertTrue(report(g.copy(deadline=GoalDates.parse("16/09/2026"))).plans.isEmpty())
        assertTrue(report(g.copy(status=GoalStatus.PAUSED)).plans.isEmpty())
        assertTrue(report(g.copy(status=GoalStatus.ARCHIVED)).plans.isEmpty())
        val input=Input(emptyList(),listOf(g),emptyList(),pack.equipment,Settings(easyPace=390))
        assertTrue(RunningPrograms.build(pack,input,emptyList(),now,"deleted-id").plans.isEmpty())
    }
}
