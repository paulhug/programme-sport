package com.programmesport.adaptive

import com.google.mlkit.genai.common.FeatureStatus
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flow
import org.junit.Assert.*
import org.junit.Test

class NanoAssistantTest {
    private val conversation = ChatConversation("fixture", "Consigne locale, sans outils.", listOf("Mot ?" to "FALAISE"), 1)
    private class Engine(var statusValue: Int = FeatureStatus.AVAILABLE) : NanoEngine {
        var closed = false
        var calls = 0
        var downloads = 0
        var output = 0
        var limit = 4096
        var tokens: (String) -> Int = { (it.length + 2) / 3 }
        var checking: suspend () -> Int = { statusValue }
        var counting: suspend (String) -> Int = { tokens(it) }
        var downloading: suspend ((Long, Long?) -> Unit) -> Unit = { progress ->
            progress(5, 10); statusValue = FeatureStatus.AVAILABLE
        }
        var seen = ""
        var action: suspend ((String) -> Unit) -> Unit = { it("FALAISE") }
        override suspend fun status() = checking()
        override suspend fun name() = "nano-test"
        override suspend fun countTokens(prompt: String) = counting(prompt)
        override suspend fun tokenLimit() = limit
        override suspend fun download(progress: (Long, Long?) -> Unit) { downloads++; downloading(progress) }
        override suspend fun generate(prompt: String, outputTokens: Int, chunk: (String) -> Unit) { calls++; output = outputTokens; seen = prompt; action(chunk) }
        override fun close() { closed = true }
    }
    @Test fun actualStatusIsRequiredAndDownloadableNeverMeansInstalled() = runBlocking {
        for ((code, expected) in listOf(0 to NanoAssistant.Availability.UNAVAILABLE, 1 to NanoAssistant.Availability.DOWNLOADABLE,
            2 to NanoAssistant.Availability.DOWNLOADING, 3 to NanoAssistant.Availability.AVAILABLE)) {
            val engine = Engine(code); val backend = NanoAssistant { engine }
            assertEquals(expected, backend.refresh()); assertEquals(0, engine.calls); assertTrue(engine.closed)
        }
    }
    @Test fun historyAndIdentityArePreservedWithoutClaimingNativeReuse() = runBlocking {
        val engine = Engine(); val reply = NanoAssistant { engine }.chat(conversation, "Quel mot ?") {}
        assertTrue(engine.seen.contains("Assistant : FALAISE")); assertTrue(engine.seen.contains("Quel mot ?"))
        assertEquals("FALAISE", reply.text); assertEquals("nano-test", reply.modelId)
        assertFalse(reply.stats.conversationReused); assertTrue(engine.closed)
    }
    @Test fun absentNanoDoesNotStartAGeneration() = runBlocking {
        val engine = Engine(FeatureStatus.DOWNLOADABLE)
        try { NanoAssistant { engine }.chat(conversation, "Bonjour") {}; fail() }
        catch (expected: LocalInferenceUnavailable) { assertEquals(0, engine.calls) }
        assertTrue(engine.closed)
    }
    @Test fun stopPreservesPartialAndSuppressesLateCallbackThenAllowsANewTurn() = runBlocking {
        val ready = CompletableDeferred<Unit>(); var late: ((String) -> Unit)? = null
        val engine = Engine().apply { action = { emit -> late = emit; emit("FALAISE"); ready.complete(Unit); awaitCancellation() } }
        val backend = NanoAssistant { engine }; val chunks = mutableListOf<String>()
        val result = async { backend.chat(conversation, "Continue") { chunks += it } }
        ready.await(); backend.stop(); val reply = result.await(); late!!("interdit")
        assertEquals("FALAISE", reply.text); assertTrue(reply.stopped); assertEquals(listOf("FALAISE"), chunks)
        engine.action = { it("reprise") }
        assertEquals("reprise", backend.chat(conversation, "Et ensuite ?") {}.text)
    }
    @Test fun ownerCancellationRemainsCancellationAndClosesTheClient() = runBlocking {
        val ready = CompletableDeferred<Unit>()
        val engine = Engine().apply { action = { ready.complete(Unit); awaitCancellation() } }
        val backend = NanoAssistant { engine }
        val request = async { backend.chat(conversation, "Continue") {} }
        ready.await(); request.cancelAndJoin(); assertTrue(request.isCancelled); assertTrue(engine.closed)
    }
    @Test fun queriesDoNotInstantiateAClientUntilExplicitlyRequested() {
        var opened = 0; val backend = NanoAssistant { opened++; Engine() }
        assertEquals(NanoAssistant.Availability.UNKNOWN, backend.availability.value); assertEquals(0, opened)
        assertFalse(backend.supportsTools)
    }

