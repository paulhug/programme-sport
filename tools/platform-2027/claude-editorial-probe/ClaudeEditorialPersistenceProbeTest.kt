package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.editorial.*
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class ClaudeEditorialPersistenceProbeTest {
    @Test fun selectorsAndFavoritesRoundTripWithTheIndependentWorkJournalAdapter()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>();val name="SYNTHETIC-editorial-probe-${UUID.randomUUID()}.db"
        fun open()=Room.databaseBuilder(context,LocalDatabase::class.java,name).build()
        var db=open();val day=LocalDate.of(2026,10,8)
        val corpus=EditorialCorpus((0..29).map {i->EditorialEntry("synthetic-$i","SYNTHETIC phrase $i",kind=EntryKind.ORIGINAL,
            reliability=Reliability.ORIGINAL,categories=listOf(Category.ORIGINAL),tones=listOf(Tone.entries[i%Tone.entries.size]),usage=Usage.OWN,weekTitle=true)})
        try {
            val selected=withContext(Dispatchers.Default) {
                val store=JournalEditorialAdapter(Repository(db));val daily=DailySelector(corpus).show(day,store)
                val week=WeekTitleSelector(corpus).show(day,store);store.setFavorite(daily.id,true,day.toString());daily.id to week.id
            }
            db.close();db=open()
            withContext(Dispatchers.Default) {
                val store=JournalEditorialAdapter(Repository(db))
                repeat(3) {assertEquals(selected.first,DailySelector(corpus).show(day,store).id);assertEquals(selected.second,WeekTitleSelector(corpus).show(day.plusDays(1),store).id)}
                assertEquals(2,store.history().size);assertEquals(listOf(selected.first),store.favorites().map {it.entryId})
                assertEquals(2,EditorialHistory.items(store,corpus).size)
                assertThrows(IllegalStateException::class.java) {store.record(ShownEntry("synthetic-conflict",day.toString(),Slot.DAILY,DailySelector.isoWeek(day)))}
                assertEquals(2,store.history().size)
            }
        } finally {db.close();context.deleteDatabase(name)}
    }
}
