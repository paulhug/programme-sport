package com.programmesport

import com.programmesport.chemin.AmbitionGuard
import com.programmesport.chemin.Qualification
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class GoalTargetChangeTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day=86_400_000L
    private fun goal(metric: String="exercise_pullup_reps",unit: String="répétitions",spec: ExerciseGoalSpec?=ExerciseGoalSpec("pullup",GoalMeasure.REPS)) =
        Goal("goal","Objectif déclaré","pull",metric,10.0,unit,1.0,null,GoalStatus.ACTIVE,now,now,exerciseTarget=spec)
    private fun weight()=goal("weight","kg",null).copy(target=80.0,baseline=84.0,baselineAt=now,deadline=now+56*day)
    private fun validate(g: Goal,value: Double,at: Long=now)=GoalTargetChange.validate(pack,g,value,at,zone)
    private fun rejected(block: () -> Unit): String {
        try { block(); fail("La cible doit être relue") } catch(e: IllegalArgumentException) { return e.message.orEmpty() }
        return ""
    }

    @Test fun anExplicitRepetitionTargetKeepsItsUnitAndDoesNotMutateTheGoal() {
        val original=goal()
        val facts=validate(original,20.0)
        assertTrue(facts.any { it.contains("20 répétitions") })
        assertEquals(10.0,original.target)
        assertEquals(ExerciseGoalSpec("pullup",GoalMeasure.REPS),original.exerciseTarget)
        rejected { validate(original,20.5) }
        for(value in listOf(0.0,-1.0,Double.NaN,Double.POSITIVE_INFINITY)) rejected { validate(original,value) }
    }

    @Test fun loadedTargetsUseTheExistingConventionAndBarTareGuard() {
        val pair=goal("exercise_db_press_load","kg",ExerciseGoalSpec("db_press",GoalMeasure.LOAD,
            Load(LoadKind.PAIR,20.0,"dumbbells"),reps=5))
        assertTrue(validate(pair,30.0).any { it.contains("30 kg par main") })
        assertEquals(20.0,pair.exerciseTarget!!.load.kg)
        val bar=goal("exercise_bench_load","kg",ExerciseGoalSpec("bench",GoalMeasure.LOAD,
            Load(LoadKind.BAR_TOTAL,60.0,"bar20",20.0),reps=5))
        rejected { validate(bar,19.0) }
        assertTrue(validate(bar,100.0).any { it.contains("barre comprise") })
        rejected { validate(pair.copy(unit="répétitions"),30.0) }
    }

    @Test fun runningTargetsStayInTheirExactProtocolAndNeverBecomeMinutesOrKilometres() {
        val p=RunningGoals.protocolForDistance(pack,5000.0)
        val running=goal(p.metric,"s",null).copy(quality="run")
        assertTrue(validate(running,1800.0).any { it.contains(p.name) })
        rejected { validate(running,86401.0) }
        rejected { validate(running.copy(unit="km"),30.0) }
        val shuttle=RunningGoals.protocols(pack).first { it.guided!!.mode==BenchmarkMode.SHUTTLE }
        val shuttleGoal=goal(shuttle.metric,"navettes",null).copy(quality="run")
        rejected { validate(shuttleGoal,10.5) }
    }

    @Test fun aWeightTargetUsesTheDeclaredBaselineAndDeadlineWithoutInferringADelta() {
        val original=weight()
        val facts=validate(original,78.0)
        assertTrue(facts.any { it.contains("78 kg") })
        assertTrue(facts.any { it.contains("84 kg") })
        assertTrue(facts.any { it.contains("0,75 kg par semaine") })
        assertEquals(80.0,original.target)
        rejected { validate(original,5.0) } // "perdre 5 kg" cannot become an absolute 5 kg target.
        assertEquals(84.0,original.baseline)
    }

    @Test fun rapidLossAndAnUnspecifiedOrInvalidCalendarRequireProgramReview() {
        rejected { validate(weight().copy(deadline=now+14*day),60.0) }
        rejected { validate(weight().copy(baseline=null,baselineAt=null),78.0) }
        rejected { validate(weight().copy(baselineAt=null),78.0) }
        rejected { validate(weight().copy(baselineAt=now+day),78.0) }
        rejected { validate(weight().copy(deadline=now-day),78.0) }
        assertEquals(Qualification.Disposition.REFUSE,AmbitionGuard.qualify("perdre 10 kg en 2 semaines").disposition)
        assertEquals(Qualification.Disposition.REFUSE,
            AmbitionGuard.qualify("perdre ${"9".repeat(400)} kg en 2 semaines").disposition)
    }

    @Test fun aLegitimateAbsoluteTargetWithoutADeadlineDoesNotInventAStartingWeightOrDate() {
        val g=goal("weight","kg",null).copy(baseline=null,baselineAt=null,deadline=null)
        val facts=validate(g,78.0)
        assertTrue(facts.any { it.contains("aucun rythme") })
        assertFalse(facts.any { it.contains("Point de départ déclaré") })
        assertNull(g.baseline)
        assertNull(g.deadline)
        rejected { validate(g,5.0) }
    }

    @Test fun exceptionalDeclaredWeightsCanMoveInwardWithoutInventingANewMedicalBan() {
        val g=weight().copy(baseline=450.0,baselineAt=now,deadline=now+365*day)
        val facts=validate(g,440.0)
        assertTrue(facts.any { it.contains("hors des repères usuels") })
        rejected { validate(g,500.0) }
        rejected { validate(g.copy(baseline=null,baselineAt=null),440.0) }
    }

    @Test fun bodyCompositionUsesItsOwnUnitsAndTheExistingIntakeReviewSignals() {
        for(metric in listOf("fat_pct","body_fat")) {
            val g=goal(metric,"%",null).copy(baseline=25.0)
            assertTrue(validate(g,18.0).any { it.contains("18 %") })
            rejected { validate(g,101.0) }
            rejected { validate(g.copy(unit="kg"),18.0) }
        }
        val fatKg=goal("fat","kg",null).copy(baseline=20.0)
        assertTrue(validate(fatKg,15.0).any { it.contains("15 kg") })
        rejected { validate(fatKg,500.0) }
    }

    @Test fun aCompositeAmbitionAndUnknownLegacyMetricsNeedTheirOwnReviewFlow() {
        val ambition=goal("free","",null).copy(id="ambition-123e4567-e89b-12d3-a456-426614174020")
        assertTrue(rejected { validate(ambition,20.0) }.contains("phrase et son programme"))
        rejected { validate(goal("custom_progress","points",null),10.0) }
        rejected { validate(goal("rhr","bpm",null),45.0) }
    }

    @Test fun weeklyLossUsesCivilDaysAcrossTheSpringClockChange() {
        val start=LocalDate.of(2027,3,27).atStartOfDay(zone).toInstant().toEpochMilli()
        val end=LocalDate.of(2027,4,3).atStartOfDay(zone).toInstant().toEpochMilli()
        val g=weight().copy(baseline=84.0,baselineAt=start,deadline=end)
        assertTrue(end-start<7*day)
        assertTrue(validate(g,83.0,start).any { it.contains("1 kg par semaine") })
    }
}
