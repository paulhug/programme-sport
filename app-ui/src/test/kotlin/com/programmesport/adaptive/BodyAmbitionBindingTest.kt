package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.experience.body.BodyAmbitionMark
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class BodyAmbitionBindingTest {
    private val now = Instant.parse("2026-11-02T12:00:00Z").toEpochMilli()
    private val pack get() = ContentPack.load()
    private fun goal(n: Int, phrase: String) = Goal("ambition-00000000-0000-0000-0000-${n.toString().padStart(12, '0')}",
        phrase, null, "ambition", null, "", 1.0, null, GoalStatus.ACTIVE, now - 10000 + n, now,
        ambitionConfiguration = AmbitionProtocols.configure(phrase, pack, emptyList()))
    private fun fixture(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try { block(Repository(db, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))) } finally { db.close() }
    }

    @Test fun twoCanonicalAmbitionsUseExactC3SourcesAndFiltersWithoutWritesOrLocalizingRunning() = fixture { repo ->
        val phrase = "Je veux courir 5 km en 25 minutes."
        val runProtocol = pack.tests.single { it.id == "run_5k" }
        val requirement = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(phrase)), pack).first { it.selection.capacityId == "energy.aerobic_base" }
        val run = goal(1, phrase).copy(ambitionConfiguration = AmbitionProtocols.configure(phrase, pack,
            listOf(AmbitionProtocolChoice(requirement.id, runProtocol.id, runProtocol.version, mapOf("terrain" to "road")))))
        val hang = goal(2, "Je veux tenir un dead hang de 60 secondes en pronation.")
        repo.createGoals(listOf(run, hang))
        val protocol = pack.tests.single { it.id == "run_5k" }
        val test = TestResult("SYNTHETIC-exact-test", protocol.id, 1500.0, now - 1000, true, true,
            context = "standardized", version = protocol.version, attempt = "SYNTHETIC-exact-test",
            conditions = BenchmarkConditions("SYNTHETIC declared", warmupDose = 1,
                course = BenchmarkCourse("road", true, true, 300, 360)), seconds = 1500.0, distanceM = 5000.0)
        repo.put("test", test.id, Codec.json.encodeToString(test), test.at)
        val before = repo.backup()
        val scene = BodyAmbitionBinding.read(repo, pack, AnatomyV2.default.taxonomy)
        assertEquals(2, scene.goals.size)
        assertEquals(mapOf(run.id to 0, hang.id to 1), scene.goals.associate { it.id to it.tintOrdinal })
        val demand = scene.filtered(run.id).single().demands.first { it.selection.capacityId == "energy.aerobic_base" }
        assertTrue(demand.regions.isEmpty())
        val facts = repo.ambitionFacts(pack)
        val expected = AmbitionCapacityReadBinding.read(facts, listOf(demand.selection),
            CapacityReadContext(Clock.fixed(Instant.ofEpochMilli(now), ZoneId.systemDefault()), ZoneId.systemDefault(),
                CapacityReadWindow(0, now + 1), facts.canonicalRevision)).states.single()
        assertEquals(expected, demand.proof)
        assertTrue(demand.proof!!.sources.any { it.id == test.id })
        assertEquals(BodyAmbitionMark.UNKNOWN, demand.mark) // no physiological validity rule invented
        assertTrue(scene.filtered(hang.id).single().demands.any { "region:wrist_hand" in it.regions })
        assertEquals(before, repo.backup())
    }

    @Test fun staleConfigurationAndFuturePlannedFactsNeverBecomeMeasuredAndDeletedIdentityKeepsItsTintSlot() = fixture { repo ->
        val removed = goal(1, "Je veux tenir un dead hang de 60 secondes en pronation.")
        val active = goal(2, "Je veux courir 5 km en 25 minutes.")
        val repetitions = goal(3, "Je veux faire 20 pompes.")
        repo.createGoals(listOf(removed, active, repetitions))
        repo.deleteGoal(removed.id)
        val protocol = pack.tests.single { it.id == "run_5k" }
        val future = TestResult("SYNTHETIC-future", protocol.id, 1200.0, now + 1000, true, true, version = protocol.version)
        repo.put("test", future.id, Codec.json.encodeToString(future), now)
        val plan = SportEngagement("SYNTHETIC-planned", "Course prévue", "run", SportEngagement.Recurrence.ONE_OFF,
            dayAt = Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            startMinute = 18 * 60, minutes = 30, zoneId = "UTC")
        repo.saveSportEngagement(plan)
        val first = BodyAmbitionBinding.read(repo, pack, AnatomyV2.default.taxonomy)
        assertEquals(1, first.filtered(active.id).single().tintOrdinal)
        assertTrue(first.goals.flatMap { it.demands }.all { it.proof?.sources.orEmpty().none { ref -> ref.id == future.id || ref.id == plan.id } })
        val endurance = first.filtered(repetitions.id).single().demands.single { it.selection.capacityId == "muscle.strength_endurance" }
        assertTrue("CW039 repetitions must not inherit the old push-strength anatomy", endurance.regions.isEmpty())
        val stale = active.copy(ambitionConfiguration = active.ambitionConfiguration!!.copy(packFingerprint = "0".repeat(64)))
        repo.put("goal", active.id, Codec.json.encodeToString(stale), now)
        val before = repo.backup()
        val scene = BodyAmbitionBinding.read(repo, pack, AnatomyV2.default.taxonomy)
        assertTrue(scene.filtered(active.id).single().demands.isEmpty())
        assertNotNull(scene.filtered(active.id).single().unavailableFr)
        assertEquals(before, repo.backup())
    }
    private fun identityTintJourney(extraRevisions: Int) = runBlocking {
        var tick = now - 2000
        val clock = object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId): Clock = this
            override fun instant(): Instant = Instant.ofEpochMilli(tick)
        }
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        val repo = Repository(db, clock)
        suspend fun adopt(phrase: String): String {
            val configuration = AmbitionProtocols.configure(phrase, pack, emptyList())
            val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), repo.ambitionFacts(pack),
                AmbitionProtocols.selections(phrase, pack, configuration))
            val review = repo.prepareAmbition(project, 0, pack, configuration = configuration)
            val gateway = AssistantGateway(clock)
            return repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack).entity
        }
        try {
            val phrase = "Je veux tenir un dead hang de 60 secondes en pronation."
            val a = adopt(phrase)
            tick += 500
            val b = adopt("Je veux courir 5 km en 25 minutes.")
            assertEquals(1, BodyAmbitionBinding.read(repo, pack, AnatomyV2.default.taxonomy).filtered(b).single().tintOrdinal)
            repo.deleteGoal(a)
            tick += 500
            assertEquals(a, adopt(phrase))
            if (extraRevisions > 0) {
                val saved = repo.readAmbitionPath(a, pack).goal
                repeat(extraRevisions) { index ->
                    tick += 10
                    repo.put("goal", a, Codec.json.encodeToString(saved.copy(notes = "SYNTHETIC note $index")), saved.created)
                }
                // Two real events per adoption; this page begins with the deletion.
                assertEquals(103, repo.backup().entries.count { it.kind == "goal" && it.entity == a })
                assertEquals(99, repo.goalHistory(a, limit = 100).size)
            }
            val reread = BodyAmbitionBinding.read(repo, pack, AnatomyV2.default.taxonomy)
            assertEquals(1, reread.filtered(b).single().tintOrdinal)
            assertEquals(0, reread.filtered(a).single().tintOrdinal)
        } finally { db.close() }
    }

    @Test fun reAdoptingAnIdentityKeepsOtherAmbitionsInTheirOriginalTintSlot() = identityTintJourney(0)
    @Test fun aTruncatedMappedHistoryCannotReassignAnUnchangedAmbitionsTint() = identityTintJourney(98)

}
