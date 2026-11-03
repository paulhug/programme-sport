package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.*
import com.programmesport.chemin.c6.*
import com.programmesport.chemin.c7.*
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

/** Actual immutable Room rows, synthetic facts. This is the C7 read boundary, not a native or complete P4 D37 journey. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class D37HeldCanonicalRowsTest {
    @Test fun repositorySuppliesTheActualPreAdoptionRowsWhileFreshPlacementKeepsActualCurrentSources() = runBlocking {
        val at = Instant.parse("2026-11-02T00:00:00Z").toEpochMilli()
        var wall = at
        val clock = object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId): Clock = Clock.fixed(instant(), zone)
            override fun instant(): Instant = Instant.ofEpochMilli(wall)
        }
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        try {
            val repo = Repository(db, clock)
            val pack = ContentPack.load()
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, timeZoneId = "UTC",
                weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))), at)
            d37SyntheticRunningReference(repo, pack, at - 172800000)
            val easy = Activity("SYNTHETIC-easy", "run", at - 345600000, "UTC", duration = 2700,
                distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC", at = at - 345600000)))
            repo.put("activity", easy.id, Codec.json.encodeToString(easy), easy.at)
            val phrase = "Je veux courir 10 km sur route en moins de 50 minutes et réussir un trail de nuit."
            val spec = AmbitionUnderstanding.understand(phrase)
            val base = CheminProjector.project(spec, repo.ambitionFacts(pack))
            val candidate = base.sessions.first { it.plan.id.startsWith("custom-running-easy-") }
            val required = CheminProjector.requirements(listOf(spec), pack)
            val road = required.single { it.selection.scopeId == PathMethods.RUN_SCOPE }
            val night = required.single { it.selection.capacityId == "terrain.night" }
            val day = LocalDate.parse(candidate.envelope!!.civilDay)
            val declared = D37PracticeDeclaration.nightChoice(night.id, candidate, NightRehearsal.Request(
                day.atTime(20, 17).toInstant(ZoneOffset.UTC).toEpochMilli(), "UTC", "SYNTHETIC-known-loop", day, true,
                NightRehearsal.Checklist(true, true, true, true), NightRehearsal.Fatigue.UNKNOWN), at)
            val baseChoice = AmbitionProtocolChoice(road.id, road.selection.conditions.getValue("protocol"),
                road.selection.conditions.getValue("protocol_version"), road.selection.conditions - setOf("protocol", "protocol_version"))
            val goal = AmbitionAdoption.goal(base, 0, at).copy(ambitionConfiguration = AmbitionConfiguration(phrase,
                pack.version, AmbitionProtocols.packFingerprint(pack), listOf(baseChoice, declared)))
            // Canonical fixture insertion; no claim that this substitutes for the D37 human confirmation journey.
            repo.createGoals(listOf(goal))
            fun runtime(facts: PathFacts) = facts.copy(practiceRuntime =
                D37PracticeRuntime("SYNTHETIC-unread-health", facts.at, D37PracticeRuntime.Mode.NOT_READ))
            val before = runtime(repo.ambitionFacts(pack))
            val project = CheminProjector.project(spec, before, AmbitionProtocols.selections(goal, before))
            assertEquals(1, project.sessions.count { c -> c.plan.steps.any { it.id.startsWith("d37-night-v1/") } })
            val decision = HeldPathDecision("SYNTHETIC-decision", "SYNTHETIC-proposal", PathDecision.ADOPT, at,
                JournalFingerprint.of(before.journal), AmbitionProtocols.packFingerprint(pack), "Décision de fixture synthétique.")
            val held = HeldPathCodec.capture(project, before.journal, pack, at, decision)
            val oldRows = repo.backup().entries.associateBy { it.id }
            repo.put("goal", goal.id, Codec.json.encodeToString(goal.copy(heldPath = held)), at)
            val early = repo.readAmbitionPath(goal.id, pack)
            val earlyHead = early.facts.journal.entries.single { it.kind == "goal" }
            assertTrue(earlyHead.recorded > early.facts.at)
            val earlyFacts = runtime(early.facts)
            val earlyProject = CheminProjector.project(spec, earlyFacts, AmbitionProtocols.selections(early.goal, earlyFacts))
            assertTrue(HeldPathPlacement.review(requireNotNull(early.current), requireNotNull(early.before), earlyProject,
                earlyFacts, held.packFingerprint, early.goal.heldPath, early.canonicalReferenceEntries).candidates.isEmpty())
            wall = at + 10 // Follow the real immutable event clock, never relax the production source guard.
            val read = repo.readAmbitionPath(goal.id, pack)
            assertEquals(held.referenceEventIds.toSet(), read.canonicalReferenceEntries.map { it.id }.toSet())
            read.canonicalReferenceEntries.forEach { assertEquals(oldRows.getValue(it.id), it) }
            assertEquals(before.journal, read.before)
            assertEquals(project, read.current)
            val freshFacts = runtime(read.facts)
            val fresh = CheminProjector.project(spec, freshFacts, AmbitionProtocols.selections(read.goal, freshFacts))
            val oldHead = read.canonicalReferenceEntries.single { it.kind == "goal" }
            val newHead = freshFacts.journal.entries.single { it.kind == "goal" }
            val oldGoal = Codec.json.decodeFromString<Goal>(oldHead.payload)
            val newGoal = Codec.json.decodeFromString<Goal>(newHead.payload)
            assertEquals(oldGoal.copy(heldPath = null), newGoal.copy(heldPath = null))
            assertEquals(held, newGoal.heldPath)
            assertEquals(Codec.json.parseToJsonElement(HeldPathCodec.strip(oldHead).payload),
                Codec.json.parseToJsonElement(HeldPathCodec.strip(newHead).payload))
            assertTrue("old recorded ${oldHead.recorded}, new ${newHead.recorded}, at ${freshFacts.at}",
                newHead.recorded in oldHead.recorded..freshFacts.at)
            val oldSource = project.sessions.flatMap { it.sources }.single { it.kind == "goal" }
            val freshSource = fresh.sessions.flatMap { it.sources }.single { it.kind == "goal" }
            assertEquals(oldHead.id, oldSource.revision)
            assertEquals(oldHead.recorded, oldSource.at)
            assertEquals(newHead.id, freshSource.revision)
            assertEquals(newHead.recorded, freshSource.at)
            assertNotEquals(oldSource, freshSource)
            val storedBefore = repo.backup()
            val matched = HeldPathPlacement.review(requireNotNull(read.current), requireNotNull(read.before), fresh,
                freshFacts, held.packFingerprint, read.goal.heldPath, read.canonicalReferenceEntries)
            assertTrue(matched.reasonsFr.toString(), matched.candidates.any { c -> c.plan.steps.any { it.id.startsWith("d37-night-v1/") } })
            assertEquals(project, HeldPathCodec.readProject(held))
            assertEquals(storedBefore, repo.backup())
            assertFalse(read.toString().contains(phrase))
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
