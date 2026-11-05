package com.programmesport.adaptive

import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual application factory, Repository queue and Room; only provider grants/data are scripted. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = ConfirmationHealthApplication::class)
class HealthConfirmationTransactionRevocationTest {
    @get:Rule val owner = RestoreBackupOwnerRule()

    @Test fun revocationWhileWaitingForTheRealJournalTransactionCannotCommitTheConfirmedPreview() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<ConfirmationHealthApplication>()
        val gateway = app.confirmationGateway
        val repo = app.repo
        val db = app.fixtureJournalDatabase
        val queue = Repository::class.java.getDeclaredField("mutex").apply { isAccessible = true }.get(repo) as Mutex
        var confirmation: Deferred<Unit>? = null
        var held = false
        try {
            owner.attach(db)
            // The archive-owner fixture supplies its journal wrapping key, not Android's
            // separate Health staging alias. Keep the factory's actual encrypted store and
            // replace only its hardware key supplier with the established software AES fixture.
            val delegate = SportApplication::class.java.getDeclaredField("healthStore\$delegate")
                .apply { isAccessible = true }.get(app) as Lazy<*>
            val store = delegate.value as EncryptedHealthSyncStore
            val key = javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
            EncryptedHealthSyncStore::class.java.getDeclaredField("cipher").apply { isAccessible = true }
                .set(store, HealthSyncCipher { key })
            assertTrue("The synthetic source record must satisfy the actual importer contract", HealthImport.validate(gateway.record))
            val importer = app.healthImporter()
            importer.read(gateway.categories, gateway.window)
            assertFalse("Initial provider preview failed: ${importer.state.value.message}", importer.state.value.error)
            val preview = requireNotNull(importer.state.value.review)
            assertEquals(listOf(gateway.record), preview.records)
            val before = repo.backup()
            queue.lock(); held = true
            val checked = CompletableDeferred<Unit>()
            gateway.checked = checked
            confirmation = async(Dispatchers.Default) { importer.confirm(HealthImport.defaults(preview)) }
            withTimeout(5_000) { checked.await() }
            assertTrue(queue.isLocked)
            assertTrue(confirmation.isActive)
            gateway.granted = emptySet()
            queue.unlock(); held = false
            withTimeout(5_000) { confirmation.await() }
            assertTrue("Revocation during the real repository wait must refuse confirmation", importer.state.value.error)
            assertNull(importer.state.value.review)
            assertTrue(requireNotNull(importer.state.value.access).granted.isEmpty())
            assertEquals("Refusal must not append canonical history", before.entries, repo.backup().entries)
            assertTrue(repo.current().none { it.entity == gateway.record.entity })

            gateway.checked = null
            gateway.granted = gateway.categories
            importer.read(gateway.categories, gateway.window)
            val authorized = requireNotNull(importer.state.value.review)
            importer.confirm(HealthImport.defaults(authorized))
            assertFalse(importer.state.value.error)
            assertEquals(gateway.record.payload, repo.current().single { it.entity == gateway.record.entity }.payload)

            // Local archive imports do not require a live provider permission.
            gateway.granted = emptySet()
            val local = HealthImport.observation(HealthCategory.WEIGHT, "archive/local-weight", "weight", 81.0,
                "kg", gateway.at + 86_400_000, "UTC", "SYNTHETIC local archive", gateway.at + 86_400_000)
            val localReview = HealthImport.review(listOf(local), repo.healthSnapshot())
            assertEquals(1, repo.importHealth(localReview, HealthImport.defaults(localReview)))
            assertEquals(local.payload, repo.current().single { it.entity == local.entity }.payload)
        } finally {
            if (held) queue.unlock()
            try { confirmation?.cancelAndJoin() } finally { gateway.checked = null; db.close() }
        }
    }
}

class ConfirmationHealthApplication : TestSportApplication() {
    val confirmationGateway = ConfirmationHealthGateway()
    override fun createHealthGateway(): HealthGateway = confirmationGateway
}

class ConfirmationHealthGateway : HealthGateway {
    val categories = setOf(HealthCategory.WEIGHT)
    val at = 1_799_000_000_000L
    val window = HealthWindow(at - 1, at + 10_000, "UTC")
    val record = HealthImport.observation(HealthCategory.WEIGHT, "provider/confirmed-weight", "weight", 80.0,
        "kg", at, "UTC", "SYNTHETIC provider", at)
    @Volatile var granted = categories
    @Volatile var checked: CompletableDeferred<Unit>? = null
    override suspend fun access(): HealthAccess {
        val observed = HealthAccess(HealthAvailability.AVAILABLE, granted)
        checked?.complete(Unit)
        return observed
    }
    override suspend fun read(categories: Set<HealthCategory>, window: HealthWindow) = HealthReadResult(listOf(record))
    override suspend fun changesToken(category: HealthCategory) = "initial"
    override suspend fun changes(category: HealthCategory, token: String, window: HealthWindow, knownSources: Set<String>) =
        HealthChangesPage(emptyList(), "next", false)
    override suspend fun disconnect() { granted = emptySet() }
}
