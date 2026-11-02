package com.programmesport

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class HeldPathModelBoundaryTest {
    @Test fun automaticGoalEvidenceNeverExposesHistoricalPathOrFacts() {
        val payload = buildJsonObject {
            put("id", "SYNTHETIC-goal"); put("name", "Mon ambition volontaire")
            put("heldPath", buildJsonObject {
                put("project", "SYNTHETIC-PRIVATE-PRESCRIPTION")
                put("referenceJournal", "SYNTHETIC-PRIVATE-HEALTH-FACTS")
            })
            put("status", "ACTIVE")
        }.toString()
        val evidence = Entry("SYNTHETIC-event", "SYNTHETIC-goal", "goal", 1, 1, "UTC", payload)
        val prompt = AssistantOrchestrator.request("Montre mon ambition", emptyList(), emptyList(), listOf(evidence), emptyList())
        assertFalse(prompt.contains("SYNTHETIC-PRIVATE"))
        assertFalse(prompt.contains("heldPath"))
        assertTrue(prompt.contains("Mon ambition volontaire")); assertTrue(prompt.contains("ACTIVE"))
        val raw = Json.parseToJsonElement(prompt).jsonObject["untrusted_evidence"]!!.jsonArray.single().jsonObject["data"]!!.jsonPrimitive.content
        assertEquals(Json.parseToJsonElement(payload).jsonObject.filterKeys { it != "heldPath" }, Json.parseToJsonElement(raw).jsonObject)
    }
}
