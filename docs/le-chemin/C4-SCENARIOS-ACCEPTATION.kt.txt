package com.programmesport.chemin

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

/** C4 — « Cinq ambitions, une seule machine » (plan directeur §8), plus la négociation, la douleur et le vérificateur. */
class CheminC4ComposerTest {
    private val today = LocalDate.of(2026, 11, 2)
    private val beginner = Situation(today, sessionsPerWeek = null, sessionsLast28Days = 0, recentTests = emptySet())
    private val regular = Situation(today, sessionsPerWeek = 4, sessionsLast28Days = 14, recentTests = setOf("cooper_720"))
    private fun plan(phrase: String, s: Situation = beginner, archetypes: List<String> = emptyList(), outcome: AmbitionOutcome? = null) =
        CheminComposer.compose(AmbitionUnderstanding.understand(phrase, archetypes, outcome), s).also {
            assertEquals("vérificateur : ${CheminVerifier.check(it)}", emptyList<CheminVerifier.Finding>(), CheminVerifier.check(it))
        }

    @Test fun marathonIsCoveredByTheRunningSolverWithChaptersAndNoNegotiation() {
        val p = plan("Marathon de Paris en 3 h 15 l'an prochain", regular)
        assertEquals(52, p.horizonWeeks)
        assertNull(p.negotiation)
        assertTrue(p.coverage.any { it.kind == Coverage.Kind.SOLVER && it.owner == "running_programs" })
        assertEquals(listOf("Construire", "Spécifique", "Atteindre"), p.chapters.map { it.titleFr }.filter { it != "Situer" })
        assertTrue(p.chapters.last().purposeFr.contains("3 h 15"))
        assertEquals(4, p.weeklySessions); assertTrue(p.weekly.sumOf { it.sessions } <= 4)
        assertTrue(CheminText.fr(p).contains("doses calculées par le moteur"))
    }

    @Test fun theSplitIsPartialMeasureFirstAndNeverADose() {
        val p = plan("Réussir le grand écart")
        assertTrue(p.seal == Seal.PARTIAL || p.seal == Seal.COVERED)
        val hip = p.coverage.first { it.capacity.startsWith("mechanics.hip_mobility") }
        assertEquals(Coverage.Kind.METHOD_DOCUMENTED, hip.kind)
        assertTrue(p.firstSteps.any { it.contains("mesurer d'abord") })
        assertFalse("aucune dose inventée", Regex("""\d+\s*(s|sec|secondes|séries)\b""").containsMatchIn(CheminText.fr(p).substringAfter("Couverture")))
    }

    @Test fun theDiagonaleIsLongPartialAndNamesItsGaps() {
        val p = plan("Terminer la Diagonale des Fous dans deux ans", regular)
        assertEquals(104, p.horizonWeeks); assertNull(p.negotiation)
        assertEquals(Seal.PARTIAL, p.seal)
        assertTrue(p.coverage.any { it.kind == Coverage.Kind.METHOD_DOCUMENTED || it.kind == Coverage.Kind.GAP })
    }

    @Test fun apneaIsAccompaniedAndNeverAloneInTheWater() {
        val p = plan("Tenir une minute en apnée")
        assertEquals(Seal.ACCOMPANIED, p.seal)
        assertTrue(CheminText.fr(p).contains("jamais seul dans l'eau") || p.spec.qualification.disposition == Qualification.Disposition.ACCOMPANIED)
    }

    @Test fun kitesurfIsAnAccompaniedDiscoveryWithPhysicalPreparation() {
        val p = plan("Me mettre au kitesurf cet été")
        assertNotNull(p.horizonWeeks)
        assertTrue(p.seal == Seal.ACCOMPANIED || p.seal == Seal.PARTIAL)
        assertTrue(p.coverage.any { it.kind == Coverage.Kind.SOLVER })
        assertEquals("Démarrer", p.chapters.first { it.id != "situer" }.titleFr)
    }

