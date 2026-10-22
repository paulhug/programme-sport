package com.programmesport

import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.*
import org.junit.Test

/**
 * Lois du SHA sportif 525746d, exécutées sur le moteur du produit.
 * Ce n'est pas une validation Android, ni SQLCipher, ni un appareil.
 */
class SportConsolidationTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal(id: String, name: String, metric: String, target: Double) = Goal(
        id, name, "run", metric, target, "s", 1.5, now + 70L * day, GoalStatus.ACTIVE, now, now, lowerIsBetter = true,
    )

    private fun footing(id: String, minutes: Int, agoDays: Int, state: ActivityState = ActivityState.COMPLETED) =
        Activity(
            id, "run", now - agoDays * day, "UTC",
            duration = minutes * 60L, distanceM = minutes * 150.0, rpe = 4.0,
            sources = listOf(Source(Origin.MANUAL, "journal", at = now - agoDays * day)),
            state = state,
        )

    private fun input(activities: List<Activity>, goals: List<Goal>) =
        Input(activities, goals, emptyList(), pack.equipment, Settings(easyPace = 420))

    private fun runSeconds(plan: Plan) = plan.steps.filter { it.exercise == "run" }.sumOf { it.seconds ?: 0 }

    private fun easy(goals: List<Goal>, activities: List<Activity>) =
        RunningPrograms.build(pack, input(activities, goals), emptyList(), now).plans
            .first { it.id.startsWith("custom-running-easy-") }

    @Test fun longGoalFollowsTheLongestDemonstratedOutingNotTheMostRecentShortOne() {
        val acts = listOf(footing("long", 70, 4), footing("short", 25, 1))
        val semi = runSeconds(easy(listOf(goal("g21", "21 km", "run_21k_seconds", 6300.0)), acts))
        val marathon = runSeconds(easy(listOf(goal("g42", "42 km", "run_42k_seconds", 14000.0)), listOf(footing("hundred", 100, 6))))
        val fifteen = runSeconds(easy(listOf(goal("g15", "15 km", "run_15k_seconds", 4500.0)), acts))
        assertEquals("21 km : 70 min démontrées, pas les 25 min récentes", 70 * 60, semi)
        assertEquals("42 km : 100 min démontrées, sous le plafond 150 min", 100 * 60, marathon)
        assertEquals("15 km : le plafond 60 min et le dernier footing restent en place", 25 * 60, fifteen)
    }

    @Test fun partialOutingFeedsTheNextPrescriptionAndAnAbandonedOneDoesNot() {
        val partial = footing("part", 48, 2, ActivityState.PARTIAL)
        val fed = runSeconds(easy(listOf(goal("g21", "21 km", "run_21k_seconds", 6300.0)), listOf(partial)))
        assertEquals(48 * 60, fed)
        val abandoned = footing("none", 80, 2, ActivityState.ABANDONED)
        val gated = abandoned.takeIf { ActivityFacts.isObserved(it) }
        assertNull(gated)
        val fallback = runSeconds(easy(listOf(goal("g21b", "21 km", "run_21k_seconds", 6300.0)), emptyList()))
        assertEquals("sans réalisé observé, la proposition reste 20 min", 20 * 60, fallback)
    }

    @Test fun anAbandonedContinuousRunPassedDirectlyDoesNotSizeTheEasyPlan() {
        // 525746d laissait easyPlan retenir un ABANDONED qui avait encore la forme d'un
        // footing. Coach.build transmet le journal tel quel : cette annulation devenait
        // le dernier footing et changeait l'horizon. Le filtre est ActivityFacts.isObserved.
        // PARTIAL reste un volume (partialOutingFeedsTheNextPrescriptionAndAnAbandonedOneDoesNot).
        val abandoned = footing("shaped", 80, 2, ActivityState.ABANDONED)
        val seconds = runSeconds(easy(listOf(goal("g21", "21 km", "run_21k_seconds", 6300.0)), listOf(abandoned)))
        assertEquals("sans réalisé observé, la proposition reste 20 min", 20 * 60, seconds)
    }

    @Test fun gripDoseComesFromAValidTestAndRejectsAMismatchedAttempt() {
        val goal = Goal("gg", "Préhension", "grip", "hang_max", 75.0, "secondes", 1.0, null, GoalStatus.ACTIVE, now, now)
        val equipment = pack.equipment.map { it.copy(confirmed = true) }
        val input = Input(emptyList(), listOf(goal), emptyList(), equipment, Settings(easyPace = 420))
        val version = pack.tests.first { it.id == "hang_max" }.version
        val valid = TestResult(
            "tg", "hang_max", 44.0, now - day, true, true,
            context = "standardized", version = version, seconds = 44.0, attempt = null,
        )
        val served = GripPrograms.build(pack, input, listOf(valid), now)
        assertNotNull(served.plan)
        assertEquals(22, served.plan!!.steps.first { it.exercise == "dead_hang" }.seconds)
        val mismatched = valid.copy(id = "tg2", attempt = "autre")
        val refused = GripPrograms.build(pack, input, listOf(mismatched), now)
        assertNull(refused.plan)
        val trajectory = Coach.build(pack, input, listOf(valid), now)
        assertTrue(trajectory.sessions.any { s -> s.goals.any { it.id == "gg" } })
    }

    @Test fun legacyActivityDecodesAndNewStatesRoundTripWithoutBecomingACorrection() {
        val legacy = """{"id":"old","sport":"walk","at":10,"zone":"UTC","sources":[{"origin":"MANUAL","name":"ancien","at":10}],"state":"COMPLETED"}"""
        val old = Codec.json.decodeFromString<Activity>(legacy)
        assertEquals(ActivityState.COMPLETED, old.state)
        assertFalse(old.corrected)
        val fresh = listOf(
            footing("p", 40, 1, ActivityState.PARTIAL).copy(corrected = true),
            footing("a", 10, 1, ActivityState.ABANDONED),
        )
        val json = Codec.json.encodeToString(ListSerializer(Activity.serializer()), fresh)
        val back = Codec.json.decodeFromString(ListSerializer(Activity.serializer()), json)
        assertEquals(fresh, back)
        val password = "motdepasse-de-test-local".toCharArray()
        try {
            val cipher = EncryptedBackup.encrypt(json.toByteArray(), password)
            assertTrue(EncryptedBackup.isEncrypted(cipher))
            assertEquals(json, EncryptedBackup.decrypt(cipher, password).toString(Charsets.UTF_8))
        } finally {
            password.fill('\u0000')
        }
    }

    @Test fun lateFusionKeepsPartialSetsAndNeverMergesADifferentState() {
        val set = SetResult("s1", "m", "bench", Block.MAIN, 1, now - day, Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), reps = 8)
        val partial = footing("p", 40, 1, ActivityState.PARTIAL).copy(sets = listOf(set))
        val imported = partial.copy(
            id = "import",
            at = partial.at + 30_000L,
            duration = 2500L,
            sets = listOf(set.copy(at = partial.at)),
            sources = listOf(Source(Origin.IMPORTED, "shealth", "rec-42", partial.at)),
        )
        val fused = ActivityFusion.reconcile(listOf(
            RawActivityObservation("p:raw", partial, receivedAt = partial.at),
            RawActivityObservation("i:raw", imported, "shealth", receivedAt = imported.at),
        ))
        assertEquals(1, fused.canonical.size)
        assertEquals(ActivityState.PARTIAL, fused.canonical.single().state)
        assertEquals(listOf("s1"), fused.canonical.single().sets.map { it.id })
        assertFalse(fused.canonical.single().corrected)
        val completed = partial.copy(id = "done", state = ActivityState.COMPLETED, sets = emptyList())
        val split = ActivityFusion.reconcile(listOf(
            RawActivityObservation("p:raw", partial, receivedAt = partial.at),
            RawActivityObservation("c:raw", completed, receivedAt = completed.at),
        ))
        assertEquals(2, split.canonical.size)
    }

    @Test fun sevenStatesStayDistinctInTheJournalWording() {
        assertEquals(
            listOf("prévue", "proposée", "commencée", "réalisée", "partiellement réalisée", "abandonnée", "annulée"),
            ActivityState.entries.map { ActivityFacts.sentenceFr(it) },
        )
        assertFalse(ActivityFacts.isObserved(Activity("x", "run", 1, "UTC", sources = emptyList(), state = ActivityState.ABANDONED)))
        assertFalse(ActivityFacts.isCompleted(Activity("y", "run", 1, "UTC", sources = emptyList(), state = ActivityState.PARTIAL)))
        assertTrue(ActivityFacts.setsAreFacts(Activity("z", "run", 1, "UTC", sources = emptyList(), state = ActivityState.PARTIAL)))
    }
}
