package com.programmesport.adaptive

import com.programmesport.LoadKind
import com.programmesport.programme.ProgramProgress
import com.programmesport.programme.ProgramSheet
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

/** App binding tests, authored for grouped qualification; actual ephemeral domain point contracts. */
class ProgressReadingBindingTest {
    private val zone=ZoneId.of("UTC")
    private fun reading(goal:ProgramSheet.Goal,lower:Boolean=false,points:List<ProgramProgress.Point> = emptyList()) =
        ProgramProgress.Reading(goal,points,"Aucune tendance confirmée.","Aucune date calculable.",emptyList(),goal.unit,lower)
    @Test fun effortWindowChangesBothTheVisibleMeaningAndTheSeriesSelectionOwner() {
        val untimed=ProgramSheet.Goal(ProgramSheet.Kind.REPS,"Pompes",unit="rép.",exercise="pushup")
        val source=ProgramProgress.Point(1000,20.0,"set-a",false,"pushup:180s","Déclaré en180s",sourceKind="set",sourceParentId="activity-a")
        val plain=ProgramProgressBinding.read(listOf(reading(untimed,points=listOf(source))),zone,"same-ambition").single()
        val timed=ProgramProgressBinding.read(listOf(reading(untimed.copy(windowSeconds=180),points=listOf(source))),zone,"same-ambition").single()
        assertNotEquals(plain.key,timed.key)
        assertEquals("Pompes en 3 min",timed.titleFr)
        assertEquals(ProgressSource.RecordedSet("set-a","activity-a"),timed.points.single().source)
        val memory=ProgressPointSelectionMemory().apply {select(plain.key,plain.points.single().id)}
        assertNull(memory.state.value[timed.key])
    }
    @Test fun sixAxesKeepDirectionFractionConventionEstimationAndAbsenceAsDomainFacts() {
        val goals=listOf(
            ProgramSheet.Goal(ProgramSheet.Kind.BODY_WEIGHT,"Poids",unit="kg"),
            ProgramSheet.Goal(ProgramSheet.Kind.PACE,"Allure",unit="s/km"),
            ProgramSheet.Goal(ProgramSheet.Kind.LIFT,"Développé",unit="kg",exercise="bench"),
            ProgramSheet.Goal(ProgramSheet.Kind.REPS,"Pompes",unit="rép.",exercise="pushup"),
            ProgramSheet.Goal(ProgramSheet.Kind.GRIP,"Suspension",unit="s",exercise="dead_hang"),
            ProgramSheet.Goal(ProgramSheet.Kind.CARDIO,"Cardio"))
        val lift=ProgramProgress.Point(1000,60.25,"set-real",true,"pair:8reps","Maximum estimé depuis série réelle",
            sourceKind="set",sourceParentId="activity-real",loadKind=LoadKind.PAIR)
        val result=ProgramProgressBinding.read(goals.map {g ->reading(g,
            lower=g.kind in setOf(ProgramSheet.Kind.BODY_WEIGHT,ProgramSheet.Kind.PACE),
            points=if(g.kind==ProgramSheet.Kind.LIFT)listOf(lift) else emptyList())},zone,"six-axes")
        assertEquals(6,result.size)
        assertTrue(result[0].lowerIsBetter);assertTrue(result[1].lowerIsBetter)
        assertFalse(result[2].lowerIsBetter)
        assertTrue(result[2].points.single().readingFr.contains("60,25 kg par main"))
        assertTrue(result[2].points.single().estimated)
        assertEquals(60.25,result[2].points.single().value,0.0)
        assertTrue(result.last().points.isEmpty())
        assertTrue(result.last().rangeFr.contains("Aucun repère"))
    }
}
