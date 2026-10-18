package com.programmesport

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

/**
 * Témoins Grok de qualification croisée (PR #105). Ils ne modifient aucun code Codex.
 * Ils portent sur les préférences : fuseau `timeZoneId` (#105), anciennes sauvegardes sans ce champ,
 * correction lue une seule fois, une seule vérité par entité, et la forme des préférences de #102
 * (`guidanceVibration`) lue par ce SHA.
 */
class GrokSettingsWitnessTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private fun entry(payload: String, revision: Int = 1, supersedes: String? = null, id: String = "settings-preferences-$revision") =
        Entry(id, "preferences", "settings", now, now + revision, "UTC", payload, supersedes, false)
    private fun obj(s: Settings) = Codec.json.encodeToJsonElement(s).jsonObject

    @Test fun timeZoneIdRoundTripsAndIsValidatedByTheJournal() {
        val s = Settings(timeZoneId = "Europe/Paris")
        assertEquals(s, Codec.json.decodeFromString<Settings>(Codec.json.encodeToString(s)))
        assertEquals(emptyList<String>(), Journal.validate(listOf(entry(Codec.json.encodeToString(s)))))
        assertFalse(Journal.validate(listOf(entry(Codec.json.encodeToString(Settings(timeZoneId = "Unknown/Zone"))))).isEmpty())
    }

    @Test fun legacySettingsWithoutTimeZoneKeepEveryOtherValueAndAreAccepted() {
        val custom = Settings(haptics = false, keepScreen = false, interfaceLevel = "expert")
        val legacy = JsonObject(obj(custom) - "timeZoneId").toString()
        assertFalse(legacy.contains("timeZoneId"))
        val decoded = Codec.json.decodeFromString<Settings>(legacy)
        assertNull(decoded.timeZoneId)
        assertEquals(custom, decoded)
        assertEquals(emptyList<String>(), Journal.validate(listOf(entry(legacy))))
        assertEquals(custom, SportJournalSnapshot.fromCurrent(pack, listOf(entry(legacy))).input.settings)
    }

    @Test fun aCorrectedSettingsEntryIsReadOnceFromItsLatestRevision() {
        val first = entry(Codec.json.encodeToString(Settings(timeZoneId = "UTC")))
        val second = entry(Codec.json.encodeToString(Settings(timeZoneId = "Europe/Paris")), 2, first.id)
        val history = listOf(first, second)
        assertEquals(emptyList<String>(), Journal.validate(history))
        val visible = Journal.visible(history)
        assertEquals(1, visible.count { it.kind == "settings" })
        assertEquals("Europe/Paris", SportJournalSnapshot.fromCurrent(pack, visible).input.settings.timeZoneId)
    }

    @Test fun twoCurrentHeadsForOneEntityAreRefusedNeverMerged() {
        val a = entry(Codec.json.encodeToString(Settings(timeZoneId = "UTC")))
        val b = entry(Codec.json.encodeToString(Settings(timeZoneId = "Europe/Paris")), id = "other")
        assertTrue(runCatching { SportJournalSnapshot.fromCurrent(pack, listOf(a, b)) }.isFailure)
    }

    /** Conflit de convergence : la forme des préférences de #102 (champ `guidanceVibration`) lue par ce SHA seul. */
    @Test fun settingsWrittenByPr102AreRefusedByThisShaAloneFailClosed() {
        val pr102 = JsonObject(obj(Settings(timeZoneId = "Europe/Paris")) + ("guidanceVibration" to JsonPrimitive(false))).toString()
        assertTrue("ignoreUnknownKeys=false : décodage refusé", runCatching { Codec.json.decodeFromString<Settings>(pr102) }.isFailure)
        assertFalse("le journal refuse l’entrée au lieu de la tronquer", Journal.validate(listOf(entry(pr102))).isEmpty())
    }
}
