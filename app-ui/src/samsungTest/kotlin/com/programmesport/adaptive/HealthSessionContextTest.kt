package com.programmesport.adaptive

import android.content.Context
import android.content.pm.PackageManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.healtharchive.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthSessionContextTest {
    @Test fun thirtyOneSportSdkReadPermissionsAreDeclaredAndNoWritePermissionIsRequested() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val declared=context.packageManager.getPackageInfo(context.packageName,PackageManager.GET_PERMISSIONS).requestedPermissions!!.toSet()
        val expected=AndroidHealthConnectArchiveTransport.types.keys.map(AndroidHealthConnectArchiveTransport::permission).toSet()
        assertEquals(31,AndroidHealthConnectArchiveTransport.types.size)
        assertTrue("Missing: ${expected-declared}",declared.containsAll(expected))
        assertFalse(declared.any { it.startsWith("android.permission.health.WRITE_") })
        assertFalse("android.permission.health.READ_EXERCISE_ROUTES" in declared)
    }
    @Test fun realSessionJournalRetainsAnnotationsActionsAndTemporalContextAfterCompletion()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db);val plan=ContentPack.load().templates.first();val started=1790856000000L
            val session=SessionReducer.start("SYNTHETIC-context",plan,started)
            repo.start(session,Decision("SYNTHETIC-decision",started,plan.id,emptyList()))
            val note=SessionInterruption("SYNTHETIC-note",started+1000,SessionInterruptionKind.WATER)
            repo.annotateInterruption(session.id,note);repo.annotateInterruption(session.id,note)
            val entry=repo.healthSessionEntries(started+500,started+3600000).single()
            val saved=Codec.json.decodeFromString<Session>(entry.payload)
            assertEquals(listOf(note),saved.interruptions);assertEquals(plan,saved.initialPlan)
            val finished=SessionReducer.apply(saved,Action("SYNTHETIC-stop",session.id,ActionKind.ABORT,started+1800000,1800000,"SYNTHETIC"))
            repo.put("session",finished.id,Codec.json.encodeToString(Session.serializer(),finished),finished.started)
            val reopened=repo.healthSessionEntries(started+1000,started+2000).single()
            val context=SessionHealthContext.of(Codec.json.decodeFromString(reopened.payload),reopened.id)
            val timeline=ActivityTimeline.build(context,emptyList(),java.time.Instant.ofEpochMilli(started+3600000))
            assertTrue(timeline.items.any { it.label.contains("gourde") && it.nature==TimelineNature.CONFIRMED })
            assertTrue(timeline.items.any { it.label=="Séance arrêtée" })
            assertTrue(repo.healthSessionEntries(started+1800001,started+3600000).isEmpty())
            assertTrue(repo.healthSessionEntries(started-3600000,started).isEmpty())
        } finally { db.close() }
    }
}
