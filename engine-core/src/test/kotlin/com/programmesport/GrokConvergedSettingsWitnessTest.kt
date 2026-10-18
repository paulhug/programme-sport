package com.programmesport

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

/**
 * Témoin Grok sur la convergence #106 (cd425a95). Aucun code Codex n’est modifié.
 * `guidanceVibration` (#102) et `timeZoneId` (#105) doivent être conservés ensemble, et les formes
 * antérieures doivent être relues avec leurs défauts, sans perte des autres valeurs.
 */
class GrokConvergedSettingsWitnessTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private fun entry(payload: String, revision: Int = 1, supersedes: String? = null) =
        Entry("settings-preferences-$revision", "preferences", "settings", now, now + revision, "UTC", payload, supersedes, false)
    private val custom = Settings(haptics = false, keepScreen = false, interfaceLevel = "expert", guidanceVibration = false, timeZoneId = "Europe/Paris")
    private fun without(vararg keys: String) = JsonObject(Codec.json.encodeToJsonElement(custom).jsonObject - keys.toSet()).toString()

    @Test fun bothFieldsSurviveSerializationTheJournalAndTheSnapshot() {
        val json = Codec.json.encodeToString(custom)
        assertTrue(json.contains("\"guidanceVibration\":false") && json.contains("\"timeZoneId\":\"Europe/Paris\""))
        assertEquals(custom, Codec.json.decodeFromString<Settings>(json))
        assertEquals(emptyList<String>(), Journal.validate(listOf(entry(json))))
        assertEquals(custom, SportJournalSnapshot.fromCurrent(pack, listOf(entry(json))).input.settings)
    }

    @Test fun eachEarlierShapeIsReadWithItsDefaultsAndKeepsEveryOtherValue() {
        val shapes = mapOf(
            "base 22b3f3ab (aucun des deux)" to without("guidanceVibration", "timeZoneId"),
            "#102 seule (pas de fuseau)" to without("timeZoneId"),
            "#105 seule (pas de vibration du guidage)" to without("guidanceVibration"))
        for ((label, json) in shapes) {
            val decoded = Codec.json.decodeFromString<Settings>(json)
            val expected = custom.copy(
                guidanceVibration = if (json.contains("guidanceVibration")) false else true,
                timeZoneId = if (json.contains("timeZoneId")) "Europe/Paris" else null)
            assertEquals(label, expected, decoded)
            assertEquals(label, emptyList<String>(), Journal.validate(listOf(entry(json))))
        }
    }

    @Test fun aCorrectionChangingOnlyOneFieldKeepsTheOther() {
        val first = entry(Codec.json.encodeToString(custom))
        val second = entry(Codec.json.encodeToString(custom.copy(timeZoneId = "UTC")), 2, first.id)
        val visible = Journal.visible(listOf(first, second))
        assertEquals(emptyList<String>(), Journal.validate(listOf(first, second)))
        val settings = SportJournalSnapshot.fromCurrent(pack, visible).input.settings
        assertEquals("UTC", settings.timeZoneId)
        assertFalse(settings.guidanceVibration)
    }
}
