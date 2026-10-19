package com.programmesport

import com.programmesport.SportReasons.Action
import com.programmesport.SportReasons.Code
import com.programmesport.SportReasons.ReferenceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * CW-ENGINES-002 — codes rares : chaque test exécute le MOTEUR RÉEL sur des entrées de
 * moteur ordinaires (activités, douleurs, matériel, tests, réglages) et vérifie la cause
 * typée, l'alternative, la référence, les inconnues restées nulles et la correspondance avec
 * la phrase historique (même index que les chaînes du rapport).
 *
 * Les scénarios sont des entrées de moteur pures : ils sont portables vers toute autre
 * représentation typée (seules les assertions sur `Reason` dépendent de SportReasons).
 * Les valeurs attendues sont lues dans le moteur ou le catalogue, jamais inventées.
 *
 * Classement des 19 codes : docs/evidence/cw-engines-002/rare-codes.md.
 */
class CwEngines002RareCodesTest {
    private val S = CwEngines002Scenarios
    private val pack = S.pack
    private val NOW = S.NOW
    private val DAY = S.DAY

    private fun req(kind: SessionKind, minutes: Int, focus: SessionFocus? = null, bodyweightOnly: Boolean = false, sessionEquipment: Set<String> = emptySet()) =
        SessionOnDemandRequest(kind = kind, minutes = minutes, bodyweightOnly = bodyweightOnly, focus = focus, sessionEquipment = sessionEquipment, at = NOW)

    private fun propose(input: Input, r: SessionOnDemandRequest, p: Pack = pack, tests: List<TestResult> = emptyList()) =
        SessionOnDemand.proposeExplained(p, input, NOW, r, tests).also { x ->
            assertEquals("une raison par refus historique, même ordre", x.proposal.blockers, x.refusals.map { it.legacyText })
            assertEquals("une raison par avis historique, même ordre", x.proposal.notices, x.notices.map { it.legacyText })
        }

    private fun hyrox(input: Input) = HyroxPrograms.explain(pack, input, NOW).also { x ->
        assertEquals(x.report.blockers, x.refusals.map { it.legacyText })
        assertEquals(x.report.notes, x.notices.map { it.legacyText })
    }

    private fun run(input: Input, tests: List<TestResult>, kind: RunSessionsOnDemand.Kind, minutes: Int = 60) =
        RunSessionsOnDemand.explain(pack, input, tests, NOW, kind, minutes).also { x ->
            assertEquals(x.report.blockers, x.refusals.map { it.legacyText })
            assertEquals(x.report.notices, x.notices.map { it.legacyText })
        }

    // ---------------------------------------------------------------- atteignables

    @Test fun SessionEquipmentNoneInCatalogAndFocusNotCovered() {
        val x = propose(S.input(), req(SessionKind.STRENGTH, 45, SessionFocus.PULL, sessionEquipment = setOf("unknown_eq")))
        val none = x.notices.single { it.code == Code.SESSION_EQUIPMENT_NONE_IN_CATALOG }
        assertEquals(SportReasons.Kind.ADJUSTMENT, none.code.kind)
        assertEquals(listOf("unknown_eq"), none.facts.equipmentIds)
        assertTrue(x.notices.any { it.code == Code.EQUIPMENT_UNKNOWN_TO_CATALOG && it.facts.equipmentIds == listOf("unknown_eq") })
        val focus = x.refusals.single { it.code == Code.FOCUS_NOT_COVERED }
        assertEquals(SessionFocus.PULL, focus.facts.focus)
        assertEquals("aucun matériel effectif : la sélection de séance ne contient aucun id du catalogue", emptyList<String>(), focus.facts.equipmentIds)
        assertEquals(Action.WIDEN_EQUIPMENT, focus.alternative?.action)
        assertTrue(focus.legacyText.contains("(aucun)"))
        assertNull(x.proposal.plan)
    }

