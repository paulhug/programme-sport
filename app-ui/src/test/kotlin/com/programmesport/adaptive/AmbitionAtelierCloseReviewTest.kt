package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.actions.ActionPhase
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.util.concurrent.CopyOnWriteArrayList

/** Actual creation controller and Room queue, not navigation pixels or a restored P4 permit. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class AmbitionAtelierCloseReviewTest {
    @get:Rule val owner = RestoreBackupOwnerRule()

    private class DraftMemory : AmbitionDraftPersistence {
        @Volatile var saved: AmbitionDraft? = null
        override fun load() = saved
        override fun save(draft: AmbitionDraft) { saved = draft }
        override fun clear() { saved = null }
    }

    @Test fun closingCreationBeforeItsQueuedPreparationReturnsCannotRestoreTheDismissedReview() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val repository = Repository(database)
        val queue = ReflectionHelpers.getField<Mutex>(repository, "mutex")
        val receipts = CopyOnWriteArrayList<ActionReceipt>()
        val errors = CopyOnWriteArrayList<String>()
        var held = false
        try {
            owner.attach(database)
            val controller = AmbitionAtelierController(scope, repository, ContentPack.load(), DraftMemory(),
                { receipts += it }, { errors += it })
            controller.edit("Courir un marathon en 3 h 30 l'an prochain")
            controller.confirmUnderstanding()
            withTimeout(10_000) {
                while (controller.busy.value || controller.presentation.value.path.canonicalRevision == null) delay(10)
            }
            assertTrue(errors.toString(), errors.isEmpty())
            val before = repository.backup().entries
            queue.lock(); held = true
            controller.prepareAdoption()
            val preparation = requireNotNull(ReflectionHelpers.getField<Job?>(controller, "work"))
            assertTrue(controller.busy.value)
            assertTrue(preparation.isActive)
            assertNull(controller.editingGoalId.value) // The actual creation branch used by the host's close action.
            controller.closeEditor()
            queue.unlock(); held = false
            withTimeout(10_000) { preparation.join() }
            assertNull("A closed atelier must not acquire a late prepared action", controller.action.value)
            assertFalse(controller.busy.value)
            assertTrue(receipts.isEmpty())
            assertEquals(before, repository.backup().entries)
            // Closing cancels the reviewed action, not the preserved creation draft or its next explicit request.
            controller.prepareAdoption()
            withTimeout(10_000) { while (controller.busy.value) delay(10) }
            assertEquals(ActionPhase.PREPARED, controller.action.value?.phase)
            assertTrue(errors.toString(), errors.isEmpty())
            assertEquals(before, repository.backup().entries)
            assertTrue(receipts.isEmpty())
        } finally {
            if (held) queue.unlock()
            try { scope.cancel(); scope.coroutineContext[Job]?.join() } finally { database.close() }
        }
    }
}
