package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Real SQLite writes/rollback on another thread; no database facade or source counter substitute. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthBrowseIndexRollbackTest {
    private val from=EpisodeFixtures.t.minusSeconds(1)
    private val until=EpisodeFixtures.t.plusSeconds(3600)
    private val types=setOf("HeartRateRecord")
    private fun raw(id:Int)=EpisodeFixtures.record(id,"HeartRateRecord",buildJsonObject {
        putJsonArray("samples") {add(buildJsonObject {
            put("time",EpisodeFixtures.t.plusSeconds(60).toString())
            putJsonObject("beatsPerMinute") {put("value",70);put("unit","bpm")}
        })}
    }).copy(time=MeasureTime(EpisodeFixtures.t.toString(),EpisodeFixtures.t.plusSeconds(1800).toString()))
    private fun stamp(data:HealthDataStore,progress:(Long)->Unit={}):String?=
        data.streamingProjectionStamp(from,until,types,progress=progress,checkActive={})
    private fun rows(db:SyntheticHealthDatabase,table:String):Int {
        require(table in setOf("browse_records","browse_pages","browse_pending"))
        return db.helper.writableDatabase.query("SELECT COUNT(*) FROM $table").use {it.moveToFirst();it.getInt(0)}
    }

    @Test fun sqlFailureAfterActualDerivedRowsRollsBackWithoutInvalidatingTheSourceStamp()=exercise(false)
    @Test fun cancellationOnSecondPageRollsBackActualFirstPageOnAnotherThread()=exercise(true)

    private fun exercise(cancelSecondPage:Boolean) {
        val db=SyntheticHealthDatabase();val data=db.data;val producer=db.data
        val records=(0 until if(cancelSecondPage)251 else 1).map {raw(4000+it)}
        val pages=if(cancelSecondPage)2 else 1
        val worker=Executors.newSingleThreadExecutor()
        val workerThread=AtomicLong(0)
        val callerThread=Thread.currentThread().id
        var triggerInstalled=false
        try {
            data.confirm(EpisodeFixtures.put(data,records).id,true)
            val journalMode=db.helper.writableDatabase.query("PRAGMA journal_mode").use {it.moveToFirst();it.getString(0)}
            assertFalse("Fixture models the production non-WAL configuration",journalMode.equals("wal",ignoreCase=true))
            producer.prepareDashboardIndex()
            val originals=data.current(from,until).records
            val corrections=data.corrections().history
            assertEquals(pages,rows(db,"browse_pending"))
            assertEquals(0,rows(db,"browse_pages"))
            if(!cancelSecondPage) {
                // This actual SQLite trigger fires ONLY after rows are visible inside the transaction.
                db.helper.writableDatabase.execSQL("CREATE TEMP TRIGGER synthetic_browse_abort BEFORE INSERT ON browse_pages WHEN (SELECT COUNT(*) FROM browse_records)>0 BEGIN SELECT RAISE(ABORT,'SYNTHETIC_PARTIAL_BROWSE_WRITE'); END")
                triggerInstalled=true
            }
            val before=stamp(data);assertNotNull(before)
            var ran=false
            val cancelled=CancellationException("SYNTHETIC_SECOND_INDEX_PAGE")
            val during=stamp(data) {if(!ran) {
                ran=true
                val failure=worker.submit<Throwable?> {
                    workerThread.set(Thread.currentThread().id)
                    var checked=0
                    try {
                        producer.indexBrowsePages(from,until,checkActive={
                            if(cancelSecondPage && ++checked==2) {
                                assertEquals(1,rows(db,"browse_pages"))
                                assertTrue("Real first-page rows precede cancellation",rows(db,"browse_records")>0)
                                assertEquals(1,rows(db,"browse_pending"))
                                throw cancelled
                            }
                        })
                        null
                    } catch(error:Throwable) {error}
                }.get(10,TimeUnit.SECONDS)
                if(cancelSecondPage)assertSame(cancelled,failure)
                else assertTrue("The actual partial-write trigger must be the failure",failure?.message?.contains("SYNTHETIC_PARTIAL_BROWSE_WRITE")==true)
                assertNotEquals(callerThread,workerThread.get())
                // The future has returned only after the real transaction finally rolled back.
                assertEquals(0,rows(db,"browse_records"))
                assertEquals(0,rows(db,"browse_pages"))
                assertEquals(pages,rows(db,"browse_pending"))
            }}
            assertTrue(ran);assertEquals(before,during)
            assertEquals(originals,data.current(from,until).records)
            assertEquals(corrections,data.corrections().history)
            if(triggerInstalled) {
                db.helper.writableDatabase.execSQL("DROP TRIGGER synthetic_browse_abort")
                triggerInstalled=false
            }
            val retried=worker.submit<Int> {producer.indexBrowsePages(from,until)}.get(10,TimeUnit.SECONDS)
            assertEquals(pages,retried)
            assertEquals(records.size,rows(db,"browse_records"))
            assertEquals(pages,rows(db,"browse_pages"))
            assertEquals(0,rows(db,"browse_pending"))
            assertEquals(before,stamp(data))
            assertEquals(originals,data.current(from,until).records)
            // Accounting an aborted producer must never hide the next canonical consent write.
            var changed=false
            val consent=EpisodeFixtures.choice().copy(automatic=true).json().toString()
            assertNull(stamp(data) {if(!changed) {
                changed=true
                worker.submit {producer.setting("auto_choice",consent)}
                    .get(10,TimeUnit.SECONDS)
            }})
            assertTrue(changed)
            assertEquals(consent,data.setting("auto_choice"))
        } finally {
            worker.shutdownNow()
            try {assertTrue("Synthetic producer thread terminated",worker.awaitTermination(5,TimeUnit.SECONDS))}
            finally {
                try {if(triggerInstalled)db.helper.writableDatabase.execSQL("DROP TRIGGER synthetic_browse_abort")}
                finally {db.helper.close()}
            }
        }
    }
}
