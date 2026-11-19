package com.programmesport

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AssistantAboutMeTest {
    @Test fun anOldSettingsPayloadDecodesWithAnEmptyAboutMe() {
        // Réglages tels qu'écrits avant le 19/11 : aucun champ assistantAboutMe.
        val old = Codec.json.encodeToJsonElement(Settings.serializer(), Settings()).jsonObject.filterKeys { it != "assistantAboutMe" }
        assertFalse(JsonObject(old).containsKey("assistantAboutMe"))
        val decoded = Codec.json.decodeFromJsonElement(Settings.serializer(), JsonObject(old))
        assertEquals("", decoded.assistantAboutMe)
        val round = Codec.json.decodeFromString(Settings.serializer(), Codec.json.encodeToString(Settings.serializer(), decoded.copy(assistantAboutMe = "Genou fragile")))
        assertEquals("Genou fragile", round.assistantAboutMe)
    }

    @Test fun theDeclarationReachesThePrefaceBoundedAndNeverWhenEmpty() {
        assertEquals("", AssistantConversationPrompt.aboutMe("   "))
        val p = AssistantConversationPrompt.aboutMe("Matériel : vélo gravel\\nRéponses courtes")
        assertTrue(p.contains("À savoir sur la personne, déclaré par elle") && p.contains("vélo gravel"))
        val long = AssistantConversationPrompt.aboutMe("x".repeat(5_000))
        assertTrue(long.length < Settings.ABOUT_ME_MAX + 200)
        assertFalse(AssistantConversationPrompt.aboutMe("a\u0007b").contains("\u0007"))
    }
}
