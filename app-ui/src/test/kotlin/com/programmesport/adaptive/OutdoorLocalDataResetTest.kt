package com.programmesport.adaptive

import com.programmesport.GeoPoint
import com.programmesport.OutdoorLocationState
import com.programmesport.OutdoorLocationStatus
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.experience.outdoor.AltitudeGrid
import com.programmesport.experience.outdoor.AltitudeSample
import com.programmesport.experience.outdoor.OfflineAltitudeStore
import com.programmesport.experience.outdoor.OutdoorUniverseStore
import com.programmesport.outing.OutdoorGuidanceUse
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.OutingPersistence
import com.programmesport.outing.OutingStore
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Actual disk-backed guidance snapshot; the other persistence ports are explicit in-memory fixtures.
 * No device GPS, Keystore, encrypted file durability or system authentication is claimed here.
 */
class OutdoorLocalDataResetTest {
    private class Documents : OutingPersistence {
        val values=linkedMapOf<String,List<String>>()
        var refuseDelete=false
        var refuseRead=false
        override fun append(id:String,line:String) {values[id]=values[id].orEmpty()+line}
        override fun lines(id:String):List<String> {
            if(refuseRead) throw IOException("SYNTHETIC-private-unreadable-recording")
            return values[id].orEmpty()
        }
        override fun importAbsent(id:String,lines:List<String>) {check(id !in values);values[id]=lines.toList()}
        override fun ids()=values.keys.toList()
        override fun delete(id:String):Boolean {
            if(refuseDelete) throw IOException("SYNTHETIC-private-path-and-content")
            return values.remove(id)!=null
        }
    }

    private class Rig(val root:File) {
        val recordingDisk=Documents();val roadbookDisk=Documents();val universeDisk=Documents();val altitudeDisk=Documents()
        val time=Instant.parse("2026-11-03T12:00:00Z")
        val route=RunningRoute("SYNTHETIC-reset-route","SYNTHETIC retained name",GeoPoint(45.0,6.0),
            listOf(GeoPoint(45.0,6.0),GeoPoint(45.001,6.0)),111.0,null,null,mode=RunMode.EASY,computedAt=1)
        val resume=File(root,"resume")
        val roadbooks=OutdoorRoadbookStore(roadbookDisk)
        val guidance=OutdoorGuidanceRuntime(resume,{time},roadbooks=roadbooks)
        val recording=OutdoorRecordingRuntime(OutingStore(recordingDisk)){time}.also {it.guidance=guidance}
        val universe=OutdoorUniverseStore(universeDisk)
        val altitude=OfflineAltitudeStore(altitudeDisk)
        val grid=AltitudeGrid(route.id,"SYNTHETIC-stamp",time.toEpochMilli(),sourceFr="SYNTHETIC source",
            alongStepM=80.0,samples=listOf(AltitudeSample(45.0,6.0,123.0)))

        fun seedDocuments() {
            roadbooks.save(route.id,OutdoorGuidanceUse.roadbook(route,OutdoorKind.WALK))
            universe.savePhoto("SYNTHETICphoto01",byteArrayOf(1,2,3))
            universe.savePhoto("SYNTHETICphoto01",byteArrayOf(4,5,6))
            // A committed pending publication and an undo copy must not revive anything after reset.
            universeDisk.importAbsent("xu-s-p-SYNTHETICphoto02",universeDisk.lines("xu-p-SYNTHETICphoto01"))
            altitude.save(grid)
        }
        suspend fun finishedRecording() {
            recording.start(OutdoorKind.WALK,"SYNTHETIC recorded outing",null,route.id,true,true)
            recording.accept(45.0,6.0,time,4.0,null)
            recording.finish()
        }
        suspend fun purge(stop:suspend ()->Unit={})=OutdoorLocalDataReset.purge(recording,guidance,universe,altitude,stop)
        fun saved()=listOf(recordingDisk,roadbookDisk,universeDisk,altitudeDisk).map {it.values.toMap()}
    }

