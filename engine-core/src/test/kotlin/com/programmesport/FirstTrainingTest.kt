package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PREMIER ENTRAÎNEMENT ET DONNÉES INCONNUES — qualification métier.
 *
 * Le moteur doit accompagner aussi bien un sportif connu qu'une personne réalisant
 * son PREMIER entraînement : aucune donnée initiale inventée, mais l'absence de
 * données n'interdit jamais une séance ordinaire prudente.
 *
 * Vérifie :
 * - la séance « salle équipée » (gymSetup) : composition modérée, tirage présent,
 *   charges INCONNUES typées, jamais 0 kg ni estimation déguisée ;
 * - la charge inconnue EQUIPMENT_UNKNOWN : typée par équipement, refusée comme
 *   valeur mesurée (GoalMeasure.LOAD), saisie réelle exigée pour apprendre ;
 * - le protocole de première évaluation (FirstAssessment) : trois niveaux,
 *   prise de repères toujours proposable, pas d'impasse circulaire, prise en
 *   catégories simples, centimètres facultatifs ;
 * - la composition pour plusieurs durées, sans logique spéciale 45 minutes.
 */
class FirstTrainingTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal(id: String = "run", quality: String = "run") =
        Goal(id, id, quality, "run_5k_seconds", null, "s", 1.0, now + 60 * day, GoalStatus.ACTIVE, now, now)

    private fun input(activities: List<Activity> = emptyList()) = Input(
        activities, listOf(goal()), emptyList(),
        pack.equipment.map {
            when (it.id) {
                "chest_press_machine" -> it.copy(confirmed = true, values = listOf(20.0, 40.0, 60.0))
                else -> it.copy(confirmed = true)
            }
        },
        Settings(easyPace = 390, coachMaxMinutes = null), emptyList(), false, false, emptyList(),
    )

    private fun request(kind: SessionKind, minutes: Int?, gymSetup: Boolean = false) =
        SessionOnDemandRequest(kind, minutes, false, gymSetup, emptySet(), now)

    // — 1. Séance de démarrage standard, sans historique —
    @Test
    fun `first strength session without history is offered immediately and prudently`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 45))
        assertTrue(proposal.blockers.joinToString(" | "), proposal.blockers.isEmpty())
        assertNotNull(proposal.plan)
        val mains = proposal.plan!!.plan.steps.filter { it.block == Block.MAIN }
        // Doses prudentes du catalogue, aucune étape difficile sans exposition.
        assertTrue(mains.none { it.hard })
        // La séance est complète : échauffement, travail, tronc/mobilité, retour au calme.
        val blocks = proposal.plan!!.plan.steps.map { it.block }.toSet()
        assertTrue(Block.WARMUP in blocks && Block.MAIN in blocks && Block.COOLDOWN in blocks)
    }

    // — 2. Salle équipée : la composition s'adapte au matériel réellement disponible —
    @Test
    fun `gym setup without history adds moderate machine work with unknown typed loads`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 45, gymSetup = true))
        assertTrue(proposal.blockers.joinToString(" | "), proposal.blockers.isEmpty())
        val session = proposal.plan!!.plan
        val mains = session.steps.filter { it.block == Block.MAIN }
        // Le tirage existe enfin : le catalogue n'en a aucun modéré sans matériel,
        // la salle en fournit (lat_pulldown / low_row).
        assertTrue("un tirage à machine était attendu : ${mains.map { it.exercise }}",
            mains.any { it.exercise in setOf("lat_pulldown", "low_row") })
        // Toutes les étapes salle restent modérées : une série ordinaire n'est pas
        // un test maximal.
        assertTrue(mains.none { it.hard })
        // Charges : INCONNUES et typées, jamais 0 kg ni une estimation mesurée.
        val machineSteps = mains.filter { it.load.kind == LoadKind.EQUIPMENT_UNKNOWN }
        assertTrue("charges inconnues typées attendues : ${mains.map { it.load }}", machineSteps.isNotEmpty())
        machineSteps.forEach { s ->
            assertEquals(null, s.load.kg)
            assertFalse(s.load.equipment.isNullOrBlank())
            assertTrue(s.load.valid())
            assertTrue("l'instruction doit dire l'inconnue et la saisie : ${s.instruction}",
                s.instruction.contains("inconnue") && s.instruction.contains("saisissez"))
        }
        assertTrue(proposal.notices.any { it.contains("charge INCONNUE") && it.contains("jamais estimée") })
    }

    @Test
    fun `gym composition is honest for short intermediate and long durations`() {
        // Aucune logique spéciale pour 45 : 20, 45 et 90 suivent la même loi.
        listOf(20, 45, 90, 120).forEach { minutes ->
            val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, minutes, gymSetup = true))
            assertTrue("minutes=$minutes blockers=${proposal.blockers}", proposal.blockers.isEmpty())
            val estimated = proposal.plan!!.estimatedMinutes
            assertTrue("minutes=$minutes : estimation honnête, pas de gonflement ($estimated)", estimated <= minutes)
            // La séance reste complète : les blocs obligatoires existent toujours.
            val blocks = proposal.plan!!.plan.steps.map { it.block }.toSet()
            assertTrue(Block.WARMUP in blocks && Block.MAIN in blocks && Block.COOLDOWN in blocks)
        }
    }

    @Test
    fun `rich history keeps demonstrated loads and gym setup composes on real exposures`() {
        // Un historique riche : la charge reprise est fondée sur l'exposition réelle,
        // jamais sur une inconnue — même en salle équipée.
        val history = listOf(
            Activity(
                "a-press", "strength", now - 2 * day, "normal", sources = emptyList(),
                sets = listOf(
                    SetResult("r1", "od-gym-chestpress", "chest_press", Block.MAIN, 1, now - 2 * day,
                        load = Load(LoadKind.MACHINE, 40.0, "chest_press_machine"), reps = 10, techniqueOk = true),
                    SetResult("r2", "od-gym-chestpress", "chest_press", Block.MAIN, 2, now - 2 * day,
                        load = Load(LoadKind.MACHINE, 40.0, "chest_press_machine"), reps = 10, techniqueOk = true),
                ),
            ),
        )
        val proposal = SessionOnDemand.propose(pack, input(history), now, request(SessionKind.STRENGTH, 45, gymSetup = true))
        assertTrue(proposal.blockers.joinToString(" | "), proposal.blockers.isEmpty())
        val chest = proposal.plan!!.plan.steps.filter { it.block == Block.MAIN && it.exercise == "chest_press" }
        assertTrue(chest.isNotEmpty())
        // La charge démontrée prime : 40 kg repris, plus d'inconnue sur ce mouvement.
        chest.forEach { assertEquals(LoadKind.MACHINE, it.load.kind); assertEquals(40.0, it.load.kg!!, 0.0) }
        assertTrue(proposal.notices.any { it.contains("reprise de votre dernière exposition") })
        // Les mouvements SANS exposition gardent leur charge inconnue typée.
        val unknown = proposal.plan!!.plan.steps.filter { it.block == Block.MAIN && it.load.kind == LoadKind.EQUIPMENT_UNKNOWN }
        assertTrue(unknown.isNotEmpty())
        unknown.forEach { assertEquals(null, it.load.kg) }
    }

    // — 3. La charge inconnue n'est jamais une interdiction de s'entraîner —
    @Test
    fun `unknown load never blocks a session and never pretends to be measured`() {
        val unknown = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "lat_machine")
        assertTrue(unknown.valid())
        assertEquals(null, unknown.kg)
        assertTrue(unknown.label().contains("inconnue"))
        // Elle ne peut JAMAIS servir de cible de charge mesurée : GoalMeasure.LOAD
        // exige un kg réel (domain-model), le moteur n'apprend que du saisi.
        val target = ExerciseGoalSpec("chest_press", GoalMeasure.LOAD, Load(LoadKind.MACHINE, 40.0, "chest_press_machine"), reps = 10)
        assertTrue(target.valid())
        val unknownTarget = ExerciseGoalSpec("chest_press", GoalMeasure.LOAD, unknown, reps = 10)
        assertFalse("une charge inconnue ne peut pas être une cible LOAD", unknownTarget.valid())
    }

    // — 4. Première évaluation : trois niveaux, pas d'impasse circulaire —
    @Test
    fun `first pullup markers build without any history and accept simple grip categories`() {
        val report = FirstAssessment.build(
            pack, input(), now,
            grip = FirstAssessment.GripWidth(FirstAssessment.GripCategory.WIDER),
            technique = FirstAssessment.DeclaredTechnique(strict = true),
        )
        assertTrue("blockers: ${report.blockers}", report.blockers.isEmpty())
        assertNotNull(report.plan)
        val main = report.plan!!.steps.single { it.block == Block.MAIN }
        // La catégorie suffit : aucune valeur en centimètres n'est exigée.
        assertTrue(main.instruction.contains("plus large que les épaules"))
        // La série ordinaire n'est pas un test maximal : le plan le dit.
        // GK-107-02 : texte décidé dans FirstAssessment.kt (« Ce n'est pas un test maximal »), production inchangée.
        assertTrue(main.instruction.contains("Ce n'est pas un test maximal"))
        assertEquals(LoadKind.BODYWEIGHT, main.load.kind)
        // L'absence de test de moins de 7 jours n'est pas une impasse : la prochaine
        // étape est expliquée, pas bloquée.
        assertTrue(report.plan!!.reasons.any { it.startsWith("Prochaine étape") })
    }

    @Test
    fun `strict standardized test stays gated behind a real submaximal reference without circular deadlock`() {
        // Niveau 2 : sans repère sous-maximal récent, le test n'est PAS proposé…
        val gate = FirstAssessment.StrictTestGate.review(pack, input(), now)
        assertFalse(gate.allowed)
        // …mais la réponse explique la marche suivante au lieu de boucler.
        assertTrue(gate.nextStep.contains("commencez par la première prise de repères"))
        // Avec une référence MAIN récente, le test standardisé devient abordable —
        // ses conditions de sécurité restent celles du pack, rien n'est affaibli.
        val withReference = listOf(
            Activity(
                "a-pull", "strength", now - 2 * day, "normal", sources = emptyList(),
                sets = listOf(
                    SetResult("r1", "first-markers-pullup-pullup", "pullup", Block.MAIN, 1, now - 2 * day,
                        load = Load(LoadKind.BODYWEIGHT), reps = 2, techniqueOk = true),
                ),
            ),
        )
        val gate2 = FirstAssessment.StrictTestGate.review(pack, input(withReference), now)
        assertTrue(gate2.allowed)
    }

    @Test
    fun `first markers respect pain and missing bar with named blockers`() {
        val noBar = input().let { i ->
            Input(i.activities, i.goals, i.pain, i.equipment.map { if (it.id == "pullbar") it.copy(confirmed = false) else it },
                i.settings, i.decisions, i.declined, i.live, i.sessions)
        }
        val report = FirstAssessment.build(
            pack, noBar, now,
            FirstAssessment.GripWidth(FirstAssessment.GripCategory.SHOULDER, cm = 45.0),
            FirstAssessment.DeclaredTechnique(strict = true),
        )
        assertTrue(report.blockers.any { it.contains("barre de traction") })
        // Les centimètres restent facultatifs mais sont conservés quand donnés.
        val ok = FirstAssessment.build(
            pack, input(), now,
            FirstAssessment.GripWidth(FirstAssessment.GripCategory.SHOULDER, cm = 45.0),
            FirstAssessment.DeclaredTechnique(strict = false, note = "descentes lentes"),
        )
        assertTrue(ok.blockers.isEmpty())
        assertTrue(ok.plan!!.reasons.any { it.contains("45 cm déclarés") })
        assertTrue(ok.plan!!.reasons.any { it.contains("Technique prévue : non stricte déclarée") })
    }
}
