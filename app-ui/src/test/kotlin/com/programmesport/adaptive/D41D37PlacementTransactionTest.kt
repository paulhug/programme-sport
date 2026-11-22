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

/** Combined D41/D37 through actual canonical P4 owners; Room host qualification, not a physical-device claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class D41D37PlacementTransactionTest {
    @Test fun nightUltraReopenUndo() = runBlocking {
        var wall = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
        val clock = object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId): Clock = Clock.fixed(instant(), zone)
            override fun instant(): Instant = Instant.ofEpochMilli(wall)
        }
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "d41-${UUID.randomUUID().toString().take(8)}.db"
        val db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        val protection: suspend (PathFacts) -> D37PracticeRuntime? = {
            D37PracticeRuntime("SYNTHETIC-sleep-not-read", clock.millis(), D37PracticeRuntime.Mode.NOT_READ)
        }
        try {
            val repo = Repository(db, clock, protection)
            val pack = ContentPack.load()
            val gateway = AssistantGateway(clock)
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390,
                timeZoneId = "UTC", coachMaxMinutes = 180, weeklyMinutes = (1..7).associateWith { 180 },
                windows = listOf("06:00", "23:00"))), wall - 1000)
            pack.equipment.forEach { item -> repo.put("equipment", item.id,
                Codec.json.encodeToString(item.copy(confirmed = true)), wall - 1000) }
            listOf(Triple("prior-long-a", 7, 90), Triple("prior-long-b", 4, 90),
                Triple("prior-easy-a", 5, 60), Triple("prior-easy-b", 1, 60),
                Triple("support-a", -1, 60), Triple("support-b", -2, 60), Triple("support-c", -3, 60)).forEach { (id, days, minutes) ->
                val activity = Activity("SYNTHETIC-$id", "run", wall - days * 86_400_000L, "UTC",
                    duration = minutes * 60L, rpe = 3.0, sources = emptyList(),
                    state = if (days < 0) ActivityState.PLANNED else ActivityState.COMPLETED)
                repo.put("activity", activity.id, Codec.json.encodeToString(activity), activity.at)
            }
            val phrase = "Finir la Diagonale des Fous et m'entraîner la nuit"
            val spec = AmbitionUnderstanding.understand(phrase)
            val initial = CheminProjector.project(spec, repo.ambitionFacts(pack))
            val initialReview = repo.prepareAmbition(initial, 0, pack)
            val first = repo.confirmAmbition(initialReview, gateway,
                gateway.approveReviewed(initialReview.request, false), pack)
            wall += 10
            val goalId = first.entity
            val activitiesBefore = repo.currentKinds(setOf("activity"))
            val evidenceBefore = repo.currentKinds(setOf("test", "observation", "session"))
            val requirements = CheminProjector.requirements(listOf(spec), pack)
            val ultra = requirements.single { it.selection.capacityId == "energy.ultra_endurance" }
            val night = requirements.single { it.selection.capacityId == "terrain.night" }
            val fields = mapOf("scope_id" to UltraRunning.SCOPE, "cycle_start" to "2026-10-26",
                "fatigue_week" to "2026-10-26", "fatigue_previous_week" to "false", "fatigue_current_week" to "false",
                "race_distance_m" to "165000", "race_duration_hours" to null)
            suspend fun save(configuration: AmbitionConfiguration) {
                val before = repo.backup()
                val review = repo.prepareAmbitionConfiguration(goalId, configuration, pack)
                assertEquals("Configuration preview is read only", before, repo.backup())
                repo.confirmAmbitionConfiguration(review, gateway, gateway.approveReviewed(review.request, false), pack)
                wall += 10
            }
            // Each voluntary declaration follows its real existing P4, with no test or activity written.
            save(AmbitionProtocols.configure(phrase, pack, listOf(AmbitionProtocolChoice(ultra.id, conditions = fields))))
            val configured = repo.readAmbitionPath(goalId, pack)
            val baseProject = CheminProjector.project(spec, configured.facts,
                AmbitionProtocols.selections(configured.goal, configured.facts))
            val base = baseProject.sessions.single { it.methodId == UltraRunning.METHOD }
            val date = LocalDate.parse(base.envelope!!.civilDay)
            val start = date.atTime(20, 17).toInstant(ZoneOffset.UTC).toEpochMilli()
            val declaredNight = D37PracticeDeclaration.nightChoice(night.id, base, NightRehearsal.Request(start,
                "UTC", "SYNTHETIC-known-public-loop", date, true,
                NightRehearsal.Checklist(true, true, true, true), NightRehearsal.Fatigue.UNKNOWN), wall)
            save(AmbitionProtocols.configure(phrase, pack,
                requireNotNull(configured.goal.ambitionConfiguration).choices + declaredNight))
            val beforeAdoption = repo.backup()
            val pathReview = repo.preparePathDecision(goalId, PathDecision.ADOPT, pack)
            assertEquals("C7 preview is read only", beforeAdoption, repo.backup())
            repo.confirmPathDecision(pathReview, gateway, gateway.approveReviewed(pathReview.request, false), pack)
            wall += 10
            assertEquals(activitiesBefore, repo.currentKinds(setOf("activity")))
            assertEquals(evidenceBefore, repo.currentKinds(setOf("test", "observation", "session")))

            val read = repo.readAmbitionPath(goalId, pack)
            assertFalse(read.facts.journal.health.granted)
            assertTrue(read.facts.journal.observations.isEmpty())
            val fresh = CheminProjector.project(spec, read.facts, AmbitionProtocols.selections(read.goal, read.facts))
            val candidate = fresh.sessions.single { it.methodId == UltraRunning.METHOD }
            val marked = candidate.plan.steps.single { D37PracticeMarkers.read(it.id)?.kind == D37PracticeMarkers.Kind.NIGHT_REHEARSAL }
            assertTrue(UltraRunning.isUltraStep(marked.id))
            assertEquals(base.envelope, candidate.envelope)
            val unwrappedDose = candidate.plan.steps.map { step ->
                D37PracticeMarkers.read(step.id)?.let { marker ->
                    step.copy(id = marker.originalStepId,
                        instruction = base.plan.steps.single { it.id == marker.originalStepId }.instruction)
                } ?: step
            }
            assertEquals("Night adds neither time, intensity, load nor recovery dose", base.plan.steps, unwrappedDose)
            val held = requireNotNull(read.goal.heldPath)
            val references = repo.backup().entries.filter { it.id in held.referenceEventIds }
            val allowed = HeldPathPlacement.review(requireNotNull(read.current), requireNotNull(read.before), fresh,
                read.facts, held.packFingerprint, held, references)
            assertTrue(allowed.reasonsFr.toString(), allowed.candidates.any { it == candidate })
            val chosen = PathPlacement.prepare(fresh, read.facts, candidate.id,
                PathPlacement.Choice(date, LocalTime.of(20, 17), "UTC", wall), repo.current().map { it.id }.sorted())
            assertTrue(chosen.toString(), chosen is PathPlacement.Result.Ready)
            val ready = (chosen as PathPlacement.Result.Ready).review
            val beforePlacement = repo.backup()
            assertTrue("Both typed replay owners require the existing P4 review",
                runCatching { repo.prepareAction(CapabilityValue.WeekPlan(ready.adoption), pack = pack) }.isFailure)
            assertEquals(beforePlacement, repo.backup())
            val draft = repo.prepareAction(CapabilityValue.WeekPlan(ready.adoption), pack = pack, practiceReview = ready)
            assertEquals(beforePlacement, repo.backup())
            wall += 3
            val receipt = repo.confirmAction(draft, gateway, gateway.approveReviewed(draft.request, false))
            val added = repo.currentKinds(setOf("activity")).filter { row -> activitiesBefore.none { it.id == row.id } }
            assertEquals(1, added.size)
            val activity = Codec.json.decodeFromString<Activity>(added.single().payload)
            assertEquals(ActivityState.PLANNED, activity.state)
            assertEquals(start, activity.at)
            assertEquals(candidate.plan.steps, activity.targets)
            assertEquals(evidenceBefore, repo.currentKinds(setOf("test", "observation", "session")))
            val reopenedDb = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
            try {
                val reopened = Repository(reopenedDb, clock, protection)
                assertEquals(activity, Codec.json.decodeFromString<Activity>(reopened.currentKinds(setOf("activity"))
                    .single { it.entity == activity.id }.payload))
                assertEquals(read.goal.heldPath, reopened.readAmbitionPath(goalId, pack).goal.heldPath)
            } finally { reopenedDb.close() }
            wall += 7_999
            repo.undoJournalChange(receipt.undo)
            assertEquals(activitiesBefore, repo.currentKinds(setOf("activity")))
            assertEquals(evidenceBefore, repo.currentKinds(setOf("test", "observation", "session")))
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
