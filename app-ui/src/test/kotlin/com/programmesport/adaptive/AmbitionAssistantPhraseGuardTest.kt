package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.ambition.AtelierStep
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class AmbitionAssistantPhraseGuardTest {
    private class Drafts(var saved: AmbitionDraft? = null, val gate: CountDownLatch? = null) : AmbitionDraftPersistence {
        override fun load(): AmbitionDraft? { check(gate?.await(10, TimeUnit.SECONDS) != false); return saved }
        override fun save(draft: AmbitionDraft) { saved = draft }
        override fun clear() { saved = null }
    }
    private fun test(drafts: Drafts, block: suspend (AmbitionAtelierController, Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val repo = Repository(db)
        val controller = AmbitionAtelierController(scope, repo, ContentPack.load(), drafts, {}, {})
        try { block(controller, repo) }
        finally { drafts.gate?.countDown(); scope.coroutineContext.job.cancelAndJoin(); db.close() }
    }
    @Test fun pendingEmptyRestorationCannotBeOverwrittenAndReadyEmitsEvenWhenTheEmptySceneDoesNotChange() {
        val gate = CountDownLatch(1)
        test(Drafts(gate = gate)) { controller, repo ->
            val empty = controller.presentation.value
            assertFalse(controller.creationInputReady.value)
            assertFalse(controller.acceptAssistantPhrase("", "Je veux courir 10 km"))
            assertEquals(empty, controller.presentation.value)
            gate.countDown()
            withTimeout(10_000) { controller.creationInputReady.first { it } }
            assertEquals(empty, controller.presentation.value)
            assertTrue(controller.acceptAssistantPhrase("", "Je veux courir 10 km"))
            assertEquals("Je veux courir 10 km", controller.presentation.value.phrase)
            assertTrue(repo.current().isEmpty())
        }
    }
    @Test fun exactDraftAndInteractiveScopeGuardTheFullIncomingPhraseWithoutTruncationOrAdoption() {
        val original = "Je veux faire 20 tractions"
        test(Drafts(AmbitionDraft(original, AtelierStep.UNDERSTOOD.name, false))) { controller, repo ->
            withTimeout(10_000) { controller.creationInputReady.first { it } }
            val incoming = "Je veux faire 140 kg au développé couché, 25 tractions, améliorer mon grip et mon cardio. " +
                "Précision volontaire conservée sans couper la phrase. ".repeat(8)
            assertTrue(incoming.length > 300 && incoming.length <= 4000)
            assertFalse(controller.acceptAssistantPhrase("Ancienne phrase", incoming))
            assertEquals(original, controller.presentation.value.phrase)
            controller.setInteractive(false)
            assertFalse(controller.creationInputReady.value)
            assertFalse(controller.acceptAssistantPhrase(original, incoming))
            controller.setInteractive(true)
            assertTrue(controller.creationInputReady.value)
            assertFalse(controller.acceptAssistantPhrase(original, "x".repeat(4001)))
            assertFalse(controller.acceptAssistantPhrase(original, ""))
            assertTrue(controller.acceptAssistantPhrase(original, incoming))
            assertEquals(incoming, controller.presentation.value.phrase)
            assertNull(controller.action.value)
            assertNull(controller.adoptedGoalId.value)
            assertTrue(repo.current().isEmpty())
        }
    }
}
