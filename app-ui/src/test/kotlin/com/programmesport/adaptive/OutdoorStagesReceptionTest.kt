package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.outdoor.*
import com.programmesport.outing.*
import java.nio.file.Files
import java.time.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class OutdoorStagesReceptionTest {
    private val dir=Files.createTempDirectory("SYNTHETIC-stages").toFile()
    private val now=Instant.parse("2026-10-19T10:00:00Z")
    private val runtime=OutdoorGuidanceRuntime(dir,{now},{now.atZone(ZoneOffset.UTC).toLocalDate()})
    private val points=(0..20).map { GeoPoint(45.0+it*.0005,6.0,1000.0+it) }
    private val route=RunningRoute("SYNTHETIC-stages","SYNTHETIC étapes",points.first(),points,1110.0,null,null,mode=RunMode.TRAIL,computedAt=1,travel=TravelMode.WALK)
    @After fun close() {runtime.close();dir.deleteRecursively()}
    @Test fun preparationDoesNotStartTheGuidanceOrCreateAResumeSnapshot() {
        val (book,sheet)=runtime.previewStages(route,OutdoorKind.WALK)
        assertFalse(runtime.state.value.active)
        assertNull(runtime.roadbook)
        assertTrue(dir.listFiles().orEmpty().isEmpty())
        val scene=OutdoorStages.scene(outdoorStagesInput(sheet,book,ZoneOffset.UTC))
        assertEquals(2,scene.rows.size)
        assertTrue(scene.rows.none { it.timeEstimated })
        assertTrue(scene.rows.filter { it.id!=Roadbook.TRACE_START }.all { it.timeFr==OutdoorStages.NOT_ESTIMATED_FR })
    }
    @Test fun unknownLegDurationNeverProducesAnArrivalTime() {
        val b=Roadbook.open(route,OutdoorKind.WALK).depart(now.toEpochMilli()).declare(
            Roadbook.Point("SYNTHETIC-stage",Roadbook.Role.SUPPLY,"Ravitaillement",points[10].lat,points[10].lon))
        val sheet=OutdoorGuidanceUse.roadbookSheet(route,b,LocalDate.of(2026,10,19))
        val scene=OutdoorStages.scene(outdoorStagesInput(sheet,b,ZoneOffset.UTC))
        assertTrue(scene.rows.filter { it.id!=Roadbook.TRACE_START }.none { it.timeEstimated })
        assertTrue(scene.rows.filter { it.id!=Roadbook.TRACE_START }.all { it.timeFr==OutdoorStages.NOT_ESTIMATED_FR })
        assertNull(b.points.single().pauseSeconds)
    }
    @Test fun anOffTracePointIsRefusedWithoutAnInventedConnector() {
        val b=Roadbook.open(route,OutdoorKind.WALK).declare(Roadbook.Point("far",Roadbook.Role.STAGE,"SYNTHETIC loin",46.0,7.0))
        val scene=OutdoorStages.scene(outdoorStagesInput(OutdoorGuidanceUse.roadbookSheet(route,b,LocalDate.of(2026,10,19)),b,ZoneOffset.UTC))
        assertTrue(scene.rows.none { it.id=="far" })
        assertEquals(1,scene.refusedFr.size)
        assertEquals(points,route.points)
    }
    @Test fun undoRestoresOnlyTheExpectedDeclaredBookAndRejectsANewerChange() {
        assertTrue(runtime.open(route,OutdoorKind.WALK))
        val before=runtime.roadbook!!
        assertTrue(runtime.declare(Roadbook.Point("a",Roadbook.Role.PAUSE,"Pause",points[8].lat,points[8].lon)))
        val first=runtime.roadbook!!
        assertTrue(runtime.restoreDeclared(first,before))
        assertEquals(before,runtime.roadbook)
        assertTrue(runtime.declare(Roadbook.Point("b",Roadbook.Role.SUPPLY,"Ravitaillement",points[10].lat,points[10].lon)))
        val newer=runtime.roadbook
        assertFalse(runtime.restoreDeclared(first,before))
        assertEquals(newer,runtime.roadbook)
    }
}
