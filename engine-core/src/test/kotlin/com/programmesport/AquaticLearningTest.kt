package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.encodeToString

class AquaticLearningTest {
    private fun lesson(skill: AquaticSkill = AquaticSkill.ENTRY) = AquaticLesson("lesson", skill, 100, "Mon objectif")
    @Test fun advancedPreparationRequiresPlannedTeachingAndNeverProvidesAutonomousDose() {
        for (skill in listOf(AquaticSkill.FLOATING, AquaticSkill.ORIENTATION, AquaticSkill.SUPERVISED_COURSE, AquaticSkill.OBJECT_TRANSPORT)) {
            assertFalse(AquaticLearning.valid(lesson(skill)))
            assertTrue(AquaticLearning.valid(lesson(skill).copy(teacherPlanned = true)))
        }
    }
    @Test fun selfDeclarationAndPracticeDoNotBecomeTeacherValidation() {
        val declaration = AquaticObservation(AquaticSkill.ENTRY, AquaticEvidence.DECLARED, 200, "À l’aise")
        assertTrue(AquaticLearning.valid(lesson().copy(observations = listOf(declaration))))
        assertFalse(AquaticLearning.valid(lesson().copy(observations = listOf(declaration.copy(evidence = AquaticEvidence.PRACTICED)))))
        assertFalse(AquaticLearning.valid(lesson().copy(activityId = "swim", observations = listOf(declaration.copy(evidence = AquaticEvidence.TEACHER_VALIDATED)))))
        assertEquals(AquaticSkill.ENTRY, AquaticLearning.suggested(listOf(lesson().copy(observations = listOf(declaration)))))
    }
    @Test fun deviceDistanceDoesNotValidateTechniqueAndRemovedActivityDoesNotCountAsPractice() {
        val source = Source(Origin.IMPORTED, "Samsung Health via Health Connect", "provider-id", 200)
        val activity = Activity("swim", "swim", 200, "UTC", duration = 1800, distanceM = 1000.0, sources = listOf(source))
        val l = lesson().copy(activityId = activity.id)
        assertEquals(1, AquaticLearning.practiced(listOf(l), listOf(activity), AquaticSkill.ENTRY))
        assertEquals(1, AquaticLearning.practiced(listOf(l, l.copy(id = "another-preparation")), listOf(activity), AquaticSkill.ENTRY))
        assertEquals(0, AquaticLearning.practiced(listOf(l), emptyList(), AquaticSkill.ENTRY))
        assertEquals(AquaticSkill.ENTRY, AquaticLearning.suggested(listOf(l)))
        assertEquals(source, activity.sources.single())
    }
    @Test fun schemaRoundTripKeepsTeacherAttributionAndDatesSeparate() {
        val value = lesson().copy(activityId = "swim", observations = listOf(
            AquaticObservation(AquaticSkill.ENTRY, AquaticEvidence.TEACHER_OBSERVED, 250, "Avec appui", "Enseignante")))
        assertTrue(AquaticLearning.valid(value))
        assertEquals(value, Codec.json.decodeFromString<AquaticLesson>(Codec.json.encodeToString(value)))
        assertTrue(DataInventory.categories.any { AquaticLearning.KIND in it.kinds })
    }
}
