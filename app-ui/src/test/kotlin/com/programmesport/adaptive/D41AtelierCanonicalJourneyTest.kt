package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import java.time.*
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Real controller and Room heads: only the exact persisted choice may resolve its own authority. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class D41AtelierCanonicalJourneyTest {
    private class DraftMemory : AmbitionDraftPersistence {
        @Volatile var value: AmbitionDraft? = null
        override fun load() = value
        override fun save(draft: AmbitionDraft) { value = draft }
        override fun clear() { value = null }
    }
    private suspend fun await(controller: AmbitionAtelierController) {
        withTimeout(15_000) { while (controller.busy.value) delay(10) }
    }

    @Test fun reopenedCanonicalConditionsProduceUltraButChangedOrCreationDraftCannotBorrowTheGoal() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val at = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
            var wall = at
            val clock = object : Clock() {
                override fun getZone(): ZoneId = ZoneOffset.UTC
                override fun withZone(zone: ZoneId): Clock = Clock.fixed(instant(), zone)
                override fun instant(): Instant = Instant.ofEpochMilli(wall)
            }
            val repo = Repository(db, clock)
            val pack = ContentPack.load()
            val phrase = "Finir la Diagonale des Fous"
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390,
                timeZoneId = "UTC", coachMaxMinutes = 180, weeklyMinutes = (1..7).associateWith { 180 },
                windows = listOf("06:00", "23:00"))), at - 1000)
            pack.equipment.forEach { equipment -> repo.put("equipment", equipment.id,
                Codec.json.encodeToString(equipment.copy(confirmed = true)), at - 1000) }
            for ((id, days, minutes) in listOf(Triple("long-a", 7, 90), Triple("long-b", 4, 90),
                Triple("easy-a", 5, 60), Triple("easy-b", 1, 60), Triple("support-a", -1, 60),
                Triple("support-b", -2, 60), Triple("support-c", -3, 60))) {
                val activity = Activity("SYNTHETIC-controller-$id", "run", at - days * 86_400_000L, "UTC",
                    duration = minutes * 60L, rpe = 3.0, sources = emptyList(),
                    state = if (days < 0) ActivityState.PLANNED else ActivityState.COMPLETED)
                repo.put("activity", activity.id, Codec.json.encodeToString(activity), activity.at)
            }
            val initial = CheminProjector.project(AmbitionUnderstanding.understand(phrase), repo.ambitionFacts(pack))
            val adoption = repo.prepareAmbition(initial, 0, pack)
            val gateway = AssistantGateway(clock)
            val goalId = repo.confirmAmbition(adoption, gateway, gateway.approveReviewed(adoption.request, false), pack).entity
            val requirement = initial.requirements.single { it.selection.capacityId == "energy.ultra_endurance" }
            val choice = AmbitionProtocolChoice(requirement.id, conditions = mapOf("scope_id" to UltraRunning.SCOPE,
                "cycle_start" to "2026-10-26", "fatigue_week" to "2026-10-26", "fatigue_previous_week" to "false",
                "fatigue_current_week" to "false", "race_distance_m" to "165000", "race_duration_hours" to null))
            val configuration = AmbitionProtocols.configure(phrase, pack, listOf(choice))
            val reviewed = repo.prepareAmbitionConfiguration(goalId, configuration, pack)
            repo.confirmAmbitionConfiguration(reviewed, gateway, gateway.approveReviewed(reviewed.request, false), pack)
            wall += 10 // Read after the monotonic P4 recording instant, as the live application does.
            val canonical = repo.readAmbitionPath(goalId, pack)
            val direct = CheminProjector.project(AmbitionUnderstanding.understand(phrase), canonical.facts,
                AmbitionProtocols.selections(canonical.goal, canonical.facts))
            assertTrue("The fixture must independently admit D41 before testing its controller: ${direct.reasonsFr}",
                direct.sessions.any { it.methodId == UltraRunning.METHOD })
            val before = repo.backup()
            val errors = CopyOnWriteArrayList<String>()
            val controller = AmbitionAtelierController(scope, repo, pack, DraftMemory(), {}, { errors += it })

            controller.openGoal(goalId)
            await(controller)
            assertTrue(errors.toString(), errors.isEmpty())
            assertEquals(goalId, controller.editingGoalId.value)
            assertEquals(configuration, controller.configuration.value)
            assertTrue("The actual reopened canonical Goal must expose its qualified ultra candidate",
                controller.presentation.value.path.sessions.any { it.candidate.methodId == UltraRunning.METHOD })
            assertEquals(before, repo.backup())

            controller.updateProtocolChoice(choice.copy(conditions = choice.conditions + ("race_distance_m" to "164000")))
            await(controller)
            assertFalse("A changed declaration is still a draft until its own P4 confirmation",
                controller.presentation.value.path.sessions.any { it.candidate.methodId == UltraRunning.METHOD })
            assertEquals(before, repo.backup())

            controller.updateProtocolChoice(choice)
            await(controller)
            assertTrue("Returning exactly to the current Goal may resolve only that Goal again",
                controller.presentation.value.path.sessions.any { it.candidate.methodId == UltraRunning.METHOD })
            assertEquals(before, repo.backup())

            controller.closeEditor()
            controller.edit(phrase)
            controller.confirmUnderstanding()
            await(controller)
            controller.updateProtocolChoice(choice)
            await(controller)
            assertNull(controller.editingGoalId.value)
            assertFalse("A separate creation draft with identical words and fields must never borrow the saved Goal",
                controller.presentation.value.path.sessions.any { it.candidate.methodId == UltraRunning.METHOD })
            assertEquals(before, repo.backup())
            assertTrue(errors.toString(), errors.isEmpty())
        } finally {
            scope.cancel()
            scope.coroutineContext[Job]?.join()
            db.close()
        }
    }
}
