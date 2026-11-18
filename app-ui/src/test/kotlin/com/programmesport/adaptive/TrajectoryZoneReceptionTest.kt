package com.programmesport.adaptive

import com.programmesport.*
import java.time.Instant
import java.util.TimeZone
import org.junit.Assert.*
import org.junit.Test

/** Literal civil-day expectations, never derives the oracle from TrajectoryBinding.facts. */
class TrajectoryZoneReceptionTest {
    private val pack=ContentPack.load()
    private fun snapshot(zone:String?,deadline:String):SportJournalSnapshot {
        val at=Instant.parse("2026-01-01T12:00:00Z").toEpochMilli()
        val goal=RunningGoals.timedGoal(pack,RunningGoalRequest(42_000.0,null,Instant.parse(deadline).toEpochMilli()),at,"SYNTHETIC-zone-goal",1.5)
        val settings=Settings(timeZoneId=zone)
        return SportJournalSnapshot.fromCurrent(pack,listOf(
            Entry("settings:synthetic","synthetic","settings",at,at,"UTC",Codec.json.encodeToString(Settings.serializer(),settings)),
            Entry("goal:synthetic",goal.id,"goal",at,at,"UTC",Codec.json.encodeToString(Goal.serializer(),goal))))
    }
    private fun expected(zone:String?,now:String,deadline:String):Pair<SimulationReport,SimulationReport> {
        val s=snapshot(zone,deadline);val time=Instant.parse(now).toEpochMilli()
        val direct=TrajectorySimulator.simulate(pack,SimulationRequest(UserTrajectoryFacts(s.input,s.tests,s.engagements),listOf(UnchangedHypothesis()),time,2))
        return direct to TrajectoryBinding.simulate(pack,s,time,listOf(UnchangedHypothesis()),2)
    }
    @Test fun explicitAliasesAndParisKeepTheirDeclaredZoneAndCivilDay() {
        for(zone in listOf("UTC","Etc/UTC","Europe/Paris")) {
            val (engine,adapter)=expected(zone,"2026-03-29T22:30:00Z","2026-03-30T12:00:00Z")
            assertEquals(zone,engine.zoneId);assertEquals(zone,adapter.zoneId)
            val days=if(zone=="Europe/Paris")0L else 1L
            assertEquals(days,engine.baseline.goals.single().daysToDeadline)
            assertEquals(days,adapter.baseline.goals.single().daysToDeadline)
            assertEquals(engine,adapter)
        }
    }
    @Test fun bothSidesOfTheDstClockChangesKeepTheLiteralCivilDay() {
        for((now,deadline,days) in listOf(
            Triple("2026-03-29T00:30:00Z","2026-03-30T12:00:00Z",1L),
            Triple("2026-03-29T01:30:00Z","2026-03-30T12:00:00Z",1L),
            Triple("2026-10-25T00:30:00Z","2026-10-26T12:00:00Z",1L),
            Triple("2026-10-25T01:30:00Z","2026-10-26T12:00:00Z",1L),
            Triple("2026-10-25T23:30:00Z","2026-10-26T12:00:00Z",0L))) {
            val (engine,adapter)=expected("Europe/Paris",now,deadline)
            assertEquals(days,engine.baseline.goals.single().daysToDeadline)
            assertEquals(days,adapter.baseline.goals.single().daysToDeadline)
        }
    }
    // Audit C : sans fuseau déclaré, moteur et adaptateur suivent tous deux le fuseau de l'appareil.
    @Test fun missingZoneUsesTheSystemCivilZoneInEngineAndAdapter() {
        val previous=TimeZone.getDefault()
        try { for(system in listOf("UTC","Etc/UTC","Europe/Paris")) {
            TimeZone.setDefault(TimeZone.getTimeZone(system))
            val (engine,adapter)=expected(null,"2026-03-29T22:30:00Z","2026-03-30T12:00:00Z")
            assertEquals(system,engine.zoneId)
            assertEquals(if(system=="Europe/Paris")0L else 1L,engine.baseline.goals.single().daysToDeadline)
            assertEquals(system,adapter.zoneId)
            assertEquals(if(system=="Europe/Paris")0L else 1L,adapter.baseline.goals.single().daysToDeadline)
        }} finally { TimeZone.setDefault(previous) }
    }
}
