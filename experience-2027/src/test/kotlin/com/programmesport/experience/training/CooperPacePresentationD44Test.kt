package com.programmesport.experience.training

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class CooperPacePresentationD44Test {
    @Test fun theEstimatedSourceKeepsItsDateAndApproximationInsteadOfClaimingALegerMeasurement() {
        val at = Instant.parse("2026-11-02T23:30:00Z").toEpochMilli()
        val zone = ZoneId.of("Europe/Paris")
        val report = OnDemandReport2027(
            request = OnDemandRequest2027(OnDemandKind2027.RUN, minutes = 45, runKind = OnDemandRunKind2027.TEMPO),
            paceTestAt = at,
            paceTestEstimated = true,
        )
        val lines = OnDemandWords.lines(report, zone, at + 86_400_000)
        assertEquals(listOf("Allures estimées depuis ton test de Cooper du 03/11 (approximation). Un 10 km chronométré les rendra plus justes."), lines.linesFr)
        assertTrue(lines.engineFr.isEmpty())
        assertFalse(lines.linesFr.single().contains("Léger"))
        val measured = OnDemandWords.lines(report.copy(paceTestEstimated = false), zone, at + 86_400_000)
        assertEquals(listOf(OnDemandWords.paceTestFr(at, zone, at + 86_400_000)), measured.linesFr)
        assertFalse(measured.linesFr.single().contains("Cooper"))
    }

    @Test fun anEstimateFlagAloneDoesNotCreateADatedReference() {
        val now = Instant.parse("2026-11-03T12:00:00Z").toEpochMilli()
        val report = OnDemandReport2027(
            request = OnDemandRequest2027(OnDemandKind2027.RUN, minutes = 45, runKind = OnDemandRunKind2027.TEMPO),
            paceTestEstimated = true,
        )
        val lines = OnDemandWords.lines(report, ZoneId.of("UTC"), now)
        assertTrue(lines.linesFr.isEmpty())
    }

    @Test fun aPreferredTenKilometreReferenceDoesNotAskForAnotherTestOrInventZones() {
        val scene = OnDemandWords.refusal(listOf(Refusal2027(OnDemandRefusal2027.RUN_TEST_MISSING)),
            RefusalContext2027(preferredTenKm = true))
        assertEquals(listOf("Ton test de 10 km est prioritaire ; aucune allure n'est déduite de ton test de Cooper."), scene.linesFr)
        assertTrue(scene.actions.isEmpty())
    }
}
