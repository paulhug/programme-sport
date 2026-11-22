package com.programmesport.adaptive

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.io.Closeable
import java.io.IOException
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual AppModel and Framework Room, deliberately without the native encrypted recovery owner.
 * The existing mutable import-preview seam only supplies a Closeable synthetic preview.
 * Existing reset shadows delegate unrelated map/Health file purges; no key/store fake is installed.
 * Direct VM calls do not qualify system authentication, private encryption or device recovery.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class,
    shadows=[ShadowResetHealthArchivePurge::class,ShadowResetOfflineMapPurge::class])
class AppModelJournalRecoveryTest {
    @get:Rule val compose=createComposeRule()
    private val point=AutomaticJournalBackup("00000000-0000-0000-0000-000000000001",1000,1)

    private class PreviewEntries(private val rows:List<Entry>):AbstractList<Entry>(),Closeable {
        var closed=false
            private set
        override val size get()=rows.size
        override fun get(index:Int):Entry {check(!closed);return rows[index]}
        override fun close() {closed=true}
    }

    private fun withModel(block:(AppModel)->Unit) {
        compose.setContent {Text("SYNTHETIC journal recovery boundary")}
        val model=AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val owner=ViewModelStore().apply {put("synthetic-recovery",model)}
        try {
            compose.awaitOrDump("synthetic AppModel journal loaded") {model.state.value.loaded&&!model.busy.value}
            block(model)
        } finally {compose.runOnIdle {model.discardBackupPreview();owner.clear()}}
    }

    private fun seed(model:AppModel):List<Entry> = compose.repositoryFixture {
        val measured=Observation("SYNTHETIC-retained-observation","weight",72.5,"kg",1000,"UTC",
            Source(Origin.MANUAL,"SYNTHETIC",at=1000))
        model.repo.put("observation",measured.id,Codec.json.encodeToString(measured),measured.at)
        model.repo.current()
    }

    private fun preview(model:AppModel,rows:List<Entry>):PreviewEntries {
        val entries=PreviewEntries(rows)
        compose.runOnIdle {model.prepared.value=Backup(Versions.DB,1000,entries)}
        return entries
    }

    private fun awaitFailure(model:AppModel,label:String) {
        compose.awaitOrDump(label) {!model.busy.value&&model.journalRecoveryError.value!=null}
        assertEquals(model.message.value,model.journalRecoveryError.value)
        val shown=requireNotNull(model.journalRecoveryError.value)
        assertTrue(shown.isNotBlank())
        assertTrue(shown.length<=220)
        assertFalse("A failed owner read cannot announce a restoration",shown.startsWith("Journal remplacé"))
    }

    @Test fun loadingWithoutANativeOwnerOnlyReportsTheFailureAndNeverRestores()=withModel {model->
        val before=seed(model)
        val pending=preview(model,before)
        val previousEpoch=model.dataEpoch.value
        compose.runOnIdle {model.loadJournalRecovery()}
        awaitFailure(model,"native-owner refusal delivered for inventory")
        assertNull(model.journalRecoveryPoints.value)
        assertSame(pending,model.prepared.value!!.entries)
        assertFalse(pending.closed)
        assertEquals(before,compose.repositoryFixture {model.repo.current()})
        assertEquals(previousEpoch,model.dataEpoch.value)
        assertNull(model.actionReceipt.value)
        println("APP_MODEL_RECOVERY owner_absent=true inventory_refused=true restored=false prior_preview_retained=true")
    }

    @Test fun inspectingWithoutAnOwnerClosesTheOldPreviewAndDoesNotPublishAnother()=withModel {model->
        val before=seed(model)
        val old=preview(model,before)
        compose.runOnIdle {model.inspectJournalRecovery(point.id)}
        awaitFailure(model,"native-owner refusal delivered for preview")
        assertTrue(old.closed)
        assertNull(model.prepared.value)
        assertEquals(before,compose.repositoryFixture {model.repo.current()})
        assertNull(model.actionReceipt.value)
        assertThrows(IllegalStateException::class.java) {old[0]}
        println("APP_MODEL_RECOVERY inspect_refused=true old_preview_closed=true prepared_absent=true restored=false")
    }

    @Test fun conversationErasureInvalidatesInventoryAndThePreparedImportCannotBeConfirmedLater()=withModel {model->
        seed(model)
        val turn=AssistantTurn("SYNTHETIC-turn","SYNTHETIC-conversation",1000,"SYNTHETIC question","SYNTHETIC answer","fixture")
        compose.repositoryFixture {model.repo.put("assistant_turn",turn.id,Codec.json.encodeToString(turn),turn.at)}
        val before=compose.repositoryFixture {model.repo.current()}
        val old=preview(model,before)
        compose.runOnIdle {
            // Presentation fixture only, not a claimed result from a native archive inventory.
            model.journalRecoveryPoints.value=listOf(point)
            model.journalRecoveryError.value="SYNTHETIC previous recovery notice"
            model.deleteCategory("conversations")
        }
        compose.awaitOrDump("conversation deletion and recovery invalidation completed") {!model.busy.value&&model.dataEpoch.value==1L}
        val erased=compose.repositoryFixture {model.repo.current()}
        assertTrue(erased.none {it.kind in setOf("assistant_turn","conversation_meta")})
        assertEquals(before.filterNot {it.kind in setOf("assistant_turn","conversation_meta")},erased)
        assertTrue(old.closed)
        assertNull(model.prepared.value)
        assertNull(model.journalRecoveryPoints.value)
        assertNull(model.journalRecoveryError.value)
        compose.runOnIdle {model.message.value=null;model.restore()}
        compose.awaitOrDump("stale confirmation refused after erasure") {!model.busy.value&&model.message.value!=null}
        assertEquals(erased,compose.repositoryFixture {model.repo.current()})
        assertNull(model.prepared.value)
        assertTrue(old.closed)
        assertFalse(requireNotNull(model.message.value).startsWith("Journal remplacé"))
        println("APP_MODEL_RECOVERY erased=true inventory_invalidated=true preview_closed=true stale_restore_refused=true")
    }