    @Test fun longHistoryDropsOldestWholeExchangesAndReserves256TokensInTheActualWindow() = runBlocking {
        val engine = Engine().apply { limit = 450; tokens = { it.length } }
        val history = (1..20).map { "question-$it " + "x".repeat(40) to "answer-$it " + "y".repeat(40) }
        val backend = NanoAssistant { engine }
        backend.chat(conversation.copy(preface = "SAFETY", replay = history, outputTokens = 512), "CURRENT") {}
        assertTrue(engine.seen.startsWith("SAFETY")); assertTrue(engine.seen.contains("CURRENT"))
        assertFalse(engine.seen.contains("question-1 ")); assertTrue(engine.seen.contains("question-20 "))
        assertTrue(engine.seen.length + 256 <= 450); assertEquals(256, engine.output)
    }

    @Test fun inputMustBeStrictlyBelow3000EvenIfTheModelWindowIsLarger() = runBlocking {
        val engine = Engine().apply { limit = 10000; tokens = { if (it.contains("OLD")) 3000 else 2999 } }
        NanoAssistant { engine }.chat(conversation.copy(replay = listOf("OLD" to "old answer")), "CURRENT") {}
        assertFalse(engine.seen.contains("OLD")); assertTrue(engine.seen.contains("CURRENT"))
    }

    @Test fun stopDuringTokenCountingDoesNotStartAGenerationOrWaitForTheOwnerTimeout() = runBlocking {
        val ready = CompletableDeferred<Unit>()
        val engine = Engine().apply { counting = { ready.complete(Unit); awaitCancellation() } }
        val backend = NanoAssistant { engine }
        val task = async { backend.chat(conversation, "CURRENT") {} }
        ready.await(); backend.stop()
        val reply = withTimeout(1_000) { task.await() }
        assertTrue(reply.stopped); assertTrue(reply.text.isEmpty()); assertEquals(0, engine.calls)
        assertTrue(engine.closed)
    }

    @Test fun mandatoryContextIsNeverTruncatedAndOversizeOrUnknownWindowNeverGenerates() = runBlocking {
        for (window in listOf(256, 0, -1)) {
            val engine = Engine().apply { limit = window }
            try { NanoAssistant { engine }.chat(conversation, "CURRENT") {}; fail() }
            catch (e: LocalInferenceUnavailable) { assertEquals(AssistantFallbackReason.CONTEXT_TOO_SMALL, e.reason) }
            assertEquals(0, engine.calls); assertTrue(engine.closed)
        }
        val engine = Engine().apply { tokens = { 3000 } }
        try { NanoAssistant { engine }.chat(conversation, "CURRENT") {}; fail() }
        catch (_: LocalInferenceUnavailable) { assertEquals(0, engine.calls) }
    }

    @Test fun preparationIsVoluntaryRequiresWifiAndConfirmsAvailabilityAfterProgress() = runBlocking {
        val engine = Engine(FeatureStatus.DOWNLOADABLE); var opens = 0
        val backend = NanoAssistant { opens++; engine }
        backend.refresh(); assertEquals(0, engine.downloads)
        backend.prepare(flowOf(false)); assertEquals(1, opens); assertEquals(0, engine.downloads)
        assertNotNull(backend.preparation.value.error)
        val seen = mutableListOf<NanoAssistant.Preparation>()
        engine.downloading = { progress ->
            progress(4, 10); seen += backend.preparation.value; engine.statusValue = FeatureStatus.AVAILABLE
        }
        backend.prepare(flowOf(true))
        assertEquals(1, engine.downloads); assertEquals(4L, seen.single().downloaded)
        assertEquals(10L, seen.single().total); assertEquals(NanoAssistant.Availability.AVAILABLE, backend.availability.value)
        assertNull(backend.preparation.value.error); assertFalse(backend.preparation.value.active)
    }

