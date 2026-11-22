package com.programmesport.adaptive

import com.programmesport.EncryptedOutingPersistence
import com.programmesport.GeoPoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.nav.CourseCues
import com.programmesport.nav.LiveGuidance
import com.programmesport.outing.*
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import javax.crypto.KeyGenerator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Chaîne produit G55 : enregistrement réel → même position → guidage, annonces, roadbook → reprise → fin.
 * Tracé synthétique en L (600 m nord puis 600 m est), allure 1,2 m/s, précision 6 m. Aucune donnée de terrain.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorGuidanceChainTest {
    private val root=Files.createTempDirectory("guidance-chain").toFile()
    private val resumeDir=File(root,"guidance")
    private val key=KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()
    private var time=Instant.ofEpochMilli(1_800_000_000_000L)
    private val store=OutingStore(EncryptedOutingPersistence(File(root,"rec")){key})
    private val corner=GeoPoint(45.0054,6.0)
    private val end=GeoPoint(45.0054,6.00762)
    private val route=RunningRoute("synthetic-l","Parcours synthétique en L",GeoPoint(45.0,6.0),
        densify(listOf(GeoPoint(45.0,6.0),corner,end)),1200.0,null,null,mode=RunMode.EASY,computedAt=1)

    private class Heard : GuidanceOutput {
        val spoken=ArrayList<CourseCues.Cue>(); val haptics=ArrayList<CourseCues.Haptic>()
        override fun speak(cue: CourseCues.Cue) { spoken+=cue }
        override fun haptic(pattern: CourseCues.Haptic) { haptics+=pattern }
        var silenced=0; var paused=0
        override fun silence() { silenced++ }
        override fun pause() { paused++ }
    }

    private fun guidance(out:Heard)=OutdoorGuidanceRuntime(resumeDir,{time},{LocalDate.of(2027,6,21)}).also {it.output=out}
    private fun recording(g:OutdoorGuidanceRuntime)=OutdoorRecordingRuntime(store){time}.also {it.guidance=g}
    private fun walk(from:Int,to:Int):List<GeoPoint> = track().subList(from,to)
    private fun track():List<GeoPoint> = densify(listOf(GeoPoint(45.0,6.0),corner,end),6.0)
    private suspend fun feed(r:OutdoorRecordingRuntime,points:List<GeoPoint>) = points.forEach { p -> time=time.plusSeconds(5);r.accept(p.lat,p.lon,time,6.0,null) }
    private fun resumeText()=File(resumeDir,"resume.json").takeIf {it.isFile}?.readText()

    @Test fun theSameFixDrivesJournalGuidanceAnnouncementsAndRoadbookWithoutASecondRecord()=runBlocking {
        val out=Heard(); val g=guidance(out); val r=recording(g)
        r.refresh(); r.start(OutdoorKind.WALK,"Sortie guidée synthétique",route.distanceM,route.id,true,true)
        assertTrue(g.open(route,OutdoorKind.WALK))
        assertTrue(g.declare(Roadbook.Point("pause-angle",Roadbook.Role.PAUSE,"Pause à l’angle",corner.lat,corner.lon,pauseSeconds=300)))
        val fixes=walk(0,150); feed(r,fixes)
        val view=g.state.value
        assertEquals(LiveGuidance.State.ON_ROUTE,view.update!!.state)
        assertTrue("le cumul avance",view.update!!.alongM!!>700.0)
        // Une seule annonce par clé ; la manœuvre de l'angle est dite.
        assertEquals(out.spoken.map {it.key}.distinct(),out.spoken.map {it.key})
        assertTrue(out.spoken.any {it.kind==CourseCues.Kind.STARTED})
        assertTrue(out.spoken.any {it.maneuver!=null && it.kind in setOf(CourseCues.Kind.APPROACH,CourseCues.Kind.NOW)})
        // Roadbook : l'étape franchie dans un intervalle continu est atteinte.
        assertEquals(RoadbookFollow.State.REACHED,view.roadbook!!.stages.single {it.id=="pause-angle"}.state)
        // Pas de second enregistrement : le journal compte exactement les positions remises.
        assertEquals(fixes.size,r.state.value.samples+r.state.value.rejected)
        // resume.json : distances et états, aucune coordonnée.
        val text=requireNotNull(resumeText()); assertFalse(text.contains("\"lat\"")); assertFalse(text.contains("\"lon\""))
        assertFalse(text.contains(corner.lat.toString()))
    }

    @Test fun processDeathResumesWithoutRepeatingAnnouncementsAndFinishPurgesOnlyTheSnapshot()=runBlocking {
        val first=Heard(); val g1=guidance(first); val r1=recording(g1)
        r1.refresh(); r1.start(OutdoorKind.WALK,"Sortie guidée synthétique",route.distanceM,route.id,true,true)
        assertTrue(g1.open(route,OutdoorKind.WALK)); feed(r1,walk(0,80))
        val id=r1.state.value.metadata!!.id
        // Processus tué : nouveaux objets, mêmes fichiers.
        val second=Heard(); val g2=guidance(second); val r2=recording(g2)
        r2.refresh(); assertEquals(OutdoorRecordingPhase.INTERRUPTED,r2.state.value.phase)
        assertTrue(g2.open(route,OutdoorKind.WALK)); assertTrue(g2.state.value.resumed)
        time=time.plusSeconds(30); r2.resume(true,true); feed(r2,walk(80,track().size))
        val keys=first.spoken.map {it.key}+second.spoken.map {it.key}
        assertEquals("aucune annonce redite après la reprise",keys.distinct(),keys)
        assertTrue(second.spoken.none {it.kind==CourseCues.Kind.STARTED})
        r2.finish()
        assertFalse(g2.state.value.active)
        assertNull("instantané effacé à la fin",resumeText())
        assertTrue("l'activité reste",id in store.ids())
        assertEquals(OutdoorRecordingPhase.FINISHED,r2.state.value.phase)
    }

    @Test fun snapshotsExpireAfterSevenDaysWithoutTouchingActivities()=runBlocking {
        val g=guidance(Heard()); val r=recording(g)
        r.refresh(); r.start(OutdoorKind.WALK,"Sortie synthétique",null,route.id,true,true)
        assertTrue(g.open(route,OutdoorKind.WALK)); feed(r,walk(0,10)); r.interrupt("SYNTHETIC")
        assertNotNull(resumeText())
        time=time.plusSeconds(8L*86_400)
        guidance(Heard()).purgeExpired()
        assertNull(resumeText())
        assertEquals(1,store.ids().size)
    }

    @Test fun guidanceNeverOpensWithoutGeometryAndMutedAnnouncementsStaySilent()=runBlocking {
        val out=Heard(); val g=guidance(out)
        assertFalse(g.open(route.copy(points=route.points.take(1)),OutdoorKind.WALK))
        val r=recording(g); r.refresh(); r.start(OutdoorKind.WALK,"Sortie synthétique",null,route.id,true,true)
        assertTrue(g.open(route,OutdoorKind.WALK)); g.stopAnnouncements()
        feed(r,walk(0,150))
        assertTrue(out.spoken.isEmpty()); assertTrue(out.haptics.isEmpty())
        assertNotNull("le guidage visuel continue",g.state.value.update)
    }

    /**
     * Sémantique définie : la pause de l'enregistrement n'est pas l'arrêt des annonces. Elle interrompt une vibration en cours,
     * rien n'est dit ni vibré pendant la pause (aucune position), les annonces reprennent à la reprise sans répéter de clé ;
     * la fin de sortie coupe la voix et annule la vibration.
     */
    @Test fun pauseKeepsAnnouncementsResumeContinuesAndFinishCancels()=runBlocking {
        val out=Heard(); val g=guidance(out); val r=recording(g)
        r.refresh(); r.start(OutdoorKind.WALK,"Sortie guidée synthétique",route.distanceM,route.id,true,true)
        assertTrue(g.open(route,OutdoorKind.WALK))
        feed(r,walk(0,60))
        val before=out.spoken.size
        r.pause()
        assertEquals("vibration en cours interrompue",1,out.paused)
        assertTrue("annonces toujours lancées",g.state.value.announcing)
        feed(r,walk(60,70))
        assertEquals("rien pendant la pause",before,out.spoken.size)
        time=time.plusSeconds(60); r.resume(true,true)
        feed(r,walk(70,150))
        assertTrue("la manœuvre de l'angle est annoncée après la reprise",out.spoken.drop(before).any {it.maneuver!=null})
        assertEquals(out.spoken.map {it.key}.distinct(),out.spoken.map {it.key})
        r.finish()
        assertTrue("fin de sortie : voix coupée et vibration annulée",out.silenced>=1)
        assertFalse(g.state.value.active)
    }

    /** Constaté sur grok-ps34 : une annonce qui lève (TTS hors fil principal) ne doit ni arrêter l'enregistrement ni le guidage. */
    @Test fun aFailingVoiceNeverStopsTheRecordingNorTheGuidance()=runBlocking {
        val g=OutdoorGuidanceRuntime(resumeDir,{time},{LocalDate.of(2027,6,21)}).also {it.output=object:GuidanceOutput {
            override fun speak(cue: CourseCues.Cue) { throw IllegalStateException("voix indisponible") }
            override fun haptic(pattern: CourseCues.Haptic) { throw IllegalStateException("haptique indisponible") }
            override fun silence() {}
        }}
        val r=recording(g)
        r.refresh(); r.start(OutdoorKind.WALK,"Sortie guidée synthétique",route.distanceM,route.id,true,true)
        assertTrue(g.open(route,OutdoorKind.WALK))
        val fixes=walk(0,150); feed(r,fixes)
        assertEquals(OutdoorRecordingPhase.RECORDING,r.state.value.phase)
        assertEquals(fixes.size,r.state.value.samples+r.state.value.rejected)
        assertEquals(LiveGuidance.State.ON_ROUTE,g.state.value.update!!.state)
        assertNotNull("le texte de l'annonce reste affiché",g.state.value.lastCue)
        assertEquals("Annonce non rendue ; le texte reste affiché.",g.state.value.message)
    }

    @Test fun aJournalRejectedJumpCannotAdvanceRouteGuidanceOrTriggerAnArrival()=runBlocking {
        val out=Heard();val g=guidance(out);val r=recording(g)
        r.start(OutdoorKind.RUN,"Synthetic rejected source",route.distanceM,route.id,true,true)
        assertTrue(g.open(route,OutdoorKind.RUN))
        feed(r,walk(0,3))
        val before=g.state.value
        val said=out.spoken.size;val pulses=out.haptics.size
        time=time.plusSeconds(1)
        r.accept(end.lat,end.lon,time,4.0,null)
        assertEquals(SampleUse.JUMP,store.loadRecording(r.state.value.metadata!!.id)!!.samples.last().use)
        assertEquals(before.update,g.state.value.update)
        assertEquals(before.lastFixTimeMs,g.state.value.lastFixTimeMs)
        assertTrue(g.state.value.active)
        assertEquals(said,out.spoken.size);assertEquals(pulses,out.haptics.size)
        assertTrue(out.paused>0)
        assertEquals(OutdoorRecordingPhase.RECORDING,r.state.value.phase)
        r.finish()
    }

    companion object {
        fun densify(points:List<GeoPoint>,stepM:Double=20.0):List<GeoPoint> {
            val out=ArrayList<GeoPoint>()
            points.zipWithNext().forEach { (a,b) ->
                val dLat=(b.lat-a.lat)*111_320.0; val dLon=(b.lon-a.lon)*111_320.0*Math.cos(Math.toRadians(a.lat))
                val n=maxOf(1,(Math.hypot(dLat,dLon)/stepM).toInt())
                for(i in 0 until n) out+=GeoPoint(a.lat+(b.lat-a.lat)*i/n,a.lon+(b.lon-a.lon)*i/n)
            }
            out+=points.last(); return out
        }
    }
}
