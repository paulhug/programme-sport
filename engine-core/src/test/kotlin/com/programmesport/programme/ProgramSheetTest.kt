package com.programmesport.programme

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ProgramSheetTest {
    private val today = LocalDate.of(2026, 11, 12)
    private val phrase = "creer un programme pour perdre du poids (84kg à 78kg puis se stabiliser à 72kg), améliorer mon cardio, " +
        "faire 25 tractions (actuellement j'en suis à 5), faire 140 au développer coucher (60-70 actuellement avec une pointe à 80kg), " +
        "améliorer mon grip et passer de 5,55/km à 5,10-5,05/km avec pour échéance au 30/03/2027"

    @Test fun theOwnersPhraseKeepsEveryGoalWithItsStartAndTarget() {
        val sheet = ProgramSheet.parse(phrase, today)
        val text = sheet.summaryFr()
        assertEquals(text, LocalDate.of(2027, 3, 30), sheet.deadline)
        val byKind = sheet.goals.associateBy { it.kind }
        assertEquals(text, setOf(ProgramSheet.Kind.BODY_WEIGHT, ProgramSheet.Kind.CARDIO, ProgramSheet.Kind.REPS, ProgramSheet.Kind.LIFT,
            ProgramSheet.Kind.GRIP, ProgramSheet.Kind.PACE), byKind.keys)
        byKind.getValue(ProgramSheet.Kind.BODY_WEIGHT).let { assertEquals(text, 84.0, it.start); assertEquals(text, listOf(78.0, 72.0), it.targets) }
        byKind.getValue(ProgramSheet.Kind.REPS).let { assertEquals(text, 5.0, it.start); assertEquals(text, listOf(25.0), it.targets) }
        byKind.getValue(ProgramSheet.Kind.LIFT).let { assertEquals(text, 70.0, it.start); assertEquals(text, 80.0, it.peak); assertEquals(text, listOf(140.0), it.targets)
            assertEquals(text, ProgramSheet.Realism.AMBITIOUS, it.realism) }
        byKind.getValue(ProgramSheet.Kind.PACE).let { assertEquals(text, 355.0, it.start); assertEquals(text, listOf(310.0, 305.0), it.targets) }
        assertTrue(text, text.contains("Poids : 84 kg → 78 kg puis 72 kg"))
        assertTrue(text, text.contains("Développé couché : 70 kg → 140 kg (pointe 80 kg)"))
        assertTrue(text, text.contains("Allure de course : 5:55/km → 5:10/km puis 5:05/km"))
    }

    @Test fun aLoadAlreadyLiftedCountsAsTheReferenceNotTheRestartLoad() {
        val sheet = ProgramSheet.parse("140 kg au développé couché : 60-70 actuellement à la reprise, j'ai déjà fait 3 fois 100 kg, " +
            "je travaillais à 80 ; échéance 30/03/2027", today)
        val bench = sheet.goals.single { it.kind == ProgramSheet.Kind.LIFT }
        assertEquals(ProgramSheet.Realism.AMBITIOUS, bench.realism)
        assertTrue(bench.realismFr, bench.realismFr!!.contains("100 kg vers la semaine 6"))
        assertFalse(bench.realismFr, bench.realismFr!!.contains("peu probable"))
    }

    @Test fun coordinatedLiftsAndBodyweightGoalsKeepTheirOwnTargetsAndLevels() {
        val phrase="140 kg au développé couché (actuellement 60 kg) et 120 kg au squat (actuellement 80 kg), " +
            "20 tractions (actuellement 5) et 40 pompes (actuellement 15)"
        for(catalog in listOf(emptyList(),com.programmesport.ContentPack.load().exercises)) {
            val goals=ProgramSheet.parse(phrase,today,catalog).goals.associateBy { it.exercise }
            assertEquals(goals.toString(),setOf("bench","back_squat","pullup","pushup"),goals.keys)
            assertEquals(listOf(140.0),goals.getValue("bench").targets)
            assertEquals(60.0,goals.getValue("bench").start)
            assertEquals(listOf(120.0),goals.getValue("back_squat").targets)
            assertEquals(80.0,goals.getValue("back_squat").start)
            assertEquals(5.0,goals.getValue("pullup").start)
            assertEquals(15.0,goals.getValue("pushup").start)
        }
    }

    @Test fun genericCatalogueCompositionsAndDecimalLoadsDoNotShareNumbers() {
        val catalog=com.programmesport.ContentPack.load().exercises
        val goals=ProgramSheet.parse("hip thrust 100 kg (actuellement 62,5 kg) et 30 burpees (actuellement 10)",
            today,catalog).goals.associateBy { it.exercise }
        assertEquals(listOf(100.0),goals.getValue("hip_thrust").targets)
        assertEquals(62.5,goals.getValue("hip_thrust").start)
        assertEquals(listOf(30.0),goals.getValue("burpee").targets)
        assertEquals(10.0,goals.getValue("burpee").start)
    }

    @Test fun sameExerciseContextInsideParenthesesAndWeightMilestonesStayTogether() {
        val sheet=ProgramSheet.parse("140 kg au développé couché (actuellement 60 kg et record 80 kg) ; " +
            "perdre du poids (84 kg à 78 kg puis 72 kg)",today)
        val lift=sheet.goals.single { it.kind==ProgramSheet.Kind.LIFT }
        assertEquals(60.0,lift.start)
        assertEquals(80.0,lift.peak)
        assertEquals(listOf(140.0),lift.targets)
        assertEquals(listOf(78.0,72.0),sheet.goals.single { it.kind==ProgramSheet.Kind.BODY_WEIGHT }.targets)
    }
}
