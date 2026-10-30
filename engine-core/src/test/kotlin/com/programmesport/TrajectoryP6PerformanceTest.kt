package com.programmesport

import java.time.*
import java.io.File
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Measurements of synthetic inputs, not device/frame-rate or clinical qualification. */
class TrajectoryP6PerformanceTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=ZonedDateTime.of(2026,11,2,9,0,0,0,zone).toInstant().toEpochMilli()
    private fun facts(count:Int):UserTrajectoryFacts {
        val today=Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val from=if(count<=36)today.minusWeeks(12) else today.minusYears(5)
        val span=java.time.temporal.ChronoUnit.DAYS.between(from,today)
        val activities=(0 until count).map {i->
            val at=from.plusDays(i.toLong()*span/count.coerceAtLeast(1)).atTime(8,0).atZone(zone).toInstant().toEpochMilli()
            Activity("SYNTHETIC-p6-$i",if(i%2==0)"run" else "strength",at,zone.id,
                duration=if(i%13==0)null else 1800,rpe=4.0,sources=listOf(Source(Origin.MANUAL,"SYNTHETIC P6 performance",at=at)))
        }
        val goals=if(count==0)emptyList() else listOf(RunningGoals.timedGoal(pack,RunningGoalRequest(42000.0,null,now+120L*86400000),now,"goal"))
        return UserTrajectoryFacts(Input(activities,goals,emptyList(),pack.equipment,
            Settings(timeZoneId=zone.id,easyPace=390,coachMaxMinutes=60,weeklyMinutes=mapOf(1 to 60,3 to 60,5 to 60))),
            engagements=if(count==0)emptyList() else listOf(SportEngagement("club","SYNTHETIC club","swim",SportEngagement.Recurrence.RECURRENT,
                dayIso=1,startMinute=1080,minutes=60,zoneId=zone.id)))
    }
    @Test fun emptyTwelveWeeksFiveYearsAndTenThousandActivitiesRemainDeterministicAndReadOnly() {
        val rows=mutableListOf<JsonObject>()
        for(count in listOf(0,36,2000,10000)) {
            val f=facts(count)
            val alternatives=if(count==0)listOf(UnchangedHypothesis("same","Sans modification"),WithoutEquipmentHypothesis("none","Sans matériel"),SessionBudgetHypothesis("short","30 min",30))
                else listOf(SessionBudgetHypothesis("short","30 min",30),SuspendEngagementHypothesis("pause","Sans club","club"),ShiftDeadlineHypothesis("later","Échéance déplacée","goal",28))
            val before=TrajectoryAdoption.fingerprint(f,now,400)
            for(number in listOf(1,3)) {
                val hypotheses=alternatives.take(number)
                System.gc()
                val heap=Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory()
                val started=System.nanoTime()
                val report=TrajectorySimulator.simulate(pack,SimulationRequest(f,hypotheses,now,400))
                val nanos=System.nanoTime()-started
                System.gc()
                val retained=Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory()-heap
                assertEquals(before,TrajectoryAdoption.fingerprint(f,now,400))
                assertEquals(report,TrajectorySimulator.simulate(pack,SimulationRequest(f,hypotheses,now,400)))
                assertEquals(Coach.build(pack,f.input,f.tests,now,zone=zone),report.baseline.trajectory)
                assertEquals(number,report.arms.size)
                assertTrue(report.arms.all {it.accepted})
                assertTrue(report.arms.flatMap {it.horizonReading.undatedProposals}.all {it.minutes>=0})
                rows+=buildJsonObject {put("activities",count);put("hypotheses",number);put("nanos",nanos);put("retained_heap_delta_bytes",retained)
                    put("dated_occurrences",report.baseline.horizonReading.occurrences.size);put("conditional",report.baseline.conditionalSessionCount)}
                println("P6_BENCH activities=$count hypotheses=$number nanos=$nanos retainedHeapDeltaBytes=$retained; synthetic HotSpot, no Galaxy/peak claim")
            }
        }
        val out=File("build/reports/p6-functional/performance.json");out.parentFile.mkdirs()
        out.writeText(buildJsonObject {
            put("source_sha",System.getenv("GITHUB_SHA") ?: "uncommitted-development")
            put("runtime",System.getProperty("java.runtime.version"));put("rows",JsonArray(rows))
            put("method","Single elapsed kernel call; second call equality; retained heap delta after GC is noisy and is not peak RAM. No timing threshold assertion.")
        }.toString())
    }
}
