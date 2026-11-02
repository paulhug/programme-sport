package com.programmesport.experience.aquatic

import com.programmesport.Activity
import com.programmesport.AquaticEvidence
import com.programmesport.AquaticLesson
import com.programmesport.AquaticObservation
import com.programmesport.AquaticSkill
import com.programmesport.Origin
import com.programmesport.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** La carte aquatique : des natures de bilans rapportés et des comptes de séances réelles, jamais un niveau. */
class AquaticJourney2027Test {
    private val swim = Activity("swim-1", "swim", 1_790_000_000_000, "Europe/Paris", duration = 1200,
        sources = listOf(Source(Origin.MANUAL, "manual", "m", 1_790_000_000_000)))

    private fun lesson(id: String, skill: AquaticSkill, activity: String?, vararg evidence: AquaticEvidence) =
        AquaticLesson(id, skill, 1, "Objectif", activityId = activity,
            observations = evidence.mapIndexed { i, e -> AquaticObservation(skill, e, 1_790_000_000_000 + i, "constat", if (e.name.startsWith("TEACHER")) "Enseignant" else null) })

    @Test fun withoutReportsEverySkillSaysSoAndTheFirstIsSuggested() {
        val s = AquaticJourney2027.skills(emptyList(), emptyList())
        assertEquals(9, s.size)
        assertTrue(s.all { it.strongest == null && it.observations == 0 })
        assertEquals("Pas encore de bilan", AquaticJourney2027.stateFr(s.first()))
        assertTrue(s.first { it.skill == AquaticSkill.ENTRY }.suggested)
        assertTrue(s.first { it.skill == AquaticSkill.OBJECT_TRANSPORT }.teacherRequired)
        assertEquals("Aucun bilan pour l'instant. La carte se remplit après tes séances, avec tes propres constats.", AquaticJourney2027.summaryFr(s))
    }

    @Test fun theStrongestReportedEvidenceIsShownWithTheRealSessionCount() {
        val l = lesson("a", AquaticSkill.ENTRY, "swim-1", AquaticEvidence.DECLARED, AquaticEvidence.PRACTICED)
        val entry = AquaticJourney2027.skills(listOf(l), listOf(swim)).first { it.skill == AquaticSkill.ENTRY }
        assertEquals(AquaticEvidence.PRACTICED, entry.strongest)
        assertEquals("Pratiquée en séance · 1 séance · 2 bilans", AquaticJourney2027.stateFr(entry))
    }

    @Test fun aRemovedSessionNoLongerEstablishesPracticeButTheReportStaysReadable() {
        val l = lesson("a", AquaticSkill.FLOATING, "swim-gone", AquaticEvidence.TEACHER_VALIDATED)
        val s = AquaticJourney2027.skills(listOf(l), listOf(swim)).first { it.skill == AquaticSkill.FLOATING }
        assertNull(s.strongest)
        assertEquals(1, s.orphaned)
        assertEquals("Bilans sans séance encore présente · 1 bilan", AquaticJourney2027.stateFr(s))
        val t = AquaticJourney2027.timeline(listOf(l), listOf(swim)).single()
        assertFalse(t.sessionPresent)
        assertEquals("Enseignant", t.teacher)
    }

    @Test fun theSummaryCountsReportsAndTeacherOpinionsWithoutAScore() {
        val a = lesson("a", AquaticSkill.ENTRY, "swim-1", AquaticEvidence.PRACTICED)
        val b = lesson("b", AquaticSkill.FLOATING, "swim-1", AquaticEvidence.TEACHER_OBSERVED, AquaticEvidence.DECLARED)
        val s = AquaticJourney2027.skills(listOf(a, b), listOf(swim))
        assertEquals("3 bilans sur 2 compétences · 1 compétence avec un avis d'enseignant rapporté.", AquaticJourney2027.summaryFr(s))
        assertEquals(listOf(1_790_000_000_001, 1_790_000_000_000, 1_790_000_000_000), AquaticJourney2027.timeline(listOf(a, b), listOf(swim)).map { it.at })
    }
}
