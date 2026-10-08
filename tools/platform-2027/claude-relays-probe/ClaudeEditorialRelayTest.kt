package com.programmesport.adaptive

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.editorial.*
import java.time.LocalDate
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class ClaudeEditorialRelayTest {
    private val day=LocalDate.of(2026,10,8)
    private val corpus=EditorialCorpus((0..19).map {i->EditorialEntry("synthetic-$i","SYNTHETIC phrase $i",kind=EntryKind.ORIGINAL,
        reliability=Reliability.ORIGINAL,categories=listOf(Category.ORIGINAL),tones=listOf(Tone.entries[i%Tone.entries.size]),usage=Usage.OWN,weekTitle=true)})
    @Test fun realInterimEncodingMigratesWithoutLossAndMissingReferencesAreNeverReselected()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val prefs=EditorialInterimMigration.preferences(context);prefs.edit().clear().commit()
        val name="SYNTHETIC-claude-relay.db";context.deleteDatabase(name)
        fun open()=Room.databaseBuilder(context,LocalDatabase::class.java,name).build()
        var db=open()
        try {
            val interim=EditorialPreferencesStore(context)
            interim.record(ShownEntry("synthetic-removed",day.toString(),Slot.DAILY,DailySelector.isoWeek(day),"synthetic-original-program"))
            interim.setFavorite("synthetic-removed",true,day.toString())
            EditorialInterimMigration.migrate(context,Repository(db))
            var binding=ClaudeEditorialBinding(JournalEditorialPersonalStore(Repository(db)),corpus)
            assertTrue(binding.select(day,EditorialSlot.DAILY) is EditorialReference.Missing)
            val week=binding.select(day,EditorialSlot.WEEK_TITLE)
            assertTrue(week is EditorialReference.Present)
            val before=Repository(db).backup();db.close();db=open()
            binding=ClaudeEditorialBinding(JournalEditorialPersonalStore(Repository(db)),corpus)
            repeat(2) {assertEquals(week,binding.select(day.plusDays(1),EditorialSlot.WEEK_TITLE));assertTrue(binding.select(day,EditorialSlot.DAILY) is EditorialReference.Missing)}
            assertEquals(before.entries,Repository(db).backup().entries)
            val snapshot=binding.snapshot()
            assertEquals("synthetic-original-program",snapshot.history().first {it.slot==Slot.DAILY}.programId)
            assertEquals(listOf("synthetic-removed"),snapshot.favorites().map {it.entryId})
            assertTrue(binding.favoriteReferences().single() is EditorialFavoriteReference.Missing)
            assertEquals(2,binding.references().size)
            val refreshed=binding.favorite("synthetic-1",true,day.toString())
            assertEquals(listOf(day.toString()),binding.sheet(corpus[week.shown.entryId]!!,refreshed).shownOn)
        } finally {db.close();context.deleteDatabase(name);prefs.edit().clear().commit()}
    }
    @Test fun losingSelectionReturnsTheCompleteCommittedWinnerAndAllStoreAccessRunsOffMain()=runBlocking {
        val winner=EditorialShown("synthetic-19",day.toString(),EditorialSlot.DAILY,"2026-W41","synthetic-first-program")
        var favorite=false
        val store=object:EditorialPersonalStore {
            fun worker() {assertNotEquals(Looper.getMainLooper(),Looper.myLooper())}
            override suspend fun snapshot():EditorialUserState {worker();return EditorialUserState(emptyList(),if(favorite)listOf(EditorialFavorite(winner.entryId,day.toString())) else emptyList())}
            override suspend fun commit(shown:EditorialShown):EditorialShown {worker();return winner}
            override suspend fun favorite(entryId:String,on:Boolean,at:String) {worker();favorite=on}
        }
        val binding=ClaudeEditorialBinding(store,corpus)
        val selected=binding.select(day,EditorialSlot.DAILY,DayContext(programId="synthetic-loser")) as EditorialReference.Present
        assertEquals(winner,selected.shown);assertEquals(winner.entryId,selected.entry.id)
        val updated=binding.favorite(winner.entryId,true,day.toString())
        assertTrue(winner.entryId in updated.favoriteIds)
        assertTrue(binding.sheet(selected.entry,updated).favorite)
    }
    @Test fun failedFavoriteDoesNotClaimSuccessOrMutateTheReadSnapshot()=runBlocking {
        val store=object:EditorialPersonalStore {
            override suspend fun snapshot()=EditorialUserState(emptyList(),emptyList())
            override suspend fun commit(shown:EditorialShown)=shown
            override suspend fun favorite(entryId:String,on:Boolean,at:String):Unit=error("SYNTHETIC disk failure")
        }
        val binding=ClaudeEditorialBinding(store,corpus);val initial=binding.snapshot()
        assertTrue(runCatching {binding.favorite("synthetic-1",true,day.toString())}.isFailure)
        assertTrue(initial.favoriteIds.isEmpty());assertTrue(binding.snapshot().favoriteIds.isEmpty())
    }
}
