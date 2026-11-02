package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class PersonalHyroxChainTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val goal = Goal("personal-hyrox", "Enchaînement personnel", "hybrid", "general_hybrid",
        null, "", 1.0, null, GoalStatus.ACTIVE, now, now)

    private fun input(
        settings: Settings = Settings(easyPace = 390),
        equipment: List<Equipment> = pack.equipment,
        pain: List<Pain> = emptyList(),
    ) = Input(
        activities = listOf(Activity("run-reference", "run", now - 86_400_000L, "UTC",
            duration = 1800, distanceM = 5000.0, rpe = 4.0, sources = emptyList())),
        goals = listOf(goal),
        pain = pain,
        equipment = equipment,
        settings = settings,
    )

    private fun equipment(id: String, kg: Double): List<Equipment> = pack.equipment.map { item ->
        if (item.id == id) item.copy(confirmed = true, values = listOf(kg), minKg = null, maxKg = null)
        else item.copy(confirmed = false)
    }

    private fun personal(input: Input, sequence: List<String>) =
        HyroxPrograms.explain(pack, input, now, goal.id, sequence)

    private fun mainSequence(plan: Plan): List<String?> =
        HyroxChain.of(plan).phases
            .filter { it.kind == HyroxChain.PhaseKind.RUN || it.kind == HyroxChain.PhaseKind.STATION }
            .map { it.exerciseId }

    private fun mainSequence(explained: HyroxPrograms.Explained): List<String?> =
        mainSequence(requireNotNull(explained.report.plan))

    @Test
    fun `chaine personnelle burpee garde ordre doses allure et transitions`() {
        val sequence = listOf("run", "burpee", "run")
        val explained = personal(input(), sequence)
        val plan = explained.report.plan
        assertNotNull(explained.report.blockers.toString(), plan)
        val completePlan = requireNotNull(plan)
        assertEquals(sequence, mainSequence(explained))
        assertEquals(sequence, mainSequence(completePlan))

        val runs = completePlan.steps.filter { it.block == Block.MAIN && it.exercise == "run" }
        assertEquals(2, runs.size)
        assertTrue(runs.all { it.paceLow == 390 && it.paceHigh == 410 })
        assertTrue(runs.all {
            explained.prescriptions.single { prescription -> prescription.stepId == it.id }.pace?.basis ==
                StepPrescriptions.PaceBasis.DECLARED_EASY_PACE
        })
        val station = completePlan.steps.single { it.block == Block.MAIN && it.exercise == "burpee" }
        assertEquals(10, station.reps)
        assertEquals(3, station.sets)
        assertEquals(75, station.rest)
        assertEquals(LoadKind.BODYWEIGHT, station.load.kind)
        assertTrue(station.load.label().contains("poids du corps"))
        val prescription = explained.prescriptions.single { it.exerciseId == "burpee" }
        assertEquals(StepPrescriptions.LoadConvention.BODYWEIGHT, prescription.load.convention)

        val chain = HyroxChain.of(explained)!!
        assertEquals(2, chain.transitions.size)
        assertTrue(chain.transitions.all { it.plannedSeconds == null && it.basis == null })
        assertTrue(completePlan.steps.map { it.block }.containsAll(
            listOf(Block.WARMUP, Block.MOBILITY, Block.CORE, Block.COOLDOWN),
        ))
        assertTrue(completePlan.reasons.any { it.contains("ne sont PAS extrapolés") })
    }

    @Test
    fun `chaine personnelle farmer garde ordre et convention kg par main`() {
        val sequence = listOf("run", "farmer", "run")
        val explained = personal(input(equipment = equipment("dumbbells", 12.0)), sequence)
        val plan = explained.report.plan
        assertNotNull(explained.report.blockers.toString(), plan)
        val completePlan = requireNotNull(plan)
        assertEquals(sequence, mainSequence(explained))

        val farmer = completePlan.steps.single { it.block == Block.MAIN && it.exercise == "farmer" }
        assertEquals(LoadKind.PAIR, farmer.load.kind)
        assertEquals(12.0, farmer.load.kg!!, 0.0)
        assertEquals("2 × 12 kg (12 kg/main)", farmer.load.label())
        assertEquals(45, farmer.seconds)
        assertEquals(StepPrescriptions.LoadConvention.PAIR_PER_HAND,
            explained.prescriptions.single { it.exerciseId == "farmer" }.load.convention)
        assertEquals(StepPrescriptions.LoadBasis.CONFIRMED_EQUIPMENT,
            explained.prescriptions.single { it.exerciseId == "farmer" }.load.basis)
        assertTrue(HyroxChain.of(completePlan, explained.intents)!!.transitions.all { it.plannedSeconds == null })
    }

    @Test
    fun `chaine personnelle wall ball exige charge exacte et conserve son exercice`() {
        val sequence = listOf("run", "wall_ball", "run")
        val explained = personal(input(equipment = equipment("wallball", 6.0)), sequence)
        val plan = explained.report.plan
        assertNotNull(explained.report.blockers.toString(), plan)
        val completePlan = requireNotNull(plan)
        assertEquals(sequence, mainSequence(explained))
        val station = completePlan.steps.single { it.block == Block.MAIN && it.exercise == "wall_ball" }
        assertEquals(LoadKind.OBJECT, station.load.kind)
        assertEquals(6.0, station.load.kg!!, 0.0)
        assertEquals("6 kg", station.load.label())
        assertEquals(10, station.reps)
    }

    @Test
    fun `station demandee sans materiel confirme ou charge exacte est refusee sans substitution`() {
        val noEquipment = pack.equipment.map { it.copy(confirmed = false) }
        val missing = personal(input(equipment = noEquipment), listOf("run", "farmer", "run"))
        assertNull(missing.report.plan)
        assertTrue(missing.report.blockers.any { it.contains("dumbbells") })

        val rangeOnly = pack.equipment.map { item ->
            if (item.id == "dumbbells")
                item.copy(confirmed = true, values = emptyList(), minKg = 10.0, maxKg = 12.0)
            else item.copy(confirmed = false)
        }
        val notExact = personal(input(equipment = rangeOnly), listOf("run", "farmer", "run"))
        assertNull(notExact.report.plan)
        assertTrue(notExact.report.blockers.any { it.contains("valeur exacte unique") })

        val unsupported = personal(input(), listOf("run", "skierg", "run"))
        assertNull(unsupported.report.plan)
        assertTrue(unsupported.report.blockers.any { it.contains("n’est pas prise en charge") })
    }

    @Test
    fun `douleur et allure inconnue restent des refus`() {
        val pain = Pain("knee", "genou", "left", null, now, "seance", setOf("no_run"))
        val blockedByPain = personal(input(pain = listOf(pain)), listOf("run", "burpee", "run"))
        assertNull(blockedByPain.report.plan)
        assertTrue(blockedByPain.report.blockers.any { it.contains("course") })

        val missingPace = personal(input(settings = Settings()), listOf("run", "burpee", "run"))
        assertNull(missingPace.report.plan)
        assertTrue(missingPace.report.blockers.any { it.contains("allure") })
    }

    @Test
    fun `api optionnelle conserve le parcours par defaut et autorise une sequence differente`() {
        val facts = input()
        val defaultPlan = HyroxPrograms.build(pack, facts, now, goal.id).plan
        assertNotNull(defaultPlan)
        assertEquals(defaultPlan, HyroxPrograms.build(pack, facts, now, goal.id, sequence = null).plan)

        val personalPlan = HyroxPrograms.build(pack, facts, now, goal.id, sequence = listOf("run", "burpee", "run")).plan
        assertNotNull(personalPlan)
        assertNotEquals(
            HyroxChain.of(defaultPlan!!).phases.filter { it.kind == HyroxChain.PhaseKind.RUN || it.kind == HyroxChain.PhaseKind.STATION }
                .map { it.exerciseId },
            HyroxChain.of(personalPlan!!).phases.filter { it.kind == HyroxChain.PhaseKind.RUN || it.kind == HyroxChain.PhaseKind.STATION }
                .map { it.exerciseId },
        )
    }
}
