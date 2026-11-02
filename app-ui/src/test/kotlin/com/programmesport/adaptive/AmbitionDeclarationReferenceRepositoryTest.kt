package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.D35CanonicalDeclarations
import com.programmesport.chemin.c6.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Existing canonical declaration fixtures. This does not claim a profile creation UI. */
internal object DeclarationReferenceFixtures {
    const val PHRASE = "Préparer mon enchaînement HYROX personnel"
    fun goal(pack: Pack, id: String, name: String, sequence: String, now: Long) = Goal(id, name, null, "free", null, "", 1.0,
        null, GoalStatus.ACTIVE, now - 1000, now - 1000, ambitionConfiguration = AmbitionConfiguration(name, pack.version,
            AmbitionProtocols.packFingerprint(pack), listOf(AmbitionProtocolChoice("source-choice-$id",
                conditions = mapOf("scope_id" to D35CanonicalDeclarations.BRICK, "sequence" to sequence)))))
    fun requirement(pack: Pack) = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(PHRASE)), pack)
        .single { it.selection.capacityId == "skill.hybrid_transitions" }
    fun reference(pack: Pack, facts: PathFacts, id: String): AmbitionDeclarationReference {
        val option = D35CanonicalDeclarations.options(requirement(pack), facts).single { it.source.id == id }
        return AmbitionDeclarationReference(option.kind.name, option.source.id, requireNotNull(option.source.revision),
            option.sourceVersion, option.sourceRequirementId)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionDeclarationReferenceRepositoryTest {
    private val now = 1_800_000_000_000L
    private val pack = ContentPack.load()
    private val clock = Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)
    private lateinit var db: LocalDatabase
    private lateinit var repo: Repository
    @Before fun setup() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        repo = Repository(db, clock)
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, coachMaxMinutes = 180,
            timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))), now)
        pack.equipment.forEach { repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
        listOf("a" to "bike→run", "b" to "run→bike").forEach { (id, sequence) ->
            val source = DeclarationReferenceFixtures.goal(pack, id, "SYNTHETIC · source $id", sequence, now)
            repo.createGoals(listOf(source))
        }
    }
    @After fun close() { db.close() }
    private fun config(reference: AmbitionDeclarationReference) = AmbitionProtocols.configure(DeclarationReferenceFixtures.PHRASE, pack,
        listOf(AmbitionProtocolChoice(DeclarationReferenceFixtures.requirement(pack).id, declarationRef = reference)))
    private suspend fun adopt(configuration: AmbitionConfiguration): Goal {
        val f = repo.ambitionFacts(pack)
        val p = CheminProjector.project(AmbitionUnderstanding.understand(DeclarationReferenceFixtures.PHRASE), f,
            AmbitionProtocols.selections(DeclarationReferenceFixtures.PHRASE, f, configuration))
        val review = repo.prepareAmbition(p, 0, pack, configuration = configuration)
        val gateway = AssistantGateway(clock)
        val receipt = repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack)
        return repo.readAmbitionPath(receipt.entity, pack).goal
    }

    @Test fun changedSourceNeverFallsBackToItsNewHeadAndAnAlreadyPreparedP4CannotWrite() = runBlocking {
        val f = repo.ambitionFacts(pack)
        val a = DeclarationReferenceFixtures.reference(pack, f, "a")
        val b = DeclarationReferenceFixtures.reference(pack, f, "b")
        val goal = adopt(config(b))
        val beforeTarget = repo.currentHead("goal", goal.id)
        val review = repo.prepareAmbitionConfiguration(goal.id, config(a), pack)
        assertTrue(review.before, review.before.contains("SYNTHETIC · source b"))
        assertTrue(review.after, review.after.contains("SYNTHETIC · source a"))
        assertTrue(review.after, review.after.contains("vélo puis course"))
        assertFalse(review.before, review.before.contains(b.revision))
        assertFalse(review.after, review.after.contains(a.revision))
        val source = Codec.json.decodeFromString<Goal>(repo.currentHead("goal", "a")!!.payload)
        repo.put("goal", source.id, Codec.json.encodeToString(source.copy(name = "SYNTHETIC · source a modifiée", modified = now)), source.created)
        val gateway = AssistantGateway(clock)
        val rejected = runCatching { repo.confirmAmbitionConfiguration(review, gateway, gateway.approveReviewed(review.request, false), pack) }
        assertTrue(rejected.isFailure)
        assertEquals(beforeTarget, repo.currentHead("goal", goal.id))
        assertTrue(runCatching { repo.prepareAmbitionConfiguration(goal.id, config(a), pack) }.isFailure)
        assertTrue(runCatching { AmbitionProtocols.selections(goal.copy(ambitionConfiguration = config(a)), repo.ambitionFacts(pack)) }.isFailure)
        assertEquals(beforeTarget, repo.currentHead("goal", goal.id))
        val current = repo.readAmbitionPath(goal.id, pack)
        assertEquals(config(b), current.goal.ambitionConfiguration)
        assertEquals(emptyList<Entry>(), repo.currentKinds(setOf("activity", "test", "session", "observation")))
    }

    @Test fun theEditedGoalIsExcludedAndASelfReferenceCannotReplaceItsDefinition() = runBlocking {
        val f = repo.ambitionFacts(pack)
        val raw = CheminProjector.project(AmbitionUnderstanding.understand(DeclarationReferenceFixtures.PHRASE), f)
        val target = AmbitionAdoption.goal(raw, 0, now)
        val selfSource = DeclarationReferenceFixtures.goal(pack, target.id, target.name, "bike→run", now)
        repo.createGoals(listOf(selfSource))
        val fresh = repo.ambitionFacts(pack)
        val self = DeclarationReferenceFixtures.reference(pack, fresh, target.id)
        val available = AmbitionProtocols.catalogue(fresh, target.name, excludedEntityIds = setOf(target.id))
            .single { it.requirement.id == DeclarationReferenceFixtures.requirement(pack).id }
        assertEquals(setOf("a", "b"), available.declarations.map { it.reference.id }.toSet())
        assertNull(available.selected)
        val before = repo.currentHead("goal", target.id)
        assertTrue(runCatching { repo.prepareAmbitionConfiguration(target.id, config(self), pack) }.isFailure)
        assertTrue(runCatching { AmbitionProtocols.selections(target.copy(ambitionConfiguration = config(self)), fresh) }.isFailure)
        assertEquals(before, repo.currentHead("goal", target.id))
        assertEquals(emptyList<Entry>(), repo.currentKinds(setOf("activity", "test", "session", "observation")))
    }
}
