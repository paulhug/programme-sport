package com.programmesport.programme

import com.programmesport.ContentPack
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ProgramCreationDeclaredAnswerTest {
    private val today = LocalDate.of(2026, 11, 13)
    private val catalog = ContentPack.load().exercises
    private fun parse(phrase: String) = ProgramSheet.parse(phrase, today, catalog)
    private val phrase = "Je pratique régulièrement ; développé couché 140 kg ; 20 tractions ; améliorer mon cardio"

    @Test fun optionalAnswersReachTheirOwnAxisWithoutReplacingCompositeTargets() {
        var text = phrase
        for ((id, value) in listOf("start-bench" to "60 kg", "start-pullup" to "5 répétitions")) {
            val question = ProgramReferences.questions(text, parse(text)).single { it.id == id }
            text += "\n" + ProgramReferences.declaredAnswer(question, value)
        }
        val goals = parse(text).goals
        assertEquals(3, goals.size)
        assertEquals(60.0, goals.single { it.exercise == "bench" }.start)
        assertEquals(listOf(140.0), goals.single { it.exercise == "bench" }.targets)
        assertEquals(5.0, goals.single { it.exercise == "pullup" }.start)
        assertEquals(listOf(20.0), goals.single { it.exercise == "pullup" }.targets)
        assertNull(goals.single { it.kind == ProgramSheet.Kind.CARDIO }.start)
        assertTrue(ProgramReferences.questions(text, parse(text)).isEmpty())
    }

    @Test fun anotherTargetCannotBecomeADeclaredDeparture() {
        val goal = parse(phrase + "\nDéveloppé couché : 60 kg").goals.single { it.exercise == "bench" }
        assertNull(goal.start)
        assertEquals(listOf(140.0), goal.targets)
    }

    @Test fun conflictingLaterDeclarationsStayUnknownAndDoNotBorrowAnotherAxisLevel() {
        val goals = parse(phrase + "\nDéveloppé couché : actuellement 60 kg" +
            "\nDéveloppé couché : actuellement 80 kg\nTractions : actuellement 5 répétitions").goals
        assertNull(goals.single { it.exercise == "bench" }.start)
        assertEquals(5.0, goals.single { it.exercise == "pullup" }.start)
        assertEquals(listOf(140.0), goals.single { it.exercise == "bench" }.targets)
    }

    @Test fun anExistingDeclaredLevelIsNotSilentlyOverwritten() {
        val goal = parse("Développé couché 140 kg (actuellement 70 kg)\nDéveloppé couché : actuellement 60 kg")
            .goals.single()
        assertEquals(70.0, goal.start)
        assertEquals(listOf(140.0), goal.targets)
    }

    @Test fun aLoadGivenToTheRepetitionsQuestionCannotBecomeSixtyRepetitions() {
        val text = "Je pratique régulièrement ; 20 tractions"
        val question = ProgramReferences.questions(text, parse(text)).single()
        val goal = parse(text + "\n" + ProgramReferences.declaredAnswer(question, "60 kg")).goals.single()
        assertNull(goal.start)
        assertEquals(listOf(20.0), goal.targets)
    }
}
