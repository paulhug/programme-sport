package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.CheminVoice
import com.programmesport.chemin.c6.*
import com.programmesport.chemin.c7.PathRevisionEngine
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Real Room/P4 held paths; no model, network or fabricated TestResult. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class PourquoiCheminToolContractTest {
    private val pack = ContentPack.load()
    private val phrase = "Je veux tenir un dead hang de 60 secondes en pronation."
    private var now = 1_800_000_000_000L
    private val clock = object : Clock() {
        override fun getZone() = ZoneOffset.UTC
        override fun withZone(zone: ZoneId) = this
        override fun instant() = Instant.ofEpochMilli(now)
    }
    private fun room(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try { block(Repository(db, clock)) } finally { db.close() }
    }
    private suspend fun adopt(repo: Repository): Goal {
        val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), repo.ambitionFacts(pack))
        val review = repo.prepareAmbition(project, 0, pack)
        val gateway = AssistantGateway(clock)
        val receipt = repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack)
        return repo.readAmbitionPath(receipt.entity, pack).goal.also { assertNotNull(it.heldPath) }
    }

    @Test fun aRealHeldPathWithStaleConfigurationIsNotReportedAsNeverAdopted() = room { repo ->
        val adopted = adopt(repo)
        val stale = AmbitionProtocols.configure(phrase, pack, emptyList()).copy(packFingerprint = "0".repeat(64))
        now += 1000
        repo.put("goal", adopted.id, Codec.json.encodeToString(adopted.copy(ambitionConfiguration = stale, modified = now)))
        val read = repo.readAmbitionPath(adopted.id, pack)
        assertNotNull(read.current); assertNotNull(read.before)
        assertEquals(adopted.heldPath, read.goal.heldPath)
        assertThrows(IllegalArgumentException::class.java) { AmbitionProtocols.selections(read.goal, pack) }
        val before = repo.backup().entries
        val output = PourquoiCheminTool(repo, pack, { "Endurance de préhension" }, { false }).run(JsonObject(emptyMap()))
        assertEquals(before, repo.backup().entries)
        assertFalse("A real adopted path became an assertion that none exists: ${output.text}",
            output.text.contains("pas encore de chemin adopté"))
    }

    @Test fun aFilteredBaselineNeverClaimsThatTheUnfilteredAdoptedPathIsStable() = room { repo ->
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(assistantHealthAccess = true, timeZoneId = "UTC")))
        val observation = Observation("PRIVATE-HEALTH-REFERENCE", "grip_seconds", 77.0, "s", now - 1000, "UTC",
            Source(Origin.IMPORTED, "PRIVATE-HEALTH-SENTINEL", at = now - 1000, dataDomain = SourceDataDomain.HEALTH))
        repo.put("observation", observation.id, Codec.json.encodeToString(observation), observation.at)
        adopt(repo)
        val before = repo.backup().entries
        val output = PourquoiCheminTool(repo, pack, { "Endurance de préhension" }, { false }).run(JsonObject(emptyMap()))
        assertTrue(output.text, output.text.contains(CheminVoice.revisionFrame(com.programmesport.chemin.c7.PathRevisionKind.UNAVAILABLE)))
        assertTrue(output.text, output.text.contains(CheminToolContract.HEALTH_UNKNOWN))
        assertFalse(output.text, output.text.contains("PRIVATE-HEALTH-SENTINEL") || output.text.contains("77"))
        assertFalse(output.text, output.text.contains("n'a pas besoin de changer"))
        assertEquals(before, repo.backup().entries)
    }

    @Test fun revisionAndKeepAreReadExactlyWithoutWritingOrReplacingTheHeldPath() = room { repo ->
        val adopted = adopt(repo)
        now += 1000
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", weeklyMinutes = mapOf(1 to 45))))
        val review = repo.preparePathDecision(adopted.id, PathDecision.KEEP_CURRENT, pack)
        val gateway = AssistantGateway(clock)
        repo.confirmPathDecision(review, gateway, gateway.approveReviewed(review.request, false), pack)
        val read = repo.readAmbitionPath(adopted.id, pack)
        assertEquals(adopted.heldPath!!.project, read.goal.heldPath!!.project)
        assertEquals(PathDecision.KEEP_CURRENT, read.lastDecision!!.decision)
        assertTrue(read.refusedProposalIds.contains(review.decision.proposalId))
        val assessment = PathRevisionEngine.assess(read.current!!, read.before!!, read.facts,
            AmbitionProtocols.selections(read.goal, pack), read.refusedProposalIds,
            afterAmbitions = listOf(AmbitionUnderstanding.understand(read.goal.name)))
        val before = repo.backup().entries
        val output = PourquoiCheminTool(repo, pack, { "Endurance de préhension" }, { false }).run(JsonObject(emptyMap()))
        assertTrue(output.text, output.text.contains(CheminVoice.revisionFrame(assessment.kind).substringBefore(":")))
        assertFalse("No free ambition title reaches the model", output.text.contains(phrase))
        assertFalse(output.text, Regex("1260|840|[0-9]{2}:[0-9]{2}|kg|min/km").containsMatchIn(output.text))
        assertTrue(output.actions.isEmpty()); assertNull(output.navigation)
        assertEquals(before, repo.backup().entries)
        assertEquals(read, repo.readAmbitionPath(adopted.id, pack))
    }
}

