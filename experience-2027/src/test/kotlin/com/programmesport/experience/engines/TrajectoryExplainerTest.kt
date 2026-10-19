package com.programmesport.experience.engines

import com.programmesport.Coach
import com.programmesport.CoachPhase
import com.programmesport.ContentPack
import com.programmesport.Goal
import com.programmesport.GoalStatus
import com.programmesport.Input
import com.programmesport.ProgrammingPriority
import com.programmesport.RunningPrograms
import com.programmesport.Settings
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Le contrat SPORT aligné sur la **sortie réelle** du moteur actuel (`Coach.build`, `RunningPrograms.build`) :
 * données synthétiques, aucun journal personnel. Ce que l'Experience doit dire : priorité et effort séparés,
 * aucun créneau présenté comme un rendez-vous, une attente comme une étape (jamais une erreur), les mots
 * inconnus du moteur gardés comme ses mots.
 */
class TrajectoryExplainerTest {
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val goalNames = mapOf("run" to "5 km", "pull" to "Tractions")
    private fun goalName(id: String) = goalNames[id] ?: id
    private fun goal(id: String, quality: String, priority: Double = 1.5, deadline: Long? = null) =
        Goal(id, id, quality, if (quality == "run") "run_5k_seconds" else "general_$quality", null, if (quality == "run") "s" else "qualité",
            priority, deadline, GoalStatus.ACTIVE, now, now)
    private fun input(vararg goals: Goal, pace: Int? = 390) = Input(emptyList(), goals.toList(), emptyList(), pack.equipment, Settings(easyPace = pace))

    @Test fun theRealTrajectoryKeepsPriorityAndEffortApartAndNoSlotIsAnAppointment() {
        val t = Coach.build(pack, input(goal("run", "run", deadline = now + 9 * day)), emptyList(), now)
        val d = CoachDecisions.of(t, now, zone, inputsDigest = "journal-a")
        assertEquals(t.sessions.size, d.sessions.size)
        assertTrue("le moteur propose des séances", d.sessions.size >= 2)
        assertEquals(d, TrajectoryDecision.parse(TrajectoryDecision.write(d)))
        val s = TrajectoryExplainer.of(d, { it }, ::goalName, zone, currentDigest = "journal-a")
        assertNull(s.staleFr); assertNull(s.emptyFr)
        s.sessions.forEach { c ->
            // Deux informations, deux phrases : la priorité ne dit jamais l'effort, l'effort jamais la priorité.
            assertTrue(c.header.priorityFr!!.startsWith("Priorité ")); assertTrue(c.header.intensityFr!!.startsWith("Effort "))
            assertFalse(c.header.priorityFr!!.contains("Effort") || c.header.intensityFr!!.contains("Priorité"))
            assertNotNull(c.header.stabilityFr)
        }
        assertEquals("Prochaine : à vérifier avant de commencer.", s.sessions.first().header.stabilityFr)
        if (d.sessions.size > 3) assertEquals("Prévisionnelle : une piste, pas un rendez-vous.", s.sessions.last().header.stabilityFr)
        // L'objectif servi est dit avec son échéance réelle.
        assertTrue(s.sessions.flatMap { it.header.goalsFr }.toString(), s.sessions.flatMap { it.header.goalsFr }.any { it == "Pour « 5 km » · échéance dans 9 jours · phase spécifique" })
        // Journal vide : la reprise dit qu'il n'y a pas encore de repère, sans inventer de dose antérieure.
        assertTrue(s.recoveryFr.toString(), s.recoveryFr.any { it.startsWith("5 km : pas encore de repère") })
        // Les signalements encore en texte restent les mots du moteur, dans la seule citation admise (ENGINES §2.5,
        // CV-COMMUN-3) ; les écartés ne sont jamais montrés.
        assertEquals(t.notices.map { it.trim() }.filter { it.isNotEmpty() }.distinct().map { "Le moteur indique : « $it »" }, s.engineNotesFr)
        assertEquals(t.excluded.size, d.excludedCount)
        // Une donnée plus récente que la trajectoire : dit.
        assertEquals("Proposées avant vos dernières données : elles seront recalculées.", TrajectoryExplainer.of(d, { it }, ::goalName, zone, "journal-b").staleFr)
    }

