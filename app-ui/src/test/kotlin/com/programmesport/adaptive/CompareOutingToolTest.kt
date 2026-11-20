package com.programmesport.adaptive

import com.programmesport.outing.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CompareOutingToolTest {
    private class MemoryOutings : OutingPersistence {
        val data = linkedMapOf<String, MutableList<String>>()
        override fun append(id: String, line: String) { data.getOrPut(id) { mutableListOf() } += line }
        override fun lines(id: String) = data[id].orEmpty()
        override fun ids() = data.keys.toList()
        override fun delete(id: String) = data.remove(id) != null
    }
    private fun args(json: String) = kotlinx.serialization.json.Json.parseToJsonElement(json) as kotlinx.serialization.json.JsonObject

    private fun add(store: OutingStore, id: String, title: String, startMs: Long, paces: List<Int>, lonOffset: Double = 0.0) {
        store.create(OutingMetadata(id, OutdoorKind.RUN, title, consentedAt = startMs))
        var t = startMs
        store.appendJournal(id, GpsSample(45.0, 6.0 + lonOffset, t, 5.0, null, SampleUse.ACCEPTED))
        var i = 0
        for (pace in paces) repeat(100) {
            i++; t += pace * 10L
            store.appendJournal(id, GpsSample(45.0 + i * 0.00009, 6.0 + lonOffset, t, 5.0, null, SampleUse.ACCEPTED))
        }
    }
    private val day = 86_400_000L
    private val base = 1_790_000_000_000L
    private val paris = java.time.ZoneId.of("Europe/Paris")

    @Test fun theLastOutingIsComparedToTheLatestPreviousOneOnTheSameRoute() = runBlocking {
        val store = OutingStore(MemoryOutings())
        add(store, "old", "Footing mardi", base, listOf(360, 360, 360))
        add(store, "other", "Autre quartier", base + day, listOf(300, 300, 300), lonOffset = 0.01) // ~800 m plus à l'est
        add(store, "last", "Footing vendredi", base + 3 * day, listOf(360, 340, 370))
        val out = CompareOutingTool({ store }, paris).run(args("{}"))
        assertTrue(out.text, out.text.contains("« Footing vendredi »"))
        assertTrue(out.text, out.text.contains("« Footing mardi »"))
        assertFalse(out.text, out.text.contains("Autre quartier"))
        assertTrue(out.text, out.text.contains("Écart total : 10 s plus rapide"))
        assertTrue(out.text, out.text.contains("Kilomètre le plus rapide de la dernière sortie : km 2"))
        assertFalse("aucune position rendue au modèle", out.text.contains("45.") || out.text.contains("45,") || out.text.contains("6.0"))
    }

    @Test fun withoutAPreviousOutingOnTheSameRouteItSaysSo() = runBlocking {
        val store = OutingStore(MemoryOutings())
        add(store, "a", "A", base, listOf(360, 360, 360), lonOffset = 0.01)
        add(store, "b", "B", base + day, listOf(360, 360, 360))
        assertTrue(CompareOutingTool({ store }, paris).run(args("{}")).text.startsWith("Aucune sortie précédente sur le même parcours"))
        val single = OutingStore(MemoryOutings()).also { add(it, "a", "A", base, listOf(360, 360, 360)) }
        assertTrue(CompareOutingTool({ single }, paris).run(args("{}")).text.startsWith("Aucune sortie précédente sur le même parcours"))
    }

    @Test fun unavailableOrEmptyStoresAreAnnounced() = runBlocking {
        assertTrue(CompareOutingTool({ null }).run(args("{}")).text.startsWith("Enregistrements de sorties indisponibles"))
        assertTrue(CompareOutingTool({ OutingStore(MemoryOutings()) }).run(args("{}")).text.startsWith("Aucune sortie enregistrée"))
    }

    @Test fun theToolIsDeclaredAndTouchesHealthDataGate() {
        val tool = CompareOutingTool({ null })
        assertEquals("comparer_sortie", tool.spec.name)
        assertTrue(tool.requiresHealthAccess(args("{}")))
    }
}