    @Test fun BodyweightOnlyConflictFromAWeightedHistoryLoad() {
        // Squat réalisé avec des haltères de 10 kg confirmés : la charge connue (PAIR) n'est pas
        // une charge au poids du corps ; aucune variante « équivalente » n'est inventée.
        val load = Load(LoadKind.PAIR, 10.0, "dumbbells")
        val equipment = pack.equipment.map { if (it.id == "dumbbells") it.copy(confirmed = true, values = listOf(10.0)) else it.copy(confirmed = true) }
        val x = propose(S.input(listOf(S.strength("sqw", "squat", 2, 10, load = load)), equipment = equipment), req(SessionKind.STRENGTH, 45, bodyweightOnly = true))
        val r = x.refusals.single()
        assertEquals(Code.BODYWEIGHT_ONLY_CONFLICT, r.code)
        assertEquals("squat", r.facts.exerciseId)
        assertTrue(pack.exercises.first { it.id == "squat" }.equipment.isEmpty())
        assertNull(r.alternative)
        assertNull(x.proposal.plan)
        // Contre-épreuve : sans « sans matériel », la même séance est proposée à la charge connue.
        val ok = propose(S.input(listOf(S.strength("sqw", "squat", 2, 10, load = load)), equipment = equipment), req(SessionKind.STRENGTH, 45))
        assertTrue(ok.proposal.plan!!.plan.steps.any { it.exercise == "squat" && it.load == load })
    }

    @Test fun HardStepRemovedForRecovery() {
        val goal = S.goal("gp", "push")
        val input = S.input(listOf(S.strength("pu10", "pushup", 10, 8)), goals = listOf(goal))
        val recovery = CoachRecovery.review(pack, input, goal, NOW)
        assertTrue(recovery.blocksHardWork)
        val x = propose(input, req(SessionKind.STRENGTH, 45))
        val r = x.notices.single { it.code == Code.HARD_STEP_REMOVED_FOR_RECOVERY }
        assertEquals("pushup", r.facts.exerciseId)
        assertEquals(Block.MAIN, r.facts.block)
        assertEquals(listOf("gp"), r.facts.goalIds)
        assertEquals(recovery.stage, r.facts.recoveryStage)
        assertNotNull(r.facts.stepId)
        val plan = x.proposal.plan!!.plan
        assertFalse(plan.steps.any { it.id == r.facts.stepId })
        assertFalse(plan.steps.any { it.hard && it.exercise == "pushup" })
    }

    @Test fun PainStepRemovedBecauseTheDirectReplacementLoadIsUnknown() {
        val x = propose(S.input(listOf(S.strength("pl", "pullup", 2, 5)), pain = listOf(S.pain("pw", "poignet"))), req(SessionKind.STRENGTH, 45))
        val r = x.notices.single { it.code == Code.PAIN_STEP_REMOVED_REPLACEMENT_LOAD_UNKNOWN }
        assertEquals("pullup", r.facts.exerciseId)
        assertEquals("low_row", r.facts.replacementExerciseId)
        assertTrue("le remplaçant exige du matériel : charge à reconstruire", pack.exercises.first { it.id == "low_row" }.equipment.isNotEmpty())
        assertEquals(listOf("pw"), r.facts.painIds)
        assertEquals(listOf("poignet"), r.facts.bodyZones)
        assertEquals(Block.MAIN, r.facts.block)
        val steps = x.proposal.plan!!.plan.steps
        assertFalse(steps.any { it.id == r.facts.stepId || it.exercise == "pullup" || it.exercise == "low_row" })
    }

    private fun skiErg(hoursAgo: Long): Activity {
        val at = NOW - hoursAgo * 3_600_000L
        return Activity("ski$hoursAgo", "multisport", at, "Europe/Paris", duration = 1800, sources = listOf(Source(Origin.MANUAL, "fixture", at = at)),
            sets = (1..4).map { n -> SetResult("ski$hoursAgo-$n", "ski$hoursAgo-main", "skierg", Block.MAIN, n, at, Load(LoadKind.BODYWEIGHT), seconds = 240, rpe = 9.0, techniqueOk = true) },
            planned = mapOf("skierg" to 4))
    }

