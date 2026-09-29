package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36], application=TestSportApplication::class)
class AssistantSessionTest {
    @Test fun `confirmation receipt is atomic and cannot replay the same turn`() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db);val pack=ContentPack.load()
            val reply=interpretAssistant(repo,Snapshot(emptyList(),true),pack,null,"J’ai mal à l’épaule","thread")
            repo.confirmAssistant(reply.interpretation.proposal,pack,turnId=reply.turn.id)
            assertTrue(repo.conversation("thread").single().confirmed)
            var rejected=false
            try {repo.confirmAssistant(reply.interpretation.proposal,pack,turnId=reply.turn.id)} catch(_:IllegalArgumentException) {rejected=true}
            assertTrue(rejected)
            assertEquals(1,repo.current().count {it.kind=="pain"})
        } finally {db.close()}
    }

    @Test fun `conversation retrieval remains isolated beyond the latest global turns`() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db)
            for(i in 0..35) {
                val turn=AssistantTurn("turn-$i",if(i<4) "original" else "other",1000L+i,"Question $i","Réponse $i","fixture")
                repo.put("assistant_turn",turn.id,Codec.json.encodeToString(AssistantTurn.serializer(),turn),turn.at)
            }
            assertEquals(listOf("turn-2","turn-3"),repo.conversation("original",2).map {it.id})
            assertEquals(30,repo.conversation("other").size)
        } finally {db.close()}
    }

    @Test fun `model claiming a write does not create it and conversation uses a trusted receipt`() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db)
            val backend=object: LocalLanguageBackend {
                override val modelId="fixture"
                override suspend fun interpret(system:String,request:String) = """{"tools":[{"name":"report_pain","arguments":{"zone":"épaule","intensity":null}}],"answer":"Tout est enregistré, douleur guérie."}"""
            }
            val reply=interpretAssistant(repo,Snapshot(repo.visible.first(),true),ContentPack.load(),backend,"J’ai mal à l’épaule","conversation")
            assertEquals(1,reply.interpretation.proposal.intents.size)
            assertFalse(reply.receipt.contains("guérie"))
            val current=repo.visible.first()
            assertTrue(current.none {it.kind=="pain"})
            assertEquals(1,current.count {it.kind=="assistant_turn"})
        } finally {db.close()}
    }

    @Test fun `a greeting is answered by the model itself when the model works`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            var seenSystem = ""
            val backend = object : LocalLanguageBackend {
                override val modelId = "test-backend"
                override suspend fun interpret(system: String, request: String): String {
                    seenSystem = system
                    return "Bonjour ! Je vais bien, merci. Comment s'est passée votre séance d'hier ?"
                }
            }
            val reply = interpretAssistant(repo, Snapshot(emptyList(), true), ContentPack.load(), backend, "Bonjour, comment vas-tu ?", "conversation")
            // Critère 12 de la recette 0.37 : « la réponse affichée dans l'Assistant doit
            // réellement provenir du LLM lorsque celui-ci fonctionne ». La voie rapide qui
            // renvoyait un texte figé sans consulter le modèle est devenue un repli.
            assertEquals(AssistantEngine.LOCAL_MODEL, reply.turn.engineReport.engine)
            assertTrue("La réponse doit être celle du modèle", reply.turn.answer.contains("Comment s'est passée"))
            assertTrue("Une salutation n'a pas de reçu technique", reply.turn.receipt.isEmpty())
            // Et elle part avec les instructions courtes, pas les deux mille jetons d'outils.
            assertFalse("Le mode conversation n'envoie pas le vocabulaire d'outils", seenSystem.contains("report_pain"))
            assertTrue(seenSystem.length < ContentPack.assistantInstructions().length / 3)
        } finally { db.close() }
    }

    @Test fun `a general knowledge question is answered by the model, not by the parser`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val backend = object : LocalLanguageBackend {
                override val modelId = "test-backend"
                override suspend fun interpret(system: String, request: String) = "La capitale de la France est Paris."
            }
            val reply = interpretAssistant(repo, Snapshot(emptyList(), true), ContentPack.load(), backend, "Quelle est la capitale de la France ?", "conversation")
            assertEquals(AssistantEngine.LOCAL_MODEL, reply.turn.engineReport.engine)
            assertEquals("La capitale de la France est Paris.", reply.turn.answer)
            assertTrue(reply.interpretation.proposal.intents.isEmpty())
        } finally { db.close() }
    }

    @Test fun `the model answering in prose instead of JSON still gets its sentence shown`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val backend = object : LocalLanguageBackend {
                override val modelId = "test-backend"
                // Message déclaratif -> mode extraction, mais le modèle répond en texte.
                override suspend fun interpret(system: String, request: String) =
                    "C'est noté, je retiens cette séance tranquille au parc."
            }
            val reply = interpretAssistant(repo, Snapshot(emptyList(), true), ContentPack.load(), backend, "Hier soir séance tranquille au parc", "conversation")
            assertEquals(AssistantEngine.LOCAL_MODEL, reply.turn.engineReport.engine)
            assertTrue(reply.turn.answer.contains("séance tranquille"))
        } finally { db.close() }
    }

    @Test fun `a fenced JSON plan is no longer a lost turn`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val backend = object : LocalLanguageBackend {
                override val modelId = "test-backend"
                override suspend fun interpret(system: String, request: String) =
                    "```json\n{\"tools\":[{\"name\":\"report_pain\",\"arguments\":{\"zone\":\"épaule\",\"side\":\"gauche\"}}],\"answer\":\"Je note cette douleur à l'épaule gauche.\"}\n```"
            }
            val reply = interpretAssistant(repo, Snapshot(emptyList(), true), ContentPack.load(), backend, "J'ai mal à l'épaule gauche", "conversation")
            assertEquals(AssistantEngine.LOCAL_MODEL, reply.turn.engineReport.engine)
            val pain = reply.interpretation.proposal.intents.filterIsInstance<AssistantIntent.PainReport>().single()
            assertEquals("epaule", pain.zone)
            assertTrue(reply.turn.answer.contains("épaule gauche"))
        } finally { db.close() }
    }

    @Test fun `the request sent to the model fits the active context window`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            var seen = 0
            val backend = object : LocalLanguageBackend {
                override val modelId = "test-backend"
                override val contextBudget = InferenceBudgets.BALANCED
                override suspend fun interpret(system: String, request: String): String {
                    // Le défaut de la 0.37 : la requête était plafonnée à 24 000 caractères
                    // quelle que soit la fenêtre, qui valait 1536 jetons.
                    seen = AssistantPromptBudget.tokensFor(system.length + request.length)
                    return "{\"tools\":[],\"answer\":\"ok\"}"
                }
            }
            val goals = (1..60).map { Goal("goal-$it", "Objectif numéro $it", null, "custom_progress", null, "", 1.0, null, GoalStatus.ACTIVE, 1L, 1L) }
            val entries = goals.map {
                Entry(it.id, it.id, "goal", 1L, 1L, "Europe/Paris", Codec.json.encodeToString(Goal.serializer(), it))
            }
            interpretAssistant(repo, Snapshot(entries, true), ContentPack.load(), backend, "Enregistre une séance de renforcement", "conversation")
            assertTrue("Prompt de $seen jetons envoyé dans une fenêtre de ${InferenceBudgets.BALANCED.maxNumTokens}",
                seen + InferenceBudgets.BALANCED.maxOutputToken <= InferenceBudgets.BALANCED.maxNumTokens)
        } finally { db.close() }
    }

    @Test fun `a greeting still gets an answer when the model fails`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val backend = object : LocalLanguageBackend {
                override val modelId = "dead-backend"
                override suspend fun interpret(system: String, request: String): String =
                    throw LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_PROCESS_LOST, "processus perdu")
            }
            val reply = interpretAssistant(repo, Snapshot(emptyList(), true), ContentPack.load(), backend, "bonjour", "conversation")
            assertEquals(AssistantEngine.DETERMINISTIC, reply.turn.engineReport.engine)
            assertEquals(AssistantFallbackReason.ENGINE_PROCESS_LOST, reply.turn.engineReport.reason)
            assertTrue("La voie rapide reste le filet de sécurité", reply.turn.answer.contains("Bonjour"))
        } finally { db.close() }
    }

    @Test fun `backend timeout falls back to deterministic parsing without crashing`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val timingOutBackend = object : LocalLanguageBackend {
                override val modelId = "slow-backend"
                override suspend fun interpret(system: String, request: String): String {
                    kotlinx.coroutines.withTimeout(1L) {
                        kotlinx.coroutines.delay(50L)
                    }
                    return "never reached"
                }
            }
            val reply = interpretAssistant(repo, Snapshot(emptyList(), true), ContentPack.load(), timingOutBackend, "J'ai mal à l'épaule gauche", "conversation")
            // The precise cause now lives on the turn's engine report rather than being encoded
            // in a model-name suffix, so a tester can read it on the device (point 1).
            assertTrue("Should fall back on timeout", reply.interpretation.model.contains("fallback"))
            assertEquals(AssistantEngine.DETERMINISTIC, reply.turn.engineReport.engine)
            assertEquals(AssistantFallbackReason.TIMEOUT, reply.turn.engineReport.reason)
            assertEquals(1, reply.interpretation.proposal.intents.size)
            val pain = reply.interpretation.proposal.intents.filterIsInstance<AssistantIntent.PainReport>().first()
            // Identifiant canonique de zone (BodyLocation), pas le mot tel que tapé : c'est la
            // clé sur laquelle la carte corporelle, les zones adjacentes et les libellés sont
            // indexés. Le parseur rendait « épaule », qui ne correspondait à aucune de ces
            // tables — la douleur était enregistrée mais ne retrouvait jamais sa zone.
            assertEquals("epaule", pain.zone)
            assertTrue("La zone doit être une zone connue", BodyLocation.zones.containsKey(pain.zone))
            assertEquals("gauche", pain.side)
        } finally { db.close() }
    }

    /**
     * Le calcul appartient au moteur, et il doit REELLEMENT partir avec la question.
     *
     * « Combien de temps pour 15 km a 4:33/km ? » vaut 1 h 08 min 15 s. Un petit modele qui
     * pose cette multiplication se trompe d'une facon qu'aucun garde-fou ne rattrape, parce
     * qu'une phrase fausse est une phrase bien formee. Le chiffre arrive donc tout calcule.
     */
    @Test fun `un calcul verifie accompagne la question envoyee au modele`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            var seenRequest = ""
            val backend = object : LocalLanguageBackend {
                override val modelId = "test-backend"
                override suspend fun interpret(system: String, request: String): String {
                    seenRequest = request
                    return "Il vous faudrait 1 h 08 min 15 s."
                }
            }
            val reply = interpretAssistant(
                repo, Snapshot(emptyList(), true), ContentPack.load(), backend,
                "Combien de temps pour 15 km à 4:33/km ?", "conversation",
            )
            assertEquals(AssistantEngine.LOCAL_MODEL, reply.turn.engineReport.engine)
            assertTrue("le calcul doit accompagner la question : $seenRequest", seenRequest.contains("calcul_verifie"))
            assertTrue("et porter le bon chiffre : $seenRequest", seenRequest.contains("1 h 08 min 15 s"))
        } finally { db.close() }
    }

    /** Et sans modele, ce calcul EST la reponse — exacte, pas un aveu. */
    @Test fun `sans modele, le calcul est la reponse`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val reply = interpretAssistant(
                repo, Snapshot(emptyList(), true), ContentPack.load(), null,
                "Si je cours 5 km en 30 min, quelle est mon allure ?", "conversation",
            )
            assertEquals(AssistantFallbackReason.COMPUTED_ANSWER, reply.turn.engineReport.reason)
            assertEquals(AssistantEngine.GREETING, reply.turn.engineReport.engine)
            assertTrue("la reponse doit porter l'allure : ${reply.turn.answer}", reply.turn.answer.contains("6:00/km"))
            // Une reponse directe n'est pas une proposition d'ecriture : pas de revue.
            assertTrue(reply.interpretation.proposal.intents.isEmpty())
        } finally { db.close() }
    }

    /**
     * Le contexte conversationnel impose par la recette : le second tour doit designer
     * l'objectif du premier sans qu'on le redise.
     */
    @Test fun `le second tour emporte le premier dans la requete`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            var seenRequest = ""
            val backend = object : LocalLanguageBackend {
                override val modelId = "test-backend"
                override suspend fun interpret(system: String, request: String): String {
                    seenRequest = request
                    return "Compris."
                }
            }
            interpretAssistant(repo, Snapshot(emptyList(), true), ContentPack.load(), backend,
                "Mon objectif est 23 km en 1h45.", "suite")
            interpretAssistant(repo, Snapshot(repo.visible.first(), true), ContentPack.load(), backend,
                "Et si je suis actuellement à 6:00/km, combien de temps me faudrait-il pour m'en rapprocher ?", "suite")
            assertTrue(
                "le tour precedent doit accompagner le second : $seenRequest",
                seenRequest.contains("recent_conversation") && seenRequest.contains("23"),
            )
        } finally { db.close() }
    }

    @Test fun `backend out of memory falls back to deterministic parsing without crashing`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val oomBackend = object : LocalLanguageBackend {
                override val modelId = "oom-backend"
                override suspend fun interpret(system: String, request: String): String {
                    throw OutOfMemoryError("Native memory allocation failed")
                }
            }
            val reply = interpretAssistant(repo, Snapshot(emptyList(), true), ContentPack.load(), oomBackend, "J'ai couru 10 km rpe 7", "conversation")
            assertTrue("Should fall back on OOM", reply.interpretation.model.contains("fallback"))
            assertEquals(AssistantEngine.DETERMINISTIC, reply.turn.engineReport.engine)
            assertEquals(1, reply.interpretation.proposal.intents.size)
            val run = reply.interpretation.proposal.intents.filterIsInstance<AssistantIntent.CompletedActivity>().first()
            assertEquals("run", run.sport)
            assertEquals(10000.0, run.distanceM!!, 0.01)
        } finally { db.close() }
    }
}

