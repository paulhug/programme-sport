package com.programmesport.adaptive

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.outing.OutdoorKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers
import java.io.ByteArrayInputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Real SAF callback, import screen/navigation, VM and Room; existing reset shadows exclude archive JNI only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1000dp", application = OutdoorResetAdmissionApplication::class,
    shadows = [ShadowResetHealthArchivePurge::class, ShadowResetOfflineMapPurge::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ActivityFileResetOwnershipTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val xml = """<TrainingCenterDatabase><Activities><Activity Sport="Running"><Id>2026-01-02T10:00:00Z</Id><Lap><TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>2000</DistanceMeters></Lap></Activity></Activities></TrainingCenterDatabase>""".toByteArray()

    @Test fun aRealPickerReadSurvivesNavigationButCannotRepopulateTheImportFormAfterAnAdmittedReset() {
        val activity = compose.activity
        val app = activity.application as OutdoorResetAdmissionApplication
        val model = ViewModelProvider(activity)[AppModel::class.java]
        val runtime = app.outdoorRecording
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val slow = Uri.parse("content://synthetic-tcx/pre-reset")
        val next = Uri.parse("content://synthetic-tcx/post-reset")
        var oldRead: Job? = null
        var showImport by mutableStateOf(true)
        var importMounts = 0
        var importDisposals = 0
        val authentication = ProtectedActionAuthentication(activity) { fail("This test exercises the admitted VM reset boundary, not authentication") }
        shadowOf(app.contentResolver).registerInputStream(slow, object : ByteArrayInputStream(xml) {
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                entered.countDown()
                check(release.await(30, TimeUnit.SECONDS)) { "Synthetic provider was not released" }
                return super.read(buffer, offset, length)
            }
        })
        shadowOf(app.contentResolver).registerInputStream(next, ByteArrayInputStream(xml.toString(Charsets.UTF_8).replace("2000", "3000").toByteArray()))
        fun choose(uri: Uri) {
            compose.onNodeWithText("Choisir un fichier TCX").performScrollTo().assertIsEnabled().performClick()
            val request = requireNotNull(shadowOf(activity).nextStartedActivityForResult)
            assertEquals(Intent.ACTION_OPEN_DOCUMENT, request.intent.action)
            compose.runOnIdle {
                assertTrue(activity.activityResultRegistry.dispatchResult(request.requestCode, Activity.RESULT_OK, Intent().setData(uri)))
            }
        }
        fun resetFromDataScreen() {
            // DataManagementScreen routes this link to the same VM reset after the independently tested authentication step.
            compose.onNodeWithText("Réinitialiser toutes les données locales").performScrollTo().performClick()
        }
        try {
            compose.setContent { MaterialTheme {
                val state by model.state.collectAsState()
                val epoch by model.dataEpoch.collectAsState()
                // The same actual VM survives the key, as in MainActivity; forms do not.
                key(epoch) {
                    if (showImport) {
                        DisposableEffect(Unit) { importMounts++; onDispose { importDisposals++ } }
                        ActivityFileImportScreen(model) { showImport = false }
                    } else DataManagementScreen(model, state, authentication,
                        back = { showImport = true }, openBackup = {}, openCsvExport = {}, openRestore = {},
                        openReset = { model.reset() }, openHealthBackup = {})
                }
            } }
            compose.awaitOrDump("actual import screen and VM ready") { model.state.value.loaded && !model.busy.value }
            choose(slow)
            assertTrue("Real provider read must have begun before navigation", entered.await(10, TimeUnit.SECONDS))
            oldRead = requireNotNull(ReflectionHelpers.getField<Job?>(model, "activityImportJob"))
            compose.onNodeWithText("Retour").performScrollTo().performClick()
            compose.onNodeWithText("Gestion des données").assertExists()
            compose.runOnIdle {
                assertEquals(1, importMounts); assertEquals(1, importDisposals)
                assertTrue(model.activityImportReading.value); assertFalse(requireNotNull(oldRead).isCompleted)
            }
            // A refused reset must not revoke this read or erase its still-current presentation state.
            compose.repositoryFixture { runtime.start(OutdoorKind.WALK, "SYNTHETIC reset refusal", null, null, true, true) }
            val epochBefore = model.dataEpoch.value
            resetFromDataScreen()
            compose.awaitOrDump("actual active-recording reset refusal") {
                !model.busy.value && model.message.value == "Termine ou abandonne l'enregistrement de sortie avant de réinitialiser les données."
            }
            assertEquals(OutdoorRecordingPhase.RECORDING, runtime.state.value.phase)
            assertEquals(epochBefore, model.dataEpoch.value)
            assertSame(oldRead, ReflectionHelpers.getField<Job?>(model, "activityImportJob"))
            assertTrue(model.activityImportReading.value); assertFalse(requireNotNull(oldRead).isCancelled)
            compose.repositoryFixture { runtime.finish() }
            resetFromDataScreen()
            compose.awaitOrDump("actual reset commits and changes the form epoch") { !model.busy.value && model.dataEpoch.value == epochBefore + 1 }
            assertSame(model, ViewModelProvider(activity)[AppModel::class.java])
            assertFalse("The controlled provider has not returned yet", requireNotNull(oldRead).isCompleted)
            release.countDown()
            compose.awaitOrDump("the actual old read finishes after reset, including its publication continuation") { requireNotNull(oldRead).isCompleted }
            compose.waitForIdle()
            compose.runOnIdle { showImport = true }
            compose.onNodeWithText("Choisir un fichier TCX").assertExists()
            compose.onNodeWithText("Relire l’import").assertDoesNotExist()
            assertTrue(model.activityImportPreview.value.isEmpty())
            assertTrue(model.activityImportSelected.value.isEmpty())
            assertFalse(model.activityImportReading.value)
            assertNull(model.activityImportError.value)
            assertNull(model.activityImportFailure.value)
            assertTrue(compose.repositoryFixture { model.repo.current().none { it.kind in setOf("raw_activity", "activity") } })
            choose(next)
            compose.awaitOrDump("a newly chosen post-reset file still produces its own explicit review") { !model.activityImportReading.value && model.activityImportPreview.value.size == 1 }
            assertEquals(3000.0, model.activityImportPreview.value.single().activity.distanceM!!, 0.0)
            assertEquals(model.activityImportPreview.value.map { it.id }.toSet(), model.activityImportSelected.value)
            assertTrue(compose.repositoryFixture { model.repo.current().none { it.kind in setOf("raw_activity", "activity") } })
        } finally {
            release.countDown()
            try {
                compose.runOnIdle { model.cancelActivityFileRead() }
                compose.awaitOrDump("provider job cleanup completes") { oldRead?.isCompleted != false }
            } finally {
                try {
                    runBlocking { if (runtime.state.value.phase in setOf(OutdoorRecordingPhase.RECORDING, OutdoorRecordingPhase.PAUSED, OutdoorRecordingPhase.INTERRUPTED)) runtime.finish() }
                } finally { compose.runOnIdle { activity.viewModelStore.clear() } }
            }
        }
    }
}