    @Test fun AnatomicalLoadHighWhenAnotherDisciplineLoadedTheZonesOfTheHardSteps() {
        // SkiErg difficile il y a 6 h : épaule et poignet chargés, sans toucher les qualités
        // poussée/tirage (aucun refus d'espacement) ; la séance du jour contient des étapes
        // difficiles (pompes, tractions) sur ces zones.
        val history = listOf(skiErg(6), S.strength("pp", "pushup", 3, 8), S.strength("pl", "pullup", 3, 5))
        val input = S.input(history, goals = listOf(S.goal("g", "push")))
        val x = propose(input, req(SessionKind.STRENGTH, 45))
        val r = x.refusals.single()
        assertEquals(Code.ANATOMICAL_LOAD_HIGH, r.code)
        assertEquals(Action.REQUEST_MOBILITY, r.alternative?.action)
        val loaded = AnatomicalLoad.review(pack, input, NOW).zones.filter { it.score >= 1.0 }.map { it.zone }.toSet()
        val hardZones = listOf("pushup", "pullup").flatMap { id -> pack.exercises.first { it.id == id }.zones }.toSet()
        assertEquals((hardZones intersect loaded), r.facts.bodyZones.toSet())
        assertTrue(r.facts.bodyZones.isNotEmpty())
        assertTrue(r.facts.bodyZones.all { z -> BodyLocation.zones.getValue(z) in r.legacyText })
        assertNull(x.proposal.plan)
        // Contre-épreuves : sans la séance SkiErg, séance proposée ; la mobilité reste possible.
        assertNotNull(propose(S.input(history.drop(1), goals = listOf(S.goal("g", "push"))), req(SessionKind.STRENGTH, 45)).proposal.plan)
        assertFalse(propose(input, req(SessionKind.MOBILITY, 20)).refusals.any { it.code == Code.ANATOMICAL_LOAD_HIGH })
    }

    @Test fun StationExcludedAndNoStationCompatible() {
        val pains = listOf(S.pain("a", "epaule"), S.pain("b", "genou"), S.pain("c", "hanche"), S.pain("d", "thorax"))
        val x = hyrox(S.input(S.history, goals = listOf(S.hybridGoal), pain = pains))
        val r = x.refusals.single()
        assertEquals(Code.NO_STATION_COMPATIBLE, r.code)
        assertEquals(listOf("gh"), r.facts.goalIds)
        assertEquals(Action.WIDEN_EQUIPMENT, r.alternative?.action)
        val excluded = x.notices.filter { it.code == Code.STATION_EXCLUDED }
        assertTrue(excluded.isNotEmpty())
        excluded.forEach { e ->
            val ex = pack.exercises.first { it.id == e.facts.exerciseId }
            assertEquals("hyrox-station-${ex.id}", e.facts.stepId)
            assertNotNull(e.facts.detail)
            assertTrue(e.legacyText == "${ex.fr} : station écartée (${e.facts.detail}).")
            assertTrue(pains.any { p -> BodyLocation.affects(p.zone, ex.zones) })
        }
        assertNull(x.report.plan)
    }

