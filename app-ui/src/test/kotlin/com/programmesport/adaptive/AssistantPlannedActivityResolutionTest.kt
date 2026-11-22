package com.programmesport.adaptive

import com.programmesport.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class AssistantPlannedActivityResolutionTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val settings=Settings(timeZoneId=zone.id)
    private fun activity(id:String,day:Int)=Activity(id,"run",LocalDate.of(2026,11,day).atTime(10,0).atZone(zone).toInstant().toEpochMilli(),zone.id,
        sources=emptyList(),state=ActivityState.PLANNED)
    private val first=activity("first",14);private val second=activity("second",15)
    private fun world(activities:List<Activity> = listOf(first,second))=AssistantWorld(pack,
        Input(emptyList(),emptyList(),emptyList(),pack.equipment,settings),emptyList(),activities=activities,settings=settings,now=now,zone=zone)
    private fun resolve(text:String,selected:AssistantContextSelection?=null,value:AssistantWorld=world())=
        AssistantIntentOrchestrator.resolve(text,value,selected)
    @Test fun sourceDateAndDestinationDateDoNotCompeteOrChooseTheFirstHomonym() {
        val intent=resolve("Déplace la séance de course du 15 novembre 2026 au 16 novembre 2026 à 18 heures 30")!!.intent as AssistantExecutableIntent.ActivityMove
        assertEquals(second,intent.expected)
        assertEquals(LocalDate.of(2026,11,16).atTime(18,30).atZone(zone).toInstant().toEpochMilli(),intent.at)
        assertEquals(zone.id,intent.zone)
        assertNull(resolve("Déplace la séance de course demain à 18 h")?.intent)
    }
    @Test fun deletedAndRealizedContextsNeverFallBackAndChangedCancellationSourceHasANewBinding() {
        assertNull(resolve("Déplace cette séance demain à 18 h",AssistantContextSelection("activity","deleted"))?.intent)
        assertNull(resolve("Annule cette séance",AssistantContextSelection("activity",first.id),world(listOf(first.copy(state=ActivityState.COMPLETED),second)))?.intent)
        val context=AssistantContextSelection("activity",second.id)
        val initial=resolve("Annule cette séance",context)!!
        val changed=resolve("Annule cette séance",context,world(listOf(first,second.copy(notes="Modification extérieure"))))!!
        assertNotEquals(initial.actionBinding(),changed.actionBinding())
        assertEquals("cancel_planned_activity",AssistantActionSequences.operation(initial.intent!!)!!.first)
    }
    @Test fun invalidAmbiguousDestinationAndDstOverlapDoNotPrepareAMove() {
        val context=AssistantContextSelection("activity",second.id)
        for(text in listOf("Déplace cette séance demain ou dimanche à 18 h","Déplace cette séance au 31 février 2027 à 18 h","Déplace cette séance demain à 18h300","Déplace cette séance demain à 18 h America/New_York","Déplace cette séance au 25 octobre 2026 à 2 h 30"))
            assertNull(text,resolve(text,context)?.intent)
    }
    @Test fun courseChangesUseTheExistingPlanningFlowWithoutCancellingAnAssociatedActivity() {
        for(text in listOf("Annule mon cours de natation demain","Déplace mon cours demain à 18 h")) {
            val intent=resolve(text)!!.intent as AssistantExecutableIntent.Destination
            assertEquals(AssistantNavigation("planning"),intent.navigation)
        }
    }
}
