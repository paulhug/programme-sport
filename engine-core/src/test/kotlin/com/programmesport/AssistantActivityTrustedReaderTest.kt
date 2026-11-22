package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class AssistantActivityTrustedReaderTest {
    private val profile = AssistantTestProfile
    private fun activity(source: Source) = Activity("selected-activity", "run", profile.NOW - 1000, profile.zone.id,
        duration = 1234, distanceM = 4321.0, sources = listOf(source), state = ActivityState.COMPLETED)
    private fun world(activity: Activity, allowed: Boolean, reader: AssistantObjectReader): AssistantWorld =
        profile.world(settings = profile.settings.copy(assistantHealthAccess = allowed), goals = emptyList(), pain = emptyList(), tests = emptyList())
            .copy(activities = listOf(activity), objectReader = reader)

    @Test fun privateProvenanceIsDeniedBeforeReaderEvenWhenResolveReceivesAnUnfilteredRawWorld() {
        for (source in listOf(Source(Origin.MANUAL, "Public label", at = profile.NOW, dataDomain = SourceDataDomain.HEALTH),
            Source(Origin.IMPORTED, "Renamed public supplier", at = profile.NOW))) {
            var calls = 0
            val a = activity(source)
            val reading = AssistantSelectedContext.resolve(AssistantContextSelection("activity", a.id), world(a, false,
                AssistantObjectReader { _, _ -> calls++; error("PRIVATE_READER_MUST_NOT_RUN") }))
            assertEquals(0, calls)
            assertTrue(reading.facts.any { it.startsWith("Santé —") })
            assertFalse(reading.facts.joinToString().contains("4321"))
            assertFalse(reading.facts.joinToString().contains("1234"))
        }
    }

    @Test fun publicActivityUsesTheExactActivitySelectorAndOnlyTrustedFactsSourcesAndLimits() {
        val a = activity(Source(Origin.MANUAL, "SYNTHETIC training", at = profile.NOW))
        val selected = AssistantContextSelection("activity", a.id)
        var seen: AssistantContextSelection? = null
        val reader = AssistantObjectReader { request, _ ->
            seen = request
            ObjectReading("UNTRUSTED_TITLE_NOT_A_FACT", "activity", listOf(ObjectFigure("UNTRUSTED_FIGURE", "9999")),
                listOf("Exact canonical contribution fact"), listOf("Exact canonical revision"), listOf("activity:${a.id}"),
                listOf("No imagined global historical state"))
        }
        val reading = AssistantSelectedContext.resolve(selected, world(a, false, reader))
        assertEquals(selected, seen)
        assertEquals("activity", seen!!.kind)
        assertTrue(reading.facts.contains("Exact canonical contribution fact"))
        assertTrue(reading.facts.contains("Source : Exact canonical revision"))
        assertTrue(reading.facts.contains("No imagined global historical state"))
        assertFalse(reading.facts.joinToString().contains("UNTRUSTED"))
    }

    @Test fun explicitHealthAccessAllowsTheExactHealthActivityReaderAndMissingSourceNeverInvokesIt() {
        val a = activity(Source(Origin.IMPORTED, "SYNTHETIC", at = profile.NOW, dataDomain = SourceDataDomain.HEALTH))
        var calls = 0
        val reader = AssistantObjectReader { _, _ -> calls++; ObjectReading("Fact", "activity", emptyList(),
            listOf("Santé — fait autorisé"), emptyList(), emptyList(), emptyList()) }
        val w = world(a, true, reader)
        assertTrue(AssistantSelectedContext.resolve(AssistantContextSelection("activity", a.id), w).facts.any { it.contains("fait autorisé") })
        assertEquals(1, calls)
        AssistantSelectedContext.resolve(AssistantContextSelection("activity", "missing"), w)
        assertEquals(1, calls)
    }
}
