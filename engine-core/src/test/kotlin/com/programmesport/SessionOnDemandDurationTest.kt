package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lot B — durées crédibles des séances à la demande.
 *
 * La durée demandée est une CONTRAINTE DE PLANIFICATION. Le moteur ne comble jamais le
 * chronomètre par du volume inventé : il sert le budget quand les DONNÉES le permettent
 * (expositions réelles, mouvements réels du catalogue), et il DIT l'écart quand elles ne
 * le permettent pas — avec les DEUX nombres, la CAUSE précise, et ce qu'il faut mesurer.
 *
 * Ce fichier verrouille les garanties suivantes :
 * - une prise de repères courte n'est JAMAIS présentée comme une séance de la durée
 *   demandée (les deux nombres sont dits, la cause est nommée, la mesure à faire est dite) ;
 * - les passages supplémentaires ne concernent QUE les exercices dont la capacité est
 *   démontrée, et la dose des autres reste EXACTEMENT celle du catalogue ;
 * - la mobilité sert le temps demandé avec les mouvements RÉELS du catalogue (ni charge,
 *   ni capacité présumée), les répétitions d'un mouvement ne changent pas ;
 * - aucune charge n'est inventée : « poids du corps » + méthode de choix explicite ;
 * - les allures sont celles déclarées ou une plage prudente DITE — jamais une allure inventée.
 */
class SessionOnDemandDurationTest {

    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal(id: String = "run", quality: String = "run") = Goal(
        id, id, quality, if (quality == "run") "run_5k_seconds" else "general_$quality",
        null, "s", 1.0, now + 60 * day, GoalStatus.ACTIVE, now, now,
    )

    private fun input(
        activities: List<Activity> = emptyList(),
        goals: List<Goal> = listOf(goal()),
        equipment: List<Equipment> = pack.equipment.map { it.copy(confirmed = true) },
        pain: List<Pain> = emptyList(),
        easyPace: Int? = 390,
    ) = Input(
        activities, goals, pain, equipment, Settings(easyPace = easyPace), emptyList(), false, false, emptyList(),
    )

    private fun request(
        kind: SessionKind,
        minutes: Int? = null,
        bodyweightOnly: Boolean = false,
        excluded: Set<String> = emptySet(),
    ) = SessionOnDemandRequest(kind, minutes, bodyweightOnly, excluded, now)

    private fun exposureActivity(
        id: String,
        exercise: String,
        daysAgo: Long,
        reps: Int,
        sets: Int = 3,
    ) = Activity(
        id, "strength", now - daysAgo * day, "dos", duration = 240000,
        sources = listOf(Source(Origin.MANUAL, "test", at = now - daysAgo * day)),
        sets = (1..sets).map { n ->
            SetResult(
                "$id-$n", "$id-main", exercise, Block.MAIN, n, now - daysAgo * day,
                Load(LoadKind.BODYWEIGHT), reps = reps, techniqueOk = true,
            )
        },
        planned = mapOf("$id-main" to sets),
    )

    private fun catalogDose(exercise: String): Int =
        pack.templates.flatMap { it.steps }.first { it.block == Block.MAIN && it.exercise == exercise }.sets

    // 1. Écart de durée : les deux nombres, la cause, la mesure à faire.

