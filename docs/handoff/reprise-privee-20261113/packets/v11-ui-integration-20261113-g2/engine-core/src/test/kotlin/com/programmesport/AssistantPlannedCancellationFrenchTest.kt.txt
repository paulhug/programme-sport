package com.programmesport

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class AssistantPlannedCancellationFrenchTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private fun activity(id:String,day:Int) = Activity(id,"run",LocalDate.of(2026,11,day).atTime(10,0).atZone(zone).toInstant().toEpochMilli(),zone.id,
        sources=emptyList(),state=ActivityState.PLANNED)
    private val first=activity("first",14)
    private val next=activity("next",15)
    private fun world() = AssistantTestProfile.world().copy(now=now,zone=zone,activities=listOf(first,next))
    @Test fun frenchSourceDateDisambiguatesTwoPlannedRunsWithoutChoosingTheFirst() {
        val result=CapabilitySelection.deterministic("Annule la séance de course du 15 novembre 2026",world(),emptyList())
        assertEquals(next,(result?.value as? CapabilityValue.PlannedCancellation)?.activity)
    }
    @Test fun sameSportWithoutAnExactOccurrenceRemainsAmbiguous() {
        val result=CapabilitySelection.deterministic("Annule la séance de course",world(),emptyList())
        assertTrue(result==null || !result.succeeded)
    }

    @Test fun deletedOrCompletedSelectedActivityCannotFallBackToTheOnlyPlannedSibling() {
        assertNull(AssistantPlannedActivities.select("Annule cette séance",world().copy(activities=listOf(next)),AssistantContextSelection("activity","deleted")))
        assertNull(AssistantPlannedActivities.select("Annule cette séance",world().copy(activities=listOf(first.copy(state=ActivityState.COMPLETED),next)),AssistantContextSelection("activity",first.id)))
    }
    @Test fun sourceAndDestinationHaveSeparateCivilEvidence() {
        val parts=AssistantPlannedActivities.moveText("Déplace la séance de course du 15 novembre 2026 au 16 novembre 2026 à 18 heures 30")
        assertEquals(next,AssistantPlannedActivities.select(parts.source,world()))
        assertEquals(LocalDate.of(2026,11,16),AssistantPlannedActivities.day(parts.destination,now,zone).value)
        assertNull(AssistantPlannedActivities.select("la séance du 14 novembre 2026",world(),AssistantContextSelection("activity",next.id)))
    }
    @Test fun conflictingDatesInvalidDatesAndIncompleteDatesNeverBecomeTheFirstRecognizedDay() {
        for(text in listOf("demain ou après-demain","31 février 2027","15 novembre", "lundi 15 novembre 2026", "14/11/2026 ou 15/11/2026"))
            assertNull(text,AssistantPlannedActivities.day(text,now,zone).value)
        assertEquals(LocalDate.of(2026,11,15),AssistantPlannedActivities.day("dimanche 15 novembre 2026",now,zone).value)
    }
    @Test fun civilDayUsesSportZoneAndPeriodContextDoesNotSelectOutsideItsBounds() {
        val near=Instant.parse("2026-11-13T23:30:00Z").toEpochMilli()
        assertEquals(LocalDate.of(2026,11,15),AssistantPlannedActivities.day("demain",near,zone).value)
        assertEquals(LocalDate.of(2026,11,14),AssistantPlannedActivities.day("demain",near,ZoneId.of("America/New_York")).value)
        val period=AssistantContextSelection("period",from=first.at-1000,until=first.at+1000)
        assertEquals(first,AssistantPlannedActivities.select("Annule la séance de course",world(),period))
        assertNull(AssistantPlannedActivities.select("Annule la séance du 15 novembre 2026",world(),period))
    }

    @Test fun unknownNamedSourceOrCanonicalDeletedIdCannotBorrowTheOnlyRemainingActivity() {
        val singleton=world().copy(activities=listOf(next))
        assertNull(AssistantPlannedActivities.select("Annule l’activité deleted",singleton))
        assertNull(AssistantPlannedActivities.select("Annule la séance de yoga",singleton))
        assertEquals(next,AssistantPlannedActivities.select("Annule cette séance",singleton))
    }
}
