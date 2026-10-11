package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * ProgressionStates — le dernier point du contrat Claude ENGINES-FOR-EXPERIENCE absent côté
 * moteur : phase de bloc, semaine N/M, stagnation datée avec faits. Aucune phase inventée :
 * sans exposition = étalonnage ; sans échéance = pas de semaine N/M ; stagnation seulement
 * sur faits comparables, datée, jamais médicale.
 */
class ProgressionStatesTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val equipment = pack.equipment.map { it.copy(confirmed = true) }

    private fun runGoal(deadline: Long? = null, created: Long = now - 30L * day, status: GoalStatus = GoalStatus.ACTIVE) = Goal(
        "g", "Course \u00b7 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, deadline, status, created, created, lowerIsBetter = true,
    )

    private fun run(at: Long, id: String, duration: Long = 2700, distance: Double = 6000.0) =
        Activity(id, "run", at, "UTC", duration = duration, distanceM = distance, rpe = 4.0, sources = emptyList())

    private fun input(activities: List<Activity>, goals: List<Goal>) =
        Input(activities, goals, emptyList(), equipment, Settings(easyPace = 390))

    @Test
    fun `sans exposition - etalonnage, aucune phase inventee`() {
        val state = ProgressionStates.of(pack, runGoal(), input(emptyList(), listOf(runGoal())), now)
        assertEquals(ProgressionStates.BlockPhase.CALIBRATION, state.phase)
        assertNull(state.stagnation)
        assertTrue(state.explanation.contains("\u00e9talonnage"))
    }

    @Test
    fun `avec echeance - semaine N sur M en dates civiles, phase d'intensification proche de l'echeance`() {
        val deadline = now + 14L * day
        val goal = runGoal(deadline = deadline, created = now - 28L * day)
        val acts = listOf(run(now - 6L * day, "r1"), run(now - 4L * day, "r2"), run(now - 1L * day, "r3"))
        val state = ProgressionStates.of(pack, goal, input(acts, listOf(goal)), now)
        assertEquals(ProgressionStates.BlockPhase.INTENSIFICATION, state.phase)
        // Cr\u00e9\u00e9 il y a 4 semaines, \u00e9ch\u00e9ance dans 2 semaines : M = 6, N = 4.
        assertEquals(4, state.weekN)
        assertEquals(6, state.weekM)
        assertTrue(state.explanation.contains("Semaine 4 sur 6"))
    }

    @Test
    fun `sans echeance - pas de semaine N sur M, aucune duree inventee`() {
        val goal = runGoal(deadline = null)
        val acts = listOf(run(now - 6L * day, "r1"), run(now - 3L * day, "r2"), run(now - 1L * day, "r3"))
        val state = ProgressionStates.of(pack, goal, input(acts, listOf(goal)), now)
        assertNull(state.weekN)
        assertNull(state.weekM)
        assertTrue(state.explanation.contains("aucune dur\u00e9e de programme invent\u00e9e"))
        // Avec des expositions et pas d'\u00e9ch\u00e9ance : accumulation (progression continue).
        assertEquals(ProgressionStates.BlockPhase.ACCUMULATION, state.phase)
    }

    @Test
    fun `echance proche - allégée (taper), jamais intensification le jour meme`() {
        val goal = runGoal(deadline = now + 5L * day, created = now - 60L * day)
        val state = ProgressionStates.of(pack, goal, input(emptyList(), listOf(goal)), now)
        assertEquals(ProgressionStates.BlockPhase.TAPERING, state.phase)
        val eventDay = runGoal(deadline = now, created = now - 60L * day)
        val stateEvent = ProgressionStates.of(pack, eventDay, input(emptyList(), listOf(eventDay)), now)
        assertEquals(ProgressionStates.BlockPhase.TEST, stateEvent.phase)
    }

    @Test
    fun `reprise - phase RETURN, jamais accumulation pendant la reprise`() {
        val goal = runGoal()
        // Derni\u00e8re exposition il y a 20 jours : reprise prudente (70 %).
        val acts = listOf(run(now - 20L * day, "old"))
        val state = ProgressionStates.of(pack, goal, input(acts, listOf(goal)), now)
        assertEquals(ProgressionStates.BlockPhase.RETURN, state.phase)
        assertTrue(state.explanation.contains("reprise"))
    }

    @Test
    fun `objectif entretien - phase MAINTENANCE`() {
        val goal = runGoal(status = GoalStatus.MAINTAIN)
        val acts = listOf(run(now - 3L * day, "recent"))
        val state = ProgressionStates.of(pack, goal, input(acts, listOf(goal)), now)
        assertEquals(ProgressionStates.BlockPhase.MAINTENANCE, state.phase)
    }

    @Test
    fun `stagnation - seulement sur faits comparables, datee, avec ses temoins, jamais medicale`() {
        val goal = runGoal(deadline = now + 60L * day, created = now - 90L * day)
        // Progression jusqu'\u00e0 r5 (3000 s), puis 4 expositions sans progr\u00e8s sur > 14 jours.
        val acts = listOf(
            run(now - 80L * day, "r1", duration = 3200),
            run(now - 70L * day, "r2", duration = 3000),
            run(now - 60L * day, "r3", duration = 2900),
            run(now - 50L * day, "r4", duration = 2800),   // dernier progr\u00e8s
            run(now - 40L * day, "r5", duration = 2900),   // plateau
            run(now - 30L * day, "r6", duration = 2950),   // plateau
            run(now - 20L * day, "r7", duration = 2900),   // plateau
            run(now - 5L * day, "r8", duration = 2980),    // plateau
        )
        val state = ProgressionStates.of(pack, goal, input(acts, listOf(goal)), now)
        assertNotNull(state.stagnation)
        val st = state.stagnation!!
        assertEquals("le dernier progr\u00e8s est r4 (2800 s, le plus rapide)", java.time.Instant.ofEpochMilli(acts[3].at).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString(), java.time.Instant.ofEpochMilli(st.lastProgressAt).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString())
        assertEquals(4, st.exposuresSince)
        // Les t\u00e9moins sont les activit\u00e9s depuis le dernier progr\u00e8s : r5..r8.
        assertEquals(listOf("r5", "r6", "r7", "r8"), st.evidence)
        assertTrue("aucune cause m\u00e9dicale", state.explanation.contains("aucune cause m\u00e9dicale"))
    }

    @Test
    fun `pas de stagnation - moins de 3 expositions ou historique trop court`() {
        val goal = runGoal(deadline = now + 60L * day)
        val two = listOf(run(now - 5L * day, "a"), run(now - 1L * day, "b"))
        assertNull(ProgressionStates.of(pack, goal, input(two, listOf(goal)), now).stagnation)
        // 3 expositions mais sur moins de 14 jours :
        val close = listOf(run(now - 3L * day, "c1"), run(now - 2L * day, "c2"), run(now - 1L * day, "c3"))
        assertNull(ProgressionStates.of(pack, goal, input(close, listOf(goal)), now).stagnation)
    }

    @Test
    fun `en progression - aucune stagnation declaree`() {
        val goal = runGoal(deadline = now + 60L * day, created = now - 40L * day)
        val acts = listOf(
            run(now - 35L * day, "p1", duration = 3200),
            run(now - 25L * day, "p2", duration = 3000),
            run(now - 15L * day, "p3", duration = 2800),
            run(now - 2L * day, "p4", duration = 2700),   // progr\u00e8s r\u00e9cent
        )
        val state = ProgressionStates.of(pack, goal, input(acts, listOf(goal)), now)
        assertNull(state.stagnation)
    }

    @Test
    fun `semaine N sur M - jamais N superieur a M ni negatif, meme objectif recent`() {
        val goal = runGoal(deadline = now + 7L * day, created = now - 2L * day)
        val state = ProgressionStates.of(pack, goal, input(emptyList(), listOf(goal)), now)
        assertNotNull(state.weekN)
        assertTrue(state.weekN!! <= state.weekM!!)
        assertTrue(state.weekN!! >= 1)
    }
}
