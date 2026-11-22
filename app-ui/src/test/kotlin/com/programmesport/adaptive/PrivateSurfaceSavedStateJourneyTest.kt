package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.programmesport.*
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.programmesport.healtharchive.*

/** Actual surface fields, parent registry and SavedState reconstruction; no OS/device claim.
 * SDK tests are written for CI, never executed on the local app environment. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class,qualifiers="fr-rFR-w411dp-h1000dp")
class PrivateSurfaceSavedStateJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val secret="SYNTHETIC_PRIVATE_NOTE_ADDRESS_GPS_48271"
    private var android:SaveableStateRegistry?=null
    private var observedMemory:CentralNavigationMemory?=null
    private var sourceEpoch by mutableLongStateOf(1L)
    private class StoreOwner:ViewModelStoreOwner {override val viewModelStore=ViewModelStore()}
    private class ScreenLifecycle:LifecycleOwner {
        val registry=LifecycleRegistry(this)
        override val lifecycle:Lifecycle get()=registry
    }
    @Composable private fun Draft(prefix:String="private-synthetic-surface") {
        android=LocalSaveableStateRegistry.current
        val memory:CentralNavigationMemory=viewModel()
        remember(memory,sourceEpoch) {memory.ensureEpoch(sourceEpoch)}
        observedMemory=memory
        MaterialTheme {PrivateSurfaceStateHost(prefix) {
            var draft by rememberSaveable {mutableStateOf("")}
            OutlinedTextField(draft,{draft=it},Modifier.testTag("private-surface-field"))
        }}
    }
    private fun noPrivateSavedState()=compose.runOnIdle {
        val saved=requireNotNull(android).performSave().toString()
        assertFalse(saved.contains(secret));assertFalse(saved.contains("NOTE_ADDRESS_GPS"))
        assertTrue("Android receives only an opaque surface owner",Regex(
            "(health-connect-data|body-progress|private-synthetic-surface):[a-f0-9-]{36}").containsMatchIn(saved))
    }
    private fun sourceChip()=compose.onAllNodes(hasText(secret) and hasClickAction()).onFirst()
    private fun revealSource() {
        compose.onNodeWithTag("body-progress-sources").performScrollTo()
        compose.onNodeWithTag("body-progress-sources").performScrollToNode(hasText(secret))
    }

    @Test fun aRealBodySourceFilterNeverSavesItsFreeProducerLabelButRotationKeepsTheChoice() {
        val db=SyntheticHealthDatabase()
        try {
            val now=System.currentTimeMillis()
            val observations=listOf(Observation("SYNTHETIC-body-a","weight",70.0,"kg",now-1000,"UTC",Source(Origin.MANUAL,secret,at=now)),
                Observation("SYNTHETIC-body-b","weight",71.0,"kg",now-2000,"UTC",Source(Origin.MANUAL,"SYNTHETIC-other-source",at=now)))
            val restore=StateRestorationTester(compose)
            restore.setContent {
                android=LocalSaveableStateRegistry.current
                MaterialTheme {BodyProgress2027(observations,{}, {}, {}, {},dataOverride=db.data,now=now)}
            }
            compose.awaitOrDump("Real body source filter ready") {compose.onAllNodesWithTag("body-progress-sources").fetchSemanticsNodes().isNotEmpty()}
            revealSource();sourceChip().performClick();sourceChip().assertIsSelected()
            noPrivateSavedState();restore.emulateSavedInstanceStateRestore()
            compose.awaitOrDump("Source filter survives in RAM") {compose.onAllNodesWithTag("body-progress-sources").fetchSemanticsNodes().isNotEmpty()}
            revealSource();sourceChip().assertIsSelected();noPrivateSavedState()
        } finally {db.helper.close()}
    }
    @Test fun healthArchiveNavigationTextCannotEnterTheParentRegistryAndKeepsItsUnsubmittedDraft() {
        val db=SyntheticHealthDatabase();val calls=AtomicInteger()
        val transport=object:HealthConnectArchiveTransport {
            override suspend fun allowed(type:String):Boolean {calls.incrementAndGet();error("Unexpected source access")}
            override suspend fun reserve(type:String):String=error("Unexpected reserve")
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch=error("Unexpected read")
            override suspend fun changes(type:String,token:String):HealthConnectSourceChanges=error("Unexpected changes")
        }
        try {
            val restore=StateRestorationTester(compose)
            restore.setContent {
                android=LocalSaveableStateRegistry.current
                MaterialTheme {HealthConnectDataEntry(db.data,transport,browseOnly=true) {}}
            }
            // L'attente porte sur ce qu'elle annonce : le champ de date est modifiable (lecture initiale terminée), pas seulement
            // le texte d'introduction, qui paraît avant la fin de la lecture et laissait la saisie échouer sous charge.
            compose.awaitOrDump("Archive navigation editable") {
                compose.onAllNodesWithText("Samsung et Health Connect partagent les mêmes épisodes, avec toutes les sources conservées.").fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodes(hasTestTag("health-browse-date") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("health-browse-date").performScrollTo().performTextReplacement(secret)
            noPrivateSavedState();restore.emulateSavedInstanceStateRestore()
            compose.onNodeWithTag("health-browse-date").performScrollTo().assertTextContains(secret)
            noPrivateSavedState();assertEquals(0,calls.get());assertTrue(db.data.runs().isEmpty())
        } finally {db.helper.close()}
    }
    @Test fun privateSurfaceDraftSurvivesSavedStateReconstructionOnlyThroughTheLiveVm() {
        val restore=StateRestorationTester(compose)
        restore.setContent {Draft()}
        compose.onNodeWithTag("private-surface-field").performTextReplacement(secret)
        noPrivateSavedState();restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("private-surface-field").assertTextContains(secret);noPrivateSavedState()
    }
    @Test fun changingSurfaceAtTheSameCallSiteCannotSeedItsPredecessorsPrivateDraft() {
        var prefix by mutableStateOf("private-synthetic-surface")
        compose.setContent {Draft(prefix)}
        compose.onNodeWithTag("private-surface-field").performTextReplacement(secret)
        noPrivateSavedState();compose.runOnIdle {prefix="body-progress"}
        compose.onNodeWithTag("private-surface-field").assertTextEquals("");noPrivateSavedState()
    }
    @Test fun pauseWithoutStopCapturesRamWithoutPublishingTheDraftToAndroid() {
        val owner=ScreenLifecycle();val restore=StateRestorationTester(compose)
        compose.runOnUiThread {owner.registry.currentState=Lifecycle.State.RESUMED}
        restore.setContent {CompositionLocalProvider(LocalLifecycleOwner provides owner) {Draft()}}
        compose.onNodeWithTag("private-surface-field").performTextReplacement(secret)
        compose.runOnUiThread {owner.registry.currentState=Lifecycle.State.STARTED}
        noPrivateSavedState();restore.emulateSavedInstanceStateRestore()
        compose.runOnUiThread {owner.registry.currentState=Lifecycle.State.RESUMED}
        compose.onNodeWithTag("private-surface-field").assertTextContains(secret);noPrivateSavedState()
    }
    @Test fun journalEpochRetiresTheMountedDraftAndCannotRestoreItFromAndroid() {
        val restore=StateRestorationTester(compose)
        restore.setContent {Draft()}
        compose.onNodeWithTag("private-surface-field").performTextReplacement(secret)
        noPrivateSavedState();compose.runOnIdle {sourceEpoch=2;requireNotNull(observedMemory).ensureEpoch(2)}
        compose.onNodeWithTag("private-surface-field").assertTextEquals("")
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("private-surface-field").assertTextEquals("");noPrivateSavedState()
    }
    @Test fun anOpaqueRestoredOwnerCannotRecreatePrivateFieldsInANewVmStore() {
        var owner by mutableStateOf(StoreOwner(),referentialEqualityPolicy())
        val original=owner;val restore=StateRestorationTester(compose)
        restore.setContent {CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {Draft()}}
        try {
            compose.onNodeWithTag("private-surface-field").performTextReplacement(secret)
            noPrivateSavedState()
            compose.runOnIdle {owner=StoreOwner()}
            restore.emulateSavedInstanceStateRestore()
            compose.onNodeWithTag("private-surface-field").assertTextEquals("");noPrivateSavedState()
        } finally {compose.runOnIdle {original.viewModelStore.clear();owner.viewModelStore.clear()}}
    }
}