    @Test fun RecoveryReducesHybridIsSaidWhenTheReducedSessionCannotBeBuilt() {
        // Conditionnel : la cause « reprise » n'est visible que si la séance réduite échoue
        // (sinon elle reste un bloqueur interne et l'avis HYBRID_VOLUME_CAPPED la porte).
        val history = listOf(S.activity("r10", "run", 10.0, 45), S.strength("b10", "burpee", 10, 8, rir = 4))
        val pains = listOf("epaule", "genou", "hanche", "thorax", "cheville").mapIndexed { i, z -> S.pain("p$i", z) }
        val input = S.input(history, goals = listOf(S.hybridGoal), pain = pains)
        val recovery = CoachRecovery.review(pack, input, S.hybridGoal, NOW)
        val x = hyrox(input)
        assertEquals(listOf(Code.RECOVERY_REDUCES_HYBRID, Code.NO_STATION_COMPATIBLE), x.refusals.map { it.code })
        val r = x.refusals.first()
        assertEquals(recovery.volumePercent, r.facts.percent)
        assertEquals(recovery.gapDays, r.facts.gapDays)
        assertEquals(recovery.stage, r.facts.recoveryStage)
        assertEquals(listOf("gh"), r.facts.goalIds)
        assertEquals("${recovery.stage} : séance hybride réduite, sans station difficile ni sprint.", r.legacyText)
        // Même reprise sans douleur : séance proposée, la cause passe par l'avis plafonné.
        val ok = hyrox(S.input(history, goals = listOf(S.hybridGoal)))
        assertNotNull(ok.report.plan)
        assertTrue(ok.refusals.isEmpty())
        assertEquals(recovery.volumePercent, ok.notices.single { it.code == Code.HYBRID_VOLUME_CAPPED }.facts.percent)
    }

    private fun cooper(distanceM: Double, daysAgo: Long): TestResult {
        val p = pack.tests.first { it.id == "cooper_720" }
        val at = NOW - daysAgo * DAY
        return TestResult("c-$at", p.id, distanceM, at, true, true, context = "standardized", version = p.version, attempt = "c-$at",
            conditions = BenchmarkConditions("Piste mesurée", warmupDose = 1, course = BenchmarkCourse("track", true, true, 300, 420), sound = false, audioVersion = null),
            seconds = 720.0, distanceM = distanceM)
    }

    @Test fun RunZonesFromCooperEstimateIsUnreachableByProductPolicy() {
        // Consolidation canonique : politique Android (programme-sport 15a15423) — un Cooper ne
        // dérive aucune zone. Le code reste déclaré (compatibilité des contrats), il devient
        // inatteignable par décision produit ; le Cooper reste exposé comme référence liée.
        val test = cooper(2600.0, 3)
        assertNull(RunTrainingZones.fromCooper(2600.0, test.at))
        val x = run(S.input(S.history), listOf(test), RunSessionsOnDemand.Kind.THRESHOLD)
        assertNull(x.report.plan)
        assertFalse(x.notices.any { it.code == Code.RUN_ZONES_FROM_COOPER_ESTIMATE })
        val missing = x.refusals.single { it.code == Code.RUN_REFERENCE_MISSING }
        assertEquals(ReferenceKind.COOPER_ESTIMATE, missing.facts.reference?.kind)
        assertEquals(test.id, missing.facts.reference?.id)
        assertEquals(test.at, missing.facts.reference?.at)
        assertTrue(missing.legacyText.contains("La conversion Cooper en zones n\u2019est pas qualifi\u00e9e"))
        // Contre-épreuve : un Luc Léger complet ouvre les zones, Cooper présent ou non.
        val both = run(S.input(S.history), listOf(test, S.leger()), RunSessionsOnDemand.Kind.THRESHOLD)
        assertNotNull(both.report.plan)
        assertFalse(both.notices.any { it.code == Code.RUN_ZONES_FROM_COOPER_ESTIMATE })
        assertTrue(both.notices.any { it.code == Code.RUN_ZONES_FROM_LEGER })
    }

    private fun burpeeSession(id: String, daysAgo: Double, reps: Int, rir: Int): Activity {
        val at = NOW - (daysAgo * DAY).toLong()
        val target = Step("$id-main", "burpee", Block.MAIN, 3, reps = reps, rest = 75, rir = 4, tempo = "2 / 1 / 2", instruction = "Burpee", purpose = "Station")
        return Activity(id, "hyrox", at, "Europe/Paris", duration = 1800, sources = listOf(Source(Origin.MANUAL, "fixture", at = at)),
            sets = (1..3).map { n -> SetResult("$id-$n", "$id-main", "burpee", Block.MAIN, n, at, Load(LoadKind.BODYWEIGHT), reps = reps, rir = rir, techniqueOk = true) },
            targets = listOf(target), planned = mapOf("$id-main" to 3))
    }