    private fun withRig(block:suspend (Rig)->Unit)=runBlocking {
        val root=Files.createTempDirectory("SYNTHETIC-outdoor-reset-").toFile()
        try {block(Rig(root))} finally {check(root.deleteRecursively())}
    }

    @Test fun aPersistedUnopenedGuidanceSnapshotAndAllOwnedDocumentsAreErasedWithoutRevival()=withRig {r->
        r.seedDocuments();r.finishedRecording()
        r.recording.position(null,true,OutdoorLocationStatus.STALE)
        r.recording.showNotice(com.programmesport.outing.OutingNotification.card(r.recording.notificationFacts(null)))
        assertEquals(1,r.recording.history.value.size)
        assertNotNull(r.recording.notice.value)
        val former=OutdoorGuidanceRuntime(r.resume,{r.time},roadbooks=r.roadbooks)
        assertTrue(former.open(r.route,OutdoorKind.WALK,announce=false))
        val snapshot=File(r.resume,"resume.json")
        assertTrue(snapshot.isFile)
        assertFalse("The current runtime has never opened this persisted snapshot",r.guidance.state.value.active)
        var joined=false
        r.purge {joined=true}
        assertTrue(joined)
        assertFalse(snapshot.exists())
        assertTrue(r.saved().all {it.isEmpty()})
        assertNull(r.universe.photo("SYNTHETICphoto01"))
        assertNull(r.altitude.read(r.route.id))
        assertEquals(OutdoorRecordedView(),r.recording.state.value)
        assertEquals(OutdoorLocationState(),r.recording.position.value)
        assertTrue(r.recording.history.value.isEmpty())
        assertNull(r.recording.restoredTrace.value);assertNull(r.recording.notice.value)
        assertEquals(OutdoorGuidanceView(),r.guidance.state.value);assertNull(r.guidance.roadbook)
        // The callbacks queued by the old service no longer possess metadata/session/follow.
        r.recording.accept(45.001,6.0,r.time.plusSeconds(10),4.0,null)
        r.recording.interrupt("SYNTHETIC late onDestroy")
        r.guidance.onFix(45.001,6.0,r.time.plusSeconds(10).toEpochMilli(),4.0)
        r.recording.refresh()
        assertTrue(r.saved().all {it.isEmpty()});assertFalse(snapshot.exists())
        assertEquals(OutdoorRecordedView(),r.recording.state.value)
        // Reset does not permanently disable a subsequent explicit recording or guidance.
        r.recording.start(OutdoorKind.WALK,"SYNTHETIC new choice",null,null,true,true)
        assertEquals(OutdoorRecordingPhase.RECORDING,r.recording.state.value.phase)
        // A subsequent explicit write recreates even a removed, empty parent directory.
        assertTrue(r.resume.delete())
        assertTrue(r.guidance.open(r.route,OutdoorKind.WALK,announce=false))
        assertTrue(snapshot.isFile)
        assertFalse(r.guidance.state.value.resumed)
    }

    @Test fun recordingPausedAndInterruptedEachRefuseBeforeJoiningOrErasingAnything()=runBlocking {
        for(phase in listOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) {
            withRig {r->
                r.seedDocuments()
                val snapshot=File(r.resume,"resume.json")
                assertTrue(r.guidance.open(r.route,OutdoorKind.WALK,announce=false))
                r.recording.start(OutdoorKind.WALK,"SYNTHETIC active",null,null,true,true)
                assertFalse("A new recording retires the previous guidance checkpoint",snapshot.exists())
                // Seed guidance belonging to this recording, not the retired predecessor.
                assertTrue(r.guidance.open(r.route,OutdoorKind.WALK,announce=false))
                assertTrue(snapshot.isFile)
                when(phase) {
                    OutdoorRecordingPhase.PAUSED->r.recording.pause()
                    OutdoorRecordingPhase.INTERRUPTED->r.recording.interrupt("SYNTHETIC interrupted")
                    else->Unit
                }
                val snapshotBefore=snapshot.readBytes()
                val before=r.saved();val view=r.recording.state.value;var joined=false
                val failure=runCatching {r.purge {joined=true}}.exceptionOrNull()
                assertTrue(failure is OutdoorLocalResetRefused)
                assertEquals(OutdoorLocalResetProblem.RECORDING_NOT_STOPPED,(failure as OutdoorLocalResetRefused).problem)
                assertFalse(joined);assertEquals(before,r.saved());assertEquals(view,r.recording.state.value)
                assertArrayEquals(snapshotBefore,snapshot.readBytes())
            }
        }
    }