    @Test fun aGoalWaitingForAReferenceIsAStepToTakeNeverAnError() {
        val r = RunningPrograms.build(pack, input(goal("run", "run"), pace = null), emptyList(), now)
        assertTrue(r.plans.isEmpty())
        val p = requireNotNull(CoachDecisions.pending(r))
        assertEquals(listOf(BlockerKind.PACE_MISSING), p.blockers.map { it.kind })
        val said = TrajectoryExplainer.pending(p, ::goalName)
        assertEquals("5 km : en attente", said.titleFr)
        assertEquals(listOf("Il manque votre allure facile actuelle pour proposer une course."), said.stepsFr)
        assertEquals(PendingAction.SET_EASY_PACE, said.action); assertEquals("Renseigner mon allure", said.actionFr)
        // Repos choisi : rien à rattraper, aucune action poussée.
        val rest = TrajectoryExplainer.pending(requireNotNull(CoachDecisions.pending(
            RunningPrograms.build(pack, input(goal("run", "run")).copy(declined = true), emptyList(), now))), ::goalName)
        assertEquals("Repos choisi", rest.titleFr); assertNull(rest.action)
        assertEquals(listOf("Repos choisi aujourd'hui. Rien à rattraper."), rest.stepsFr)
        // Échéance passée : la marche à suivre, pas un échec.
        val late = RunningPrograms.build(pack, input(goal("run", "run", deadline = now - 3 * day)), emptyList(), now)
        assertEquals(PendingAction.EDIT_GOAL, TrajectoryExplainer.pending(requireNotNull(CoachDecisions.pending(late)), ::goalName).action)
        // Une séance prête n'est pas une attente.
        assertNull(CoachDecisions.pending(RunningPrograms.build(pack, input(goal("run", "run")), emptyList(), now)))
        // Un texte que l'adaptateur ne connaît pas reste les mots du moteur, jamais une cause devinée.
        val other = TrajectoryExplainer.pending(GoalPending("hyrox", listOf(CoachDecisions.blocker("Station indisponible : rameur absent."))), { "Hyrox" })
        assertEquals(listOf("Le moteur indique : « Station indisponible : rameur absent. »"), other.stepsFr)
        assertNull(other.action)
    }

    @Test fun theAdapterFollowsTheEngineVocabularyAndRefusesToGuess() {
        assertEquals(CoachPhase.entries.map { it.name }, GoalPhase.entries.map { it.name })
        assertEquals(ProgrammingPriority.entries.map { it.name }, SessionPriority.entries.map { it.name })
        assertEquals(SessionIntensity.MODERATE, CoachDecisions.intensity("Modérée")); assertNull(CoachDecisions.intensity("Intense"))
        assertEquals(SlotStability.READY, CoachDecisions.stability("Prête à vérifier")); assertNull(CoachDecisions.stability("Réservée"))
        assertEquals(RecoveryStage.UNKNOWN, CoachDecisions.stage("Étape nouvelle"))
        // Une étape de reprise inconnue garde les mots du moteur ; un signal d'alerte retire toute action d'effort.
        assertEquals("Tractions — Le moteur indique : « Paliers propres à la préhension. »",
            TrajectoryExplainer.recoveryFr(GoalRecoveryState("pull", RecoveryStage.UNKNOWN, engineText = "Paliers propres à la préhension."), ::goalName))
        // Sans ses mots, l'acteur est le Coach (CV-COMMUN-3).
        assertEquals("Tractions : étape de reprise non fournie par le Coach.",
            TrajectoryExplainer.recoveryFr(GoalRecoveryState("pull", RecoveryStage.UNKNOWN), ::goalName))
        assertEquals(listOf("Raison non fournie par le Coach."), TrajectoryExplainer.pending(GoalPending("pull", listOf(Blocker(BlockerKind.UNKNOWN))), ::goalName).stepsFr)
        val alarm = TrajectoryExplainer.pending(GoalPending("run", listOf(Blocker(BlockerKind.PACE_MISSING), CoachDecisions.blocker("Un signal d’alerte actif interdit toute proposition d’effort."))), ::goalName)
        assertNull(alarm.action)
        assertEquals("Un signal d'alerte est actif : aucune proposition d'effort.", alarm.stepsFr[1])
        // Rien de proposable et rien en attente : dit sans dramatiser.
        assertEquals("Aucune séance compatible pour l'instant : rien n'est inventé, rien n'est à rattraper.",
            TrajectoryExplainer.of(TrajectoryDecision("e", "v", now, sessions = emptyList()), { it }, ::goalName, zone).emptyFr)
    }
}
