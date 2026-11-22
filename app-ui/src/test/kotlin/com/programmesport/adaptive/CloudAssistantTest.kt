package com.programmesport.adaptive

import com.programmesport.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.runBlocking
import com.programmesport.AssistantToolbox
import org.junit.Assert.*
import org.junit.Test

/** D-25 / D-26 : le client Mistral et l'aiguillage, contre un faux serveur. Aucun réseau. */
class CloudAssistantTest {
    private class MemoryBudget : CloudBudgetStore {
        var state = CloudBudgetState(); override fun read() = state
        override fun compareAndSet(expectedRevision: String, next: CloudBudgetState): Boolean {
            if (state.revision != expectedRevision) return false
            state = next.copy(revision = java.util.UUID.randomUUID().toString()); return true
        }
    }
    private class FakeConnection(private val status: Int, private val body: String) : HttpURLConnection(URL(MistralProtocol.ENDPOINT)) {
        val sent = ByteArrayOutputStream(); val headers = mutableMapOf<String, String>()
        override fun setRequestProperty(key: String, value: String) { headers[key] = value }
        override fun getOutputStream() = sent
        override fun getResponseCode() = status
        override fun getInputStream() = ByteArrayInputStream(body.toByteArray())
        override fun connect() {}; override fun disconnect() {}; override fun usingProxy() = false
    }
    private class FakeLocal(override val modelId: String = "gemma4-e4b") : LocalChatBackend {
        var calls = 0; var lastMessage = ""; var lastConversation: ChatConversation? = null
        override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
            calls++; lastMessage = message; lastConversation = conversation; onChunk("local"); return ChatReply("local")
        }
    }
    private val sse = listOf(
        """data: {"choices":[{"delta":{"content":[{"type":"thinking","thinking":[{"type":"text","text":"..."}]}]}}]}""",
        """data: {"choices":[{"delta":{"content":"Dublin est "}}]}""",
        """data: {"choices":[{"delta":{"content":"la capitale de l'Irlande."},"finish_reason":"stop"}],"usage":{"prompt_tokens":500,"completion_tokens":300}}""",
        "data: [DONE]").joinToString("\n\n")
    private val conversation = ChatConversation("k", "Tu es l'assistant.", emptyList(), 0)

    private fun ledger(ceiling: Long = 10_000_000) = CloudBudgetLedger(MemoryBudget()).apply { setCeiling(ceiling) }

    @Test fun theAnswerStreamsAndTheExactCostIsSettled() = runBlocking {
        val budget = ledger(); var connection: FakeConnection? = null
        val cloud = MistralChatBackend({ "test-key-0123456789" }, budget, connect = { FakeConnection(200, sse).also { c -> connection = c } })
        val chunks = mutableListOf<String>()
        val reply = cloud.chat(conversation, "Capitale de l'Irlande ?") { chunks += it }
        assertEquals("Dublin est la capitale de l'Irlande.", reply.text)
        assertEquals(listOf("Dublin est ", "la capitale de l'Irlande."), chunks)
        assertEquals("mistral-large-4", reply.modelId)
        assertEquals(MistralProtocol.costMicros("mistral-large-4", 500, 300), budget.snapshot().spentMicros)
        assertTrue(budget.snapshot().reservations.isEmpty())
        assertEquals("Bearer test-key-0123456789", connection!!.headers["Authorization"])
        assertFalse("la clé ne part jamais dans le corps", connection!!.sent.toString().contains("test-key"))
    }

    @Test fun aRefusedKeyCostsNothingAndTheLocalModelTakesTheTurn() = runBlocking {
        val budget = ledger(); val local = FakeLocal()
        val routed = RoutedChatBackend(MistralChatBackend({ "bad-key-0123456789" }, budget, connect = { FakeConnection(401, "") }), local)
        val reply = routed.chat(conversation, "Bonjour") {}
        assertEquals("local", reply.text); assertEquals(1, local.calls); assertEquals("gemma4-e4b", routed.modelId)
        assertEquals(0L, budget.snapshot().spentMicros)
    }

    @Test fun atTheCeilingNothingIsSentAndTheLocalModelAnswers() = runBlocking {
        var sent = false; val local = FakeLocal()
        val routed = RoutedChatBackend(MistralChatBackend({ "test-key-0123456789" }, ledger(ceiling = 10), connect = { sent = true; FakeConnection(200, sse) }), local)
        assertEquals("local", routed.chat(conversation, "Bonjour") {}.text)
        assertFalse("aucune requête au-delà du plafond", sent)
    }

    @Test fun withoutAKeyTheCloudIsNeverCalled() = runBlocking {
        var sent = false; val local = FakeLocal()
        val routed = RoutedChatBackend(MistralChatBackend({ null }, ledger(), connect = { sent = true; FakeConnection(200, sse) }), local)
        assertEquals("local", routed.chat(conversation, "Bonjour") {}.text); assertFalse(sent)
    }

    private fun toolbox(text: String) = AssistantToolbox(CapabilityContext(AssistantModelPrivacy.world(
        ContentPack.load().let { pack -> AssistantWorld(pack, Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings()), emptyList(), now = 0, zone = java.time.ZoneId.of("UTC")) }),
        CapabilityCaller.COPILOT, text))

    @Test fun mistralCallsAnAppToolThenAnswersWithItsResult() = runBlocking {
        val round1 = listOf(
            """data: {"choices":[{"delta":{"tool_calls":[{"index":0,"id":"call_1","function":{"name":"calculer_allure","arguments":"{\"question\":\"10 km en 50 min\"}"}}]},"finish_reason":"tool_calls"}],"usage":{"prompt_tokens":900,"completion_tokens":30}}""",
            "data: [DONE]").joinToString("\n\n")
        val round2 = listOf("""data: {"choices":[{"delta":{"content":"Ça fait 5:00/km."},"finish_reason":"stop"}],"usage":{"prompt_tokens":1000,"completion_tokens":20}}""", "data: [DONE]").joinToString("\n\n")
        val connections = mutableListOf<FakeConnection>()
        val cloud = MistralChatBackend({ "test-key-0123456789" }, ledger(), connect = { FakeConnection(200, if (connections.isEmpty()) round1 else round2).also { connections += it } })
        val tb = toolbox("Quelle allure pour 10 km en 50 min ?")
        val reply = cloud.chat(conversation.copy(toolbox = tb), "Quelle allure pour 10 km en 50 min ?") {}
        assertEquals("Ça fait 5:00/km.", reply.text)
        assertEquals(2, connections.size)
        val second = connections[1].sent.toString()
        assertTrue(second, second.contains("\"role\":\"tool\"") && second.contains("5:00"))
        assertTrue(tb.results.single().contains("5:00"))
    }

    @Test fun claudeKeepsItsSignedReasoningWhenItCallsATool() = runBlocking {
        val round1 = listOf(
            """data: {"type":"message_start","message":{"usage":{"input_tokens":800}}}""",
            """data: {"type":"content_block_start","index":0,"content_block":{"type":"thinking","thinking":""}}""",
            """data: {"type":"content_block_delta","index":0,"delta":{"type":"thinking_delta","thinking":"Il faut lire ses objectifs."}}""",
            """data: {"type":"content_block_delta","index":0,"delta":{"type":"signature_delta","signature":"SIG123"}}""",
            """data: {"type":"content_block_start","index":1,"content_block":{"type":"tool_use","id":"toolu_1","name":"lire_objectifs","input":{}}}""",
            """data: {"type":"content_block_delta","index":1,"delta":{"type":"input_json_delta","partial_json":"{}"}}""",
            """data: {"type":"message_delta","delta":{"stop_reason":"tool_use"},"usage":{"output_tokens":40}}""",
            """data: {"type":"message_stop"}""").joinToString("\n\n")
        val round2 = listOf(
            """data: {"type":"message_start","message":{"usage":{"input_tokens":900}}}""",
            """data: {"type":"content_block_start","index":0,"content_block":{"type":"text","text":""}}""",
            """data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"Tu n'as aucun objectif actif."}}""",
            """data: {"type":"message_delta","delta":{"stop_reason":"end_turn"},"usage":{"output_tokens":12}}""",
            """data: {"type":"message_stop"}""").joinToString("\n\n")
        val connections = mutableListOf<FakeConnection>()
        val cloud = AnthropicChatBackend({ "test-key-0123456789" }, ledger(), AnthropicProtocol.SONNET,
            connect = { FakeConnection(200, if (connections.isEmpty()) round1 else round2).also { connections += it } })
        val reply = cloud.chat(conversation.copy(toolbox = toolbox("Où en sont mes objectifs ?")), "Où en sont mes objectifs ?") {}
        assertEquals("Tu n'as aucun objectif actif.", reply.text)
        val second = connections[1].sent.toString()
        assertTrue("la réflexion signée est renvoyée telle quelle", second.contains("SIG123") && second.contains("Il faut lire ses objectifs."))
        assertTrue(second, second.contains("\"tool_result\"") && second.contains("toolu_1"))
        assertEquals("test-key-0123456789", connections[0].headers["x-api-key"])
    }

    /** DIRECTION-IA §10 — un fournisseur qui commence puis lâche : on n'enchaîne pas une seconde réponse par-dessus. */
    private class Breaking(override val modelId: String, private val emitFirst: Boolean) : LocalChatBackend {
        var calls = 0
        override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
            calls++; if (emitFirst) onChunk("Début ")
            throw LocalInferenceUnavailable(AssistantFallbackReason.TIMEOUT, "coupure")
        }
    }
    private val open = CloudRouting.Budget(true, 0.1)

    @Test fun whenTheCloudFailsThePhoneGetsItsOwnInstructionsAndNoTools() = runBlocking {
        val local = FakeLocal(); val mistral = Breaking("mistral-large-4", emitFirst = false)
        val dual = DualCloudBackend(mistral, { open }, { null }, { CloudRouting.Budget(false, 1.0) }, local)
        val online = conversation.copy(toolbox = toolbox("Bonjour"), webSearch = true, offlineMessage = "Bonjour\n\nconsigne locale")
        assertEquals("local", dual.chat(online, "Bonjour\n\nconsigne en ligne") {}.text)
        assertEquals(1, mistral.calls)
        assertEquals("Bonjour\n\nconsigne locale", local.lastMessage)
        assertNull(local.lastConversation!!.toolbox); assertFalse(local.lastConversation!!.webSearch)
        assertEquals("gemma4-e4b", dual.modelId)
    }

    @Test fun aProviderThatAlreadySpokeIsNotOverwrittenByAnother() = runBlocking {
        val local = FakeLocal(); val claude = Breaking("claude-haiku-5-5", emitFirst = false)
        val mistral = Breaking("mistral-large-4", emitFirst = true)
        val dual = DualCloudBackend(mistral, { open }, { claude }, { open }, local)
        val failure = runCatching { dual.chat(conversation, "Bonjour") {} }.exceptionOrNull()
        assertTrue(failure is LocalInferenceUnavailable)
        assertEquals("ni Claude ni le téléphone ne répondent par-dessus un texte déjà affiché", 0, claude.calls + local.calls)
    }

    @Test fun everydayTurnsGoToMistralThenClaudeThenThePhone() = runBlocking {
        val local = FakeLocal(); val mistral = Breaking("mistral-large-4", false); val claude = Breaking("claude-haiku-5-5", false)
        val dual = DualCloudBackend(mistral, { open }, { claude }, { open }, local)
        assertEquals("local", dual.chat(conversation, "Bonjour") {}.text)
        assertEquals(1, mistral.calls); assertTrue(claude.calls >= 1); assertEquals(1, local.calls)
    }

    // DIRECTION-IA §10 — l'itinéraire composé : position, durée, étapes.
    private fun routeTool(locate: com.programmesport.GeoPoint? = null, places: List<PlaceResult> = emptyList(),
                          osm: (OsmPlaces.Category) -> OsmPlaces.Parse? = { null }, asked: MutableList<OsmPlaces.Category> = mutableListOf(),
                          named: MutableList<String> = mutableListOf()) = RouteTool(
        RouteController(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined), kotlin.io.path.createTempDirectory().toFile()),
        geocode = { null }, locate = { locate }, searchNear = { q, _ -> named += q; places }, osmNear = { c, _ -> asked += c; osm(c) })
    private fun args(json: String) = kotlinx.serialization.json.Json.parseToJsonElement(json) as kotlinx.serialization.json.JsonObject

    @Test fun threeHoursOfHikingIsTwelveKilometresAndStopsAreSearchedWithinHalfOfIt() {
        assertEquals(12.0, RouteComposition.kmForDuration(180.0, "randonnee"), 1e-9)
        assertEquals(30.0, RouteComposition.kmForDuration(180.0, "course"), 1e-9)
        assertEquals(6000, RouteComposition.searchRadiusM(12.0))
        assertEquals(2000, RouteComposition.searchRadiusM(1.0)); assertEquals(15000, RouteComposition.searchRadiusM(80.0))
        assertTrue(RouteComposition.meansHere("ma position")); assertTrue(RouteComposition.meansHere(" Ici "))
        assertFalse(RouteComposition.meansHere("Marseille"))
    }

    @Test fun withoutLocationPermissionTheToolAsksForAPlaceAndNeverGuesses() = runBlocking {
        val out = routeTool(locate = null).run(args("""{"depart":"ma position","duree_min":180,"pratique":"randonnee"}"""))
        assertTrue(out.text, out.text.contains("Position du téléphone indisponible")); assertTrue(out.actions.isEmpty())
    }

    @Test fun stopsTooFarFromTheStartAreReportedAndNoRouteIsInvented() = runBlocking {
        val here = com.programmesport.GeoPoint(43.2100, 5.4480)
        val faraway = PlaceResult("Calanque d'En-Vau", com.programmesport.GeoPoint(43.2030, 5.5000))
        val out = routeTool(locate = here, places = listOf(faraway)).run(args(
            """{"depart":"ma position","duree_min":60,"pratique":"randonnee","etapes":["Calanque d'En-Vau"]}"""))
        assertTrue(out.text, out.text.contains("Aucune des étapes")); assertTrue(out.actions.isEmpty())
        assertFalse("la position n'est jamais rendue au modèle", out.text.contains("43.21"))
    }

    @Test fun aRouteNeedsALengthOrStops() = runBlocking {
        assertTrue(routeTool().run(args("""{"depart":"Marseille"}""")).text.contains("distance"))
    }

    @Test fun aWaterStopGoesToOpenStreetMapAndAFailurePlacesNothing() = runBlocking {
        val asked = mutableListOf<OsmPlaces.Category>(); val named = mutableListOf<String>()
        val failed = OsmPlaces.Parse(emptyList(), 0, OsmPlaces.LICENCE, OsmPlaces.FAILURE_FR, failed = true)
        val out = routeTool(locate = com.programmesport.GeoPoint(43.21, 5.448), osm = { failed }, asked = asked, named = named).run(args(
            """{"depart":"ma position","duree_min":180,"pratique":"randonnee","etapes":["point d'eau"]}"""))
        assertEquals(listOf(OsmPlaces.Category.WATER), asked)
        assertTrue("une catégorie ne passe pas par le géocodeur", named.isEmpty())
        assertTrue(out.text, out.text.contains("recherche OpenStreetMap indisponible")); assertTrue(out.actions.isEmpty())
    }

    // IA-6 — préparer une sortie sur le parcours d'Explorer.
    private fun controller() = RouteController(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined), kotlin.io.path.createTempDirectory().toFile())

    @Test fun withoutARouteTheOutingToolSaysSo() = runBlocking {
        assertTrue(OutingTool(controller()).run(args("{}")).text.startsWith("Aucun parcours affiché"))
    }

    @Test fun anAfternoonHikeInDecemberIsWarnedAboutTheNight() = runBlocking {
        val paris = java.time.ZoneId.of("Europe/Paris")
        val points = (0..20).map { com.programmesport.GeoPoint(48.80 + it * 0.001, 2.30) }
        val route = RunningRoute("r1", "Boucle test", points.first(), points, 12_000.0, null, 3 * 3600, ascentM = 400.0, mode = RunMode.TRAIL,
            computedAt = 0, travel = com.programmesport.TravelMode.WALK)
        val c = controller().apply { showImported(listOf(route)) }
        val hourly = """{"hourly":{"time":["2026-12-21T14:00","2026-12-21T15:00","2026-12-21T16:00","2026-12-21T17:00"],
            "temperature_2m":[6.0,5.5,4.0,3.0],"precipitation_probability":[0,0,10,20],"wind_speed_10m":[10,12,15,15],"weather_code":[1,1,2,3]}}"""
        val fountain = OsmPlaces.Place("Fontaine", "WATER", 48.8101, 2.3001, "osm", "Potabilité indiquée par le tag drinking_water=yes. À confirmer sur place.", "")
        val out = OutingTool(c, water = { OsmPlaces.Parse(listOf(fountain), 0, OsmPlaces.LICENCE, "") }, get = { hourly }, zone = paris,
            now = { java.time.ZonedDateTime.of(2026, 12, 21, 13, 0, 0, 0, paris) }).run(args("""{"depart":"14h"}"""))
        assertTrue(out.text, out.text.contains("Départ 14:00, retour estimé 17:00"))
        assertTrue(out.text, out.text.contains("après le coucher du soleil : lampe frontale indispensable"))
        assertTrue(out.text, out.text.contains("Météo pendant la sortie (14:00–17:00)"))
        assertTrue(out.text, out.text.contains("km 1,1 · Fontaine"))
        assertFalse("aucune coordonnée rendue au modèle", out.text.contains("48.8"))
        assertEquals(AssistantActions.OPEN_ROUTES, out.actions.single().kind)
    }

    // IA-6 — commenter une sortie enregistrée.
    private class MemoryOutings : com.programmesport.outing.OutingPersistence {
        val data = linkedMapOf<String, MutableList<String>>()
        override fun append(id: String, line: String) { data.getOrPut(id) { mutableListOf() } += line }
        override fun lines(id: String) = data[id].orEmpty()
        override fun ids() = data.keys.toList()
        override fun delete(id: String) = data.remove(id) != null
    }

    @Test fun aRecordedRunIsCommentedFromItsMeasuredTraceOnly() = runBlocking {
        val store = com.programmesport.outing.OutingStore(MemoryOutings())
        store.create(com.programmesport.outing.OutingMetadata("o1", com.programmesport.outing.OutdoorKind.RUN, "Footing du soir", consentedAt = 0, plannedM = 2000.0))
        (0..20).forEach { i -> store.appendJournal("o1", com.programmesport.outing.GpsSample(45.0 + i * 0.0009, 6.0, 1_790_000_000_000 + i * 30_000L, 5.0, null,
            com.programmesport.outing.SampleUse.ACCEPTED)) }
        val out = TraceTool({ store }, java.time.ZoneId.of("Europe/Paris")).run(args("{}"))
        assertTrue(out.text, out.text.startsWith("Sortie « Footing du soir » (run)"))
        assertTrue(out.text, out.text.contains("Allure par kilomètre : km 1 "))
        assertTrue(out.text, out.text.contains("Prévu : 2,00 km"))
        assertFalse("aucune position rendue au modèle", out.text.contains("45.0") || out.text.contains("45,0"))
        assertTrue(TraceTool({ store }).run(args("""{"date":"2001-01-01"}""")).text.startsWith("Aucune sortie enregistrée le"))
        assertTrue(TraceTool({ null }).run(args("{}")).text.startsWith("Enregistrements de sorties indisponibles"))
    }
    // Campagne S25+ : qui a répondu, et pourquoi le cloud n'a pas répondu, toujours dits.
    @Test fun aRefusedKeyFallbackSaysWhyUnderThePhoneReply() = runBlocking {
        val local = FakeLocal()
        val refused = MistralChatBackend({ "bad-key-0123456789" }, ledger(), connect = { FakeConnection(401, "") })
        val dual = DualCloudBackend(refused, { open }, { null }, { CloudRouting.Budget(false, 1.0) }, local)
        val reply = dual.chat(conversation, "Bonjour") {}
        assertEquals("local", reply.text)
        assertTrue(reply.stats.backend, reply.stats.backend.startsWith("repli : ") && reply.stats.backend.contains("Authentification Mistral refusée"))
        val label = AssistantResponderChoice.responderFr("LOCAL_MODEL", reply.modelId ?: "gemma4-e4b", reply.stats.backend)
        // Toujours un nom honnête : le téléphone a pris le relais d'un échec en ligne.
        assertEquals("Modèle du téléphone · relais après un échec en ligne",label)
    }

    @Test fun everyResponderHasItsName() {
        // Un nom non prouvé n'est jamais affiché, mais la ligne n'est jamais vide.
        assertEquals("Origine non confirmée", AssistantResponderChoice.responderFr("LOCAL_MODEL", "mistral-large-4", ""))
        assertEquals("Claude · en ligne", AssistantResponderChoice.responderFr("LOCAL_MODEL", AnthropicProtocol.SONNET, "cloud:anthropic"))
        assertEquals("Origine non confirmée", AssistantResponderChoice.responderFr("LOCAL_MODEL", "gemini-nano-aicore", ""))
        assertEquals("Application · sans IA", AssistantResponderChoice.responderFr("DETERMINISTIC", "", ""))
        assertEquals("Mistral · en ligne", AssistantResponderChoice.responderFr("LOCAL_MODEL", "mistral-large-4", "cloud:mistral"))
        assertEquals("Gemma 4 · sur le téléphone", AssistantResponderChoice.responderFr("LOCAL_MODEL", "gemma4-e4b", "CPU"))
        assertEquals("Modèle du téléphone", AssistantResponderChoice.responderFr("LOCAL_MODEL", "qwen3-0-6b", "CPU"))
        assertTrue(AssistantResponderChoice.noteFr("AUTO", "NO_NETWORK", true, true, true).contains("connexion Internet validée"))
        assertTrue(AssistantResponderChoice.noteFr("CLAUDE", "ONLINE_READY", true, false, true).contains("sans clé"))
    }

    @Test fun forcedCloudBackendHasNoHiddenFallbackAndReportsHttpCause() = runBlocking {
        for (status in listOf(401, 403, 503)) {
            val backend = MistralChatBackend({ "fake-only-key" }, ledger(), connect = { FakeConnection(status, "private body") })
            var otherCalls = 0
            val only = DualCloudBackend(backend, { open }, { otherCalls++; null }, { CloudRouting.Budget(false, 1.0) }, null)
            try { only.chat(conversation, "Bonjour") {}; fail() }
            catch (e: LocalInferenceUnavailable) {
                assertTrue(e.message.orEmpty(), e.message.orEmpty().contains(status.toString()))
                assertFalse(e.message.orEmpty().contains("private body"))
                if (status != 401) assertFalse(e.message.orEmpty().contains("Authentification"))
            }
            assertEquals(0, otherCalls)
        }
    }

    @Test fun nanoNativeNameStillShowsNanoAndForcedOfflineNotesKeepTheActualCause() {
        assertEquals("Gemini Nano · sur le téléphone",
            AssistantResponderChoice.responderFr("LOCAL_MODEL", "native-base-model", "AICore · native-base-model"))
        assertEquals("Gemini Nano · sur le téléphone",
            AssistantResponderChoice.responderFr("LOCAL_MODEL", "gemma4-e4b", "AICore · native-base-model"))
        assertEquals("Gemini Nano · sur le téléphone",
            AssistantResponderChoice.responderFr("LOCAL_MODEL", "native-base-model", "repli : réseau absent · AICore · native-base-model"))
        assertTrue(AssistantResponderChoice.noteFr("MISTRAL", "NO_NETWORK", true, true, true).contains("connexion Internet validée"))
        assertTrue(AssistantResponderChoice.noteFr("CLAUDE", "CEILINGS_REACHED", true, true, true).contains("plafond du mois"))
        assertTrue(AssistantResponderChoice.noteFr("PHONE", "OFF_SWITCH", true, true, true).contains("aucun appel en ligne"))
    }
}
