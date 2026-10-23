package com.programmesport.experience.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Compte les lectures réellement demandées. Le temps n'est pas une preuve. */
class SearchMaterialTest {
    private fun item(kind: SearchKind, id: String, subtitle: String = "") =
        SearchItem(kind, id, id, subtitle)

    @Test fun catalogueIsBuiltOnceAndRepeatedQueriesDoNotRereadPersonalMaterial() {
        var libraryReads = 0
        var personalReads = 0
        val cache = SearchMaterialCache {
            libraryReads++
            listOf(item(SearchKind.EXERCISE, "pullup"), item(SearchKind.EQUIPMENT, "bar", "Matériel du catalogue"))
        }
        val revision = listOf("head-1")
        repeat(4) {
            val items = cache.items(true, revision) {
                personalReads++
                listOf(item(SearchKind.ROUTE, "r1"))
            }
            assertTrue(items.any { it.id == "pullup" })
            assertTrue(items.any { it.id == "r1" })
        }
        assertEquals(1, libraryReads)
        assertEquals(1, personalReads)
    }

    @Test fun revisionChangeRereadsAndConsentOffReadsNothingThenConsentOnReadsAgain() {
        var personalReads = 0
        val cache = SearchMaterialCache { listOf(item(SearchKind.EXERCISE, "pullup")) }
        val personal = listOf(item(SearchKind.GOAL, "g1"), item(SearchKind.ROUTE, "r1"))
        cache.items(true, listOf("a")) { personalReads++; personal }
        cache.items(true, listOf("a", "b")) { personalReads++; personal }
        assertEquals(2, personalReads)
        val hidden = cache.items(false, listOf("a", "b")) { personalReads++; error("journal lu sans consentement") }
        assertEquals(2, personalReads)
        assertTrue(hidden.none { it.kind.personal })
        assertEquals(listOf("pullup"), hidden.map { it.id })
        val restored = cache.items(true, listOf("a", "b")) { personalReads++; personal }
        assertEquals(3, personalReads)
        assertTrue(restored.any { it.id == "g1" })
    }

    @Test fun consentRevokedDuringTheReadIsNotCachedAndTheNextConsentReadsAgain() {
        var personalReads = 0
        val cache = SearchMaterialCache { listOf(item(SearchKind.EXERCISE, "pullup")) }
        val dropped = cache.items(true, listOf("a")) {
            personalReads++
            cache.revokePersonal()
            listOf(item(SearchKind.ROUTE, "secret"))
        }
        assertEquals(1, personalReads)
        assertTrue(dropped.none { it.kind.personal })
        assertFalse(dropped.any { it.id == "secret" })
        val again = cache.items(true, listOf("a")) { personalReads++; listOf(item(SearchKind.ROUTE, "r1")) }
        assertEquals(2, personalReads)
        assertTrue(again.any { it.id == "r1" })
    }

    @Test fun aStaleTicketCannotStorePersonalMaterialAndAFailedReadIsNotCached() {
        val cache = SearchMaterialCache { listOf(item(SearchKind.EXERCISE, "pullup")) }
        val started = cache.start(true, listOf("h"))
        assertTrue(started is SearchMaterialStart.Read)
        cache.revokePersonal()
        val rejected = cache.commit((started as SearchMaterialStart.Read).ticket, listOf("h"), listOf(item(SearchKind.ROUTE, "secret")))
        assertFalse(rejected.any { it.id == "secret" })
        var reads = 0
        assertThrows(IllegalStateException::class.java) {
            cache.items(true, listOf("h")) { reads++; throw IllegalStateException("journal indisponible") }
        }
        assertEquals(1, reads)
        cache.items(true, listOf("h")) { reads++; emptyList() }
        cache.items(true, listOf("h")) { reads++; error("échec mis en cache") }
        assertEquals(2, reads)
    }

    @Test fun confirmedEquipmentReplacesTheCatalogueEntryWithoutDuplicatingIt() {
        val library = listOf(
            item(SearchKind.EXERCISE, "e"),
            item(SearchKind.EQUIPMENT, "bar", "Matériel du catalogue"),
            item(SearchKind.TEMPLATE, "t"),
            item(SearchKind.FEATURE, "f"),
        )
        val personal = listOf(
            item(SearchKind.EQUIPMENT, "bar", "Dans votre matériel, confirmé"),
            item(SearchKind.EQUIPMENT, "bell", "Dans votre matériel, confirmé"),
            item(SearchKind.ROUTE, "r"),
        )
        val merged = combineSearchMaterial(library, personal)
        assertEquals(listOf("e", "bar", "t", "f", "bell", "r"), merged.map { it.id })
        assertEquals("Dans votre matériel, confirmé", merged.first { it.id == "bar" }.subtitleFr)
        assertEquals("Matériel du catalogue", combineSearchMaterial(library, emptyList()).first { it.id == "bar" }.subtitleFr)
    }

    @Test fun anOlderPublishTicketCannotOverwriteANewerClaim() {
        val gate = SearchPublishGate()
        val first = gate.claim()
        val second = gate.claim()
        assertFalse(gate.current(first))
        assertTrue(gate.current(second))
        val cache=SearchMaterialCache { emptyList() }
        val previous=cache.start(true,listOf("old")) as SearchMaterialStart.Read
        val latest=cache.start(true,listOf("new")) as SearchMaterialStart.Read
        cache.commit(latest.ticket,listOf("new"),listOf(item(SearchKind.ROUTE,"current")))
        assertTrue(cache.commit(previous.ticket,listOf("old"),listOf(item(SearchKind.ROUTE,"retired"))).isEmpty())
        val kept=cache.start(true,listOf("new")) as SearchMaterialStart.Ready
        assertEquals(listOf("current"),kept.items.map {it.id})
    }
}