    @Test fun StationDoseFromReferenceAndRepsProgression() {
        // Une exposition complète (prescription d'origine, toutes les séries, technique, marge) :
        // la dose réalisée devient la dose — sans progression.
        val one = hyrox(S.input(listOf(S.activity("r2", "run", 2.0, 45), burpeeSession("b1", 2.0, 8, 4)), goals = listOf(S.hybridGoal)))
        val dose = one.notices.single { it.code == Code.STATION_DOSE_FROM_REFERENCE }
        assertEquals("burpee", dose.facts.exerciseId)
        assertEquals(ReferenceKind.EXERCISE_EXPOSURE, dose.facts.reference?.kind)
        assertEquals("b1", dose.facts.reference?.id)
        assertEquals(NOW - 2 * DAY, dose.facts.reference?.at)
        assertEquals(8, dose.facts.reps)
        assertEquals(8, one.report.plan!!.steps.single { it.id == dose.facts.stepId }.reps)
        assertFalse(one.notices.any { it.code == Code.STATION_REPS_PROGRESSION })
        // Deux expositions complètes comparables réussies avec la marge : progression des répétitions.
        val two = hyrox(S.input(listOf(S.activity("r2", "run", 1.0, 45), burpeeSession("b1", 4.0, 8, 4), burpeeSession("b2", 2.0, 8, 4)), goals = listOf(S.hybridGoal)))
        val prog = two.notices.single { it.code == Code.STATION_REPS_PROGRESSION }
        assertEquals("burpee", prog.facts.exerciseId)
        assertEquals(listOf("b1", "b2"), prog.facts.evidenceIds)
        val step = two.report.plan!!.steps.single { it.id == prog.facts.stepId }
        assertEquals(step.reps, prog.facts.reps)
        assertTrue(step.reps!! > 8)
        assertEquals("b2", two.notices.single { it.code == Code.STATION_DOSE_FROM_REFERENCE }.facts.reference?.id)
        // Contre-épreuve : marge insuffisante (RIR 1) : pas de référence, dose par défaut.
        val tired = hyrox(S.input(listOf(S.activity("r2", "run", 1.0, 45), burpeeSession("b1", 4.0, 8, 1), burpeeSession("b2", 2.0, 8, 1)), goals = listOf(S.hybridGoal)))
        assertFalse(tired.notices.any { it.code == Code.STATION_REPS_PROGRESSION || it.code == Code.STATION_DOSE_FROM_REFERENCE })
    }

    @Test fun PlanInvalidOnlyWithAnInvalidEasyPaceSetting() {
        // Conditionnel : allure facile déclarée à 0 (réglage invalide) ; sans allure : EASY_PACE_MISSING.
        val h = hyrox(S.input(S.history, goals = listOf(S.hybridGoal), settings = Settings(easyPace = 0)))
        val r = h.refusals.single()
        assertEquals(Code.PLAN_INVALID, r.code)
        assertEquals("Allure manquante", r.facts.detail)
        assertEquals("Séance hybride invalide : Allure manquante", r.legacyText)
        assertEquals(listOf("gh"), r.facts.goalIds)
        val e = run(S.input(S.history, settings = Settings(easyPace = 0)), emptyList(), RunSessionsOnDemand.Kind.EASY, 30)
        val re = e.refusals.single()
        assertEquals(Code.PLAN_INVALID, re.code)
        assertEquals("Allure manquante", re.facts.detail)
        assertEquals(RunSessionsOnDemand.Kind.EASY, re.facts.runKind)
        assertFalse(hyrox(S.input(S.history, goals = listOf(S.hybridGoal), settings = Settings())).refusals.any { it.code == Code.PLAN_INVALID })
    }

