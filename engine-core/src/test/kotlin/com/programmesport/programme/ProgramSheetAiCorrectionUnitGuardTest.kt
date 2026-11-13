package com.programmesport.programme

import com.programmesport.ContentPack
import org.junit.Assert.*
import org.junit.Test

/** A frequency correction is never an inherited duration, even through trusted effective text. */
class ProgramSheetAiCorrectionUnitGuardTest {
    @Test fun frequencyCannotBecomeATimedDepartureThroughOptionalExtraction() {
        val catalog=ContentPack.load().exercises
        val base=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.TIME,"Planche",unit="s",exercise="front_plank")),null,null)
        val text="Planche : départ 100 minutes, plutôt 3 fois par semaine"
        val result=ProgramSheetAi.merge(text,"""[{"type":"duree","exercice":"planche","depart":180,"cible":[]}]""",base,catalog)
        val declared=ProgramSheetAi.merge("Planche : départ 3 minutes", """[{"type":"duree","exercice":"planche","depart":180,"cible":[]}]""",base,catalog)
        assertEquals(180.0,declared.goals.single().start)
        assertNull(result.goals.single().start)
        assertTrue(result.goals.single().targets.isEmpty())
    }

    @Test fun explicitRepetitionsCannotInheritThePreviousDurationUnit() {
        val catalog=ContentPack.load().exercises
        val base=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.TIME,"Planche",unit="s",exercise="front_plank")),null,null)
        val result=ProgramSheetAi.merge("Planche : départ 100 minutes, plutôt 3 reps",
            """[{"type":"duree","exercice":"planche","depart":180,"cible":[]}]""",base,catalog)
        assertNull(result.goals.single().start)
    }
}
