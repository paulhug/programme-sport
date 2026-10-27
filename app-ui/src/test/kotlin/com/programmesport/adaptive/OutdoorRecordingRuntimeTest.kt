package com.programmesport.adaptive

import com.programmesport.EncryptedOutingPersistence
import com.programmesport.outing.*
import java.nio.file.Files
import java.time.Instant
import javax.crypto.KeyGenerator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorRecordingRuntimeTest {
    private val root=Files.createTempDirectory("outdoor-runtime").toFile()
    private val key=KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()
    private var time=Instant.ofEpochMilli(1_800_000_000_000L)
    private fun runtime()=OutdoorRecordingRuntime(OutingStore(EncryptedOutingPersistence(root){key})){time}
    private fun next(seconds:Long) {time=time.plusSeconds(seconds)}
    private suspend fun start(r:OutdoorRecordingRuntime) {r.refresh();r.start(OutdoorKind.WALK,"Sortie synthétique",15000.0,"prepared",true,true)}
    @Test fun departureZoneSurvivesTravelProcessDeathAndInterruptedFinishWithoutNewIdentity()=runBlocking {
        val original=java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Europe/Paris"))
            time=Instant.parse("2026-10-19T21:30:00Z")
            val first=runtime();start(first)
            val meta=first.state.value.metadata!!
            assertEquals("Europe/Paris",meta.departureZone)
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Tokyo"))
            val recovered=runtime();recovered.refresh()
            assertEquals(meta,recovered.state.value.metadata)
            assertEquals(OutdoorRecordingPhase.INTERRUPTED,recovered.state.value.phase)
            next(60);recovered.finish()
            val reopened=runtime();reopened.refresh()
            assertEquals(listOf(meta.id),reopened.store.ids());assertEquals(meta,reopened.state.value.metadata)
            val publication=reopened.publication(meta.id)
            assertEquals("Europe/Paris",publication.raw.activity.zone)
            assertEquals(java.time.LocalDate.of(2026,10,19),com.programmesport.ActivityCivilTime.day(publication.raw.activity))
            assertFalse(publication.qualified);assertTrue(reopened.state.value.incomplete)
        } finally {java.util.TimeZone.setDefault(original)}
    }
    @Test fun consentAndPermissionAreBothRequiredAndRefusalCreatesNoJournal()= runBlocking {
        val r=runtime()
        assertTrue(runCatching {r.start(OutdoorKind.WALK,"Refus",null,null,false,true)}.isFailure)
        assertTrue(runCatching {r.start(OutdoorKind.WALK,"Refus",null,null,true,false)}.isFailure)
        assertTrue(r.store.ids().isEmpty())
    }
    @Test fun persistedJournalSurvivesNewRuntimeAndResumesWithoutJoiningTheUnobservedPeriod()=runBlocking {
        val first=runtime();start(first)
        first.accept(45.0,6.0,time,4.0,null);next(10);first.accept(45.0001,6.0,time,4.0,null)
        val before=first.state.value.report!!.distanceM
        val id=first.state.value.metadata!!.id
        val restored=runtime();restored.refresh();assertEquals(OutdoorRecordingPhase.INTERRUPTED,restored.state.value.phase)
        assertTrue(restored.state.value.incomplete);assertEquals(before,restored.state.value.report!!.distanceM,.001)
        val archived=OutingMetadata("SYNTHETIC-older",OutdoorKind.WALK,"Ancienne sortie",time.minusSeconds(7200).toEpochMilli(),null,null)
        restored.store.create(archived)
        val older=OutdoorUse.Session(archived.id,archived.kind,null,restored.store)
        older.start(time.minusSeconds(7200));older.stop(time.minusSeconds(7100))
        assertTrue(runCatching {restored.inspect(archived.id)}.isFailure)
        assertEquals(id,restored.state.value.metadata!!.id)
        next(3600);restored.resume(true,true)
        next(1);restored.accept(46.0,6.0,time,4.0,null);next(10);restored.accept(46.0001,6.0,time,4.0,null)
        restored.finish();val last=runtime();last.refresh()
        assertEquals(OutdoorRecordingPhase.FINISHED,last.state.value.phase);assertEquals(20_000L,last.state.value.report!!.movingMs)
        assertTrue(last.state.value.report!!.distanceM in 20.0..25.0);assertEquals(15000.0,last.state.value.metadata!!.plannedM!!,.001)
        assertEquals(2,Regex("<trkseg>").findAll(last.export(id)).count())
        assertTrue(root.listFiles()!!.all { !it.readBytes().toString(Charsets.ISO_8859_1).contains("45.0001") })
    }
    @Test fun permissionWithdrawalInterruptsAndRefusesResumeUntilReauthorized()=runBlocking {
        val r=runtime();start(r);r.accept(45.0,6.0,time,4.0,null)
        r.interrupt("Autorisation retirée")
        assertEquals(OutdoorRecordingPhase.INTERRUPTED,r.state.value.phase)
        assertTrue(runCatching {r.resume(true,false)}.isFailure)
        next(10);r.resume(true,true);r.pause();next(30);r.finish()
        assertEquals(OutdoorRecordingPhase.FINISHED,r.state.value.phase)
        assertEquals(0L,r.state.value.report!!.movingMs)
    }
    @Test fun aSignalGapOrUnobservedActiveTailRemainsIncompleteAfterFinishing()=runBlocking {
        val r=runtime();start(r);r.accept(45.0,6.0,time,4.0,null)
        next(10);r.accept(45.0001,6.0,time,4.0,null);val before=r.state.value.report!!.distanceM
        next(60);r.finish()
        assertTrue(r.state.value.incomplete);assertEquals(before,r.state.value.report!!.distanceM,.001)
        assertTrue(runtime().also {it.refresh()}.state.value.incomplete)
    }
    @Test fun aLongVoluntaryPauseIsNotMistakenForAnUnobservedActivePeriod()=runBlocking {
        val r=runtime();start(r);r.accept(45.0,6.0,time,4.0,null)
        next(10);r.accept(45.0001,6.0,time,4.0,null);r.pause();next(3600);r.finish()
        assertFalse(r.state.value.incomplete);assertEquals(10_000L,r.state.value.report!!.movingMs)
    }
    @Test fun authenticatedCorruptionIsNotSilentlyReplacedByAnEmptyActivity()=runBlocking {
        val r=runtime();start(r);val f=root.listFiles()!!.single();val bytes=f.readBytes();bytes[bytes.lastIndex]=(bytes.last().toInt() xor 1).toByte();f.writeBytes(bytes)
        assertTrue(runCatching {runtime().refresh()}.isFailure)
        assertEquals(bytes.toList(),f.readBytes().toList())
    }
    @Test fun incompletePowerLossTailRecoversTheCommittedPrefixAndNextWriteRemainsReadable()=runBlocking {
        val r=runtime();start(r);r.accept(45.0,6.0,time,4.0,null)
        val id=r.state.value.metadata!!.id;val f=root.listFiles()!!.single();f.appendBytes(byteArrayOf(0,0,0,50,1,2))
        val restored=runtime();restored.refresh();assertEquals(1,restored.state.value.samples)
        next(10);restored.resume(true,true);restored.finish()
        assertEquals(OutdoorRecordingPhase.FINISHED,runtime().also {it.refresh()}.state.value.phase)
        restored.delete(id);assertTrue(root.listFiles()!!.isEmpty())
    }
    @Test fun atlasLookupRequiresCanonicalRouteIdentityAndDoesNotSelectOrWrite()=runBlocking {
        val r=runtime();start(r)
        val id=r.state.value.metadata!!.id
        r.accept(45.0,6.0,time,4.0,null)
        val before=r.state.value;val ids=r.store.ids();val samples=r.store.readJournal(id)
        assertNull(r.atlasTraces("other-route",id).first)
        assertNull(r.atlasTraces("prepared","missing-trace").first)
        val found=r.atlasTraces("prepared",id)
        assertEquals(id,found.first!!.metadata.id)
        assertNull(found.second)
        assertEquals(before,r.state.value);assertEquals(ids,r.store.ids());assertEquals(samples,r.store.readJournal(id))
    }
    @Test fun twoRealRecordedPassagesReachTheRibbonAndGhostWithTheirCanonicalIdentities()=runBlocking {
        val r=runtime()
        suspend fun passage():String {
            start(r)
            val id=r.state.value.metadata!!.id
            for(i in 0..10) {r.accept(45.0+i*.0001,6.0,time,4.0,null);next(10)}
            r.finish();next(60)
            return id
        }
        val reference=passage();val primary=passage()
        val state=r.state.value;val ids=r.store.ids()
        val traces=r.atlasTraces("prepared",primary)
        assertEquals(primary,traces.first!!.metadata.id);assertEquals(reference,traces.second!!.metadata.id)
        val points=listOf(com.programmesport.GeoPoint(45.0,6.0),com.programmesport.GeoPoint(45.001,6.0))
        val route=com.programmesport.RunningRoute("prepared","Tracé de test",points.first(),points,111.0,null,null,
            mode=com.programmesport.RunMode.EASY,computedAt=time.toEpochMilli(),travel=com.programmesport.TravelMode.WALK)
        val reading=AtlasJourneyBinding.read(route,traces.first,traces.second,time.toEpochMilli())
        assertEquals(com.programmesport.experience.outdoor.FollowVerdict.SAME_DIRECTION,reading.verdict)
        assertTrue(reading.followedM>90.0)
        assertTrue(reading.notesFr.any {primary in it})
        assertNotNull(reading.ghost);assertTrue(reference in reading.ghost!!.referenceFr)
        assertEquals(state,r.state.value);assertEquals(ids,r.store.ids())
    }
}