    @Test fun NoTemplateOnlyWithAPackMissingItsReferenceTemplate() {
        // Conditionnel : le pack livré contient foundation et mobility ; seul un pack amputé y mène.
        assertTrue(pack.templates.any { it.id == "foundation" } && pack.templates.any { it.id == "mobility" })
        val noMobility = pack.copy(templates = pack.templates.filter { it.id != "mobility" })
        val m = propose(S.input(S.history), req(SessionKind.MOBILITY, 20), noMobility).refusals.single()
        assertEquals(Code.NO_TEMPLATE, m.code)
        assertEquals("mobility", m.facts.sport)
        val noFoundation = pack.copy(templates = pack.templates.filter { it.id != "foundation" })
        val f = propose(S.input(S.history), req(SessionKind.STRENGTH, 45), noFoundation).refusals.single()
        assertEquals(Code.NO_TEMPLATE, f.code)
        assertEquals("strength", f.facts.sport)
        assertNull(f.alternative)
        assertFalse(propose(S.input(S.history), req(SessionKind.MOBILITY, 20)).refusals.any { it.code == Code.NO_TEMPLATE })
    }

    // ------------------------------------------------- inaccessibles : contre-épreuves

    @Test fun RecoveryExplanationIsUnreachableBecauseTheReturnPercentNeverFallsBelow70() {
        // HyroxPrograms : `blocksHardWork && returnPercent < 70` ; CoachRecovery ne rend que
        // 70, 80, 90, 100 ou null (→ 100). Balayage des écarts et des épisodes de reprise.
        val seen = mutableSetOf<Int?>()
        for (gap in 0..120) for (resumed in 0..3) {
            val acts = mutableListOf(S.activity("old", "run", gap.toDouble() + resumed, 45), S.strength("oldb", "burpee", gap.toLong() + resumed, 8, rir = 4))
            (1..resumed).forEach { k -> acts += S.activity("new$k", "run", (resumed - k).toDouble() + 0.5, 30) }
            val input = S.input(acts, goals = listOf(S.hybridGoal))
            seen += CoachRecovery.review(pack, input, S.hybridGoal, NOW).volumePercent
            val x = HyroxPrograms.explain(pack, input, NOW)
            assertFalse((x.refusals + x.notices).any { it.code == Code.RECOVERY_EXPLANATION })
        }
        assertTrue("balayage représentatif", seen.containsAll(listOf(70, 100)))
        assertTrue(seen.filterNotNull().all { it >= 70 })
    }

    private fun kbSession(id: String, daysAgo: Double, target: Step): Activity {
        val at = NOW - (daysAgo * DAY).toLong()
        val t = target.copy(id = "$id-main")
        return Activity(id, "hyrox", at, "Europe/Paris", duration = 1800, sources = listOf(Source(Origin.MANUAL, "fixture", at = at)),
            sets = (1..t.sets).map { n -> SetResult("$id-$n", t.id, t.exercise, Block.MAIN, n, at, t.load, reps = t.reps, rir = t.rir, techniqueOk = true) },
            targets = listOf(t), planned = mapOf(t.id to t.sets))
    }

