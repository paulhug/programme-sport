package com.programmesport.experience.health

import com.programmesport.experience.health.HealthDemo.today
import com.programmesport.experience.health.HealthDemo.zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.ZonedDateTime

/** Brief Santé : DÉMONSTRATION sur les fixtures synthétiques de `HealthDemo`, horloge fixée. */
class HealthBriefTest {
    private fun home(now: ZonedDateTime, values: List<com.programmesport.healtharchive.HealthDashboardValue> = HealthDemo.everything()) =
        HealthHomeComposer(zone).compose(HealthHomeInputs(now, today.minusDays(34), values, HealthDemo.nights(35), HealthDemo.activities()))
    private val morning = HealthDemo.now // 9 h 30
    private val evening = morning.withHour(21).withMinute(10)

    @Test fun theMorningBriefReadsTheNightAndTheHeartFirstAndIsDated() {
        val b = HealthBrief.scene(home(morning), emptyList(), morning, zone)!!
        assertEquals(BriefMoment.MORNING, b.moment)
        assertEquals("Ce matin", b.titleFr)
        assertEquals("vendredi 9 octobre, 09:30", b.datedFr)
        assertEquals(HealthFamily.SLEEP, b.lines.first().family)
        assertTrue(b.lines.first().textFr, b.lines.first().textFr.contains("de sommeil fournies"))
        assertTrue(b.lines.any { it.textFr.startsWith("Fréquence cardiaque au repos") })
        assertTrue(b.basisFr, b.basisFr.startsWith("D’après : nuit, Fréquence cardiaque au repos"))
        assertEquals(HealthBrief.BOUNDARY_FR, b.boundaryFr)
        // Aucun score, aucune cause, aucun diagnostic dans un brief.
        (b.lines.map { it.textFr } + listOfNotNull(b.suggestion?.textFr)).forEach {
            assertTrue(it, Regex("score de forme|à cause|car vous|diagnostic|malade|surentra", RegexOption.IGNORE_CASE).find(it) == null)
        }
    }

    @Test fun theEveningBriefFollowsTheDayAndARecentSessionOpensAGentleOption() {
        val session = TrainingFact("Force du haut du corps", evening.minusHours(2).toInstant(), "46 min")
        val b = HealthBrief.scene(home(evening), listOf(session), evening, zone)!!
        assertEquals(BriefMoment.EVENING, b.moment)
        assertTrue(b.lines.first().textFr, b.lines.first().textFr.endsWith("aujourd’hui."))
        assertTrue(b.lines.any { it.textFr == "Séance « Force du haut du corps » terminée aujourd’hui à 19:10, 46 min." })
        val s = b.suggestion
        // Un changement démontrable (nuit, cœur) passe avant la mobilité : il ouvre une lecture, sans conclure.
        if (home(evening).changes.none { it.family in setOf(HealthFamily.SLEEP, HealthFamily.CARDIO, HealthFamily.RECOVERY) })
            assertEquals(BriefOpening.MOBILITY, s!!.opening)
        else assertTrue(s!!.opening in setOf(BriefOpening.SLEEP, BriefOpening.RECOVERY))
    }

    @Test fun anOldSessionIsNotNewsAndNothingIsInventedWhenLittleIsKnown() {
        val old = TrainingFact("Jambes", morning.minus(Duration.ofDays(3)).toInstant(), "40 min")
        val onlyWeight = home(morning, HealthDemo.weight())
        val b = HealthBrief.scene(HealthHomeComposer(zone).compose(HealthHomeInputs(morning, today.minusDays(34), HealthDemo.weight())), listOf(old), morning, zone)!!
        assertTrue(b.lines.none { it.textFr.contains("Jambes") })
        assertNull("rien ne soutient une proposition", b.suggestion.takeIf { it?.opening == BriefOpening.MOBILITY })
        assertTrue(b.basisFr.startsWith("Peu de données disponibles") || onlyWeight.objects.isNotEmpty())
        assertNull("rien de reçu : pas de brief", HealthBrief.scene(HealthHomeComposer(zone).compose(HealthHomeInputs(morning, today.minusDays(34), emptyList())), emptyList(), morning, zone))
    }

    /** L-CL-21 (H9) : « 13 silences dans vos sources » comptait aussi la note de lecture ; on compte les mesures qui se taisent. */
    @Test fun theBasisCountsQuietMeasuresNotTheReadNote() {
        val stale = HealthDemo.everything().filter { it.at.atZone(zone).toLocalDate() < today.minusDays(9) }
        val h = HealthHomeComposer(zone).compose(HealthHomeInputs(morning, today.minusDays(34), stale,
            reads = listOf(SourceRead("Samsung direct", SourceReadKind.REVIEW))))
        val quiet = h.missing.count { it.kind == NoteKind.MISSING }
        assertTrue(quiet >= 2); assertTrue(h.missing.any { it.kind == NoteKind.READ })
        val b = HealthBrief.scene(h, emptyList(), morning, zone)!!
        assertTrue(b.basisFr, b.basisFr.contains(" · $quiet mesures sans nouvelles, détaillées plus bas."))
        assertTrue(b.basisFr, !b.basisFr.contains("silence"))
    }

    @Test fun theMomentFollowsTheClock() {
        assertEquals(BriefMoment.MORNING, HealthBrief.moment(morning.withHour(4)))
        assertEquals(BriefMoment.AFTERNOON, HealthBrief.moment(morning.withHour(12)))
        assertEquals(BriefMoment.EVENING, HealthBrief.moment(morning.withHour(18)))
        assertEquals(BriefMoment.EVENING, HealthBrief.moment(morning.withHour(2)))
    }
}