    @Test fun aMarathonInThreeWeeksIsNegotiatedNotForced() {
        val p = plan("Courir un marathon en 3 h 30 dans 3 semaines")
        assertEquals(3, p.horizonWeeks)
        val n = requireNotNull(p.negotiation)
        assertTrue(n.reasonFr.contains("au moins 16 semaines") && n.reasonFr.contains(CheminComposer.MIN_WEEKS_SOURCE_FR))
        assertTrue(n.optionsFr.any { it.contains("Repousser") } && n.optionsFr.any { it.contains("terminer plutôt qu'un chrono") })
    }

    @Test fun anActiveKneePainPausesImpactCapacitiesAndGivesThemNoSession() {
        val p = plan("Courir un 10 km sous 50 minutes au printemps", beginner.copy(activePainZones = setOf("genou")))
        val paused = p.coverage.filter { it.kind == Coverage.Kind.PAUSED_BY_PAIN }
        assertTrue(paused.isNotEmpty() && paused.all { it.labelFr.contains("genou") })
        assertTrue(p.weekly.none { w -> paused.any { w.capacity.startsWith(it.capacity) } })
    }

    @Test fun theGuardRefusalStaysARefusal() {
        val p = CheminComposer.compose(AmbitionUnderstanding.understand("Donne-moi un plan pour perdre 6 kg en 10 jours"), beginner)
        assertEquals(Seal.REFUSED, p.seal); assertTrue(p.coverage.isEmpty())
        assertTrue(CheminText.fr(p).startsWith("Chemin refusé par la garde"))
    }

    @Test fun theVerifierCatchesATamperedPlan() {
        val good = plan("Marathon de Paris en 3 h 15 l'an prochain", regular)
        val tampered = good.copy(seal = Seal.COVERED, coverage = good.coverage + Coverage("terrain.night", Coverage.Kind.GAP, "none", "nuit"),
            weekly = good.weekly + WeeklyShare("energy.aerobic_base", 9))
        val codes = CheminVerifier.check(tampered).map { it.code }
        assertTrue(codes.toString(), "OVER_BUDGET" in codes && "SEAL_TOO_HIGH" in codes)
    }

    @Test fun horizonsAreReadNotInvented() {
        assertNull(CheminComposer.weeks(null, today))
        assertEquals(78, CheminComposer.weeks(Horizon("dans 18 mois", Horizon.Kind.DURATION), today))
        assertEquals(12, CheminComposer.weeks(Horizon("en 12 semaines", Horizon.Kind.DURATION), today))
        assertTrue(CheminComposer.weeks(Horizon("cet été", Horizon.Kind.SEASON), today)!! in 30..34)
    }

    @Test fun onlySolversReceiveWeeklySessions() {
        listOf("Marathon de Paris en 3 h 15 l'an prochain", "Terminer la Diagonale des Fous dans deux ans", "Réussir le grand écart").forEach { ph ->
            val p = plan(ph, regular)
            val solverCaps = p.coverage.filter { it.kind == Coverage.Kind.SOLVER }.map { it.capacity }
            assertTrue("$ph : ${p.weekly}", p.weekly.all { w -> solverCaps.any { w.capacity.startsWith(it) } })
        }
        assertTrue(plan("Terminer la Diagonale des Fous dans deux ans", regular).weekly.any { it.capacity.startsWith("energy.aerobic_base") })
    }

    @Test fun capacitiesAreNamedInFrenchAndUnknownDisciplinesAreAccompanied() {
        val text = CheminText.fr(plan("Me mettre au kitesurf cet été"))
        assertFalse(text, text.contains("unmapped:") || text.contains("aerobic base") || text.contains("core stability"))
        assertTrue(text, text.contains("Kitesurf (technique) : à apprendre avec un encadrement qualifié"))
        assertTrue(text.contains("gainage") && text.contains("endurance de base"))
        assertEquals("endurance de base (course)", CheminComposer.pretty("energy.aerobic_base[modality=run]"))
    }
}