    @Test fun StationLoadProgressionIsUnreachableBecauseOnlyASingleConfirmedValueBecomesAStationLoad() {
        val base = listOf(S.activity("r1", "run", 1.0, 45), burpeeSession("b1", 2.0, 8, 4))
        fun eq(values: List<Double>, min: Double? = null, max: Double? = null) =
            pack.equipment.map { if (it.id == "kettlebell") it.copy(confirmed = true, values = values, minKg = min, maxKg = max) else it.copy(confirmed = false) }
        val single = eq(listOf(20.0))
        val first = hyrox(S.input(base, goals = listOf(S.hybridGoal), equipment = single))
        val station = first.report.plan!!.steps.single { it.exercise == "kb_swing" }
        // Deux séances comparables réussies à la prescription exacte de la station.
        val history = base + kbSession("k1", 4.0, station) + kbSession("k2", 3.0, station)
        val x = hyrox(S.input(history, goals = listOf(S.hybridGoal), equipment = single))
        assertTrue(x.report.plan!!.steps.any { it.exercise == "kb_swing" })
        assertFalse(x.notices.any { it.code == Code.STATION_LOAD_PROGRESSION })
        val inventory = single.first { it.id == "kettlebell" }
        val held = Progression.advise(station, history, inventory, NOW, false, pack.policy)
        assertFalse(held.changed)
        assertEquals("Cible réussie ; aucun palier supérieur confirmé dans le matériel.", held.reason)
        // La règle progresserait avec un palier suivant dans la limite de saut (Policy.maxLoadJump)…
        assertTrue(Progression.advise(station, history, inventory.copy(values = listOf(20.0, 22.0)), NOW, false, pack.policy).changed)
        // …mais deux valeurs ne font pas une charge de station (valeur unique exigée) ;
        assertFalse(hyrox(S.input(history, goals = listOf(S.hybridGoal), equipment = eq(listOf(20.0, 22.0)))).report.plan!!.steps.any { it.exercise == "kb_swing" })
        // et une plage confirmée garde la charge (bornes sans paliers).
        val range = eq(emptyList(), 20.0, 24.0)
        val r = hyrox(S.input(history, goals = listOf(S.hybridGoal), equipment = range))
        assertEquals(station.load, r.report.plan!!.steps.single { it.exercise == "kb_swing" }.load)
        assertFalse(r.notices.any { it.code == Code.STATION_LOAD_PROGRESSION })
        val rangeAdvice = Progression.advise(station, history, range.first { it.id == "kettlebell" }, NOW, false, pack.policy)
        assertFalse(rangeAdvice.changed)
        assertTrue(rangeAdvice.reason.startsWith("Charge conservée : les bornes du matériel"))
    }

    @Test fun RunKindNotPrescribableIsUnreachableBecauseARefusedRunAlwaysCarriesItsCause() {
        val kinds = RunSessionsOnDemand.Kind.values().filter { it != RunSessionsOnDemand.Kind.EASY }
        var refused = 0
        for (c in S.contexts) for (k in kinds) for (m in listOf(30, 60)) {
            val r = SessionOnDemandRequest(kind = SessionKind.RUN, minutes = m, runKind = k, at = NOW)
            val x = SessionOnDemand.proposeExplained(pack, c.input, NOW, r, c.tests)
            assertFalse("${c.id}/$k/$m", x.refusals.any { it.code == Code.RUN_KIND_NOT_PRESCRIBABLE })
            if (x.refusals.any { it.code == Code.GUIDANCE_EASY_RUN_AVAILABLE }) {
                refused++
                assertTrue("${c.id}/$k/$m : une cause réelle précède l'alternative", x.refusals.size >= 2)
            }
        }
        assertTrue(refused > 0)
    }

    @Test fun PainSubstitutionIsUnreachableWithTheCurrentCatalogue() {
        // Une substitution n'est comparable que d'un exercice au poids du corps vers un remplaçant
        // SANS matériel ; dans le catalogue actuel, aucun remplaçant direct ne l'est hors des
        // zones douloureuses. Ce test échouera — et le code deviendra atteignable — dès que le
        // catalogue gagnera un tel remplaçant.
        val all = pack.equipment.map { it.copy(confirmed = true) }
        var substitutions = 0
        for (ex in pack.exercises.filter { it.direct.isNotEmpty() }) for (zone in BodyLocation.zones.keys) {
            val step = Step("s-${ex.id}", ex.id, Block.MAIN, 3, reps = 8, rest = 90, rir = 2, instruction = "x", purpose = "y")
            val sub = PlateauResponse.substitution(pack, step, listOf(S.pain("p", zone)), all, NOW) ?: continue
            substitutions++
            assertFalse("${ex.id}/$zone → ${sub.toExercise}", sub.loadComparable)
        }
        assertTrue("des substitutions existent, toutes à charge à reconstruire", substitutions > 0)
        for (zone in BodyLocation.zones.keys) {
            val x = propose(S.input(S.history + S.strength("pl", "pullup", 2, 5), pain = listOf(S.pain("p", zone))), req(SessionKind.STRENGTH, 45))
            assertFalse(zone, x.notices.any { it.code == Code.PAIN_SUBSTITUTION })
        }
    }
}
