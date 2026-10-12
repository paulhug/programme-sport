package com.programmesport.experience.search

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CancellationException

/** Synthetic journal. Host CPU timing, never a Galaxy performance claim. */
class GlobalSearchVolumeTest {
    private val journal = (0 until 10_000).map {
        SearchItem(SearchKind.ACTIVITY, "SYNTHETIC-$it", "Course", "Activité synthétique", at = it.toLong())
    }
    @Test fun largeJournalKeepsTheExactCountAndEditorialOrderWithBoundedVisibleGroups() {
        val begin = System.nanoTime()
        val scene = GlobalSearch.scene("course", journal)
        println("SYNTHETIC_SEARCH items=10000 elapsed_ms=${(System.nanoTime()-begin)/1_000_000}")
        assertEquals(10_000,scene.total)
        assertEquals(9_995,scene.groups.single().hidden)
        assertEquals("SYNTHETIC-9999",scene.groups.single().hits.first().item.id)
        assertEquals(100,GlobalSearch.scene("course",journal,expanded=setOf(SearchKind.ACTIVITY)).groups.single().hits.size)
        assertEquals(0,GlobalSearch.scene("course",journal,SearchScope(personal=false)).total)
    }
    @Test fun cancellationOfAnObsoleteQueryNeverReturnsAPartialScene() {
        var checkpoints=0
        val outcome=runCatching {
            GlobalSearch.scene("course",journal,checkActive={
                if(++checkpoints==4)throw CancellationException("SYNTHETIC cancelled query")
            })
        }
        assertTrue(outcome.exceptionOrNull() is CancellationException)
        assertEquals(4,checkpoints)
    }
}
