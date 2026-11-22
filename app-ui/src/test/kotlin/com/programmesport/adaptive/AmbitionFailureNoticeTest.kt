package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class AmbitionFailureNoticeTest {
    private val privateDiagnostic = "C:\\private-fixture\\ambition-draft-v1\\staging: SYNTHETIC_PRIVATE_PAYLOAD"

    private fun exercise(loadFailure: Boolean) = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),
            LocalDatabase::class.java).build()
        val repository = Repository(database)
        val before = repository.backup()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val errors = CopyOnWriteArrayList<String>()
        val receipts = CopyOnWriteArrayList<ActionReceipt>()
        val persistence = object : AmbitionDraftPersistence {
            override fun load(): AmbitionDraft? {
                if (loadFailure) throw IOException(privateDiagnostic)
                return null
            }
            override fun save(draft: AmbitionDraft) { throw IOException(privateDiagnostic) }
            override fun clear() { error("No reviewed adoption permits clearing a draft") }
        }
        try {
            val controller = AmbitionAtelierController(scope, repository, ContentPack.load(), persistence,
                { receipts += it }, { errors += it })
            if (!loadFailure) controller.edit("Courir un marathon l'an prochain")
            withTimeout(10_000) { while (errors.isEmpty()) delay(10) }
            val expected = if (loadFailure)
                "Le brouillon ne peut pas être relu ; aucune ambition n'a été créée."
            else "Le brouillon n'a pas pu être conservé."
            assertEquals(listOf(expected), errors.toList())
            assertEquals(expected, controller.notice.value)
            assertFalse(controller.notice.value.orEmpty().contains("SYNTHETIC_PRIVATE_PAYLOAD"))
            assertNull(controller.action.value)
            assertNull(controller.adoptedGoalId.value)
            assertTrue(receipts.isEmpty())
            assertEquals(before.entries, repository.backup().entries)
        } finally {
            scope.cancel()
            scope.coroutineContext[Job]?.join()
            database.close()
        }
    }

    @Test fun failedDraftReadUsesTheContextualNoticeWithoutPublishingPrivateDiagnostics() = exercise(true)
    @Test fun failedDraftSaveUsesTheContextualNoticeWithoutWritingOrPublishingPrivateDiagnostics() = exercise(false)
}
