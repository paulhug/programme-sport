package com.programmesport

import java.time.*

/** Contre-épreuves partagées entre JUnit et le banc Kotlin autonome. */
object ActivityCivilTimeChecks {
    fun run(): Int {
        var checks=0
        fun verify(value: Boolean) { check(value); checks++ }
        val paris=ZoneId.of("Europe/Paris"); val tokyo=ZoneId.of("Asia/Tokyo")
        val source=Source(Origin.MEASURED,"Outdoor GPS","outdoor:synthetic",0)
        fun activity(text: String, zone: String="Europe/Paris")=Activity("outdoor-synthetic","run",Instant.parse(text).toEpochMilli(),zone,
            sources=listOf(source),rawObservationIds=setOf("outdoor:synthetic"),
            fieldSources=mapOf("zone" to Source(Origin.IMPORTED,"Fuseau déclaré par l’appareil au départ","outdoor:synthetic",0)))
        val late=activity("2026-10-19T21:30:00Z")
        verify(ActivityCivilTime.day(late,paris)==LocalDate.of(2026,10,19))
        verify(ActivityCivilTime.at(late,paris).toLocalTime()==LocalTime.of(23,30))
        verify(ActivityCivilTime.day(late,tokyo)==LocalDate.of(2026,10,19))
        verify(ActivityCivilTime.at(activity("2026-10-19T05:42:00Z"),paris).toLocalTime()==LocalTime.of(7,42))
        val legacy=late.copy(zone="UTC",fieldSources=emptyMap())
        verify(ActivityCivilTime.historicalOutdoor(legacy))
        verify(ActivityCivilTime.day(legacy,paris)==LocalDate.of(2026,10,19))
        verify(ActivityCivilTime.day(legacy,tokyo)==LocalDate.of(2026,10,20))
        verify(legacy.zone=="UTC" && ActivityCivilTime.context(legacy,paris).contains("inconnu"))
        verify(!ActivityCivilTime.historicalOutdoor(activity("2026-10-19T21:30:00Z","UTC")))
        val ordinaryUtc=legacy.copy(id="health",sources=emptyList(),rawObservationIds=emptySet())
        verify(ActivityCivilTime.zone(ordinaryUtc,paris)==ZoneId.of("UTC"))
        verify(ActivityCivilTime.zone(legacy.copy(fieldSources=mapOf("at" to Source(Origin.MANUAL,"correction",at=1))),paris)==ZoneId.of("UTC"))
        val october1=activity("2026-10-25T00:30:00Z"); val october2=activity("2026-10-25T01:30:00Z")
        verify(ActivityCivilTime.at(october1,paris).hour==2 && ActivityCivilTime.at(october2,paris).hour==2)
        verify(ActivityCivilTime.at(october1,paris).offset!=ActivityCivilTime.at(october2,paris).offset)
        verify(ActivityCivilTime.at(october2,paris).toInstant()==Instant.parse("2026-10-25T01:30:00Z"))
        verify(ActivityCivilTime.at(activity("2027-03-28T00:30:00Z"),paris).hour==1)
        verify(ActivityCivilTime.at(activity("2027-03-28T01:30:00Z"),paris).hour==3)
        verify(ActivityCivilTime.context(late,tokyo)=="heure de Paris")
        verify(ActivityCivilTime.context(late,paris).isEmpty())
        return checks
    }
}
