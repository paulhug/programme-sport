package com.programmesport.chemin.c4

import com.programmesport.ContentPack
import com.programmesport.chemin.AmbitionUnderstanding
import org.junit.Assert.*
import org.junit.Test

class D42SplitImportanceTest {
    @Test fun splitKeepsHipAxesDeterminingAndOtherRequirementsUseful() {
        val requirements = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand("Réussir le grand écart")), ContentPack.load())
        assertEquals(setOf("mechanics.hip_mobility[axis=flexion]", "mechanics.hip_mobility[axis=abduction]"),
            requirements.filter { it.importance == RequirementImportance.DETERMINING }.map { it.id.substringAfter('/') }.toSet())
        assertEquals(setOf("mechanics.thoracic_mobility", "mechanics.joint_stability"),
            requirements.filter { it.importance == RequirementImportance.USEFUL }.map { it.selection.capacityId }.toSet())
    }
}
