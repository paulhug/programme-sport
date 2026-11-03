package com.programmesport.adaptive

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.outing.OutdoorKind
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Public VM refusal must precede journal/preview mutation; recording is an explicit memory fixture, not GPS. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=OutdoorResetAdmissionApplication::class,
    shadows=[ShadowResetHealthArchivePurge::class,ShadowResetOfflineMapPurge::class])
class AppModelOutdoorResetRefusalTest {
    @get:Rule val compose=createComposeRule()

    @Test fun anUnfinishedRecordingKeepsTheJournalAndPreparedPreviewAndNeverReportsErasure() {
        compose.setContent {Text("SYNTHETIC Outdoor reset refusal")}
        val app=ApplicationProvider.getApplicationContext<OutdoorResetAdmissionApplication>()
        val model=AppModel(app)
        val owner=ViewModelStore().apply {put("SYNTHETIC-outdoor-reset-refusal",model)}
        try {
            compose.awaitOrDump("SYNTHETIC refusal journal loaded") {model.state.value.loaded&&!model.busy.value}
            val observation=Observation("SYNTHETIC-reset-retained","weight",72.0,"kg",1000,"UTC",
                Source(Origin.MANUAL,"SYNTHETIC",at=1000))
            compose.repositoryFixture {model.repo.put("observation",observation.id,Codec.json.encodeToString(observation),1000)}
            val before=compose.repositoryFixture {model.repo.current()}
            val preview=Backup(Versions.DB,1000,before)
            val runtime=app.outdoorRecording
            runBlocking {runtime.start(OutdoorKind.WALK,"SYNTHETIC unclosed outing",null,null,true,true)}
            val recording=runtime.state.value;val frames=runtime.store.portableFrames(recording.metadata!!.id)
            compose.runOnIdle {model.prepared.value=preview;model.reset()}
            compose.awaitOrDump("SYNTHETIC reset refusal delivered") {!model.busy.value&&model.message.value!=null}
            assertEquals(before,compose.repositoryFixture {model.repo.current()})
            assertSame(preview,model.prepared.value)
            assertEquals(0L,model.dataEpoch.value)
            assertEquals(recording,runtime.state.value)
            assertEquals(frames,runtime.store.portableFrames(recording.metadata!!.id))
            val message=requireNotNull(model.message.value)
            assertTrue(message.isNotBlank())
            assertFalse(message.startsWith("Données locales effacées"))
            assertFalse(message.contains("RECORDING_NOT_STOPPED"))
            assertFalse(message.contains(app.noBackupFilesDir.toString()))
        } finally {
            runBlocking {if(app.outdoorRecording.state.value.phase==OutdoorRecordingPhase.RECORDING) app.outdoorRecording.finish()}
            compose.runOnIdle {owner.clear()}
        }
    }
}
