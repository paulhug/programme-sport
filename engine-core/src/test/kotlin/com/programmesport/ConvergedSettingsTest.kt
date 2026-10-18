package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class ConvergedSettingsTest {
    @Test fun oldArchivesKeepDefaultsAndNewPreferencesRoundTripTogether() {
        val legacy = Codec.json.decodeFromString<Settings>("{\"theme\":\"dark\",\"haptics\":false}")
        assertTrue(legacy.guidanceVibration)
        assertNull(legacy.timeZoneId)
        assertFalse(legacy.haptics)
        val current = legacy.copy(guidanceVibration = false, timeZoneId = "Europe/Paris")
        val restored = Codec.json.decodeFromString<Settings>(Codec.json.encodeToString(current))
        assertEquals(current, restored)
        assertEquals("dark", restored.theme)
        val entry = Entry("settings-event", "preferences", "settings", 1000, 1000, "UTC", Codec.json.encodeToString(current))
        val backup = Backup(Versions.DB, 1000, listOf(entry))
        val decoded = Codec.json.decodeFromString<Backup>(Codec.json.encodeToString(backup))
        assertTrue(Journal.validate(decoded.entries).isEmpty())
        assertEquals(current, Codec.json.decodeFromString<Settings>(decoded.entries.single().payload))
    }
}
