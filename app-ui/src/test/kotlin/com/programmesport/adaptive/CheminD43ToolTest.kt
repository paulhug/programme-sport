package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionProtocols
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=android.app.Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class CheminD43ToolTest {
    private val pack=ContentPack.load()
    private val at=1_800_000_000_000L
    private val phrase="Courir 10 km en 50 minutes"
    private fun goal(n:Int)=Goal("ambition-${UUID(0,n.toLong())}",phrase,null,"free",null,"",1.0,
        null,GoalStatus.ACTIVE,at-1000,at-1000)
    private fun room(block:suspend(Repository)->Unit)=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try { block(Repository(db,Clock.fixed(Instant.ofEpochMilli(at),ZoneOffset.UTC))) } finally { db.close() }
    }

    @Test fun deniedHealthCompositionUsesTheAuthorizedSnapshotAndWritesNothing()=room { repo ->
        val g=goal(1)
        repo.put("goal",g.id,Codec.json.encodeToString(g))
        repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=false,timeZoneId="UTC")))
        val privateActivity=Activity("PRIVATE-HEALTH-SENTINEL","run",at-86_400_000L,"UTC",duration=2400,
            sources=listOf(Source(Origin.IMPORTED,"PRIVATE-HEALTH-SENTINEL","health-record",at-86_400_000L,SourceDataDomain.HEALTH)))
        repo.put("activity",privateActivity.id,Codec.json.encodeToString(privateActivity))
        val before=repo.backup().entries
        val output=CheminTool(repo,pack,{"Endurance aérobie"},{false}).run(JsonObject(emptyMap()))
        assertTrue(output.text,output.text.contains("Verdict du chemin commun"))
        assertTrue(output.text,output.text.contains(CheminToolContract.HEALTH_UNKNOWN))
        assertFalse(output.text,output.text.contains("PRIVATE-HEALTH-SENTINEL"))
        assertTrue(output.actions.isEmpty());assertNull(output.navigation)
        assertEquals(before,repo.backup().entries)
    }

    @Test fun seventeenthAmbitionIsExplicitlyOutsideTheComposedSixteen()=room { repo ->
        (1..17).forEach { n -> val g=goal(n);repo.put("goal",g.id,Codec.json.encodeToString(g)) }
        val before=repo.backup().entries
        val output=CheminTool(repo,pack,{"Endurance aérobie"},{false}).run(JsonObject(emptyMap()))
        assertTrue(output.text,output.text.startsWith(CheminToolContract.AMBITION_LIMIT))
        assertTrue(output.text,output.text.contains("Verdict du chemin commun"))
        assertEquals(before,repo.backup().entries)
    }

    @Test fun staleNonNullConfigurationNeverGetsAnInferredDefault()=room { repo ->
        val stale=AmbitionProtocols.configure(phrase,pack,emptyList()).copy(packFingerprint="0".repeat(64))
        val g=goal(1).copy(ambitionConfiguration=stale)
        repo.put("goal",g.id,Codec.json.encodeToString(g))
        val output=CheminTool(repo,pack,{"Endurance aérobie"},{false}).run(JsonObject(emptyMap()))
        assertEquals(CheminToolContract.STALE_CONFIGURATION,output.text)
        assertFalse(output.text.contains("pas encore adopté"))
    }

    @Test fun deniedPrivatePainStillConstrainsLocalDomainButCannotEnterToolProse()=room {repo ->
        val g=goal(1)
        repo.put("goal",g.id,Codec.json.encodeToString(g))
        repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=false)))
        val pain=Pain("SYNTHETIC-private-pain","genou","gauche",7,at-1000,"PRIVATE_SENTINEL",setOf("no_run"))
        repo.put("pain",pain.id,Codec.json.encodeToString(pain))
        val before=repo.backup().entries
        val output=CheminTool(repo,pack,{"Endurance"},{false}).run(JsonObject(emptyMap()))
        assertEquals(CheminToolContract.UNAVAILABLE + "\n" + CheminToolContract.HEALTH_UNKNOWN,output.text)
        assertFalse(output.text.contains("douleur"));assertFalse(output.text.contains("PRIVATE_SENTINEL"))
        assertEquals(before,repo.backup().entries)
        assertEquals(listOf(pain),repo.authorizedAmbitionFacts(pack,{false}).journal.input.pain)
    }

    @Test fun aRegrantedConsentDoesNotReviveCompositionFromAnOldSettingsRevision()=room {repo ->
        val g=goal(1)
        repo.put("goal",g.id,Codec.json.encodeToString(g))
        repo.updateSettings {it.copy(assistantHealthAccess=true)}
        val expected=repo.currentKinds(setOf("settings")).single().id
        var checks=0
        val output=CheminTool(repo,pack,{"Endurance"},{true},publicationAllowed={
            checks++
            if(checks==2) {
                repo.updateSettings {it.copy(assistantHealthAccess=false)}
                repo.updateSettings {it.copy(assistantHealthAccess=true)}
            }
            healthAssistantReadAllowed(expected,repo.currentKinds(setOf("settings")))
        }).run(JsonObject(emptyMap()))
        assertEquals(2,checks)
        assertTrue(output.text,output.text.contains(CheminToolContract.UNAVAILABLE))
        assertFalse(output.text.contains("Verdict du chemin commun"))
        assertTrue(Snapshot(repo.currentKinds(setOf("settings")),true).settings.assistantHealthAccess)
    }
}