    @Test fun aServiceStillAttachedRefusesEvenAfterTheRuntimeHasFinished()=withRig {r->
        r.seedDocuments();r.finishedRecording()
        val ticket=requireNotNull(r.recording.commandTicket())
        assertTrue(r.recording.attachService("SYNTHETIC-service",ticket))
        val before=r.saved();var joined=false
        val failure=runCatching {r.purge {joined=true}}.exceptionOrNull() as OutdoorLocalResetRefused
        assertEquals(OutdoorLocalResetProblem.RECORDING_NOT_STOPPED,failure.problem)
        assertFalse(joined);assertEquals(before,r.saved())
        assertTrue(r.recording.releaseService("SYNTHETIC-service",ticket,true,"SYNTHETIC clean stop"))
        r.purge {joined=true}
        assertTrue(joined);assertTrue(r.saved().all {it.isEmpty()})
    }

    @Test fun theLastJoinedAltitudeWritePrecedesErasureAndAnActiveGuidanceLosesItsRetainedGeometry()=withRig {r->
        r.seedDocuments();r.finishedRecording()
        assertTrue(r.guidance.open(r.route,OutdoorKind.WALK,announce=false))
        assertNotNull(r.guidance.roadbook)
        var silenced=0
        r.guidance.output=object:GuidanceOutput {
            override fun speak(cue:com.programmesport.nav.CourseCues.Cue)=Unit
            override fun haptic(pattern:com.programmesport.nav.CourseCues.Haptic)=Unit
            override fun silence() {silenced++}
        }
        r.purge {
            assertNotNull(r.altitude.read(r.route.id))
            r.altitude.save(r.grid.copy(fetchedAt=r.grid.fetchedAt+1))
        }
        assertEquals(1,silenced)
        assertNull(r.guidance.roadbook);assertEquals(OutdoorGuidanceView(),r.guidance.state.value)
        assertNull(r.altitude.read(r.route.id));assertTrue(r.saved().all {it.isEmpty()})
    }

    @Test fun aStorageRefusalCannotBeReportedAsACompleteResetOrExposeItsPrivateDiagnostic()=withRig {r->
        r.seedDocuments();r.finishedRecording()
        val recordingBefore=r.recordingDisk.values.toMap();val altitudeBefore=r.altitudeDisk.values.toMap()
        r.universeDisk.refuseDelete=true
        val failure=runCatching {r.purge()}.exceptionOrNull() as OutdoorLocalResetRefused
        assertEquals(OutdoorLocalResetProblem.PURGE_INCOMPLETE,failure.problem)
        assertEquals("PURGE_INCOMPLETE",failure.message)
        assertFalse(failure.message!!.contains("SYNTHETIC-private"))
        assertEquals(recordingBefore,r.recordingDisk.values);assertEquals(altitudeBefore,r.altitudeDisk.values)
        assertTrue(r.universeDisk.values.isNotEmpty())
    }

    @Test fun cancellationWhileJoiningRemainsCancellationWithItsOriginalCauseAndErasesNoOwnedStore()=withRig {r->
        r.seedDocuments();r.finishedRecording()
        val before=r.saved();val cancelled=CancellationException("SYNTHETIC cancellation")
        val caught=runCatching {r.purge {throw cancelled}}.exceptionOrNull()
        // Coroutine stack-trace recovery can copy an exception across withContext; it must remain cancellation,
        // with the exact originating object in its cause chain, rather than become a public storage refusal.
        assertTrue(caught is CancellationException)
        assertEquals(cancelled.message,caught!!.message)
        assertTrue(generateSequence(caught) {it.cause}.any {it===cancelled})
        assertEquals(before,r.saved())
    }

