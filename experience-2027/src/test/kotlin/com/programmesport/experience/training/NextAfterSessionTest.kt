package com.programmesport.experience.training

import com.programmesport.*
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** D-14 — « Et maintenant » : la suite n'est liée à la séance que si le moteur l'a écrit ; rien n'est inventé. */
class NextAfterSessionTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val now = java.time.ZonedDateTime.of(2026, 10, 30, 10, 20, 0, 0, zone).toInstant().toEpochMilli()
    private val tomorrow = now + 24 * 3_600_000L
    private val names = mapOf("bench" to "Développé couché", "back_squat" to "Squat")
    private fun name(id: String) = names[id] ?: id
    private val bar = Load(LoadKind.BAR_TOTAL, 62.5, "bar20", 20.0)

    private fun plan(adjustment: PrescriptionAdjustment?) = Plan("upper-b", "Haut du corps", "strength", listOf(
        Step("s1", "bench", Block.MAIN, 4, 8, load = bar, rest = 150, instruction = "Démonstration", purpose = "Démonstration", adjustment = adjustment),
        Step("s2", "back_squat", Block.MAIN, 3, 6, load = Load(LoadKind.BAR_TOTAL, 80.0, "bar20", 20.0), rest = 180,
            instruction = "Démonstration", purpose = "Démonstration")))
    private val increase = PrescriptionAdjustment("increase", "60 kg → 62,5 kg.", listOf("session-today"),
        DoseReference(4, 8, load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 150))
    private val next = Upcoming("Haut du corps", tomorrow, "upper-b")

    private fun finding(id: String, method: String, status: EvidenceStatus, why: String, nature: EpistemicNature = EpistemicNature.MEASUREMENT) =
        SelfFinding(id, method, "s", now, now, zone.id, emptyList(), emptyList(),
            SampleQuality(3, 3, CoverageLevel.COMPLETE, RepetitionLevel.REPEATED, FreshnessLevel.FRESH, ComparabilityLevel.SAME_PROTOCOL, CoherenceLevel.COHERENT),
            emptyList(), status, why, "test", nature)
    private fun review(vararg f: SelfFinding, refused: Boolean = false) =
        SelfReview("DEBRIEF", now, now, "2026-10-30", "2026-10-30", zone.id, f.toList(), cautious = false, refused = refused, whyFr = "")

    @Test fun aDoseThatCitesThisSessionIsSaidAsComingFromIt() {
        val s = NextAfterSession.of("session-today", false, false, next, plan(increase), ::name, zone, now)
        assertEquals(NextChange.CHANGED, s.change)
        assertTrue(s.changeFr, s.changeFr.startsWith("Découle de cette séance — Développé couché : "))
        assertEquals("upper-b", s.nextPlanId)
        assertEquals("demain à 10h20", s.nextWhenFr)
    }

    @Test fun anAdjustmentFromAnotherSessionIsNotAttributedToThisOne() {
        val other = increase.copy(evidence = listOf("session-last-week"))
        val s = NextAfterSession.of("session-today", false, false, next, plan(other), ::name, zone, now)
        assertEquals(NextChange.UNCHANGED, s.change)
        assertEquals("Aucune dose de ta prochaine séance ne découle de celle-ci.", s.changeFr)
        // Même règle pour l'épisode d'une reprise.
        val episode = increase.copy(kind = "return", evidence = emptyList(), episode = "session-today", phase = 2, gapDays = 18, percent = 80)
        assertEquals(NextChange.CHANGED, NextAfterSession.of("session-today", false, false, next, plan(episode), ::name, zone, now).change)
    }

    @Test fun nothingPlannedPendingOrUnreadableIsSaidWithoutAnyInvention() {
        assertEquals(NextChange.NONE_PLANNED, NextAfterSession.of("x", false, false, null, null, ::name, zone, now).change)
        val pending = NextAfterSession.of("x", false, true, next, plan(increase), ::name, zone, now)
        assertEquals(NextChange.PENDING, pending.change); assertNull(pending.nextTitleFr)
        val unknown = NextAfterSession.of("x", false, false, next, null, ::name, zone, now)
        assertEquals(NextChange.UNKNOWN, unknown.change); assertNull(unknown.nextPlanId); assertEquals("Haut du corps", unknown.nextTitleFr)
        val first = NextAfterSession.of("x", true, false, next, plan(null), ::name, zone, now)
        assertTrue(first.changeFr.startsWith("C'est ta première séance"))
    }

    @Test fun onlyTwoEstablishedFindingsAreLearnedAndTheSessionDescriptionIsNotOne() {
        val r = review(
            finding("d", "SESSION_DEBRIEF", EvidenceStatus.CONSTAT, "Description de la séance."),
            finding("a", "STRENGTH_SERIES", EvidenceStatus.CONSTAT, "Ta charge au développé couché monte depuis trois séances."),
            finding("b", "FREQUENCY", EvidenceStatus.HYPOTHESE, "Une hypothèse."),
            finding("c", "RUN_SERIES", EvidenceStatus.TENDANCE_CONDITIONNELLE, "Tes footings s'allongent.", EpistemicNature.DECLARATION),
            finding("e", "QUALITY_EXPOSURE", EvidenceStatus.CONSTAT, "Un troisième constat."))
        val s = NextAfterSession.of("x", false, false, null, null, ::name, zone, now, debrief = r)
        assertEquals(listOf("Ta charge au développé couché monte depuis trois séances.", "Tes footings s'allongent."), s.learned.map { it.textFr })
        assertEquals(listOf("mesuré", "déclaré · tendance"), s.learned.map { it.natureFr })
        assertNull(s.learnedEmptyFr)
        assertEquals("Rien de nouveau à retenir de cette séance.",
            NextAfterSession.of("x", false, false, null, null, ::name, zone, now, debrief = review(finding("d", "SESSION_DEBRIEF", EvidenceStatus.CONSTAT, "D."))).learnedEmptyFr)
        assertEquals("Pas assez de données comparables pour en retenir quelque chose.",
            NextAfterSession.of("x", false, false, null, null, ::name, zone, now, debrief = review(refused = true)).learnedEmptyFr)
    }
}
