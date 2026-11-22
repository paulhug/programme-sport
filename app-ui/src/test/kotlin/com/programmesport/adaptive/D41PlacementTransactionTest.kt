package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.*
import com.programmesport.chemin.c6.*
import com.programmesport.chemin.c7.HeldPathPlacement
import java.time.*
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Actual configuration, C7 adoption, placement P4, Room reopening and undo; no extra calendar or writer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class D41PlacementTransactionTest {
    private class Live {
        var wall = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
        val clock = object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId): Clock = Clock.fixed(instant(), zone)
            override fun instant(): Instant = Instant.ofEpochMilli(wall)
        }
    }
    private data class Fixture(val repo: Repository, val pack: Pack, val live: Live,
        val goalId: String, val context: Context, val databaseName: String) {
        suspend fun configuredAndAdopted() {
            val goal = repo.readAmbitionPath(goalId, pack).goal
            val requirement = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(goal.name)), pack)
                .single { it.selection.capacityId == "energy.ultra_endurance" }
            val fields = mapOf("scope_id" to UltraRunning.SCOPE, "cycle_start" to "2026-10-26",
                "fatigue_week" to "2026-10-26", "fatigue_previous_week" to "false", "fatigue_current_week" to "false",
                "race_distance_m" to "165000", "race_duration_hours" to null)
            val configuration = AmbitionProtocols.configure(goal.name, pack,
                listOf(AmbitionProtocolChoice(requirement.id, conditions = fields)))
            val before = repo.backup()
            val review = repo.prepareAmbitionConfiguration(goal.id, configuration, pack)
            assertEquals(before, repo.backup())
            val gateway = AssistantGateway(live.clock)
            repo.confirmAmbitionConfiguration(review, gateway, gateway.approveReviewed(review.request, false), pack)
            live.wall += 10
            val beforeAdoption = repo.backup()
            val path = repo.preparePathDecision(goal.id, PathDecision.ADOPT, pack)
            assertEquals(beforeAdoption, repo.backup())
            repo.confirmPathDecision(path, gateway, gateway.approveReviewed(path.request, false), pack)
            live.wall += 10
        }
        suspend fun ready(): PathPlacement.Review {
            val read = repo.readAmbitionPath(goalId, pack)
            val project = CheminProjector.project(AmbitionUnderstanding.understand(read.goal.name), read.facts,
                AmbitionProtocols.selections(read.goal, read.facts))
            val candidate = project.sessions.single { it.methodId == UltraRunning.METHOD }
            val held = requireNotNull(read.goal.heldPath)
            val references = repo.backup().entries.filter { it.id in held.referenceEventIds }
            val allowed = HeldPathPlacement.review(requireNotNull(read.current), requireNotNull(read.before),
                project, read.facts, held.packFingerprint, held, references)
            assertTrue(allowed.reasonsFr.toString(), allowed.candidates.any { it == candidate })
            val choice = PathPlacement.Choice(LocalDate.parse(candidate.envelope!!.civilDay), LocalTime.of(14, 0),
                "UTC", live.wall)
            val result = PathPlacement.prepare(project, read.facts, candidate.id, choice,
                repo.current().map { it.id }.sorted())
            assertTrue(result.toString(), result is PathPlacement.Result.Ready)
            return (result as PathPlacement.Result.Ready).review
        }
    }
    private fun runCase(longMinutes: Int = 90, body: suspend Fixture.() -> Unit) = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Robolectric isolates every method; keep native Windows SQLite journal paths below MAX_PATH.
        val name = "s.db"
        val db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        try {
            val live = Live()
            val repo = Repository(db, live.clock)
            val pack = ContentPack.load()
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390,
                timeZoneId = "UTC", coachMaxMinutes = 180, weeklyMinutes = (1..7).associateWith { 180 },
                windows = listOf("06:00", "23:00"))), live.wall - 1000)
            pack.equipment.forEach { equipment -> repo.put("equipment", equipment.id,
                Codec.json.encodeToString(equipment.copy(confirmed = true)), live.wall - 1000) }
            val day = 86_400_000L
            val runs = listOf(Triple("prior-long-a", 7, longMinutes), Triple("prior-long-b", 4, longMinutes),
                Triple("prior-easy-a", 5, 60), Triple("prior-easy-b", 1, 60),
                Triple("support-a", -1, 60), Triple("support-b", -2, 60), Triple("support-c", -3, 60))
            runs.forEach { (id, days, minutes) ->
                val activity = Activity("SYNTHETIC-$id", "run", live.wall - days * day, "UTC", duration = minutes * 60L,
                    rpe = 3.0, sources = emptyList(),
                    state = if (days < 0) ActivityState.PLANNED else ActivityState.COMPLETED)
                repo.put("activity", activity.id, Codec.json.encodeToString(activity), activity.at)
            }
            val initial = CheminProjector.project(AmbitionUnderstanding.understand("Finir la Diagonale des Fous"), repo.ambitionFacts(pack))
            val review = repo.prepareAmbition(initial, 0, pack)
            val gateway = AssistantGateway(live.clock)
            val receipt = repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack)
            live.wall += 10
            Fixture(repo, pack, live, receipt.entity, context, name).body()
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun actualConfigurationAndHeldAdoptionPlaceOneExactActivityReopenAndUndo() = runCase {
        val activities = repo.currentKinds(setOf("activity"))
        val evidence = repo.currentKinds(setOf("test", "observation", "session"))
        configuredAndAdopted()
        assertEquals(activities, repo.currentKinds(setOf("activity")))
        val ready = ready()
        val before = repo.backup()
        val draft = repo.prepareAction(CapabilityValue.WeekPlan(ready.adoption), pack = pack, practiceReview = ready)
        assertEquals(before, repo.backup())
        val gateway = AssistantGateway(live.clock)
        live.wall += 3 // The transaction's actual read may finish after the reviewed snapshot.
        val receipt = repo.confirmAction(draft, gateway, gateway.approveReviewed(draft.request, false))
        val added = repo.currentKinds(setOf("activity")).filter { row -> activities.none { it.id == row.id } }
        assertEquals(1, added.size)
        val activity = Codec.json.decodeFromString<Activity>(added.single().payload)
        assertEquals(ActivityState.PLANNED, activity.state)
        assertEquals(ready.startAt, activity.at)
        assertEquals(ready.candidate.plan.steps, activity.targets)
        assertEquals(evidence, repo.currentKinds(setOf("test", "observation", "session")))
        val second = Room.databaseBuilder(context, LocalDatabase::class.java, databaseName).build()
        try { assertEquals(activity, Codec.json.decodeFromString<Activity>(Repository(second, live.clock)
            .currentKinds(setOf("activity")).single { it.entity == activity.id }.payload)) }
        finally { second.close() }
        live.wall += 7_999
        repo.undoJournalChange(receipt.undo)
        assertEquals(activities, repo.currentKinds(setOf("activity")))
    }

    @Test fun missingOrForgedReviewAndFutureDayCannotAuthorizeAnyPlacement() = runCase {
        configuredAndAdopted()
        val ready = ready()
        val before = repo.backup()
        assertTrue(runCatching { repo.prepareAction(CapabilityValue.WeekPlan(ready.adoption), pack = pack) }.isFailure)
        val forged = ready.copy(candidate = ready.candidate.copy(methodVersion = "unreviewed-version"))
        assertTrue(runCatching { repo.prepareAction(CapabilityValue.WeekPlan(ready.adoption), pack = pack,
            practiceReview = forged) }.isFailure)
        assertEquals(before, repo.backup())
        val read = repo.readAmbitionPath(goalId, pack)
        assertTrue(D41UltraMethods.placementBlockers(ready.candidate, read.facts,
            ready.startAt + 86_400_000L).isNotEmpty())
        assertEquals(before, repo.backup())
    }

    @Test fun removingCanonicalFutureSupportAfterP4ReviewCannotConsumeAStaleMargin() = runCase {
        configuredAndAdopted()
        val ready = ready()
        val draft = repo.prepareAction(CapabilityValue.WeekPlan(ready.adoption), pack = pack, practiceReview = ready)
        val removed = repo.currentKinds(setOf("activity")).single { it.entity == "SYNTHETIC-support-a" }
        val activity = Codec.json.decodeFromString<Activity>(removed.payload)
        repo.put("activity", activity.id, Codec.json.encodeToString(activity.copy(state = ActivityState.CANCELLED)), activity.at)
        val before = repo.backup()
        val gateway = AssistantGateway(live.clock)
        val permit = gateway.approveReviewed(draft.request, false)
        assertTrue(runCatching { repo.confirmAction(draft, gateway, permit) }.isFailure)
        assertEquals(before, repo.backup())
        assertTrue(runCatching { repo.confirmAction(draft, gateway, permit) }.isFailure)
        assertEquals(before, repo.backup())
    }

    @Test fun existingAerobicBaseStillAuthenticatesAnExplicitD41ReviewWithoutRequiringUltraMarkers() = runCase(longMinutes = 45) {
        configuredAndAdopted()
        val ready = ready()
        assertFalse(D41UltraMethods.requiresPlacementReplay(ready.adoption.activities))
        assertEquals(UltraRunning.METHOD, ready.candidate.methodId)
        val before = repo.backup()
        val forged = ready.copy(candidate = ready.candidate.copy(methodVersion = "unreviewed-base-version"))
        assertTrue(runCatching { repo.prepareAction(CapabilityValue.WeekPlan(ready.adoption), pack = pack,
            practiceReview = forged) }.isFailure)
        assertEquals(before, repo.backup())
        val draft = repo.prepareAction(CapabilityValue.WeekPlan(ready.adoption), pack = pack, practiceReview = ready)
        val gateway = AssistantGateway(live.clock)
        repo.confirmAction(draft, gateway, gateway.approveReviewed(draft.request, false))
        assertEquals(before.entries.filter { it.kind == "activity" }.map { it.entity }.distinct().size + 1,
            repo.currentKinds(setOf("activity")).size)
    }
}
