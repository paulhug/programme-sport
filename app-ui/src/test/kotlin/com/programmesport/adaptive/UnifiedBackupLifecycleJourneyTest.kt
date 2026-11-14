package com.programmesport.adaptive

import android.app.Activity
import android.app.KeyguardManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import java.io.File
import java.time.Duration
import java.util.UUID
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowBiometricPrompt
import org.robolectric.shadows.ShadowContentResolver
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UnifiedBackupLifecycleJourneyTest {
    @get:Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose=createAndroidComposeRule<MainActivity>()
    @Before fun before()=releaseDeviceLock()
    @After fun after()=releaseDeviceLock()
    private val phrase="SYNTHETIC unified backup phrase"

    private fun openBackupEntry():AppModel {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture {vm.repo.reset()}
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("application prête") {vm.state.value.loaded && compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("top-settings").performClick()
        compose.onNodeWithText("Sauvegarde et restauration").performScrollTo().performClick()
        return vm
    }
    private fun openJournalExport():AppModel {
        val vm=openBackupEntry()
        compose.onNodeWithTag("unified-backup-more").performScrollTo().performClick()
        compose.onNodeWithText("Journal uniquement").performScrollTo().performClick()
        return vm
    }
    private fun enterPassword() {
        compose.onNodeWithText("Mot de passe").performTextReplacement(phrase)
        compose.onNodeWithText("Confirmer le mot de passe").performTextReplacement(phrase)
    }
    @Test fun backgroundWithLockDisabledDiscardsThePasswordInsteadOfRestoringItsDialog() {
        openJournalExport();enterPassword()
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithText("Protéger la sauvegarde").assertDoesNotExist()
        compose.onNodeWithText(phrase).assertDoesNotExist()
    }

    private class Destination(private val file:File):ContentProvider() {
        private val name="synthetic.unified-backup."+UUID.randomUUID()
        val uri=Uri.parse("content://$name/export.psbackup")
        var writes=0
        fun install() {
            attachInfo(ApplicationProvider.getApplicationContext(),android.content.pm.ProviderInfo().apply {authority=this@Destination.name})
            ShadowContentResolver.registerProviderInternal(name,this)
        }
        override fun onCreate()=true
        override fun getType(uri:Uri)="application/octet-stream"
        override fun query(uri:Uri,p:Array<out String>?,s:String?,a:Array<out String>?,o:String?):Cursor?=null
        override fun insert(uri:Uri,v:ContentValues?):Uri?=null
        override fun delete(uri:Uri,s:String?,a:Array<out String>?)=0
        override fun update(uri:Uri,v:ContentValues?,s:String?,a:Array<out String>?)=0
        override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor {
            check(uri==this.uri)
            if(mode=="r")return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)
            writes++
            return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_TRUNCATE)
        }
    }
    @Test fun lockedPickerReturnNeedsFreshAuthenticationAndCredentialStopCannotLoseTheCiphertext() {
        val output=File.createTempFile("synthetic-unified-picker-",".psbackup")
        try {
            val destination=Destination(output).also {it.install()}
            openJournalExport();enterPassword()
            compose.runOnIdle {shadowOf(compose.activity.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)}
            compose.onNodeWithText("Choisir le fichier").performClick()
            // The previous implementation authenticated before launching SAF. Let that old
            // prompt finish so this oracle reaches the actual long picker/lock return.
            compose.awaitOrDump("choix fichier ou ancien prompt système") {
                shadowOf(compose.activity).nextStartedActivityForResult?.let {request ->
                    // Peeking consumes this queue; keep the real request below instead.
                    pendingRequest=request;true
                } ?: (ShadowBiometricPrompt.getCurrentPrompt()!=null)
            }
            val oldPrompt=ShadowBiometricPrompt.getCurrentPrompt()
            if(pendingRequest==null) {
                compose.runOnIdle {ShadowBiometricPrompt.authenticateCurrentSessionSuccessfully()}
                compose.awaitOrDump("sélecteur SAF réel") {
                    shadowOf(compose.activity).nextStartedActivityForResult?.let {pendingRequest=it;true} ?: false
                }
            }
            val request=requireNotNull(pendingRequest);pendingRequest=null
            assertEquals(Intent.ACTION_CREATE_DOCUMENT,request.intent.action)
            val lock=ViewModelProvider(compose.activity)[AppLockModel::class.java].controller
            compose.runOnIdle {lock.success(requireNotNull(lock.begin(LockAction.ENABLE)))}
            compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            ShadowSystemClock.advanceBy(Duration.ofMinutes(3))
            compose.runOnUiThread {assertTrue(compose.activity.activityResultRegistry.dispatchResult(request.requestCode,Activity.RESULT_OK,Intent().setData(destination.uri)))}
            compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            compose.onNodeWithText("Programme Sport verrouillé").assertExists()
            compose.runOnIdle {lock.success(requireNotNull(lock.begin(LockAction.UNLOCK)))}
            compose.awaitOrDump("preuve native fraîche après retour SAF",30_000) {
                ShadowBiometricPrompt.getCurrentPrompt()?.let {it!==oldPrompt}==true
            }
            assertEquals("No public copy can reuse the proof from before the long picker",0,destination.writes)
            val preRotationPrompt=ShadowBiometricPrompt.getCurrentPrompt()
            val oldSession=ReflectionHelpers.getStaticField<Any>(ShadowBiometricPrompt::class.java,"currentAuthenticateSession")
            val oldCallback=ReflectionHelpers.getField<BiometricPrompt.AuthenticationCallback>(oldSession,"callback")
            val oldResult=ReflectionHelpers.callInstanceMethod<BiometricPrompt.AuthenticationResult>(oldSession,"getAuthenticationResult")
            compose.activityRule.scenario.recreate()
            compose.runOnUiThread {oldCallback.onAuthenticationSucceeded(oldResult)}
            assertEquals("The old Activity callback cannot copy after rotation",0,destination.writes)
            val returnedLock=ViewModelProvider(compose.activity)[AppLockModel::class.java].controller
            compose.runOnIdle {returnedLock.success(requireNotNull(returnedLock.begin(LockAction.UNLOCK)))}
            compose.onNodeWithText("Confirmer l’export").performScrollTo().performClick()
            compose.awaitOrDump("nouvelle preuve après rotation") {
                ShadowBiometricPrompt.getCurrentPrompt()?.let {it!==preRotationPrompt}==true
            }
            compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            compose.runOnUiThread {ShadowBiometricPrompt.authenticateCurrentSessionSuccessfully()}
            assertEquals("Credential proof cannot copy while the activity is hidden",0,destination.writes)
            compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            compose.awaitOrDump("copie après preuve fraîche et retour visible",30_000) {destination.writes==1 && output.length()>0}
            assertFalse(returnedLock.state.value.locked)
        } finally {output.delete()}
    }
    @Test fun encryptedBiometricWithoutStopRequiresThePhraseAgainThenRestoresOnExplicitConfirmation() = restoreReturn(plain=false,stop=false)
    @Test fun legacyPlainBiometricWithoutStopRebuildsItsReviewAndRestoresWithoutAPhrase() = restoreReturn(plain=true,stop=false)
    @Test fun legacyPlainCredentialStopRecapturesTheSameFileWithoutKeepingRawSourceInTheHandoff() = restoreReturn(plain=true,stop=true)

    @Test fun cancellingALegacyPlainPreviewUnlinksItsRawStagingWithoutTouchingTheChosenFile() {
        val item=Observation("SYNTHETIC-cancel-plain","weight",72.5,"kg",1000,"UTC",Source(Origin.MANUAL,"SYNTHETIC",at=1000))
        val entry=Entry(UUID.randomUUID().toString(),item.id,"observation",1000,1000,"UTC",Codec.json.encodeToString(item))
        val bytes=Codec.json.encodeToString(Backup(Versions.DB,1000,listOf(entry))).toByteArray()
        val input=File.createTempFile("synthetic-plain-cancel-",".psbackup").apply {writeBytes(bytes)}
        try {
            val provider=Destination(input).also {it.install()}
            val vm=openBackupEntry()
            val staging=File(compose.activity.applicationContext.noBackupFilesDir,"unified-backup-staging")
            compose.onNodeWithTag("unified-backup-restore").performScrollTo().performClick()
            compose.awaitOrDump("sélecteur de la sauvegarde JSON") {
                shadowOf(compose.activity).nextStartedActivityForResult?.let {pendingRequest=it;true} ?: false
            }
            val request=requireNotNull(pendingRequest);pendingRequest=null
            compose.runOnIdle {assertTrue(compose.activity.activityResultRegistry.dispatchResult(request.requestCode,Activity.RESULT_OK,Intent().setData(provider.uri)))}
            compose.awaitOrDump("aperçu réel du JSON privé",30_000) {
                compose.onAllNodesWithTag("unified-backup-confirm").fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue("The real preview owns private staging before cancellation",staging.listFiles().orEmpty().any {it.isFile})
            compose.onNodeWithText("Annuler la préparation").performScrollTo().performClick()
            compose.runOnIdle {
                assertNull(vm.unifiedBackupHandoff.state.value)
                assertTrue("Cancellation must unlink the private plaintext source as well as the review",staging.listFiles().orEmpty().none {it.isFile})
            }
            assertEquals(0,provider.writes)
            assertArrayEquals(bytes,input.readBytes())
            assertFalse(vm.state.value.observations.any {it.id==item.id})
        } finally {bytes.fill(0);input.delete()}
    }
    private fun restoreReturn(plain:Boolean,stop:Boolean) {
        val item=Observation("SYNTHETIC-restore-$plain-$stop","weight",72.5,"kg",1000,"UTC",Source(Origin.MANUAL,"SYNTHETIC",at=1000))
        val entry=Entry(UUID.randomUUID().toString(),item.id,"observation",1000,1000,"UTC",Codec.json.encodeToString(item))
        val json=Codec.json.encodeToString(Backup(Versions.DB,1000,listOf(entry))).toByteArray()
        val original=if(plain)json.copyOf() else {
            val chars=phrase.toCharArray()
            try {EncryptedBackup.encrypt(json,chars)} finally {chars.fill('\u0000')}
        }
        json.fill(0)
        val input=File.createTempFile("synthetic-unified-restore-",".psbackup").apply {writeBytes(original)}
        try {
            val provider=Destination(input).also {it.install()}
            val vm=openBackupEntry()
            restoreOwner.attach(ApplicationProvider.getApplicationContext<TestSportApplication>().fixtureJournalDatabase)
            compose.runOnIdle {shadowOf(compose.activity.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)}
            compose.onNodeWithTag("unified-backup-restore").performScrollTo().performClick()
            compose.awaitOrDump("sélecteur de restauration") {
                shadowOf(compose.activity).nextStartedActivityForResult?.let {pendingRequest=it;true} ?: false
            }
            val request=requireNotNull(pendingRequest);pendingRequest=null
            assertEquals(Intent.ACTION_OPEN_DOCUMENT,request.intent.action)
            compose.runOnIdle {assertTrue(compose.activity.activityResultRegistry.dispatchResult(request.requestCode,Activity.RESULT_OK,Intent().setData(provider.uri)))}
            fun decrypt() {
                compose.awaitOrDump("phrase de la sauvegarde",30_000) {
                    compose.onAllNodesWithText("Déchiffrer et vérifier").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithText("Mot de passe").performTextReplacement(phrase)
                compose.onNodeWithText("Déchiffrer et vérifier").performClick()
            }
            if(!plain)decrypt()
            compose.awaitOrDump("aperçu initial avant toute mutation",30_000) {
                compose.onAllNodesWithTag("unified-backup-confirm").fetchSemanticsNodes().isNotEmpty()
            }
            assertFalse(vm.state.value.observations.any {it.id==item.id})
            val lock=ViewModelProvider(compose.activity)[AppLockModel::class.java].controller
            if(stop)compose.runOnIdle {lock.success(requireNotNull(lock.begin(LockAction.ENABLE)))}
            compose.onNodeWithTag("unified-backup-confirm").performScrollTo().performClick()
            compose.awaitOrDump("confirmation biométrique native") {ShadowBiometricPrompt.getCurrentPrompt()!=null}
            if(stop) {
                compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
                assertNull("Plaintext must never be the ViewModel handoff",vm.unifiedBackupHandoff.state.value?.source)
                assertNotNull(vm.unifiedBackupHandoff.state.value?.sourceDigest)
                compose.runOnUiThread {ShadowBiometricPrompt.authenticateCurrentSessionSuccessfully()}
                assertFalse(vm.state.value.observations.any {it.id==item.id})
                compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            } else compose.runOnIdle {ShadowBiometricPrompt.authenticateCurrentSessionSuccessfully()}
            assertFalse("Native authentication alone cannot restore automatically",vm.state.value.observations.any {it.id==item.id})
            if(!plain)decrypt()
            else compose.onNodeWithText("Mot de passe").assertDoesNotExist()
            compose.awaitOrDump("aperçu reconstruit après la preuve native",30_000) {
                compose.onAllNodesWithTag("unified-backup-confirm").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("unified-backup-confirm").performScrollTo().performClick()
            compose.awaitOrDump("confirmation explicite restaure l’observation exacte",30_000) {
                vm.state.value.observations.any {it==item}
            }
            assertEquals(item,compose.repositoryFixture {Snapshot(vm.repo.current(),true).observations.single {it.id==item.id}})
            assertEquals("Restoring never writes the chosen source",0,provider.writes)
            assertArrayEquals(original,input.readBytes())
            assertNull("One fresh proof is sufficient and cannot autostart another prompt",ShadowBiometricPrompt.getCurrentPrompt())
        } finally {original.fill(0);input.delete()}
    }
    private var pendingRequest:org.robolectric.shadows.ShadowActivity.IntentForResult?=null
}
