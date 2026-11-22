package com.programmesport.adaptive

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import com.programmesport.Codec
import com.programmesport.EncryptedOutingPersistence
import java.io.File
import java.nio.file.Files
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import javax.crypto.KeyGenerator
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Software AES fixture and filesystem tests; not a hardware Keystore or real process-kill qualification. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class AmbitionDraftStoreTest {
    private val home = Files.createTempDirectory("ambition-draft-fixture").toFile()
    private val context = object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
        override fun getNoBackupFilesDir() = home
    }
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val root get() = File(home, "ambition-draft-v1")
    private val snapshot get() = File(root, "draft-v1.outdoor")
    private fun store() = EncryptedAmbitionDraftStore(context) { key }
    private val draft = AmbitionDraft("SYNTHETIC : traverser la forêt", "UNDERSTANDING", true)
    @After fun cleanup() { home.deleteRecursively() }

    @Test fun recreationRestoresOnlyTheThreeEditingFieldsAndDiskNeverContainsThePhrase() {
        assertNull(store().load())
        store().save(draft)
        assertEquals(draft, store().load())
        assertFalse(snapshot.readBytes().toString(Charsets.UTF_8).contains(draft.phrase))
        val plain = EncryptedOutingPersistence(root) { key }.boundedLines("draft-v1", 32 * 1024, 1).single()
        assertEquals(setOf("phrase", "step", "understandingConfirmed"), Codec.json.parseToJsonElement(plain).jsonObject.keys)
    }

    @Test fun phraseAndEnumNameAreBoundedWithoutTruncation() {
        val longest = draft.copy(phrase = "é".repeat(4_000))
        store().save(longest)
        assertEquals(longest, store().load())
        assertThrows(IllegalArgumentException::class.java) { draft.copy(phrase = "a".repeat(4_001)) }
        assertThrows(IllegalArgumentException::class.java) { draft.copy(step = "STEP\nprivate payload") }
        assertThrows(IllegalArgumentException::class.java) { draft.copy(step = "S".repeat(65)) }
        assertEquals(longest, store().load())
    }

    @Test fun replacingIsBoundedAndClearCannotResurrectAnEarlierDraft() {
        repeat(50) { store().save(draft.copy(phrase = "SYNTHETIC-$it")) }
        assertEquals("SYNTHETIC-49", store().load()!!.phrase)
        assertEquals(listOf("draft-v1.outdoor"), root.list()!!.toList())
        store().clear()
        assertNull(store().load())
        assertTrue(root.list()!!.isEmpty())
    }

    @Test fun anInterruptedStagingWriteNeverReplacesThePublishedSnapshotAndNextSaveCleansIt() {
        store().save(draft)
        val stage = File(root, "staging")
        EncryptedOutingPersistence(stage) { key }.importAbsent("draft-v1", listOf("unpublished synthetic payload"))
        File(stage, "restore-interrupted.pending").writeBytes(byteArrayOf(1, 2))
        assertEquals(draft, store().load())
        val next = draft.copy(phrase = "SYNTHETIC next", understandingConfirmed = false)
        store().save(next)
        assertEquals(next, store().load())
        assertFalse(stage.exists())
    }

    @Test fun failedEncryptionPreservesThePreviousSnapshotAndTamperingFailsClosed() {
        store().save(draft)
        val before = snapshot.readBytes()
        val failing = EncryptedAmbitionDraftStore(context) { error("synthetic unavailable key") }
        assertThrows(Exception::class.java) { failing.save(draft.copy(phrase = "unpublished")) }
        assertArrayEquals(before, snapshot.readBytes())
        assertEquals(draft, store().load())
        val bytes = snapshot.readBytes()
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        snapshot.writeBytes(bytes)
        assertThrows(Exception::class.java) { store().load() }
        snapshot.writeBytes(before.copyOf(before.size / 2))
        assertThrows(Exception::class.java) { store().load() }
        store().clear()
        assertNull(store().load())
    }

    @Test fun independentInstancesSerializeReplacementAndReadersOnlySeeCompleteDrafts() {
        store().save(draft)
        val pool = Executors.newFixedThreadPool(4)
        try {
            val operations = (1..20).map { index -> Callable {
                val candidate = draft.copy(phrase = "SYNTHETIC-$index", understandingConfirmed = index % 2 == 0)
                store().save(candidate)
                val seen = store().load()!!
                assertTrue(seen.phrase.startsWith("SYNTHETIC-"))
                assertEquals(seen.phrase.removePrefix("SYNTHETIC-").toInt() % 2 == 0, seen.understandingConfirmed)
            } }
            pool.invokeAll(operations).forEach { it.get() }
            assertEquals(listOf("draft-v1.outdoor"), root.list()!!.toList())
        } finally { pool.shutdownNow() }
    }

    @Test fun symlinkedStorageIsRejectedWithoutTouchingItsTarget() {
        val outside = File(home, "outside").apply { writeText("SYNTHETIC unchanged") }
        root.mkdirs()
        Files.createSymbolicLink(snapshot.toPath(), outside.toPath())
        assertThrows(Exception::class.java) { store().save(draft) }
        assertEquals("SYNTHETIC unchanged", outside.readText())
        assertTrue(Files.isSymbolicLink(snapshot.toPath()))
    }
}
