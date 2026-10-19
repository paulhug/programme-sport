package com.programmesport.adaptive

import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.outing.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=RecordingTestApplication::class)
class ActivityRecordNavigationIntegrityTest {
    private val app:RecordingTestApplication get()=ApplicationProvider.getApplicationContext()
    private suspend fun oldTrace():String {
        app.outdoorRecording.start(OutdoorKind.WALK,"SYNTHETIC trace précédente",null,null,true,true)
        val id=app.outdoorRecording.state.value.metadata!!.id
        app.outdoorRecording.finish()
        return id
    }
    @Test fun consultingAnOldTraceCannotReplaceTheHeldPausedRecordingWithoutAService()=runBlocking {
        val r=app.outdoorRecording;val old=oldTrace()
        r.start(OutdoorKind.RUN,"SYNTHETIC sortie ouverte",null,null,true,true);r.pause()
        assertFalse(r.serviceAttached) // Condition qui rendait un inspect() de lecture destructeur.
        val before=r.state.value
        requireOutdoorTracePresent(r,old)
        assertEquals(before,r.state.value)
        r.resume(true,true)
        assertEquals(OutdoorRecordingPhase.RECORDING,r.state.value.phase)
        assertEquals(before.metadata!!.id,r.state.value.metadata!!.id)
        r.finish()
        assertEquals(2,r.store.ids().size)
        assertTrue(app.repo.current().none {it.kind=="activity"})
    }
    @Test fun anAbsentConsultedTraceFailsWithoutAlteringTheActiveRecording()=runBlocking {
        val r=app.outdoorRecording
        r.start(OutdoorKind.RUN,"SYNTHETIC sortie active",null,null,true,true)
        val before=r.state.value
        try {requireOutdoorTracePresent(r,"SYNTHETIC-absent");fail("Une absence ne doit pas être présentée comme une trace")}
        catch(_:IllegalStateException) { }
        assertEquals(before,r.state.value)
        assertEquals(1,r.store.ids().size)
        r.finish()
    }
    @Test fun theEditorReadsTheCurrentCanonicalActivityAndNeverRevivesADeletedHead()=runBlocking {
        val id=oldTrace();val r=app.outdoorRecording
        val saved=requireNotNull(app.repo.confirmOutdoor(r.publication(id)).activity)
        app.repo.saveActivity(saved.copy(distanceM=42.0,corrected=true))
        val current=requireNotNull(app.repo.activity(saved.id))
        assertEquals(42.0,current.distanceM!!,0.0)
        assertTrue(current.corrected)
        assertEquals(saved.id,current.id)
        app.repo.deleteWorkout(saved.id)
        assertNull(app.repo.activity(saved.id))
        assertTrue(r.hasTrace(id))
    }
}