    @Test fun fullResetAlsoClosesThePreviewAndClearsTheRecoveryPresentation()=withModel {model->
        val before=seed(model)
        val old=preview(model,before)
        compose.runOnIdle {
            model.journalRecoveryPoints.value=listOf(point)
            model.journalRecoveryError.value="SYNTHETIC previous recovery notice"
            model.reset()
        }
        compose.awaitOrDump("full journal reset completed") {!model.busy.value&&model.dataEpoch.value==1L}
        assertTrue(compose.repositoryFixture {model.repo.current()}.isEmpty())
        assertTrue(old.closed)
        assertNull(model.prepared.value)
        assertNull(model.journalRecoveryPoints.value)
        assertNull(model.journalRecoveryError.value)
        println("APP_MODEL_RECOVERY reset=true inventory_invalidated=true preview_closed=true native_crypto_qualified=false")
    }

    @Test fun aPrivateCloseFailureStillRemovesThePreviewBeforeReportingAPublicWarning()=withModel {model->
        val before=seed(model)
        val privateDiagnostic="C:\\SYNTHETIC-private-journal\\backup-stage.tmp PRIVATE-CONTENT"
        var closeCalls=0
        var removedBeforeClose=false
        val broken=object:AbstractList<Entry>(),Closeable {
            override val size get()=before.size
            override fun get(index:Int)=before[index]
            override fun close() {
                closeCalls++
                removedBeforeClose=model.prepared.value==null
                throw IOException(privateDiagnostic)
            }
        }
        compose.runOnIdle {
            model.prepared.value=Backup(Versions.DB,1000,broken)
            model.message.value=null
            // The existing import-preview seam supplies only this disposable synthetic resource.
            model.discardBackupPreview()
        }
        assertEquals(1,closeCalls)
        assertTrue("Logical disposal must precede fallible resource close",removedBeforeClose)
        assertNull(model.prepared.value)
        val warning=requireNotNull(model.message.value)
        assertTrue(warning.isNotBlank())
        assertTrue(warning.length<=220)
        assertFalse(warning.contains("PRIVATE-CONTENT"))
        assertFalse(warning.contains("backup-stage.tmp"))
        assertFalse(warning.contains("C:\\SYNTHETIC"))
        assertEquals(before,compose.repositoryFixture {model.repo.current()})
        assertFalse(model.busy.value)
        println("APP_MODEL_RECOVERY close_failed=true preview_removed_first=true private_diagnostic_exposed=false public_warning=true")
    }

    @Test fun authenticationForAnOldPreviewCannotRestoreTheNewlyPublishedPreview()=withModel {model->
        val before=seed(model)
        val oldEntries=preview(model,before)
        val authenticatedPreview=requireNotNull(model.prepared.value)
        compose.runOnIdle {model.discardBackupPreview()}
        val currentEntries=preview(model,before)
        val currentPreview=requireNotNull(model.prepared.value)
        val previousEpoch=model.dataEpoch.value
        assertNotSame(authenticatedPreview,currentPreview)
        assertTrue(oldEntries.closed)
        compose.runOnIdle {
            model.message.value=null
            // Reproduce the delayed authentication callback with its captured preview identity.
            model.restore(authenticatedPreview)
        }
        compose.awaitOrDump("old authentication callback refused before native-owner access") {
            !model.busy.value&&model.message.value!=null
        }
        assertEquals("L'aper\u00e7u a chang\u00e9. Examine \u00e0 nouveau la sauvegarde avant de confirmer.",
            model.message.value)
        assertSame(currentPreview,model.prepared.value)
        assertSame(currentEntries,model.prepared.value!!.entries)
        assertFalse("The current preview must remain open after refusing an old confirmation",currentEntries.closed)
        assertEquals(before,currentEntries.toList())
        assertEquals(before,compose.repositoryFixture {model.repo.current()})
        assertEquals(previousEpoch,model.dataEpoch.value)
        assertNull(model.actionReceipt.value)
        println("APP_MODEL_RECOVERY old_auth_preview_refused=true current_preview_retained_open=true epoch_unchanged=true restored=false owner_access_not_required=true")
    }
    @Test fun revokedHealthAgreementHasAPublicRefusalWithoutChangingJournalOrPreview()=withModel {model->
        val archive=compose.repositoryFixture {
            model.repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=true)))
            model.repo.backup()
        }
        compose.repositoryFixture {
            model.repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=false)))
        }
        val before=compose.repositoryFixture {model.repo.backup().entries}
        val pending=preview(model,archive.entries)
        val epoch=model.dataEpoch.value
        compose.runOnIdle {model.message.value=null;model.restore()}
        compose.awaitOrDump("revoked Health archive refused with a public explanation") {
            !model.busy.value&&model.message.value!=null
        }
        assertEquals("Cette sauvegarde contient un ancien accord Santé révoqué sur cet appareil. Le journal a été conservé.",
            model.message.value)
        assertEquals(before,compose.repositoryFixture {model.repo.backup().entries})
        assertFalse(compose.repositoryFixture {Snapshot(model.repo.current(),true).settings.assistantHealthAccess})
        assertSame(pending,model.prepared.value!!.entries)
        assertFalse(pending.closed)
        assertEquals(epoch,model.dataEpoch.value)
        assertNull(model.actionReceipt.value)
    }

}
