package com.programmesport.adaptive

import androidx.sqlite.db.*
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import kotlinx.serialization.json.*
import java.time.Instant
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Real SQLite cursor order, bounded production page session; never a SQLCipher claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthPageOrderConvergenceTest {
    private val start=Instant.parse("2026-01-01T10:00:00Z")
    private fun raw(id:String)=RawHealthRecord(RecordKey("health_connect","HeartRateRecord",id),
        MeasureTime(start.toString(),start.plusSeconds(60).toString()),
        Provenance("synthetic.cache-order",sdkVersion="SYNTHETIC"),"2026-01-02T00:00:00Z",
        buildJsonObject {putJsonArray("samples") {add(buildJsonObject {
            put("time",start.plusNanos(123456789).toString())
            putJsonObject("beatsPerMinute") {put("value",70);put("unit","bpm")}
        })}})
    private fun withPrefix(label:String,prefix:String):RawHealthRecord =
        (0..4095).asSequence().map {raw("SYNTHETIC-$label-$it")}
            .firstOrNull {ArchiveCodec.revisionId(it).startsWith(prefix)}
            ?: error("SYNTHETIC deterministic hash fixture unavailable")
    @Test fun aSharedTrailingPageIsDecodedOnceAndPublicRecordOrderRemainsExact() {
        val h=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
            .builder(ApplicationProvider.getApplicationContext()).name(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
            .callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
                override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
                override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
                override fun onUpgrade(db:SupportSQLiteDatabase,a:Int,b:Int)=HealthDataStore.upgradeSchema(db,a,b)
            }).build())
        try {
            val data=HealthDataStore(h.writableDatabase)
            // The trailing page has the smallest revision ID. An unordered IN
            // metadata query therefore visits it before the two earlier pages.
            // A two-page LRU must still retain the page last requested by the caller.
            val a=withPrefix("a","f");val b=withPrefix("b","f");val c=withPrefix("c","0");val d=raw("SYNTHETIC-d")
            val expected=listOf(a,b,c,d)
            val spec=buildJsonObject {put("legacyArchive","SYNTHETIC")}
            var run=data.begin(spec,listOf(HealthImportTask("synthetic",spec)))
            var cursor=ArchiveCursor("synthetic",run.id,null)
            listOf(listOf(a),listOf(b),listOf(c,d)).forEachIndexed {i,records->
                val end=i==2
                val next=cursor.copy(page=cursor.page+1,token=if(end)null else "SYNTHETIC-page-${i+1}",complete=end)
                run=data.append(run.id,"synthetic",ArchiveBatch(cursor,next,records,requestContext=spec))
                cursor=next
            }
            data.confirm(run.id,true)
            val profile=HealthReadProfile();val session=data.fineReadSession(profile)
            try {
                val first=data.overlappingRecords(start.minusSeconds(1),start.plusSeconds(61),setOf("HeartRateRecord"),"",-1,3,session)
                assertFalse(first.end);assertEquals(expected.take(3),first.records.map {it.raw})
                val second=data.overlappingRecords(start.minusSeconds(1),start.plusSeconds(61),setOf("HeartRateRecord"),first.cursorPage,first.cursorItem,3,session)
                assertTrue(second.end);assertEquals(listOf(d),second.records.map {it.raw})
                assertEquals("Three original pages must not become four decodes",3L,profile.snapshot().getValue("PAGE_MISS").count)
                assertEquals(1L,profile.snapshot().getValue("PAGE_HIT").count)
                assertEquals(3L,profile.snapshot().getValue("PAGE_DECODE").count)
            } finally {session.close()}
            expected.forEach {assertEquals(it,data.history(it.key).single().raw)}
            h.writableDatabase.query("PRAGMA integrity_check").use {assertTrue(it.moveToFirst());assertEquals("ok",it.getString(0))}
        } finally {h.close()}
    }
}
