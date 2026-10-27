package com.programmesport.experience.copilot

import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId

class CopilotReadingsTest {
    private val pack=ContentPack.load()
    private val anatomy=AnatomyV2.default.exercises
    private val now=1793610000000L
    private val zone=ZoneId.of("Europe/Paris")
    private val exercise=pack.exercises.first { anatomy[it.id]!=null }.id
    private val muscle=anatomy[exercise]!!.muscles.keys.first().value
    private fun session(id:String,ago:Long,kg:Double)=Session(id,pack.templates.first(),now-ago,null,
        actual=listOf(SetResult("set-$id","step",exercise,Block.MAIN,1,now-ago,Load(LoadKind.BAR_TOTAL,kg),reps=8)),finished=now-ago+1000)
    private val sessions=listOf(session("a",3*86400000,40.0),session("b",86400000,45.0))
    private fun world()=AssistantWorld(pack,Input(emptyList(),emptyList(),emptyList(),pack.equipment,Settings(),sessions=sessions),emptyList(),
        now=now,zone=zone,objectReader=CopilotReadings(anatomy))
    @Test fun interfaceAndCopilotReturnSameStructuredFiguresFromComposer() {
        val w=world()
        for(selection in listOf(AssistantContextSelection("muscle",muscle),AssistantContextSelection("exercise",exercise),
            AssistantContextSelection("session","b"),AssistantContextSelection("set","b/set-b"))) {
            val request=CapabilityRequest.ReadObject(selection)
            val ui=CapabilityCatalog.execute(request,CapabilityContext(w,CapabilityCaller.INTERFACE,""))
            val ai=CapabilityCatalog.execute(request,CapabilityContext(w,CapabilityCaller.COPILOT,"Explique"))
            assertTrue(ui.message,ui.succeeded);assertEquals(ui,ai)
            val reading=(ui.value as CapabilityValue.ObjectCalculation).reading
            assertTrue(reading.entities.contains("${selection.kind}:${selection.id}"))
            assertFalse(reading.sources.isEmpty())
            assertEquals(sessions,w.input.sessions)
        }
        val trend=CopilotReadings(anatomy).read(AssistantContextSelection("exercise",exercise),w)!!
        assertEquals("Trend",trend.shape);assertEquals(2,trend.figures.size)
        assertTrue(trend.figures.all { it.value.contains("kg") })
    }
    @Test fun anatomyRoleWeightsNeverBecomeCompletedSets() {
        val reading=CopilotReadings(anatomy).read(AssistantContextSelection("exercise",exercise,reading="exercise-muscles"),world())!!
        assertEquals("Body",reading.shape)
        assertTrue(reading.figures.all { it.unit=="pondération du rôle" && it.number!=null })
        assertTrue(reading.limits.any { it.contains("pas une mesure") })
    }
    @Test fun periodAndTestReadingsKeepRealIdentitiesAndDates() {
        val w=world()
        val acts=listOf(Activity("past","run",now-10*86400000,zone.id,duration=1000,sources=emptyList()),
            Activity("current","run",now-86400000,zone.id,duration=2000,sources=emptyList()))
        val period=AssistantContextSelection("period",from=now-7*86400000,until=now,reading="period-compare")
        val reading=CopilotReadings(anatomy).read(period,w.copy(activities=acts))!!
        assertEquals("Comparison",reading.shape)
        assertTrue(reading.entities.containsAll(listOf("activity:past","activity:current")))
        assertTrue(reading.limits.any { it.contains("durées connues") })
        val tests=listOf(TestResult("t1","cooper_720",2400.0,now-86400000,true,true),TestResult("t2","cooper_720",2500.0,now,true,true))
        val trend=CopilotReadings(anatomy).read(AssistantContextSelection("test","t2",reading="test-trend"),w.copy(tests=tests))!!
        assertEquals(listOf(2400.0,2500.0),trend.figures.map {it.number})
        assertTrue(trend.entities.containsAll(listOf("test:t1","test:t2")))
    }
    @Test fun missingObjectsAndUndeclaredReadingsFailClosed() {
        val w=world()
        for(s in listOf(AssistantContextSelection("muscle","missing"),AssistantContextSelection("muscle",anatomy.taxonomy.structures.first { it.kind != com.programmesport.anatomy.StructureKind.MUSCLE }.id.value),AssistantContextSelection("session","missing"),
            AssistantContextSelection("set","a/missing"),AssistantContextSelection("exercise",exercise,reading="write_everything"))) {
            assertEquals(CapabilityError.NOT_FOUND,CapabilityCatalog.execute(CapabilityRequest.ReadObject(s),CapabilityContext(w,CapabilityCaller.INTERFACE,"")).error)
        }
    }
    @Test fun muscleContextRetainsIdentityAndHealthIsNeverReadThroughThisBridge() {
        val w=world()
        val selection=AssistantContextSelection("muscle",muscle)
        val evidence=AssistantSelectedContext.resolve(selection,w)
        assertTrue(evidence.label.contains(anatomy.taxonomy.structures.first { it.id.value==muscle }.labelFr))
        assertTrue(evidence.facts.joinToString().contains("pas une mesure de fatigue"))
        assertFalse(evidence.label=="sport")
        val gastro=AssistantSelectedContext.resolve(AssistantContextSelection("muscle","muscle:gastrocnemius"),w)
        assertTrue(gastro.label.contains("Gastrocnémien"))
        assertEquals(CapabilityError.INVALID_ARGUMENTS,CapabilityCatalog.execute(CapabilityRequest.ReadObject(AssistantContextSelection("goal","missing")),CapabilityContext(w,CapabilityCaller.COPILOT,"")).error)
    }
    @Test fun modelSelectionUsesClosedCatalogueAndCannotExecutePreparedCards() {
        val w=world()
        val raw="""{"tools":[{"name":"calculate_object","arguments":{"kind":"exercise","id":"$exercise","reading":"exercise-progress"}}]}"""
        assertTrue(CapabilityCatalog.fromModel(raw,CapabilityContext(w,CapabilityCaller.COPILOT,"")).succeeded)
        assertEquals(CapabilityError.NOT_FOUND,CapabilityCatalog.fromModel(raw.replace("exercise-progress","exercise-open"),CapabilityContext(w,CapabilityCaller.COPILOT,"")).error)
    }
}
