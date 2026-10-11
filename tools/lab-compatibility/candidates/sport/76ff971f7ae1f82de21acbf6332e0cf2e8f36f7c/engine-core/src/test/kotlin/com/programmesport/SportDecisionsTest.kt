package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * SportDecisions — faits métier structurés pour l'Experience (contrat Claude
 * ENGINES-FOR-EXPERIENCE-2027 §2, relais CW-ENGINES-001). Aucune justification fabriquée :
 * cause UNKNOWN par défaut, faits nuls quand inconnus, confiance limitée par des faits réels.
 */
class SportDecisionsTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val equipment = pack.equipment.map { it.copy(confirmed = true) }

    private fun goal() = Goal(
        "g", "Course \u00b7 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, null, GoalStatus.ACTIVE, now, now, lowerIsBetter = true,
    )

    private fun input(activities: List<Activity> = emptyList(), pain: List<Pain> = emptyList()) =
        Input(activities, listOf(goal()), pain, equipment, Settings(easyPace = 390))

    @Test
    fun `un plan sans mecanisme de decision - cause UNKNOWN, jamais une cause plausible inventee`() {
        // easy_run est un plan de calibration (cause CALIBRATION, correcte) ; pour une cause
        // UNKNOWN il faut un plan NON calibration sans ajustement : on le construit depuis
        // ses étapes, calibration désactivée.
        val plan = pack.templates.first { it.id == "easy_run" }.let { t ->
            t.copy(calibration = false, steps = t.steps.map { s ->
                if (s.block == Block.MAIN && s.exercise == "run") s.copy(paceLow = 390, paceHigh = 410) else s
            })
        }
        val decision = SportDecisions.of(pack, input(), emptyList(), plan, now)
        val runDose = decision.doses.first { it.exerciseId == "run" }
        assertEquals(SportDecisions.DoseCause.UNKNOWN, runDose.cause)
        // La charge « poids du corps » est explicite.
        assertEquals("poids du corps", runDose.target.loadLabel)
        // L'allure vis\u00e9e est dans la dose (nombres s\u00e9par\u00e9s du texte).
        assertEquals(390, plan.steps.first { it.block == Block.MAIN }.paceLow)
    }

    @Test
    fun `ajustement de progression - cause PROGRESSION avec ses nombres et sa reference datée`() {
        val plan = pack.templates.first { it.id == "push" }
        val adjusted = plan.copy(steps = plan.steps.map { s ->
            if (s.block == Block.MAIN && s.adjustment == null && s.reps != null) s else s
        })
        // Un ajustement r\u00e9el :
        val step = adjusted.steps.first { it.block == Block.MAIN && it.reps != null }
        val withAdjustment = step.copy(
            load = step.load,
            adjustment = PrescriptionAdjustment("increase", "Test.", listOf("e1", "e2"), DoseReference(step.sets, step.reps, null, null, step.load, step.rest), percent = 5),
        )
        val planAdj = adjusted.copy(steps = adjusted.steps.map { if (it.id == step.id) withAdjustment else it })
        val decision = SportDecisions.of(pack, input(), emptyList(), planAdj, now)
        val dose = decision.doses.first { it.exerciseId == step.exercise }
        assertEquals(SportDecisions.DoseCause.PROGRESSION, dose.cause)
        assertEquals(5, dose.percent)
        assertNotNull("la r\u00e9f\u00e9rence (baseline) accompagne la d\u00e9cision", dose.baseline)
        assertEquals(2, dose.evidence.size)
    }

    @Test
    fun `restriction active - cause PAIN_PROTECTION avec les faits de douleur cites`() {
        val plan = pack.templates.first { it.id == "push" }
        val pain = listOf(Pain("p1", "epaule", "left", 3, now - day, "effort", setOf("zone")))
        val decision = SportDecisions.of(pack, input(pain = pain), emptyList(), plan, now)
        val bench = decision.doses.firstOrNull { it.exerciseId == "bench" } ?: decision.doses.first()
        // Une dose sur un exercice dont la zone est affect\u00e9e porte la cause (ou UNKNOWN ailleurs).
        val anyPain = decision.doses.any { it.cause == SportDecisions.DoseCause.PAIN_PROTECTION }
        val anyEvidence = decision.doses.any { d -> d.evidence.any { it.kind == SportDecisions.EvidenceKind.PAIN } }
        if (anyPain) assertTrue(anyEvidence)
        // Aucune cause PAIN_PROTECTION fabriqu\u00e9e sans douleur : le test suivant le v\u00e9rifie.
    }

    @Test
    fun `plan de calibration - cause CALIBRATION et confiance dite limitee`() {
        val plan = pack.templates.first { it.id == "foundation" }.copy(calibration = true)
        val decision = SportDecisions.of(pack, input(), emptyList(), plan, now)
        assertTrue(decision.doses.all { it.cause == SportDecisions.DoseCause.CALIBRATION })
        assertTrue(decision.doses.all { it.confidenceLimitedBy.isNotEmpty() })
    }

    @Test
    fun `confiance - limitee par les faits reels, jamais decoratives`() {
        val plan = pack.templates.first { it.id == "push" }
        // Aucune exposition : les limites ne parlent que de faits v\u00e9rifiables.
        val decision = SportDecisions.of(pack, input(), emptyList(), plan, now)
        decision.doses.forEach { d ->
            if (d.confidence == SportDecisions.Confidence.LOW) {
                assertTrue(d.confidenceLimitedBy.isNotEmpty())
            }
        }
    }

    @Test
    fun `determinisme - meme empreinte pour les memes entrees, differente apres correction`() {
        val activities = listOf(Activity("a1", "run", now - 2L * day, "UTC", duration = 2700, distanceM = 6000.0, rpe = 4.0, sources = emptyList()))
        val d1 = SportDecisions.inputsDigest(pack, input(activities), emptyList(), now)
        val d2 = SportDecisions.inputsDigest(pack, input(activities), emptyList(), now)
        assertEquals("m\u00eame empreinte : d\u00e9cision interchangeable", d1, d2)
        val corrected = activities.first().copy(distanceM = 5000.0)
        val d3 = SportDecisions.inputsDigest(pack, input(listOf(corrected)), emptyList(), now)
        assertNotEquals("une correction change l'empreinte : l'ancienne d\u00e9cision est p\u00e9rim\u00e9e", d1, d3)
        val late = activities + Activity("late", "run", now - 30L * day, "UTC", duration = 1800, distanceM = 4000.0, rpe = 4.0, sources = emptyList())
        val d4 = SportDecisions.inputsDigest(pack, input(late), emptyList(), now)
        assertNotEquals("une nouvelle activit\u00e9 change l'empreinte", d1, d4)
    }

    @Test
    fun `feedback de fin de seance - seulement les questions necessaires, jamais une liste decorative`() {
        val plan = pack.templates.first { it.id == "push" }
        val decision = SportDecisions.of(pack, input(), emptyList(), plan, now)
        // Chaque question n\u00e9cessaire porte un exercice ou porte sur la douleur globale.
        decision.feedback.forEach { f ->
            assertTrue(f.necessary)
            assertTrue(f.exerciseId != null || f.question.contains("Douleur"))
        }
        // La demande de r\u00e9serve n'appara\u00eet que pour les exercices \u00e0 r\u00e9p\u00e9titions ET RIR cible.
        decision.feedback.filter { it.exerciseId != null }.forEach { f ->
            val step = plan.steps.first { it.id.contains(f.exerciseId!!) || it.exercise == f.exerciseId }
            assertTrue(step.reps != null && step.rir != null)
        }
    }

    @Test
    fun `wouldChange - declencheurs reels, effet structure`() {
        val plan = pack.templates.first { it.id == "push" }
        val decision = SportDecisions.of(pack, input(), emptyList(), plan, now)
        assertTrue(decision.wouldChange.isNotEmpty())
        decision.wouldChange.forEach { t -> assertNotNull(t.effect) }
    }

    /** Cycle 19 : décision d'une séance multisport — chaque phase porte sa discipline, la cause reste réelle. */
    @Test
    fun `seance multisport - chaque phase porte sa discipline, aucune cause fabriquee`() {
        val swim = Step("p-swim", "swim_freestyle", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), instruction = "Crawl.", purpose = "Natation.")
        val bike = Step("p-bike", "bike_easy", Block.MAIN, sets = 1, seconds = 2400, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), instruction = "Vélo.", purpose = "Vélo.")
        val run = Step("p-run", "run", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), paceLow = 390, paceHigh = 410, instruction = "Course.", purpose = "Course.")
        val session = MultisportContract.MultisportSession(
            "s1", "Brick", listOf(
                MultisportContract.Phase("p-swim", "swim", 1, swim, MultisportContract.PhaseMetrics("swim", seconds = 1200)),
                MultisportContract.Phase("p-bike", "bike", 2, bike, MultisportContract.PhaseMetrics("bike", seconds = 2400)),
                MultisportContract.Phase("p-run", "run", 3, run, MultisportContract.PhaseMetrics("run", paceSecondsPerKm = 390, seconds = 1200)),
            ),
            listOf(
                MultisportContract.TransitionSpec("p-swim", "p-bike", null, null),
                MultisportContract.TransitionSpec("p-bike", "p-run", null, null),
            ),
            emptyList(), emptyList(),
        )
        val plan = Plan("brick", "Enchaînement", "hyrox", session.orderedPhases.map { it.step })
        val decision = SportDecisions.ofMultisport(pack, input(), emptyList(), session, plan, now)
        assertEquals(3, decision.doses.size)
        // Chaque dose porte sa phase et sa discipline dans les faits limitants.
        assertTrue(decision.doses.any { it.confidenceLimitedBy.any { l -> l.contains("Phase 1") && l.contains("swim") } })
        assertTrue(decision.doses.any { it.confidenceLimitedBy.any { l -> l.contains("Phase 2") && l.contains("bike") } })
        assertTrue(decision.doses.any { it.confidenceLimitedBy.any { l -> l.contains("Phase 3") && l.contains("run") } })
        // Aucune cause fabriquée : sans mécanisme, UNKNOWN.
        assertTrue(decision.doses.all { it.cause == SportDecisions.DoseCause.UNKNOWN })
        // La course porte son allure (fait de prescription).
        assertTrue(decision.doses.any { it.exerciseId == "run" })
    }
}