    @Test fun aCommandQueuedBeforeResetAndAnOldServiceDestructionCannotReattachOrAlterTheNewRecording()=withRig {r->
        r.seedDocuments();r.finishedRecording()
        val oldTicket=requireNotNull(r.recording.commandTicket())
        r.purge {
            assertNull("No new command may be admitted while quiescence/purge is suspended",r.recording.commandTicket())
        }
        assertFalse(r.recording.attachService("SYNTHETIC-old-service",oldTicket))
        assertFalse(r.recording.serviceAttached)
        val failure=runCatching {
            r.recording.startWithTicket(oldTicket,OutdoorKind.WALK,"SYNTHETIC stale queued START",null,null,true,true)
        }.exceptionOrNull()
        assertTrue(failure is IllegalStateException)
        assertTrue(r.recording.store.ids().isEmpty())
        val fresh=requireNotNull(r.recording.commandTicket())
        assertNotEquals(oldTicket,fresh)
        assertTrue(r.recording.attachService("SYNTHETIC-new-service",fresh))
        r.recording.startWithTicket(fresh,OutdoorKind.WALK,"SYNTHETIC new choice",null,null,true,true)
        val before=r.recording.state.value;val data=r.recordingDisk.values.toMap()
        assertFalse(r.recording.releaseService("SYNTHETIC-old-service",oldTicket,false,"SYNTHETIC late destruction"))
        r.recording.interruptFromService("SYNTHETIC-old-service",oldTicket,"SYNTHETIC late callback")
        assertTrue(r.recording.serviceAttached);assertEquals(before,r.recording.state.value)
        assertEquals(data,r.recordingDisk.values)
        // Owner identity also protects against a previous service from the same admission epoch.
        assertFalse(r.recording.releaseService("SYNTHETIC-other-service",fresh,false,"SYNTHETIC wrong owner"))
        assertEquals(before,r.recording.state.value);assertEquals(data,r.recordingDisk.values)
    }

    @Test fun aNewRuntimeCannotEraseAPersistedUnfinishedRecordingBeforeThePersonFinishesIt()=runBlocking {
        for(phase in listOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) {
            withRig {r->
                r.seedDocuments();r.recording.start(OutdoorKind.WALK,"SYNTHETIC persisted unfinished",null,null,true,true)
                when(phase) {
                    OutdoorRecordingPhase.PAUSED->r.recording.pause()
                    OutdoorRecordingPhase.INTERRUPTED->r.recording.interrupt("SYNTHETIC interrupted")
                    else->Unit
                }
                val cold=OutdoorRecordingRuntime(r.recording.store){r.time}
                assertEquals(OutdoorRecordingPhase.EMPTY,cold.state.value.phase)
                val before=r.saved();var joined=false
                val refusal=runCatching {OutdoorLocalDataReset.purge(cold,r.guidance,r.universe,r.altitude) {joined=true}}
                    .exceptionOrNull() as OutdoorLocalResetRefused
                assertEquals(OutdoorLocalResetProblem.RECORDING_NOT_STOPPED,refusal.problem)
                assertFalse(joined);assertEquals(before,r.saved())
            }
        }
    }

    @Test fun anUnreadableRecordingRefusesBeforeJoiningOrErasingAnyOtherOwnedStore()=withRig {r->
        r.seedDocuments();r.finishedRecording()
        val before=r.saved();var joined=false
        r.recordingDisk.refuseRead=true
        val refusal=runCatching {r.purge {joined=true}}.exceptionOrNull() as OutdoorLocalResetRefused
        assertEquals(OutdoorLocalResetProblem.PURGE_INCOMPLETE,refusal.problem)
        assertFalse(joined);assertEquals(before,r.saved())
        assertEquals("PURGE_INCOMPLETE",refusal.message)
        assertFalse(refusal.message!!.contains("SYNTHETIC-private"))
    }
}
