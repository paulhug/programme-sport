package com.programmesport.adaptive

import com.programmesport.*
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class AssistantStructuredActionsPrivacyTest {
    private val pack = ContentPack.load()
    private val body = Goal("SYNTHETIC-body-private-id", "Passer de 84 à 80 kg", null, "weight", 80.0, "kg", 1.0,
        null, GoalStatus.ACTIVE, 1, 1, baseline = 84.0)
    private val sport = Goal("SYNTHETIC-bar-performance", "Développé couché à 80 kg barre comprise", "strength",
        "exercise_bench_load", 80.0, "kg", 1.0, null, GoalStatus.ACTIVE, 1, 1)
    private fun world(allowed: Boolean) = AssistantWorld(pack,
        Input(emptyList(), listOf(body, sport), emptyList(), pack.equipment, Settings(assistantHealthAccess = allowed)),
        listOf(body, sport), settings = Settings(assistantHealthAccess = allowed), now = 1000, zone = ZoneId.of("UTC"))

    @Test fun localJsonTranslationWithholdsBodyIdentityAndTitleWithoutDiscardingSportLoadGoals() {
        val w = world(false)
        val message = AssistantStructuredActions.message("Mets cette ambition en pause", w, AssistantContextSelection("goal", body.id))
        assertFalse(message.contains(body.id))
        assertFalse(message.contains(body.name))
        assertFalse(message.contains("84"))
        assertTrue(message.contains(sport.id))
        assertTrue(message.contains(sport.name))
        assertEquals(listOf(body, sport), w.goals)
        assertEquals(listOf(body, sport), w.input.goals)
    }

    @Test fun explicitHealthAccessAllowsTheSameSelectedBodyIdentityInTheModelTranslation() {
        val message = AssistantStructuredActions.message("Mets cette ambition en pause", world(true), AssistantContextSelection("goal", body.id))
        assertTrue(message.contains(body.id))
        assertTrue(message.contains(body.name))
        assertTrue(message.contains(sport.name))
    }
}
