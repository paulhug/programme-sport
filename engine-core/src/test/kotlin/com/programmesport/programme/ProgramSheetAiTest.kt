package com.programmesport.programme

import com.programmesport.ContentPack
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ProgramSheetAiTest {
    private val catalog = ContentPack.load().exercises
    private val today = LocalDate.of(2026, 11, 12)

    @Test fun theModelFillsGapsButAnInventedNumberIsRejected() {
        val phrase = "j'aimerais enchaîner plus de tractions, je suis bloqué à 5, et le fameux muscle-up un jour"
        val base = ProgramSheet.parse(phrase, today, catalog)
        val model = """Voici : [{"exercice":"tractions","type":"repetitions","depart":5,"pointe":null,"cible":[255]},
            {"exercice":"muscle-up","type":"repetitions","depart":null,"pointe":null,"cible":[]}]"""
        val merged = ProgramSheetAi.merge(phrase, model, base, catalog)
        val pull = merged.goals.first { it.kind == ProgramSheet.Kind.REPS && it.exercise == "pullup" }
        assertEquals(5.0, pull.start)
        assertTrue("255 n'est pas dans la phrase", pull.targets.isEmpty())
        assertTrue(merged.goals.toString(), merged.goals.any { it.exercise?.contains("muscle") == true })
    }

    @Test fun garbageLeavesTheDeterministicSheetUntouched() {
        val phrase = "25 tractions, actuellement 5"
        val base = ProgramSheet.parse(phrase, today, catalog)
        assertEquals(base, ProgramSheetAi.merge(phrase, "je ne sais pas", base, catalog))
        assertEquals(base, ProgramSheetAi.merge(phrase, "[{\"type\":", base, catalog))
    }

    @Test fun whatTheModelAddedIsWrittenSoTheRulesReadItBack() {
        val phrase = "j'aimerais enchaîner plus de tractions, je suis bloqué à 5, viser 12"
        val rules = ProgramSheet.parse(phrase, today, catalog)
        val merged = ProgramSheetAi.merge(phrase, """[{"exercice":"tractions","type":"repetitions","depart":5,"pointe":null,"cible":[12]}]""", rules, catalog)
        val added = ProgramSheetAi.additions(rules, merged)
        val reread = ProgramSheet.parse(phrase + "\n" + added.joinToString(" ; "), today, catalog)
        val pull = reread.goals.first { it.exercise == "pullup" }
        assertEquals(5.0, pull.start); assertEquals(listOf(12.0), pull.targets)
    }
}