    @Test
    fun `a long request without any reference is answered as a calibration with both numbers`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 90))
        val offered = proposal.plan!!
        val estimated = offered.estimatedMinutes

        // La séance est plus courte que le budget — et elle le DIT.
        assertTrue("la séance doit rester sous le budget demandé", estimated < 90)
        val calibration = proposal.notices.firstOrNull { it.contains("90 min demandées") && it.contains("$estimated min proposées") }
        assertNotNull(
            "la notice de calibration doit nommer la durée demandée ET la durée proposée. Notices : ${proposal.notices}",
            calibration,
        )
        // La CAUSE est précise : ce n'est pas « on n'a pas su faire », c'est l'absence de preuve.
        assertTrue(
            "la cause doit nommer l'absence d'exposition démontrée : $calibration",
            calibration!!.contains("exposition démontrée"),
        )
        // CE QU'IL FAUT MESURER est dit — la voie pour obtenir une séance plus complète.
        assertTrue(
            "la notice doit dire ce qu'il faut mesurer : $calibration",
            calibration.contains("enregistre tes séries réelles"),
        )
    }

    @Test
    fun `a short calibration is never presented as the requested duration`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 90))
        val offered = proposal.plan!!
        assertTrue(offered.estimatedMinutes < 90)
        // Aucune notice ne laisse croire que 90 minutes ont été proposées.
        proposal.notices.forEach { notice ->
            assertFalse(
                "une notice ne doit pas présenter 90 min comme une durée proposée : $notice",
                notice.contains("90 min proposées") || notice.contains("90 minutes proposées"),
            )
        }
        // Le plan lui-même ne ment pas : son estimation est la durée réellement proposée.
        assertEquals(
            Coach.estimateMinutes(offered.plan).toLong(),
            offered.estimatedMinutes.toLong(),
        )
    }

    @Test
    fun `the requested duration is never exceeded whatever the request`() {
        for (minutes in listOf(15, 25, 45, 60, 90, 120, 180)) {
            val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, minutes))
            if (proposal.plan != null) {
                assertTrue("à $minutes min", proposal.plan!!.estimatedMinutes <= minutes)
            } else {
                assertTrue("à $minutes min", proposal.blockers.isNotEmpty())
            }
        }
    }

    // 2. Composition fondée sur les faits : les passages concernent les exercices démontrés.

    @Test
    fun `extra rounds concern only the exercises whose capacity is demonstrated`() {
        // Exposition démontrée sur le squat et le wall_pushup UNIQUEMENT.
        val history = listOf(
            exposureActivity("h-squat", "squat", 3, 8),
            exposureActivity("h-wall", "wall_pushup", 3, 10),
        )
        val proposal = SessionOnDemand.propose(
            pack, input(activities = history), now, request(SessionKind.STRENGTH, 90),
        )
        val session = proposal.plan!!.plan
        val mains = session.steps.filter { it.block == Block.MAIN }

        // Un passage supplémentaire ne concerne QUE les exercices démontrés.
        mains.filter { it.id.startsWith("od-r") }.forEach { step ->
            assertTrue(
                "passage sur un exercice non démontré : ${step.exercise}",
                step.exercise == "squat" || step.exercise == "wall_pushup",
            )
        }
        // Le budget est servi PAR LES PASSAGES des exercices démontrés : c'est le lot B
        // (avant, un seul exercice sans preuve annulait tous les passages).
        assertTrue(
            "un exercice démontré doit être répété pour servir le budget",
            mains.any { it.id.startsWith("od-r") && (it.exercise == "squat" || it.exercise == "wall_pushup") },
        )
        // Les exercices NON démontrés restent à la dose EXACTE du catalogue, en un seul passage.
        mains.groupBy { it.exercise }.forEach { (exercise, steps) ->
            val demonstrated = exercise == "squat" || exercise == "wall_pushup"
            if (!demonstrated) {
                assertEquals(
                    "dose catalogue exacte pour $exercise",
                    catalogDose(exercise),
                    steps.sumOf { it.sets },
                )
                assertTrue("un seul passage pour $exercise", steps.size == 1)
            }
        }
        // Aucun exercice inventé : tous les mouvements du catalogue.
        mains.forEach { step ->
            assertNotNull("mouvement hors catalogue : ${step.exercise}", pack.exercises.firstOrNull { it.id == step.exercise })
        }
    }

    @Test
    fun `a demonstrated capacity serves the requested duration without inflating the sets`() {
        // Exposition démontrée (3 séries) sur TOUS les exercices principaux du socle.
        val history = listOf(
            exposureActivity("h-squat", "squat", 3, 8),
            exposureActivity("h-wall", "wall_pushup", 3, 10),
            exposureActivity("h-bridge", "bridge", 3, 10),
            exposureActivity("h-calf", "calf", 3, 8),
        )
        val proposal = SessionOnDemand.propose(
            pack, input(activities = history), now, request(SessionKind.STRENGTH, 90),
        )
        val offered = proposal.plan!!
        // Les données permettent de servir le budget : la séance s'en approche.
        assertTrue("la séance doit servir le budget démontrable : ${offered.estimatedMinutes}", offered.estimatedMinutes >= 45)
        assertTrue(offered.estimatedMinutes <= 90)
        // Le volume reste borné PAR PASSAGE : ceil(E × 1,5) borné par catalogue + 3,
        // et au plus 4 passages (les étapes difficiles : 2).
        val mains = offered.plan.steps.filter { it.block == Block.MAIN }
        mains.groupBy { it.exercise }.forEach { (exercise, steps) ->
            val perPassCap = minOf(Math.ceil(3 * 1.5).toInt(), catalogDose(exercise) + 3)
            steps.forEach { step ->
                assertTrue(
                    "séries par passage trop élevées pour $exercise : ${step.sets} > $perPassCap",
                    step.sets <= perPassCap,
                )
            }
            assertTrue("trop de passages pour $exercise : ${steps.size}", steps.size <= 4)
        }
    }

    // 3. Mobilité : le temps demandé se sert des mouvements réels du catalogue.

    @Test
    fun `a long mobility request says what the gap is made of`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.MOBILITY, 45))
        val offered = proposal.plan!!
        val estimated = offered.estimatedMinutes
        val calibration = proposal.notices.firstOrNull {
            it.contains("45 min demandées") && it.contains("$estimated min proposées")
        }
        assertNotNull(
            "la notice de calibration doit nommer les deux nombres. Notices : ${proposal.notices}",
            calibration,
        )
        assertTrue("la cause doit être celle de la mobilité : $calibration", calibration!!.contains("mobilité"))
        assertTrue("ce qu'il faut confirmer doit être dit : $calibration", calibration.contains("Ce qu'il faut confirmer"))
    }

    @Test
    fun `mobility serves the requested time with real catalogue mobility movements`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.MOBILITY, 45))
        val offered = proposal.plan!!
        assertTrue("la mobilité ne doit pas dépasser le budget demandé : ${offered.estimatedMinutes}", offered.estimatedMinutes <= 45)
        // La mobilité sert le CONTENU RÉEL du catalogue, pas seulement le template : les
        // mouvements de mobilité du catalogue absents du template entrent dans la séance.
        val templateExercises = pack.templates.first { it.id == "mobility" }.steps.map { it.exercise }.toSet()
        assertTrue(
            "la mobilité doit servir les mouvements de mobilité du catalogue, pas seulement le template",
            offered.plan.steps.any { it.exercise !in templateExercises },
        )
        // Ni charge, ni capacité présumée.
        assertTrue(offered.plan.steps.none { it.hard })
        assertTrue(offered.plan.steps.all { it.load.kind == LoadKind.BODYWEIGHT })
        // Aucun mouvement n'est RÉPÉTÉ pour occuper le temps : chacun reste à la dose
        // du catalogue (répéter un étirement n'ajoute rien).
        val catalogueDoses = pack.templates.flatMap { it.steps }
            .groupBy { it.exercise }
            .mapValues { (_, steps) -> steps.sumOf { it.sets } }
        offered.plan.steps.groupBy { it.exercise }.forEach { (exercise, steps) ->
            val dose = catalogueDoses[exercise] ?: 0
            assertTrue(
                "mouvement $exercise au-delà de sa dose catalogue : ${steps.sumOf { it.sets }} séries pour $dose",
                steps.sumOf { it.sets } <= dose,
            )
        }
        // L'écart est DIT avec les deux nombres.
        if (offered.estimatedMinutes < 45) {
            assertTrue(
                "l'écart de mobilité doit être dit : ${proposal.notices}",
                proposal.notices.any { it.contains(offered.estimatedMinutes.toString()) && it.contains("45") },
            )
        }
    }

    // 4. Charges : jamais inventées.

    @Test
    fun `every step without a reference is bodyweight and says so`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 90))
        val mains = proposal.plan!!.plan.steps.filter { it.block == Block.MAIN }
        assertTrue(mains.isNotEmpty())
        mains.forEach { step ->
            assertEquals(LoadKind.BODYWEIGHT, step.load.kind)
            assertTrue("charge non dite pour ${step.exercise} : ${step.instruction}", step.instruction.contains("poids du corps"))
        }
    }

    // 5. Allures : déclarées ou prudente, jamais inventées.

    @Test
    fun `run pace is either the declared one or a disclosed prudent range`() {
        val declared = SessionOnDemand.propose(pack, input(easyPace = 390), now, request(SessionKind.RUN, 30))
        val plan = declared.plan!!.plan
        val main = plan.steps.first { it.block == Block.MAIN }
        assertEquals(390, main.paceLow)
        assertNotNull(main.paceHigh)

        // Sans allure déclarée : la plage prudente par DÉFAUT est assumée et DITE, jamais effacée.
        val undeclared = SessionOnDemand.propose(pack, input(easyPace = null), now, request(SessionKind.RUN, 30))
        assertTrue(
            "la disclosure « aucune allure enregistrée » doit remonter : ${undeclared.notices}",
            undeclared.notices.any { it.contains("Aucune allure enregistrée") },
        )
        val undeclaredMain = undeclared.plan!!.plan.steps.first { it.block == Block.MAIN }
        assertEquals(480, undeclaredMain.paceLow)
    }

    // 6. Restrictions : un mouvement interdit ne revient pas par la composition.

    @Test
    fun `a restricted movement never reappears in the composed session`() {
        val pain = listOf(
            Pain("p-knee", "knee", "left", 4, now - day, "normal", setOf("zone"), redFlag = false),
        )
        val history = listOf(
            exposureActivity("h-squat", "squat", 3, 8),
            exposureActivity("h-wall", "wall_pushup", 3, 10),
        )
        val proposal = SessionOnDemand.propose(
            pack, input(activities = history, pain = pain), now, request(SessionKind.STRENGTH, 90),
        )
        if (proposal.plan != null) {
            val steps = proposal.plan!!.plan.steps
            val kneeMoves = steps.filter { s ->
                pack.exercises.firstOrNull { it.id == s.exercise }?.zones?.contains("knee") == true
            }
            assertTrue("un mouvement douloureux est resté dans la séance : $kneeMoves", kneeMoves.isEmpty())
        }
    }
}