    @Test fun lossOfWifiCancelsTheDownloadAndAUserRetryCanSucceed() = runBlocking {
        val wifi = MutableStateFlow(true); val ready = CompletableDeferred<Unit>()
        var cancelled = false
        val engine = Engine(FeatureStatus.DOWNLOADABLE).apply { downloading = {
            ready.complete(Unit); try { awaitCancellation() } finally { cancelled = true }
        } }
        val backend = NanoAssistant { engine }
        val task = async { backend.prepare(wifi) }
        ready.await(); wifi.value = false; task.await()
        assertTrue(cancelled); assertTrue(engine.closed); assertNotNull(backend.preparation.value.error)
        assertNotEquals(NanoAssistant.Availability.AVAILABLE, backend.availability.value)
        wifi.value = true; engine.downloading = { engine.statusValue = FeatureStatus.AVAILABLE }
        backend.prepare(wifi); assertEquals(NanoAssistant.Availability.AVAILABLE, backend.availability.value)
    }

    @Test fun wifiLostBetweenTheInitialCheckAndTheDownloadDoesNotStartIt() = runBlocking {
        var observations = 0
        val wifi = flow { emit(++observations == 1) }
        val engine = Engine(FeatureStatus.DOWNLOADABLE)
        val backend = NanoAssistant { engine }; backend.prepare(wifi)
        assertEquals(0, engine.downloads); assertNotNull(backend.preparation.value.error)
    }

    @Test fun failedOrUnconfirmedDownloadNeverClaimsAvailability() = runBlocking {
        for (failure in listOf(false, true)) {
            val engine = Engine(FeatureStatus.DOWNLOADABLE).apply { downloading = { if (failure) error("synthetic") } }
            val backend = NanoAssistant { engine }; backend.prepare(flowOf(true))
            assertNotNull(backend.preparation.value.error); assertFalse(backend.preparation.value.active)
            assertNotEquals(NanoAssistant.Availability.AVAILABLE, backend.availability.value)
            engine.statusValue = FeatureStatus.AVAILABLE
            backend.refresh(); assertNull(backend.preparation.value.error)
        }
    }

    @Test fun cancellingPreparationRemainsCancellationAndAnUnsupportedDeviceDoesNotDownload() = runBlocking {
        val ready = CompletableDeferred<Unit>()
        val engine = Engine(FeatureStatus.DOWNLOADABLE).apply { downloading = { ready.complete(Unit); awaitCancellation() } }
        val backend = NanoAssistant { engine }
        val task = async { backend.prepare(flowOf(true)) }
        ready.await(); task.cancelAndJoin()
        assertTrue(task.isCancelled); assertTrue(engine.closed); assertFalse(backend.preparation.value.active)
        val unsupported = Engine(FeatureStatus.UNAVAILABLE)
        val other = NanoAssistant { unsupported }; other.prepare(flowOf(true))
        assertEquals(0, unsupported.downloads); assertEquals(NanoAssistant.Availability.UNAVAILABLE, other.availability.value)
    }

    @Test fun statusIsBoundedAndNeverLoadsGeneratesOrDownloadsEvenWhenCloudWouldHavePriority() = runBlocking {
        val engine = Engine().apply { checking = { awaitCancellation() } }
        val backend = NanoAssistant { engine }
        assertEquals(NanoAssistant.Availability.ERROR, withTimeout(3_000) { backend.refresh() })
        assertTrue(engine.closed); assertEquals(0, engine.calls); assertEquals(0, engine.downloads)
    }

    @Test fun providerErrorsAreExplainedWithoutLeakingMessagesOrStartingAnotherModel() = runBlocking {
        val engine = Engine().apply { action = { error("private provider message") } }
        try { NanoAssistant { engine }.chat(conversation, "CURRENT") {}; fail() }
        catch (e: LocalInferenceUnavailable) {
            assertTrue(e.message.orEmpty().contains("Gemini Nano n'a pas répondu"))
            assertTrue(e.message.orEmpty().contains("aucun lancement de Gemma"))
            assertFalse(e.message.orEmpty().contains("private"))
        }
        assertEquals(1, engine.calls); assertEquals(0, engine.downloads); assertTrue(engine.closed)
    }
}
