package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class AssistantManualHandoffsTest {
    private val pack = ContentPack.load()
    private val settings = Settings(localAssistantEnabled = true, assistantHealthAccess = true)
    private fun metric() = AssistantContextSelection("health_metric", healthMetric = AssistantHealthMetricContext("weight",
        "[\"health_connect\",\"SYNTHETIC.private.producer\",null,null,null]", "kg", 1_700_000_000_000L, 1_700_086_400_000L))
    private fun <T> database(block: suspend (Repository) -> T): T = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        val repo = Repository(db)
        try { repo.put("settings", "preferences", Codec.json.encodeToString(settings)); block(repo) }
        finally { db.close() }
    }
    private fun destination(result: AssistantIntentResolution?) = ((result?.intent as? AssistantExecutableIntent.Destination)?.navigation?.kind)

    @Test fun backupFromEveryScreenContextNeverReadsSelectedHealthOrCallsAModelOrWritesPersonalData() = database { repo ->
        var healthReads = 0; var modelCalls = 0
        val backend = object : LocalChatBackend {
            override val modelId = "SYNTHETIC-must-not-be-called"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                modelCalls++; error("UNEXPECTED_MODEL")
            }
        }
        val health = AssistantHealthPort { healthReads++; error("UNEXPECTED_HEALTH_READ") }
        val before = repo.current().filterNot { it.kind == "assistant_turn" }
        val contexts = listOf(null, AssistantContextSelection("session", "source-session"), AssistantContextSelection("activity", "source-activity"),
            AssistantContextSelection("goal", "source-goal"), AssistantContextSelection("period", from = 1L, until = 100L),
            AssistantContextSelection("route", "source-route"), metric())
        contexts.forEachIndexed { index, context ->
            val reply = interpretAssistant(repo, Snapshot(repo.current(), true), pack, backend,
                "Je veux sauvegarder mes données", "manual-$index", cloudEnabled = true, health = health, selectedContext = context)
            assertEquals(AssistantEngine.DETERMINISTIC, reply.turn.engineReport.engine)
            assertFalse(reply.turn.healthContextUsed == true)
            assertNull(reply.turn.selectedContext)
            val resolution = AssistantIntentOrchestrator.resolve(reply.turn.userText, assistantWorld(Snapshot(repo.current(), true), pack, System.currentTimeMillis()))
            assertEquals("backup", destination(resolution))
            assertEquals(before, repo.current().filterNot { it.kind == "assistant_turn" })
        }
        assertEquals(0, healthReads); assertEquals(0, modelCalls)
    }

    @Test fun passwordsPathsAndPersonalValuesNeverEnterSavedTurnPlanToolArgumentsOrModelPreface() = database { repo ->
        val body = Goal("SYNTHETIC-private-body-goal", "Poids privé", null, "weight", 88.0, "kg", 1.0, null, GoalStatus.ACTIVE, 1, 1)
        repo.put("goal", body.id, Codec.json.encodeToString(body))
        val original = "Je veux sauvegarder mes données de poids 88 kg dans content://SYNTHETIC.private/data avec mot de passe SYNTHETIC-SECRET-GPX"
        val reply = interpretAssistant(repo, Snapshot(repo.current(), true), pack, null, original, "secrets", selectedContext = metric())
        val saved = Codec.json.encodeToString(reply.turn) + reply.plan.proposal.original
        for (secret in listOf("SYNTHETIC-SECRET-GPX", "content://", "SYNTHETIC.private/data", "88 kg")) assertFalse(saved.contains(secret))
        assertTrue(reply.turn.answer.contains("formulaire propriétaire"))
        val world = assistantWorld(Snapshot(repo.current(), true), pack, System.currentTimeMillis())
        assertEquals("backup", destination(AssistantIntentOrchestrator.resolve(reply.turn.userText, world)))
        val translated = AssistantStructuredActions.message(original, world, metric())
        assertFalse(translated.contains("SYNTHETIC-SECRET-GPX")); assertFalse(translated.contains("88"))
        assertFalse(translated.contains("SYNTHETIC.private.producer"))
        assertFalse(translated.contains(body.id)); assertFalse(translated.contains(body.name))
        val output = AssistantIntentTool(original, world, metric()).run(buildJsonObject { put("operation", "open_backup"); put("quote", original) })
        assertFalse(output.text.contains("SYNTHETIC-SECRET-GPX"))
        assertFalse(output.actions.toString().contains("SYNTHETIC-SECRET-GPX"))
        assertFalse(output.actions.any { it.target?.startsWith(AssistantStructuredActions.PREFIX) == true })
        assertEquals("backup", destination(AssistantManualHandoffs.resolve("Sauvegarde mes données dans /storage/private/export.gpx")))
    }

    @Test fun authorizeHealthRequiresAnExplicitManualChoiceAndNeverClaimsTheSettingWasChanged() = database { repo ->
        val before = repo.current().filterNot { it.kind == "assistant_turn" }
        val reply = interpretAssistant(repo, Snapshot(repo.current(), true), pack, null, "Autorise Santé", "consent", selectedContext = metric())
        assertTrue(reply.turn.actions.all { it.kind == AssistantActions.ASK })
        assertEquals(2, reply.turn.actions.size)
        assertTrue(reply.turn.answer.contains("Aucun accord n’a été donné"))
        assertEquals("assistant-settings", destination(AssistantManualHandoffs.resolve(reply.turn.actions[0].target!!)))
        assertEquals("sync", destination(AssistantManualHandoffs.resolve(reply.turn.actions[1].target!!)))
        assertEquals(before, repo.current().filterNot { it.kind == "assistant_turn" })
    }

    @Test fun formatsRemainDistinctAndASecretFileSuffixCannotChooseGpxInsteadOfGlobalBackup() {
        assertEquals("routes", destination(AssistantManualHandoffs.resolve("Exporte un parcours GPX")))
        val route = AssistantContextSelection("route", "exact-source-route")
        val exact = AssistantManualHandoffs.resolve("Exporte ce parcours en GPX", route)!!
        assertEquals(AssistantNavigation("route", route.id), (exact.intent as AssistantExecutableIntent.Destination).navigation)
        assertEquals("data-management", destination(AssistantManualHandoffs.resolve("Je veux exporter mon journal en CSV")))
        val health = AssistantManualHandoffs.resolve("Exporte Santé")!!
        assertEquals("backup", destination(health)); assertTrue(health.explanation.contains("Santé uniquement"))
        assertNull(AssistantManualHandoffs.resolve("Exporte mes traces enregistrées")!!.intent)
        assertEquals("backup", destination(AssistantManualHandoffs.resolve("Sauvegarde mes données avec mot de passe SYNTHETIC-GPX")))
        assertNull(AssistantManualHandoffs.resolve("Ne lance jamais une sauvegarde")!!.intent)
        assertNull(AssistantManualHandoffs.resolve("Prépare un parcours de 10 km à 5:30/km près de Paris"))
        assertNull(AssistantManualHandoffs.resolve("Explique cette vitesse en m/s"))
    }

    @Test fun structuredPrivacyCommandsRemainNavigationOnlyAndDoNotRequireHealthReadConsent() = database { repo ->
        val snapshot = Snapshot(repo.current(), true)
        val world = assistantWorld(snapshot, pack, System.currentTimeMillis())
        listOf("Active l’IA locale", "Désactive l’accès Santé de l’Assistant", "Ouvre Assistant/IA").forEach { prompt ->
            val arguments = buildJsonObject { put("operation", "open_assistant_settings"); put("quote", prompt) }
            val tool = AssistantIntentTool(prompt, world, null)
            assertFalse(tool.requiresHealthAccess(arguments))
            val resolution = AssistantStructuredActions.resolve(arguments, prompt, world, null)
            assertEquals("assistant-settings", destination(resolution))
        }
        assertEquals("health-connect-permissions", destination(AssistantManualHandoffs.resolve("Ouvre les autorisations Health Connect")))
        assertEquals("samsung-permissions", destination(AssistantManualHandoffs.resolve("Ouvre les autorisations Samsung Health")))
        assertEquals(snapshot.settings, Snapshot(repo.current(), true).settings)
        assertTrue(repo.current().none { it.kind != "settings" })
    }
}
