package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import com.samsung.android.sdk.health.data.error.*
import com.samsung.android.sdk.health.data.request.DataTypes
import com.samsung.android.sdk.health.data.request.DataType
import com.samsung.android.sdk.health.data.data.entries.*
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Synthetic service responses and real builders/SQLite. No Galaxy data or service claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class SamsungTaskFailureTest {
    @Test fun richExercisePageThatOutgrowsOneArchivePageIsStoredWithoutLosingSamples()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val at=SamsungFixtures.at
            val session=ExerciseSession.builder().setStartTime(at).setEndTime(at.plusSeconds(7200))
                .setDuration(Duration.ofHours(2)).setCalories(123f).setExerciseType(DataType.ExerciseType.PredefinedExerciseType.RUNNING)
                .setLog((0 until 7200).map { ExerciseLog.of(at.plusSeconds(it.toLong()),140f,170f,null,250f,3f) }).build()
            val points=(1..8).map { n->SamsungFixtures.point("SYNTHETIC-EXERCISE-$n") { addFieldData(DataType.ExerciseType.SESSIONS,listOf(session)) } }
            val cursor=ArchiveCursor("synthetic","synthetic",null)
            val oversized=ArchiveBatch(cursor,cursor.copy(page=1,complete=true),points.map { SamsungRecordMapping.map(SamsungRecordType.EXERCISE,it,at) })
            val bound=assertThrows(IllegalArgumentException::class.java) { ArchiveCodec.encode(oversized) }
            assertEquals("HEALTH_PAGE_TOO_LARGE",bound.message)
            val transport=SyntheticSamsungTransport()
            transport.records={ SamsungPage(listOf(points.first()),null) }
            val key=javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
            val archive=ReviewedHealthPages(java.nio.file.Files.createTempDirectory("SYNTHETIC-run44-reader-").toFile()) { key }
            val old=SamsungReadSession(SamsungReadPlan("RECORD:EXERCISE","2026-10-01","2026-10-02","UTC"),transport,archive)
            assertEquals(1,old.preview().upserts.size)
            transport.records={ SamsungPage(points,null) }
            val importer=SamsungDataImport(db.data,transport)
            val choice=EpisodeFixtures.choice().copy(until="2026-10-29",families=listOf("RECORD:EXERCISE"))
            val run=importer.collect(importer.begin(choice).id)
            assertEquals(8,run.records)
            assertTrue(run.tasks.single().cursor!!.complete)
            assertTrue(run.pages>1)
            assertEquals(8,db.data.review(run.id).newRecords)
            assertEquals(1,run.tasks.single().requests);assertEquals(1,run.tasks.single().responses)
            importer.confirm(run.id)
            val kept=db.data.current(at,at.plusSeconds(7201)).records
            assertEquals(8,kept.size)
            assertEquals(oversized.upserts.associate { it.key to it.fields },kept.associate { it.raw.key to it.raw.fields })
        } finally { db.helper.close() }
    }
    @Test fun firstFamilyFailureDoesNotPreventIndependentFamilyAndNeverBecomesComplete()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val transport=SyntheticSamsungTransport()
            val called=mutableListOf<String>()
            transport.records={ request ->
                called+=request.dataType.toString()
                if(request.dataType==DataTypes.EXERCISE)throw HealthDataException(ErrorCode.ERR_UNSUPPORTED_OPERATION,"SYNTHETIC PRIVATE PAYLOAD")
                SamsungPage(listOf(SamsungFixtures.point()),null)
            }
            val importer=SamsungDataImport(db.data,transport)
            val choice=EpisodeFixtures.choice().copy(families=listOf("RECORD:EXERCISE","RECORD:HEART_RATE"))
            val run=importer.collect(importer.begin(choice).id)
            assertEquals(2,called.size)
            assertEquals(1,run.records)
            assertFalse(run.tasks.first().cursor?.complete==true)
            assertTrue(run.tasks.last().cursor?.complete==true)
        } finally { db.helper.close() }
    }
}
