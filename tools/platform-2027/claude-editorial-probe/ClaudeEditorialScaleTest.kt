package com.programmesport.adaptive

import com.programmesport.editorial.*
import java.io.File
import java.lang.management.ManagementFactory
import java.time.LocalDate
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Generated OWN fixture only: no copy or multiplication of Claude's protected excerpts. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class ClaudeEditorialScaleTest {
    private fun entry(i: Int)=EditorialEntry("synthetic-$i",
        if(i==0)"SYNTHÉTIQUE l’étoile œuvre Æther 東京" else "SYNTHETIC récit archive numéro $i voyageunique$i",
        original=if(i%2==0)"SYNTHETIC English memory archive $i" else null,lang=if(i%2==0)"en" else "fr",
        kind=EntryKind.REAL_QUOTE,reliability=Reliability.SOURCED,author="SYNTHETIC Émile Exemple $i",
        character="SYNTHETIC Héroïne $i",work=Work("SYNTHETIC Œuvre $i",2000+i%26,Medium.BOOK),
        universe="SYNTHETIC univers ${i%20}",categories=listOf(Category.entries[i%Category.entries.size]),
        tones=listOf(Tone.entries[i%Tone.entries.size]),tags=listOf("SYNTHETIC","éclat","étiquette$i"),
        translation=if(i%2==0)"SYNTHETIC test" else null,source="SYNTHETIC fixture $i",usage=Usage.OWN,
        weekTitle=i%10==0)
    private fun allocated(): Long {
        val b=ManagementFactory.getThreadMXBean() as? com.sun.management.ThreadMXBean ?: return 0
        if(!b.isThreadAllocatedMemorySupported)return 0
        b.isThreadAllocatedMemoryEnabled=true;return b.getThreadAllocatedBytes(Thread.currentThread().id).coerceAtLeast(0)
    }
    private fun heap(): Long { System.gc();System.runFinalization();System.gc();val r=Runtime.getRuntime();return r.totalMemory()-r.freeMemory() }
    @Test fun syntheticTenAndTwentyFiveThousandRetainSearchFactsAndMeasureColdWarmCosts() {
        val output=buildJsonObject {
            put("claude",System.getProperty("claudeProbeSha"));put("proof","Robolectric SDK34/JVM, synthetic OWN fixture, NOT ART/Galaxy")
            put("memoryLimit","JVM allocation deltas and post-GC heap approximation; not native/Android peak")
            putJsonArray("sizes") { for(size in listOf(10_000,25_000)) {
                val entries=(0 until size).map(::entry)
                val json=Json;val text=entries.joinToString("\n") { json.encodeToString(EditorialEntry.serializer(),it) }
                val beforeHeap=heap();val beforeAlloc=allocated();var at=System.nanoTime()
                val corpus=EditorialCorpus(EditorialCorpus.parseLines(text));val loadMs=(System.nanoTime()-at)/1e6
                val parseAlloc=allocated()-beforeAlloc
                assertEquals(entries,corpus.entries);assertTrue(corpus.validate().toString(),corpus.validate().isEmpty())
                val search=EditorialSearch(corpus);at=System.nanoTime();val warmCorpus=corpus["synthetic-0"];val lookupMs=(System.nanoTime()-at)/1e6
                assertEquals(entries[0],warmCorpus)
                val indexAllocAt=allocated();at=System.nanoTime();assertEquals("synthetic-9999",search.search("voyageunique9999").single().entry.id)
                val indexMs=(System.nanoTime()-at)/1e6;val indexAlloc=allocated()-indexAllocAt
                fun ids(q:String)=search.search(q,limit=size).map { it.entry.id }
                assertEquals(ids("étoile"),ids("etoile"));assertEquals(ids("e\u0301toile"),ids("etoile"));assertEquals(listOf("synthetic-0"),ids("\"l'etoile oeuvre aether 東京\""))
                assertEquals(ids("auteur:\"émile exemple 9999\""),ids("auteur:\"emile exemple 9999\""))
                assertEquals(listOf("synthetic-9999"),ids("perso:\"héroïne 9999\""))
                assertEquals(listOf("synthetic-9999"),ids("œuvre:\"œuvre 9999\""))
                assertEquals(size/2,ids("langue:en English").size);assertEquals(size/2,ids("langue:fr récit").size)
                assertTrue(ids("cat:cinema tag:éclat").isNotEmpty());assertEquals(listOf("synthetic-9999"),ids("tag:étiquette9999"))
                val store=InMemoryEditorialStore();val start=LocalDate.of(2025,1,1)
                repeat(800) { i->val day=start.plusDays(i.toLong());val s=ShownEntry("synthetic-${i%400}",day.toString(),Slot.DAILY,DailySelector.isoWeek(day));store.record(s);store.record(s) }
                store.setFavorite("synthetic-0",true,"2026-10-08");store.setFavorite("synthetic-0",true,"2026-10-09")
                assertEquals(800,store.history().size);assertEquals(1,store.favorites().size)
                assertEquals(listOf("synthetic-0"),search.search("",EditorialSearch.Scope.favorites(store)).map {it.entry.id})
                val history=search.search("",EditorialSearch.Scope.history(store),limit=size)
                assertEquals(400,history.size);assertEquals(history.size,history.map {it.entry.id}.distinct().size)
                assertEquals(store.history().map {it.day}.sortedDescending(),EditorialHistory.items(store,corpus).map {it.shown.day})
                assertEquals(store.history().map {it.day}.sorted(),EditorialHistory.items(store,corpus,EditorialHistory.Sort.OLDEST).map {it.shown.day})
                val duplicate=EditorialCorpus(listOf(entries[0],entries[0]));assertTrue(duplicate.validate().any {"double" in it})
                val queries=listOf("voyageunique9999","archive","auteur:exemple récit","\"l’étoile\"","tag:éclat cat:cinema","langue:en memory","東京")
                queries.forEach {search.search(it)};val samples=queries.associateWith { q ->
                    (0 until 5).map { val a=allocated();val t=System.nanoTime();search.search(q);((System.nanoTime()-t)/1e6) to (allocated()-a) }
                }
                // Explicit existing prefix ceiling: no claim of exhaustive prefix results above 64 tokens.
                val prefix=search.search("voyageunique",limit=size).size;assertEquals(64,prefix)
                val selectAt=System.nanoTime();val selected=DailySelector(corpus).show(LocalDate.of(2027,5,1),store);val selectMs=(System.nanoTime()-selectAt)/1e6
                assertEquals(selected,DailySelector(corpus).show(LocalDate.of(2027,5,1),store))
                val retained=(heap()-beforeHeap).coerceAtLeast(0)
                add(buildJsonObject {put("entries",size);put("jsonlBytes",text.toByteArray().size);put("parseAndByIdMs",loadMs);put("parseAllocatedBytes",parseAlloc)
                    put("warmIdLookupMs",lookupMs);put("firstIndexedSearchMs",indexMs);put("indexAllocatedBytes",indexAlloc);put("retainedHeapDeltaApproxBytes",retained)
                    put("dailySelectionMs",selectMs);put("prefixReturnedDistinctTokens",prefix)
                    putJsonObject("warmQueries") {samples.forEach { (q,values)->putJsonObject(q) {put("ms",JsonArray(values.map {JsonPrimitive(it.first)}));put("allocatedBytes",JsonArray(values.map {JsonPrimitive(it.second)}))} } }
                })
            } }
        }
        File("build/reports/platform-2027-lot3/editorial-scale.json").apply {parentFile.mkdirs();writeText(Json {prettyPrint=true}.encodeToString(JsonObject.serializer(),output))}
    }
}
