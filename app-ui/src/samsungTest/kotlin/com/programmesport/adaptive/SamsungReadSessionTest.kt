package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import java.nio.file.Files
import javax.crypto.KeyGenerator
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** SYNTHETIC responses with real Samsung SDK classes. No service/phone called. */
class SamsungReadSessionTest {
    private val plan=SamsungReadPlan("RECORD:HEART_RATE","2026-10-01","2026-10-03","Europe/Paris")
    private fun store(): ReviewedHealthPages {
        val k=KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        return ReviewedHealthPages(Files.createTempDirectory("SYNTHETIC-session-").toFile()){k}
    }
    private fun source()=SyntheticSamsungTransport().apply { records={SamsungPage(listOf(SamsungFixtures.point()),null)} }
    @Test fun previewDoesNotPersistAndConfirmationDoes() = runBlocking {
        val archive=store();val session=SamsungReadSession(plan,source(),archive)
        session.preview();assertFalse(archive.hasData())
        val r=session.confirm();assertEquals(1,r.records);assertTrue(archive.hasData());assertNull(session.pending)
    }
    @Test fun revokedAfterPreviewCannotBeConfirmed() = runBlocking {
        val archive=store();val source=source();val s=SamsungReadSession(plan,source,archive)
        s.preview();source.permission={emptySet()}
        assertThrows(IllegalStateException::class.java){runBlocking{s.confirm()}}
        assertFalse(archive.hasData());assertNull(s.pending)
    }
    @Test fun discardDoesNotMoveCursor() = runBlocking {
        val s=SamsungReadSession(plan,source(),store());val c=s.cursor;s.preview();s.discardPreview()
        assertNull(s.pending);assertEquals(c,s.cursor)
    }
    @Test fun reopenedRunUsesOriginalQueryAndNextCursor() = runBlocking {
        val a=store();val t=source().apply { records={SamsungPage(listOf(SamsungFixtures.point()),"TEST-NEXT")} }
        val s=SamsungReadSession(plan,t,a);s.preview();val receipt=s.confirm()
        val resumed=SamsungReadSession(SamsungReadPlan.decode(receipt.context),t,a,receipt.id,receipt)
        assertEquals("TEST-NEXT",resumed.cursor.token);assertEquals(s.cursor,resumed.cursor)
        assertThrows(IllegalArgumentException::class.java){SamsungReadSession(plan.copy(from="2026-09-30"),t,a,receipt.id,receipt)}
        Unit
    }
    @Test fun sdkErrorNeverLeaksAnExceptionPayload() {
        assertFalse(samsungError(IllegalStateException("TEST-health-private-72.1")).contains("72.1"))
    }
    @Test fun routeIsImpossibleOutsideExercise() {
        assertThrows(IllegalArgumentException::class.java){plan.copy(route=true)}
        assertEquals(2,plan.copy(kind="RECORD:EXERCISE",route=true).permissions().size)
    }
    @Test fun cancellationAndRefusalCannotPersist() = runBlocking {
        val a=store();val t=source().apply { permission={emptySet()} };val s=SamsungReadSession(plan,t,a)
        assertThrows(IllegalStateException::class.java){runBlocking{s.preview()}};assertFalse(a.hasData())
        t.permission={it};t.records={throw CancellationException("SYNTHETIC")}
        assertThrows(CancellationException::class.java){runBlocking{s.preview()}};assertFalse(a.hasData())
    }
    @Test fun invalidPlanCannotBecomeAnSdkRequest() {
        assertThrows(IllegalArgumentException::class.java){plan.copy(kind="RECORD:NOT_A_TYPE")}
        assertThrows(IllegalArgumentException::class.java){plan.copy(from="2026-01-01")}
        assertThrows(IllegalArgumentException::class.java){plan.copy(until=plan.from)}
    }
    @Test fun twentyEightCalendarDaysAcrossFallDstKeepTheEntireWindow() {
        val p=plan.copy(from="2026-10-01",until="2026-10-29")
        val reader=p.reader(source(),"test").first as SamsungSnapshotReader
        val w=reader.window as SamsungWindow.Instants
        assertEquals(java.time.Duration.ofHours(28*24L+1),java.time.Duration.between(w.from,w.until))
        assertEquals(java.time.Instant.parse("2026-10-28T23:00:00Z"),w.until)
    }
}
