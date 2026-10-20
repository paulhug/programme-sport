package com.programmesport.adaptive

import com.programmesport.ContentPack
import org.junit.Assert.*
import org.junit.Test

/** Texte reçu de Claude 012b7d10 ; aucun nouveau dessin ni verdict graphique. */
class EquipmentPedagogyReceptionTest {
    @Test fun admittedInstructionsDescribeThePrescribedObjectAndSplitDirection() {
        fun words(id: String) = ExerciseSketches.getValue(id).sequence.joinToString(" ") { it.text }.lowercase()
        assertTrue(words("kb_deadlift").contains("kettlebell au sol entre les pieds"))
        assertFalse(words("kb_deadlift").contains("barre"))
        assertTrue(words("db_front_squat").contains("haltères"))
        assertFalse(words("db_front_squat").contains("barre"))
        assertTrue(words("db_snatch").contains("haltère au sol entre les pieds, une main"))
        assertFalse(words("db_snatch").contains("barre"))
        assertTrue(words("split_jerk").contains("fente avant-arrière"))
    }
    @Test fun catalogueWithoutAnAdmittedIllustrationStillHasNoLegacyDrawing() {
        ContentPack.load().exercises.filter { it.illustration.isBlank() }.forEach {
            assertFalse(it.id, ExerciseSketches.containsKey(it.id))
        }
    }
}
