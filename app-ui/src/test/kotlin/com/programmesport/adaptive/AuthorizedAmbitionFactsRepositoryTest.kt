package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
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
@Config(sdk = [34], application = android.app.Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AuthorizedAmbitionFactsRepositoryTest {
    private val pack = ContentPack.load()
    private val at = 1_800_000_000_000L
    private val clock = Clock.fixed(Instant.ofEpochMilli(at), ZoneOffset.UTC)
    private fun test(body: suspend (Repository) -> Unit) = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        try { body(Repository(db, clock)) } finally { db.close() }
    }
    private suspend fun seed(repo: Repository, allowed: Boolean) {
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", assistantHealthAccess = allowed)), at - 1000)
        val observation = Observation("PRIVATE-observation", "grip_seconds", 77.0, "s", at - 1000, "UTC",
            Source(Origin.IMPORTED, "SYNTHETIC", at = at - 1000, dataDomain = SourceDataDomain.HEALTH))
        repo.put("observation", observation.id, Codec.json.encodeToString(observation), observation.at)
    }

    @Test fun canonicalSettingsAndForbidHealthBothCloseTheProjectionWithoutEditingTheJournal() = test { repo ->
        seed(repo, false)
        val original = repo.backup()
        val deniedBySettings = repo.authorizedAmbitionFacts(pack, { true })
        assertEquals(false, deniedBySettings.assistantHealthAuthorized)
        assertTrue(deniedBySettings.journal.observations.isEmpty())
        assertFalse(deniedBySettings.journal.entries.any { it.kind == "observation" })
        assertEquals(original, repo.backup())
        val deniedByContext = repo.authorizedAmbitionFacts(pack, { false })
        assertEquals(false, deniedByContext.assistantHealthAuthorized)
        assertTrue(deniedByContext.journal.observations.isEmpty())
    }

    @Test fun revocationDuringAReadDiscardsTheResult() = test { repo ->
        seed(repo, true)
        var checks = 0
        val result = runCatching { repo.authorizedAmbitionFacts(pack, { ++checks == 1 }) }
        assertTrue(result.isFailure)
        assertEquals(2, checks)
        assertTrue(result.exceptionOrNull() is IllegalStateException)
    }

    @Test fun c7ReadsOnlyTheAuthorizedHistoricalBaselineAndNeverReturnsTheHeldPayload() = test { repo ->
        seed(repo, true)
        val project = CheminProjector.project(AmbitionUnderstanding.understand("Tenir un dead hang de 60 secondes en pronation"),
            repo.ambitionFacts(pack))
        val review = repo.prepareAmbition(project, 0, pack)
        val gateway = AssistantGateway(clock)
        val receipt = repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack)
        val original = repo.backup()
        val read = repo.readAuthorizedAmbitionPath(receipt.entity, pack, { false })
        assertTrue(read.hasAdoptedPath)
        assertFalse(read.staleConfiguration)
        assertTrue(read.healthSourcesWithheld)
        assertNull(read.goal.heldPath)
        assertNotNull(read.current)
        assertTrue(read.before!!.observations.isEmpty())
        assertFalse(read.before!!.entries.any { it.kind == "observation" || it.payload.contains("heldPath") })
        assertTrue(read.facts.journal.observations.isEmpty())
        assertEquals(original, repo.backup())
    }
}
