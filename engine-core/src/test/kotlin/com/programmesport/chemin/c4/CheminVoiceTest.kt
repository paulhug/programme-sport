package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.*
import org.junit.Assert.*
import org.junit.Test

/** D-36 : sortie fermée de l'Assistant sur un PathProject réel, faits synthétiques. */
class CheminVoiceTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private fun facts(tests: List<TestResult> = emptyList()) = PathFacts(pack, SelfJournal(Input(emptyList(), emptyList(), emptyList(),
        pack.equipment.map { it.copy(confirmed = true) }, Settings(easyPace = 390, timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 })),
        tests = tests), now, "synthetic-voice-1", true)
    private val two = listOf(AmbitionUnderstanding.understand("Je veux courir 10 km en moins de 50 minutes."),
        AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation."))

    @Test fun everySealHasAnOfflineFrameWithoutNumbersOrPromises() {
        PathSeal.values().forEach { s ->
            val f = CheminVoice.frame(s, firstTest = "le test 10 km", reason = "douleur active")
            assertTrue(s.name, f.isNotBlank())
            assertFalse(s.name, Regex("\\d+\\s*%|réussir|garanti|semaines").containsMatchIn(f))
        }
        assertTrue(CheminVoice.frame(PathSeal.ACCOMPANIED, "le test 10 km").contains("le test 10 km"))
        assertTrue(CheminVoice.frame(PathSeal.REFUSED, reason = "douleur active.").endsWith("douleur active."))
    }

    @Test fun summaryOfOneCommonProjectNeverCarriesAppointmentsLoadsPercentagesOrIds() {
        val project = CheminProjector.project(two, facts())
        assertFalse(project.writes)
        val text = CheminVoice.summary(project) { id -> "Libellé($id)".replace(Regex("[a-z_]+\\.[a-z_]+"), "lisible") }
        assertTrue(text, text.contains("Verdict du chemin commun"))
        assertTrue(text, text.contains("pas des rendez-vous") || text.contains("Aucune séance proposée"))
        assertFalse(text, Regex("\\d+\\s*%").containsMatchIn(text))
        assertFalse(text, Regex("\\b[A-Z]+_[A-Z_]+\\b").containsMatchIn(text))
        assertFalse(text, Regex("\\b(?:energy|muscle|mobility|skill)\\.[a-z_]+").containsMatchIn(text))
        assertFalse(text, Regex("\\d{1,2}:\\d{2}|\\bkg\\b|min/km").containsMatchIn(text))
        project.sessions.forEach { assertNull("D-36 : jamais de rendez-vous", it.startAt) }
    }

    @Test fun cleanerRemovesInternalCodesAndPercentages() {
        assertEquals("Mesure manquante pour", CheminVoice.clean("Mesure manquante pour energy.aerobic_base[modality=run] SCOPE_NOT_APPROVED 40 %"))
    }
}

class CheminRevisionVoiceTest {
    @Test fun everyRevisionKindHasAFrameAndLinesStayClean() {
        com.programmesport.chemin.c7.PathRevisionKind.values().forEach { assertTrue(it.name, CheminVoice.revisionFrame(it).isNotBlank()) }
        val l = CheminVoice.revisionLine(com.programmesport.chemin.c7.PathRevisionKind.SAFETY_HOLD,
            setOf(com.programmesport.chemin.c7.RevisionChangeKind.PAIN_ACTIVE), listOf("Endurance aérobie"))
        assertTrue(l, l.startsWith("Par sécurité"))
        assertTrue(l, l.contains("douleur"))
        assertFalse(l, l.contains("SCOPE_") || l.contains("energy.") || l.contains("%"))
        val r = CheminVoice.revisionLine(com.programmesport.chemin.c7.PathRevisionKind.RECOMPOSE,
            setOf(com.programmesport.chemin.c7.RevisionChangeKind.AVAILABILITY_CHANGED), emptyList())
        assertTrue(r, r.contains("Quelque chose a changé (disponibilité)"))
        assertFalse(r, Regex("\\d").containsMatchIn(r))
    }
    @Test fun whyQuestionsRouteToTheRevisionTool() {
        assertTrue(com.programmesport.CheminQuestion.asksWhyChanged("Pourquoi mon chemin a changé ?"))
        assertTrue(com.programmesport.CheminQuestion.asksWhyChanged("pourquoi mon programme a été modifié"))
        assertFalse(com.programmesport.CheminQuestion.asksWhyChanged("Compose mon chemin"))
    }
}

