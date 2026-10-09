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
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Actual AppModel export/restore/erasure pipeline on synthetic metadata, not Keystore/SQLCipher or OS backup. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class,
    shadows=[ShadowResetHealthArchivePurge::class,ShadowResetOfflineMapPurge::class])
class EditorialExportRelayTest {
    @get:Rule val compose=createComposeRule()
    private fun idle(model:AppModel) {compose.awaitOrDump("synthetic editorial export",20000) {!model.busy.value}}
    @Test fun realEncryptedExportIncludesInterimBeforeSnapshotAndRestoreAndErasureKeepTheirContracts() {
        compose.setContent {Text("SYNTHETIC export fixture")}
        val context=ApplicationProvider.getApplicationContext<Application>();val model=AppModel(context)
        val owner=ViewModelStore();owner.put("synthetic-model",model)
        val prefs=EditorialInterimMigration.preferences(context)
        val shown=EditorialShown("synthetic-export","2026-10-08",EditorialSlot.DAILY,"2026-W41")
        val expected=EditorialUserState(listOf(shown),listOf(EditorialFavorite(shown.entryId,"2026-10-08")))
        val output=ByteArrayOutputStream();val uri=Uri.parse("content://SYNTHETIC-editorial/portable.psbackup")
        shadowOf(context.contentResolver).registerOutputStream(uri,output)
        try {
            prefs.edit().clear().putString("history",Codec.json.encodeToString(expected.history))
                .putString("favorites",Codec.json.encodeToString(expected.favorites)).commit()
            compose.runOnIdle {model.prepareBackupExport("SYNTHETIC export passphrase".toCharArray());model.exportBackup(uri)}
            idle(model)
            assertTrue(model.message.value,EncryptedBackup.isEncrypted(output.toByteArray()))
            val plain=EncryptedBackup.decrypt(output.toByteArray(),"SYNTHETIC export passphrase".toCharArray())
            val backup=Journal.inspect(plain.toString(Charsets.UTF_8));plain.fill(0)
            assertEquals(2,backup.entries.size)
            assertEquals(expected,runBlocking {model.repo.editorialState()});assertFalse(prefs.contains("history"))
            compose.runOnIdle {model.deleteCategory("editorial")};idle(model)
            assertTrue(runBlocking {model.repo.editorialState().history.isEmpty()})
            compose.runOnIdle {model.prepared.value=backup;model.restore()};idle(model)
            // A pre-erasure backup must not silently resurrect tombstoned editorial decisions.
            assertTrue(runBlocking {model.repo.editorialState().history.isEmpty()})
            assertNotNull(model.message.value)
            assertEquals(1L,model.dataEpoch.value)
            // A separately requested full reset removes the journal. Restore into that empty
            // store must still recover the actual encrypted export, including favorites.
            val healthPurges=ShadowResetHealthArchivePurge.calls;val mapPurges=ShadowResetOfflineMapPurge.calls
            compose.runOnIdle {model.reset()};idle(model)
            assertEquals(healthPurges+1,ShadowResetHealthArchivePurge.calls);assertEquals(mapPurges+1,ShadowResetOfflineMapPurge.calls)
            assertEquals(model.message.value,2L,model.dataEpoch.value)
            compose.runOnIdle {model.prepared.value=backup;model.restore()};idle(model)
            assertEquals(expected,runBlocking {model.repo.editorialState()})
            assertEquals(backup.entries,runBlocking {model.repo.backup().entries})
            assertEquals(3L,model.dataEpoch.value)
        } finally {prefs.edit().clear().commit();owner.clear()}
    }
    @Test fun aCorruptInterimBlocksCsvExportBeforeWritingAndLeavesBothStoresIntact() {
        compose.setContent {Text("SYNTHETIC corrupt export fixture")}
        val context=ApplicationProvider.getApplicationContext<Application>();val model=AppModel(context)
        val owner=ViewModelStore();owner.put("synthetic-model",model)
        val prefs=EditorialInterimMigration.preferences(context)
        val output=ByteArrayOutputStream();val uri=Uri.parse("content://SYNTHETIC-editorial/blocked.csv")
        shadowOf(context.contentResolver).registerOutputStream(uri,output)
        try {
            val before=runBlocking {model.repo.backup().entries}
            prefs.edit().clear().putString("history","{corrupt SYNTHETIC").putString("favorites","[]").commit()
            compose.runOnIdle {model.exportCsv(uri)};idle(model)
            assertEquals(0,output.size());assertEquals("{corrupt SYNTHETIC",prefs.getString("history",null))
            assertEquals(before,runBlocking {model.repo.backup().entries})
            assertNotNull(model.message.value)
        } finally {prefs.edit().clear().commit();owner.clear()}
    }
}
