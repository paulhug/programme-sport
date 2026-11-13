package com.programmesport.adaptive

import android.app.Application
import android.net.Uri
import androidx.compose.material3.Text
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

class EditorialExportRelayApplication : TestSportApplication() {
    lateinit var restoreFixtureDatabase: LocalDatabase
    override fun createDatabase(): LocalDatabase = super.createDatabase().also { restoreFixtureDatabase = it }
}

/** Actual AppModel export/restore/erasure pipeline on synthetic metadata, not Keystore/SQLCipher or OS backup. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=EditorialExportRelayApplication::class,
    shadows=[ShadowResetHealthArchivePurge::class,ShadowResetOfflineMapPurge::class])
class EditorialExportRelayTest {
    @get:Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose=createComposeRule()
    /** Fixed technical labels only: no journal, preference values or exception messages. */
    private fun <T> phase(name:String, block:()->T):T {
        println("EDITORIAL_EXPORT_PHASE $name BEGIN")
        try {
            val result=block()
            println("EDITORIAL_EXPORT_PHASE $name END")
            return result
        } catch (failure:Throwable) {
            println("EDITORIAL_EXPORT_PHASE $name FAILED")
            throw failure
        }
    }
    private fun idle(model:AppModel) {compose.awaitOrDump("synthetic editorial export",20000) {!model.busy.value}}
    @Test fun realEncryptedExportIncludesInterimBeforeSnapshotAndRestoreAndErasureKeepTheirContracts() {
        compose.setContent {Text("SYNTHETIC export fixture")}
        val context=ApplicationProvider.getApplicationContext<Application>();val model=AppModel(context)
        restoreOwner.attach((context as EditorialExportRelayApplication).restoreFixtureDatabase)
        val owner=ViewModelStore();owner.put("synthetic-model",model)
        val prefs=EditorialInterimMigration.preferences(context)
        val shown=EditorialShown("synthetic-export","2026-10-08",EditorialSlot.DAILY,"2026-W41")
        val expected=EditorialUserState(listOf(shown),listOf(EditorialFavorite(shown.entryId,"2026-10-08")))
        val output=ByteArrayOutputStream();val uri=Uri.parse("content://SYNTHETIC-editorial/portable.psbackup")
        shadowOf(context.contentResolver).registerOutputStream(uri,output)
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri){java.io.ByteArrayInputStream(output.toByteArray())}
        try {
            prefs.edit().clear().putString("history",Codec.json.encodeToString(expected.history))
                .putString("favorites",Codec.json.encodeToString(expected.favorites)).commit()
            compose.runOnIdle {model.prepareBackupExport("SYNTHETIC export passphrase".toCharArray());model.exportBackup(uri)}
            idle(model)
            assertTrue(model.message.value,EncryptedBackup.isEncrypted(output.toByteArray()))
            val plain=EncryptedBackup.decrypt(output.toByteArray(),"SYNTHETIC export passphrase".toCharArray())
            val backup=Journal.inspect(plain.toString(Charsets.UTF_8));plain.fill(0)
            assertEquals(2,backup.entries.size)
            assertEquals(expected,compose.repositoryFixture {model.repo.editorialState()});assertFalse(prefs.contains("history"))
            compose.runOnIdle {model.deleteCategory("editorial")};idle(model)
            assertTrue(compose.repositoryFixture {model.repo.editorialState().history.isEmpty()})
            compose.runOnIdle {model.prepared.value=backup;model.restore()};idle(model)
            // A pre-erasure backup must not silently resurrect tombstoned editorial decisions.
            assertTrue(compose.repositoryFixture {model.repo.editorialState().history.isEmpty()})
            assertNotNull(model.message.value)
            assertEquals(1L,model.dataEpoch.value)
            // A separately requested full reset removes the journal. Restore into that empty
            // store must still recover the actual encrypted export, including favorites.
            val healthPurges=ShadowResetHealthArchivePurge.calls;val mapPurges=ShadowResetOfflineMapPurge.calls
            compose.runOnIdle {model.reset()};idle(model)
            assertEquals(healthPurges+1,ShadowResetHealthArchivePurge.calls);assertEquals(mapPurges+1,ShadowResetOfflineMapPurge.calls)
            assertEquals(model.message.value,2L,model.dataEpoch.value)
            compose.runOnIdle {model.prepared.value=backup;model.restore()};idle(model)
            assertEquals(expected,compose.repositoryFixture {model.repo.editorialState()})
            assertEquals(backup.entries,compose.repositoryFixture {model.repo.backup().entries})
            assertEquals(3L,model.dataEpoch.value)
            assertTrue(model.message.value, model.message.value!!.startsWith("Sauvegarde restaurée :"))
            // Authenticate the real automatic return archive: the journal before this restore was empty.
            compose.repositoryFixture {
                val automatic = model.repo.automaticJournalBackups().single()
                restoreOwner.assertPrivateArchive(context.restoreFixtureDatabase, automatic)
                val previous = model.repo.prepareAutomaticJournalBackup(automatic.id)
                try { assertTrue(previous.entries.toList().isEmpty()) }
                finally { (previous.entries as? java.io.Closeable)?.close() }
            }
        } finally {prefs.edit().clear().commit();owner.clear()}
    }
    @Test fun aCorruptInterimBlocksCsvExportBeforeWritingAndLeavesBothStoresIntact() {
        phase("CONTENT") {compose.setContent {Text("SYNTHETIC corrupt export fixture")}}
        val context=ApplicationProvider.getApplicationContext<Application>()
        val model=phase("MODEL_CREATE") {AppModel(context)}
        val owner=ViewModelStore();owner.put("synthetic-model",model)
        val prefs=EditorialInterimMigration.preferences(context)
        val output=ByteArrayOutputStream();val uri=Uri.parse("content://SYNTHETIC-editorial/blocked.csv")
        val outputOpens=AtomicInteger()
        shadowOf(context.contentResolver).registerOutputStreamSupplier(uri) {
            outputOpens.incrementAndGet()
            output
        }
        try {
            // A nonempty journal makes the no-loss assertion exercise existing durable data.
            val shown=EditorialShown("synthetic-existing","2026-10-08",EditorialSlot.DAILY,"2026-W41")
            val existing=EditorialUserState(listOf(shown),listOf(EditorialFavorite(shown.entryId,"2026-10-08")))
            phase("SEED_JOURNAL") {compose.repositoryFixture {model.repo.importEditorialInterim(existing)}}
            val before=phase("BACKUP_BEFORE") {compose.repositoryFixture {model.repo.backup().entries}}
            assertEquals(2,before.size)
            val corrupt="{corrupt SYNTHETIC"
            val decodingFailure=assertThrows(SerializationException::class.java) {
                Codec.json.decodeFromString<List<EditorialShown>>(corrupt)
            }
            val expectedError=requireNotNull(decodingFailure.message).take(220)
            assertTrue(expectedError.isNotBlank())
            phase("CORRUPT_PREFS_COMMIT") {
                assertTrue(prefs.edit().clear().putString("history",corrupt).putString("favorites","[]").commit())
            }
            val preferencesBefore=prefs.all.toMap()
            phase("EXPORT_DISPATCH") {
                compose.runOnIdle {
                    // An earlier/startup message cannot stand in for this export's decoding error.
                    model.message.value="SYNTHETIC previous message"
                    model.exportCsv(uri)
                }
            }
            phase("EXPORT_WAIT") {idle(model)}
            assertEquals("Corrupt export must not open its output stream",0,outputOpens.get())
            assertEquals(0,output.size());assertEquals(corrupt,prefs.getString("history",null))
            assertEquals(preferencesBefore,prefs.all.toMap())
            assertEquals(before,phase("BACKUP_AFTER") {compose.repositoryFixture {model.repo.backup().entries}})
            assertEquals("L'opération n'a pas pu être terminée. Relis l'état actuel avant de réessayer.", model.message.value)
            assertFalse(model.message.value!!.contains(corrupt))
            assertFalse(model.message.value!!.contains(expectedError))
        } finally {
            // ViewModel cleanup still runs if clearing the interim preferences fails.
            try {
                phase("PREFS_CLEANUP") {assertTrue(prefs.edit().clear().commit())}
            } finally {
                phase("VIEWMODEL_CLEAR") {owner.clear()}
            }
        }
        println("EDITORIAL_EXPORT_PHASE TEST_BODY END")
    }
}
