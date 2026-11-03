package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.PathSeal
import org.junit.Assert.*
import org.junit.Test

/**
 * Le Chemin — C7 « Boucle de révision » : rejeu de douze semaines synthétiques (critère de
 * réception du plan directeur §7) : chaque révision a sa cause exacte ; une donnée isolée ne
 * déclenche rien ; des progrès réellement démontrés rouvrent l'examen ; une disponibilité réduite
 * ou une douleur recompose ; une correction retire la conclusion devenue injustifiée ; une
 * adoption après nouveau changement est refusée. Aucune donnée personnelle.
 */
class CheminC7ReplayTest {
    private val pack = ContentPack.load()
    private val day = 86_400_000L
    private val t0 = 1_800_000_000_000L
    private val ambitions = listOf(
        AmbitionUnderstanding.understand("Je veux courir 10 km en moins de 50 minutes."),
        AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation."),
    )

    private fun selections(): Map<String, CapacitySelection> {
        val p = pack.tests.single { it.id == "hang_max" }
        return mapOf("a1/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance", scopeId = com.programmesport.chemin.c4.PathMethods.HANG_SCOPE,
            metric = p.metric, conditions = mapOf("protocol" to p.id, "protocol_version" to p.version, "load" to "bodyweight", "grip" to "pronation")))
    }

    /**
     * Une tentative : `key` unique (une nouvelle tentative a un nouvel identifiant, une correction
     * garde le même) — exactement la grammaire du journal canonique attendue par C4
     * (attempt == id ; deux valeurs différentes d'un même identifiant sont une contradiction).
     */
    private fun reference(protocol: String, value: Double, at: Long, key: String = "SYNTHETIC-$protocol"): TestResult {
        val p = pack.tests.single { it.id == protocol }
        val hang = protocol == "hang_max"
        return TestResult(key, protocol, value, at, true, true, context = "standardized", version = p.version,
            attempt = key, conditions = BenchmarkConditions("pronation", warmupDose = 1,
                course = if (hang) null else BenchmarkCourse("road", true, true, 300, 390)),
            seconds = value, distanceM = p.guided!!.distanceM, lowerIsBetter = !hang)
    }

    private fun easyRun(id: String, at: Long, minutes: Long = 45) =
        Activity(id, "run", at, "UTC", duration = minutes * 60, distanceM = 6000.0, rpe = 4.0,
            sources = listOf(Source(Origin.MANUAL, "synthetic", at = at)))

    private fun journal(at: Long, tests: List<TestResult>, activities: List<Activity> = emptyList(),
                        pain: List<Pain> = emptyList(), observations: List<Observation> = emptyList(),
                        weeklyMinutes: Map<Int, Int> = (1..7).associateWith { 180 }): SelfJournal =
        SelfJournal(Input(activities, emptyList(), pain, pack.equipment.map { it.copy(confirmed = true) },
            Settings(easyPace = 390, timeZoneId = "UTC", weeklyMinutes = weeklyMinutes)),
            observations = observations, tests = tests)

    private fun weekNow(week: Int) = t0 + week * 7 * day

    private fun heldPath(at: SelfJournal, selection: Map<String, CapacitySelection>) =
        com.programmesport.chemin.c4.CheminProjector.project(ambitions,
            com.programmesport.chemin.c4.PathFacts(pack, at, at.entries.firstOrNull()?.at ?: t0,
                JournalFingerprint.of(at), true), selection)

    private fun at(week: Int, days: Long) = weekNow(week) - (7 - days) * day

    @Test fun twelveWeeksOfRealFactsReviseWithExactCausesAndNeverOverreact() {
        val selection = selections()
        val baselineTests = listOf(reference("run_10k", 3600.0, t0 - 2 * day), reference("hang_max", 40.0, t0 - 2 * day))
        val s0 = journal(t0, baselineTests)
        // S0 : composition initiale du chemin (références présentes, budget 180 min/jour), puis adoption.
        val initial = PathRevisionComposer.propose(pack, s0, s0, ambitions, ambitions, null, t0, selection)
        assertEquals(PathRevisionKind.UNAVAILABLE, initial.decision)
        val path0 = com.programmesport.chemin.c4.CheminProjector.project(ambitions,
            com.programmesport.chemin.c4.PathFacts(pack, s0, t0, JournalFingerprint.of(s0), true), selection)
        assertFalse(path0.sessions.isEmpty())
        var held = path0 // le chemin détenu, adopté volontairement à S0
        val adoptedFingerprint = JournalFingerprint.of(s0)

        // S1 : une séance isolée modifie réellement la prescription C4 de reprise : examen volontaire, jamais progrès.
        val s1 = journal(weekNow(1), baselineTests, activities = listOf(easyRun("w1-run", at(1, 3))),
            observations = listOf(Observation("w1-weight", "weight", 82.4, "kg", at(1, 2), "UTC", Source(Origin.MANUAL, "Balance", at = at(1, 2)))))
        val afterSession = PathRevisionComposer.propose(pack, s0, s1, ambitions, ambitions, held, weekNow(1), selection)
        assertEquals("La prescription C4 a changé, sans preuve de progrès (why=${afterSession.whyFr})", PathRevisionKind.REVIEW, afterSession.decision)
        assertTrue(afterSession.changedSessions.isNotEmpty())
        assertTrue(afterSession.whyFr.any { it.contains("aucune progression") })
        assertSame(held, afterSession.current)
        assertFalse(afterSession.writes)

        // S2 : rien de nouveau : stable.
        val afterQuiet = PathRevisionComposer.propose(pack, s1, s1, ambitions, ambitions, held, weekNow(2), selection)
        assertEquals(PathRevisionKind.STABLE, afterQuiet.decision)

        // S3 : résultats comparables nouveaux (10 km en 3 300 s, suspension retentée à 40 s) :
        // examen ouvert, pas de décision automatique. Le journal garde les deux tentatives ;
        // C4 retient la plus récente, jamais une contradiction.
        val s3Tests = listOf(
            reference("run_10k", 3300.0, at(3, 4), key = "SYNTHETIC-run_10k-w3"),
            reference("hang_max", 40.0, at(3, 5), key = "SYNTHETIC-hang_max-w3")) + baselineTests
        val s3 = journal(weekNow(3), s3Tests, activities = s1.input.activities)
        val afterTest = PathRevisionComposer.propose(pack, s1, s3, ambitions, ambitions, held, weekNow(3), selection)
        assertEquals(PathRevisionKind.REVIEW, afterTest.decision)
        assertTrue(afterTest.causes.any { it.id.startsWith("test:") })
        assertTrue(afterTest.summaryFr, afterTest.summaryFr.contains("voici ce qui changerait"))

        // S4 : disponibilité réduite (180 → 120 min/jour) : recomposition expliquée, puis adoption.
        val s4 = journal(weekNow(4), s3Tests, activities = s3.input.activities, weeklyMinutes = (1..7).associateWith { 120 })
        val afterAvailability = PathRevisionComposer.propose(pack, s3, s4, ambitions, ambitions, held, weekNow(4), selection)
        assertEquals("why=${afterAvailability.whyFr}", PathRevisionKind.RECOMPOSE, afterAvailability.decision)
        assertTrue(afterAvailability.summaryFr, afterAvailability.summaryFr.contains("budgets quotidiens déclarés ont changé"))
        assertTrue(afterAvailability.recomposed != null)
        assertTrue(afterAvailability.unchangedSessionIds.isNotEmpty() || afterAvailability.changedSessions.isNotEmpty())
        held = afterAvailability.recomposed!! // adoption volontaire de la recomposition

        // S5 : douleur active avec restriction : les séances sont suspendues, le chemin est conservé.
        val pain = Pain("w5-pain", "knee", "left", 4, at(5, 2), "run", setOf("no_heavy"))
        val s5 = journal(weekNow(5), s3Tests, activities = s4.input.activities, pain = listOf(pain))
        val afterPain = PathRevisionComposer.propose(pack, s4, s5, ambitions, ambitions, held, weekNow(5), selection)
        assertEquals("why=${afterPain.whyFr}", PathRevisionKind.SAFETY_HOLD, afterPain.decision)
        assertTrue(afterPain.causes.single().id.startsWith("pain:"))
        assertTrue(afterPain.constraintsFr.any { it.contains("suspendue") || it.contains("suspendues") })
        assertTrue(afterPain.summaryFr.contains("douleur"))
        // La proposition n'est pas adoptée pendant la douleur : le chemin détenu reste celui de S4.

        // S6 : guérison déclarée : reprise normale, examen rouvert.
        val resolved = pain.copy(status = "resolved")
        val s6 = journal(weekNow(6), s3Tests, activities = s5.input.activities, pain = listOf(resolved))
        val afterRecovery = PathRevisionComposer.propose(pack, s5, s6, ambitions, ambitions, held, weekNow(6), selection)
        assertEquals("why=${afterRecovery.whyFr}", PathRevisionKind.REVIEW, afterRecovery.decision)
        assertTrue(afterRecovery.causes.any { it.id.startsWith("pain-resolved:") })

        // S7 : correction du résultat de suspension (même tentative, 40 → 36 s) et 10 km retenté :
        // la progression antérieure n'est plus affirmée, l'examen est rouvert.
        val s7Tests = s3Tests.map { if (it.id == "SYNTHETIC-hang_max-w3") reference("hang_max", 36.0, at(7, 2), key = it.id) else it } +
            listOf(reference("run_10k", 3300.0, at(7, 3), key = "SYNTHETIC-run_10k-w7"))
        val s7 = journal(weekNow(7), s7Tests, activities = s6.input.activities)
        val afterCorrection = PathRevisionComposer.propose(pack, s6, s7, ambitions, ambitions, held, weekNow(7), selection)
        assertEquals(PathRevisionKind.REVIEW, afterCorrection.decision)
        assertTrue(afterCorrection.causes.any { it.id.startsWith("corrected:") })

        // S8 : retrait des résultats de suspension : leurs conclusions deviennent injustifiées,
        // le chemin recalculé n'offre plus la séance de suspension.
        val s8Tests = s7Tests.filter { it.protocol != "hang_max" }
        val s8 = journal(weekNow(8), s8Tests, activities = s7.input.activities)
        val afterWithdrawal = PathRevisionComposer.propose(pack, s7, s8, ambitions, ambitions, held, weekNow(8), selection)
        assertEquals(PathRevisionKind.REVIEW, afterWithdrawal.decision)
        assertTrue(afterWithdrawal.causes.any { it.id.startsWith("withdrawn:") })
        assertTrue(afterWithdrawal.recomposed!!.sessions.none { it.methodId == "grip-dead-hang" })
        assertTrue(afterWithdrawal.changedSessions.any { it.methodId == "grip-dead-hang" && it.kind == DiffKind.REMOVED })

        // S9 : deux semaines de séances concordantes : le chemin suit sans surréagir.
        val s9Activities = s8.input.activities + listOf(easyRun("w9-a", at(9, 2)), easyRun("w9-b", at(9, 5)))
        val s9 = journal(weekNow(9), s8Tests, activities = s9Activities)
        val afterConcordant = PathRevisionComposer.propose(pack, s8, s9, ambitions, ambitions, held, weekNow(9), selection)
        assertTrue("séances concordantes : examen ou retrait, jamais un silence de recomposition",
            afterConcordant.decision == PathRevisionKind.REVIEW || afterConcordant.decision == PathRevisionKind.STABLE)

        // S10 : l'adoption est admissible tant que le journal n'a pas bougé…
        assertEquals(RevisionAdoption.Admissible, PathRevisionAdoption.review(afterWithdrawal, s8, afterWithdrawal.createdAt + 1000))
        // …puis refusée après le moindre changement (une séance de plus).
        val s11 = journal(weekNow(11), s8Tests, activities = s9Activities + easyRun("w11-run", at(11, 3)))
        val refused = PathRevisionAdoption.review(afterWithdrawal, s11, weekNow(11))
        assertTrue(refused is RevisionAdoption.Refused)
        assertTrue((refused as RevisionAdoption.Refused).whyFr.contains("recalculée"))
        // L'empreinte initialement adoptée diffère bien de l'empreinte actuelle : le chemin n'est jamais figé.
        assertNotEquals(adoptedFingerprint, JournalFingerprint.of(s11))
    }

    @Test fun decisionOrderPutsSafetyAndUnavailableFirst() {
        val selection = selections()
        val tests = listOf(reference("run_10k", 3600.0, t0 - 2 * day), reference("hang_max", 40.0, t0 - 2 * day))
        val base = journal(t0, tests)
        // Douleur + nouvelle disponibilité le même jour : la sécurité prime, la proposition le dit.
        val both = journal(t0 + day, tests, pain = listOf(Pain("p", "shoulder", "right", 3, t0, "hang", setOf("no_heavy"))),
            weeklyMinutes = (1..7).associateWith { 90 })
        val decision = PathRevisionComposer.propose(pack, base, both, ambitions, ambitions, heldPath(base, selection), t0 + day, selection)
        assertEquals(PathRevisionKind.SAFETY_HOLD, decision.decision)
        // Le document conserve honnêtement son budget insuffisant et son absence de séances.
        // Aucun fait nouveau n'en change le contenu : STABLE ne qualifie pas ce périmètre.
        val starved = journal(t0 + day, tests, weeklyMinutes = (1..7).associateWith { 10 })
        val emptyScope = PathRevisionComposer.propose(pack, starved, starved, ambitions, ambitions, heldPath(starved, selection), t0 + day, selection)
        assertEquals(PathRevisionKind.STABLE, emptyScope.decision)
        assertEquals(PathSeal.OUT_OF_SCOPE, emptyScope.current!!.seal)
        assertTrue(emptyScope.current!!.sessions.isEmpty())
        assertNull(emptyScope.recomposed)
        assertTrue(emptyScope.changedSessions.isEmpty())
        val noHeldPath = PathRevisionComposer.propose(pack, starved, starved, ambitions, ambitions, null, t0 + day, selection)
        assertEquals(PathRevisionKind.UNAVAILABLE, noHeldPath.decision)
    }

    @Test fun adoptionIsRefusedOnceTheJournalMovedAgain() {
        val selection = selections()
        val tests = listOf(reference("run_10k", 3600.0, t0 - 2 * day), reference("hang_max", 40.0, t0 - 2 * day))
        val before = journal(t0, tests)
        val after = journal(t0 + day, tests + reference("run_10k", 3500.0, t0, key = "SYNTHETIC-run_10k-b"))
        val proposal = PathRevisionComposer.propose(pack, before, after, ambitions, ambitions, heldPath(before, selection), t0 + day, selection)
        assertEquals("why=${proposal.whyFr} causes=${proposal.causes.map { it.id }}", PathRevisionKind.REVIEW, proposal.decision)
        assertEquals(RevisionAdoption.Admissible, PathRevisionAdoption.review(proposal, after, proposal.createdAt + 1000))
        val later = after.copy(observations = listOf(Observation("late", "weight", 81.0, "kg", t0 + day, "UTC", Source(Origin.MANUAL, "Balance", at = t0 + day))))
        val refused = PathRevisionAdoption.review(proposal, later, t0 + 2 * day)
        assertTrue(refused is RevisionAdoption.Refused)
    }
}
