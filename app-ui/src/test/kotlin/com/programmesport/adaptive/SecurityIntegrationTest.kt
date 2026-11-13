package com.programmesport.adaptive

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import com.programmesport.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.util.zip.CRC32
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SecurityIntegrationTest {
    @get:Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose = createAndroidComposeRule<MainActivity>()

    private fun png(): ByteArray {
        val bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        return ByteArrayOutputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            bitmap.recycle()
            it.toByteArray()
        }
    }

    @Test
    fun deletedRootPayloadCannotReachTheHealthConnectParserAfterRestore() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(compose.activity, LocalDatabase::class.java).build().also(restoreOwner::attach)
        val repo = Repository(db)
        try {
            val unused = "[".repeat(2000) + "0" + "]".repeat(2000)
            val deleted = Entry("removed", "orphan", "activity", 1, 1, "UTC", unused, null, true)
            val backup =
                Journal.inspect(Codec.json.encodeToString(Backup(Versions.DB, 1, listOf(deleted))))
            val restoreReceipt=repo.restore(backup)
            assertAuthenticatedRestore(repo,restoreReceipt,backup.entries,emptyList())
            val snapshot = repo.healthSnapshot()
            assertEquals("null", snapshot.heads.single().payload)
            assertTrue(HealthImport.review(emptyList(), snapshot).items.isEmpty())
            assertEquals(unused, repo.backup().entries.single().payload)
        } finally {
            db.close()
        }
    }

    @Test
    fun validTilesStillDecodeFromNetworkBytesAndCache() {
        val bytes = png()
        val decoded = requireNotNull(SafeTileImages.decode(bytes))
        assertEquals(256, decoded.width)
        decoded.recycle()
        val file = File(compose.activity.cacheDir, "security-tile.png")
        try {
            file.writeBytes(bytes)
            val cached = requireNotNull(SafeTileImages.cached(file))
            assertEquals(256, cached.height)
            cached.recycle()
        } finally {
            file.delete()
        }
    }

    @Test
    fun oversizedImageDimensionsAreRejectedBeforePixelAllocation() {
        val bytes = png()
        // Keep the PNG header checksum valid while advertising an enormous decoded image.
        ByteBuffer.wrap(bytes, 16, 8).putInt(100_000).putInt(100_000)
        val crc = CRC32().apply { update(bytes, 12, 17) }.value.toInt()
        ByteBuffer.wrap(bytes, 29, 4).putInt(crc)
        assertTrue(bytes.size < 100_000)
        assertNull(SafeTileImages.decode(bytes))
        val file = File(compose.activity.cacheDir, "security-huge-tile.png")
        try {
            file.writeBytes(bytes)
            assertNull(SafeTileImages.cached(file))
        } finally {
            file.delete()
        }
    }

    @Test
    fun malformedOrOversizedEncodedTilesAreRejected() {
        assertNull(SafeTileImages.decode(byteArrayOf()))
        assertNull(SafeTileImages.decode("not an image".toByteArray()))
        assertNull(SafeTileImages.decode(ByteArray(SafeTileImages.MAX_BYTES + 1)))
        val file = File(compose.activity.cacheDir, "security-oversized-tile.png")
        try {
            file.writeBytes(ByteArray(SafeTileImages.MAX_BYTES + 1))
            assertNull(SafeTileImages.cached(file))
        } finally {
            file.delete()
        }
    }

    @Test
    fun aRejectedFileClearsThePreviousRestorePreviewAndNeverChangesTheJournal() {
        val model = ViewModelProvider(compose.activity)[AppModel::class.java]
        val repo = model.repo
        compose.repositoryFixture { repo.reset() }
        try {
            val activity =
                Activity(
                    "security-fact",
                    "walk",
                    System.currentTimeMillis(),
                    "UTC",
                    duration = 60,
                    sources =
                        listOf(
                            Source(Origin.MANUAL, "Test sécurité", at = System.currentTimeMillis())
                        ),
                )
            compose.repositoryFixture { repo.put("activity", activity.id, Codec.json.encodeToString(activity)) }
            val context = compose.activity.applicationContext
            compose.repositoryFixture { TodayEditorial.load(context, repo, java.time.LocalDate.now()) }
            val before = compose.repositoryFixture { repo.backup() }
            val resolver = shadowOf(compose.activity.application.contentResolver)
            fun inspect(name: String, bytes: ByteArray) {
                val uri = Uri.parse("content://security-test/$name")
                resolver.registerInputStream(uri, ByteArrayInputStream(bytes))
                compose.runOnIdle { model.inspect(uri) }
                compose.waitUntil(15000) {
                    compose.onAllNodesWithText("VOS 7 DERNIERS JOURS").fetchSemanticsNodes()
                    !model.busy.value
                }
            }
            inspect("valid", Codec.json.encodeToString(before).toByteArray())
            assertNotNull(model.message.value, model.prepared.value)
            inspect("invalid", byteArrayOf(0xc3.toByte(), 0x28))
            assertNull(model.prepared.value)
            assertNotNull(model.message.value)
            compose.runOnIdle { model.restore() }
            compose.waitUntil(15000) {
                compose.onAllNodesWithText("VOS 7 DERNIERS JOURS").fetchSemanticsNodes()
                !model.busy.value
            }
            val after = compose.repositoryFixture { repo.backup() }
            assertEquals(before.entries, after.entries)
            assertEquals(before.schema, after.schema)
        } finally {
            compose.repositoryFixture { repo.reset() }
        }
    }
}
