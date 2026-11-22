package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.D38LoadedMethods
import com.programmesport.chemin.c5.D38LoadedProjection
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

/** Actual existing Repository/P4/Room path over a synthetic walk, without a Health grant. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class D38LoadedPlacementTransactionTest {
    @Test fun bagMassReopenUndo() = runBlocking {
        var wall = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
        val clock = object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId): Clock = Clock.fixed(instant(), zone)
            override fun instant(): Instant = Instant.ofEpochMilli(wall)
        }
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "d38-${UUID.randomUUID().toString().take(8)}.db"
        val db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        try {
            val repo = Repository(db, clock)
            val pack = ContentPack.load()
            val gateway = AssistantGateway(clock)
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", easyPace = 390,
                coachMaxMinutes = 180, weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("06:00", "23:00"))), wall - 1000)
            pack.equipment.forEach { item -> repo.put("equipment", item.id,
                Codec.json.encodeToString(item.copy(confirmed = true)), wall - 1000) }
            val actual = Activity("SYNTHETIC-real-walk", "walk", wall - 8 * 86_400_000L, "UTC", duration = 3600,
                sources = emptyList(), state = ActivityState.COMPLETED)
            repo.put("activity", actual.id, Codec.json.encodeToString(actual), actual.at)
            val phrase = "Finir la Diagonale des Fous"
            val spec = AmbitionUnderstanding.understand(phrase)
            val initial = CheminProjector.project(spec, repo.ambitionFacts(pack))
            val draft = repo.prepareAmbition(initial, 0, pack)
            val created = repo.confirmAmbition(draft, gateway, gateway.approveReviewed(draft.request, false), pack)
            wall += 10
            val activitiesBefore = repo.currentKinds(setOf("activity"))
            val evidenceBefore = repo.currentKinds(setOf("test", "observation", "session"))
            val requirement = CheminProjector.requirements(listOf(spec), pack)
                .single { it.selection.capacityId == "terrain.loaded_carry_endurance" }
            val configuration = AmbitionProtocols.configure(phrase, pack, listOf(AmbitionProtocolChoice(requirement.id,
                conditions = mapOf("scope_id" to D38LoadedMethods.WALK_SCOPE, "carried_kg" to "5",
                    "duration_minutes" to "60", "terrain" to "FLAT", "change" to "INITIAL",
                    "for_civil_day" to "2026-10-26", "heat" to "NOT_STRONG"))))
            val beforeConfiguration = repo.backup()
            val configReview = repo.prepareAmbitionConfiguration(created.entity, configuration, pack)
            assertEquals(beforeConfiguration, repo.backup())
            repo.confirmAmbitionConfiguration(configReview, gateway, gateway.approveReviewed(configReview.request, false), pack)
            wall += 10
            val pathReview = repo.preparePathDecision(created.entity, PathDecision.ADOPT, pack)
            repo.confirmPathDecision(pathReview, gateway, gateway.approveReviewed(pathReview.request, false), pack)
            wall += 10
            val read = repo.readAmbitionPath(created.entity, pack)
            val fresh = CheminProjector.project(spec, read.facts, AmbitionProtocols.selections(read.goal, read.facts))
            val candidate = fresh.sessions.single { it.methodId == D38LoadedMethods.WALK_METHOD }
            val held = requireNotNull(read.goal.heldPath)
            val references = repo.backup().entries.filter { it.id in held.referenceEventIds }
            val allowed = HeldPathPlacement.review(requireNotNull(read.current), requireNotNull(read.before), fresh,
                read.facts, held.packFingerprint, held, references)
            assertTrue(allowed.reasonsFr.toString(), candidate in allowed.candidates)
            assertEquals(5.0, candidate.carriedKg!!, 0.0)
            val proposed = PathPlacement.prepare(fresh, read.facts, candidate.id,
                PathPlacement.Choice(LocalDate.parse("2026-10-26"), LocalTime.of(16, 17), "UTC", wall),
                repo.current().map { it.id }.sorted())
            assertTrue(proposed.toString(), proposed is PathPlacement.Result.Ready)
            val placement = (proposed as PathPlacement.Result.Ready).review
            val beforePlacement = repo.backup()
            assertTrue(runCatching { repo.prepareAction(CapabilityValue.WeekPlan(placement.adoption), pack = pack) }.isFailure)
            val forged = placement.copy(candidate = candidate.copy(carriedKg = 1.0))
            assertTrue(runCatching { repo.prepareAction(CapabilityValue.WeekPlan(placement.adoption), pack = pack, practiceReview = forged) }.isFailure)
            assertEquals(beforePlacement, repo.backup())
            val review = repo.prepareAction(CapabilityValue.WeekPlan(placement.adoption), pack = pack, practiceReview = placement)
            assertEquals("5 kg", review.changes(ZoneOffset.UTC).single { it.labelFr == "Poids du sac" }.afterFr)
            assertEquals(beforePlacement, repo.backup())
            wall += 3
            val receipt = repo.confirmAction(review, gateway, gateway.approveReviewed(review.request, false))
            val added = repo.currentKinds(setOf("activity")).filter { row -> activitiesBefore.none { it.id == row.id } }
            assertEquals(1, added.size)
            val activity = Codec.json.decodeFromString<Activity>(added.single().payload)
            assertEquals(ActivityState.PLANNED, activity.state)
            assertEquals(5.0, activity.carriedKg!!, 0.0)
            assertEquals(candidate.plan.steps, activity.targets)
            assertEquals(evidenceBefore, repo.currentKinds(setOf("test", "observation", "session")))
            assertFalse(read.facts.journal.health.granted)
            val reopenedDb = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
            try {
                val reopened = Repository(reopenedDb, clock)
                assertEquals(activity, Codec.json.decodeFromString<Activity>(reopened.currentKinds(setOf("activity"))
                    .single { it.entity == activity.id }.payload))
                assertEquals(5.0, HeldPathCodec.readProject(reopened.readAmbitionPath(created.entity, pack).goal.heldPath!!)
                    .sessions.single { it.methodId == D38LoadedMethods.WALK_METHOD }.carriedKg!!, 0.0)
            } finally { reopenedDb.close() }
            wall += 7_999
            repo.undoJournalChange(receipt.undo)
            assertEquals(activitiesBefore, repo.currentKinds(setOf("activity")))
            assertEquals(evidenceBefore, repo.currentKinds(setOf("test", "observation", "session")))
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun kitMassAndStaleInputs() = runBlocking {
        var wall = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
        val clock = object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId): Clock = Clock.fixed(instant(), zone)
            override fun instant(): Instant = Instant.ofEpochMilli(wall)
        }
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "kit-${UUID.randomUUID().toString().take(8)}.db"
        val db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        try {
            val repo = Repository(db, clock)
            val pack = ContentPack.load()
            val gateway = AssistantGateway(clock)
            val day = 86_400_000L
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", easyPace = 390,
                coachMaxMinutes = 180, weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("06:00", "23:00"))), wall - 1000)
            pack.equipment.forEach { item -> repo.put("equipment", item.id,
                Codec.json.encodeToString(item.copy(confirmed = true)), wall - 1000) }
            listOf(Triple("prior-long-a", 7, 90), Triple("prior-long-b", 4, 90), Triple("prior-easy-a", 5, 60),
                Triple("prior-easy-b", 1, 60), Triple("support-a", -1, 60), Triple("support-b", -2, 60),
                Triple("support-c", -3, 60)).forEach { (id, ago, minutes) ->
                val a = Activity("SYNTHETIC-$id", "run", wall - ago * day, "UTC", duration = minutes * 60L, rpe = 3.0,
                    sources = emptyList(), state = if (ago < 0) ActivityState.PLANNED else ActivityState.COMPLETED)
                repo.put("activity", a.id, Codec.json.encodeToString(a), a.at)
            }
            val phrase = "Finir la Diagonale des Fous"
            val spec = AmbitionUnderstanding.understand(phrase)
            // A real declared fixture deadline, not a date invented by either adapter.
            val goal = Goal("ambition-${UUID.randomUUID()}", phrase, null, "free", null, "", 1.0,
                wall + 30 * day, GoalStatus.ACTIVE, wall - 1000, wall - 1000)
            repo.put("goal", goal.id, Codec.json.encodeToString(goal), goal.created)
            val requirements = CheminProjector.requirements(listOf(spec), pack)
            val ultra = requirements.single { it.selection.capacityId == "energy.ultra_endurance" }
            val loaded = requirements.single { it.selection.capacityId == "terrain.loaded_carry_endurance" }
            val ultraChoice = AmbitionProtocolChoice(ultra.id, conditions = mapOf("scope_id" to UltraRunning.SCOPE,
                "cycle_start" to "2026-10-26", "fatigue_week" to "2026-10-26", "fatigue_previous_week" to "false",
                "fatigue_current_week" to "false", "race_distance_m" to "165000", "race_duration_hours" to null))
            suspend fun save(choices: List<AmbitionProtocolChoice>) {
                val configuration = AmbitionProtocols.configure(phrase, pack, choices)
                val draft = repo.prepareAmbitionConfiguration(goal.id, configuration, pack)
                repo.confirmAmbitionConfiguration(draft, gateway, gateway.approveReviewed(draft.request, false), pack)
                wall += 10
            }
            save(listOf(ultraChoice))
            val configured = repo.readAmbitionPath(goal.id, pack)
            val baseProject = CheminProjector.project(spec, configured.facts, AmbitionProtocols.selections(configured.goal, configured.facts))
            val base = baseProject.sessions.single { it.methodId == UltraRunning.METHOD }
            val option = D38LoadedProjection.options(configured.goal, configured.facts).single { it.candidateId == base.id }
            val fields = mapOf("scope_id" to D38LoadedMethods.KIT_SCOPE, "carried_kg" to "2,375",
                "for_civil_day" to option.envelope.civilDay, "heat" to "NOT_STRONG", "candidate_id" to option.candidateId,
                "base_plan_id" to option.planId, "base_hash" to option.baseHash)
            fun choice(values: Map<String, String?>) = AmbitionProtocolChoice(loaded.id, conditions = values)
            save(listOf(ultraChoice, choice(fields)))
            val adopt = repo.preparePathDecision(goal.id, PathDecision.ADOPT, pack)
            repo.confirmPathDecision(adopt, gateway, gateway.approveReviewed(adopt.request, false), pack)
            wall += 10
            suspend fun currentPlacement(): PathPlacement.Review {
                val read = repo.readAmbitionPath(goal.id, pack)
                val fresh = CheminProjector.project(spec, read.facts, AmbitionProtocols.selections(read.goal, read.facts))
                val candidate = fresh.sessions.single { it.methodId == UltraRunning.METHOD && it.carriedKg != null }
                val result = PathPlacement.prepare(fresh, read.facts, candidate.id,
                    PathPlacement.Choice(LocalDate.parse(candidate.envelope!!.civilDay), LocalTime.of(16, 17), "UTC", wall),
                    repo.current().map { it.id }.sorted())
                assertTrue(result.toString(), result is PathPlacement.Result.Ready)
                return (result as PathPlacement.Result.Ready).review
            }
            val placement = currentPlacement()
            assertEquals(base.plan, placement.candidate.plan)
            assertEquals(base.envelope, placement.candidate.envelope)
            val activitiesBefore = repo.currentKinds(setOf("activity"))
            val evidenceBefore = repo.currentKinds(setOf("test", "observation", "session"))
            val before = repo.backup()
            val missingMass = placement.copy(candidate = placement.candidate.copy(carriedKg = null))
            assertTrue(runCatching { repo.prepareAction(CapabilityValue.WeekPlan(placement.adoption), pack = pack,
                practiceReview = missingMass) }.isFailure)
            assertEquals(before, repo.backup())
            val draft = repo.prepareAction(CapabilityValue.WeekPlan(placement.adoption), pack = pack, practiceReview = placement)
            assertEquals("2,375 kg", draft.changes(ZoneOffset.UTC).single { it.labelFr == "Poids du sac" }.afterFr)
            assertEquals(before, repo.backup())
            wall += 3
            val receipt = repo.confirmAction(draft, gateway, gateway.approveReviewed(draft.request, false))
            val added = repo.currentKinds(setOf("activity")).filter { row -> activitiesBefore.none { it.id == row.id } }
            assertEquals(1, added.size)
            val activity = Codec.json.decodeFromString<Activity>(added.single().payload)
            assertEquals(ActivityState.PLANNED, activity.state)
            assertEquals(2.375, activity.carriedKg!!, 0.0)
            assertEquals(base.plan.steps, activity.targets)
            val reopenedDb = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
            try {
                val reopened = Repository(reopenedDb, clock)
                assertEquals(activity, Codec.json.decodeFromString<Activity>(reopened.currentKinds(setOf("activity"))
                    .single { it.entity == activity.id }.payload))
                assertEquals(2.375, HeldPathCodec.readProject(reopened.readAmbitionPath(goal.id, pack).goal.heldPath!!)
                    .sessions.single { it.carriedKg != null }.carriedKg!!, 0.0)
            } finally { reopenedDb.close() }
            wall += 7_999
            repo.undoJournalChange(receipt.undo)
            assertEquals(activitiesBefore, repo.currentKinds(setOf("activity")))
            assertEquals(evidenceBefore, repo.currentKinds(setOf("test", "observation", "session")))
            suspend fun refusesWithoutWrite(review: PathPlacement.Review) {
                val beforeRefusal = repo.backup()
                assertTrue(runCatching { repo.prepareAction(CapabilityValue.WeekPlan(review.adoption), pack = pack,
                    practiceReview = review) }.isFailure)
                assertEquals(beforeRefusal, repo.backup())
            }
            val oldBag = currentPlacement()
            save(listOf(ultraChoice, choice(fields + ("carried_kg" to "2,5"))))
            refusesWithoutWrite(oldBag)
            val oldHeat = currentPlacement()
            save(listOf(ultraChoice, choice(fields + ("carried_kg" to "2,5") + ("heat" to "STRONG"))))
            refusesWithoutWrite(oldHeat)
            save(listOf(ultraChoice, choice(fields)))
            val oldCalendar = currentPlacement()
            val intended = Activity("SYNTHETIC-future-kit", "run", wall + 2 * day, "UTC", duration = 3600,
                carriedKg = 2.375, targets = base.plan.steps, sources = emptyList(), state = ActivityState.PLANNED)
            repo.put("activity", intended.id, Codec.json.encodeToString(intended), intended.at)
            refusesWithoutWrite(oldCalendar)
            assertFalse(repo.readAmbitionPath(goal.id, pack).facts.journal.health.granted)
            assertEquals(evidenceBefore, repo.currentKinds(setOf("test", "observation", "session")))
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
