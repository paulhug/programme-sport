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
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import org.robolectric.shadows.ShadowBiometricPrompt
import org.robolectric.shadows.ShadowContentResolver

/** Real encrypted archive, document result and panel; Android authentication is a host shadow. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="fr-rFR-w360dp-h640dp", application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthBackupAuthenticationJourneyTest {
    // Real file/decryption work resumes from IO. The v1 rule can run recomposition on
    // that worker; v2 queues it on the Android owner, as the other async journeys do.
    @get:Rule val compose=createComposeRule()

    private class Archive(private val file:File):ContentProvider() {
        val authority="synthetic.health-backup."+java.util.UUID.randomUUID()
        val uri:Uri=Uri.parse("content://$authority/archive.pshealth")
        fun install() {
            attachInfo(ApplicationProvider.getApplicationContext(),android.content.pm.ProviderInfo().apply { authority=this@Archive.authority })
            ShadowContentResolver.registerProviderInternal(authority,this)
        }
        override fun onCreate()=true
        override fun getType(uri:Uri)="application/octet-stream"
        override fun query(uri:Uri,projection:Array<out String>?,selection:String?,args:Array<out String>?,order:String?):Cursor?=null
        override fun insert(uri:Uri,values:ContentValues?):Uri?=null
        override fun delete(uri:Uri,selection:String?,args:Array<out String>?)=0
        override fun update(uri:Uri,values:ContentValues?,selection:String?,args:Array<out String>?)=0
        override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor {
            check(uri==this.uri && mode=="r")
            return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)
        }
    }

    @Test fun cancellingSystemConfirmationReleasesPreparationThenAFreshReviewRestoresTheExactArchive() {
        val source=SyntheticHealthDatabase();val target=SyntheticHealthDatabase()
        val record=EpisodeFixtures.record(501)
        val archive=File.createTempFile("synthetic-health-auth-",".pshealth")
        val spool=File.createTempFile("synthetic-health-auth-spool-",".enc")
        val phrase="SYNTHETIC health recovery phrase"
        val targetData=target.data
        var parentBusy=false
        lateinit var activity:ComponentActivity
        try {
            source.data.confirm(EpisodeFixtures.put(source.data,listOf(record)).id,true)
            val secret=phrase.toCharArray()
            try { archive.outputStream().use { HealthPortableStore.export(source.data,it,spool,secret) } }
            finally { secret.fill('\u0000') }
            val provider=Archive(archive).also { it.install() }
            compose.setContent { MaterialTheme {
                val host=LocalContext.current.healthActivity() as ComponentActivity
                SideEffect { activity=host }
                Page("SYNTHETIC santé","Restauration") { HealthBackupPanel(targetData,onBusyChange={parentBusy=it}) }
            } }
            compose.runOnIdle { shadowOf(activity.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true) }
            compose.onNodeWithTag("health-backup-open").performScrollTo().performClick()
            fun prepare() {
                compose.onNodeWithText("Choisir une sauvegarde santé à vérifier").performScrollTo().performClick()
                val request=requireNotNull(shadowOf(activity).nextStartedActivityForResult)
                assertEquals(Intent.ACTION_OPEN_DOCUMENT,request.intent.action)
                compose.runOnIdle { assertTrue(activity.activityResultRegistry.dispatchResult(request.requestCode,Activity.RESULT_OK,Intent().setData(provider.uri))) }
                compose.waitUntil(20_000) { compose.onAllNodesWithText("Déchiffrer et vérifier").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText("Mot de passe").performTextInput(phrase)
                compose.onNodeWithText("Déchiffrer et vérifier").assertIsDisplayed().performClick()
                compose.waitUntil(30_000) { compose.onAllNodesWithTag("health-backup-restore-confirm").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithTag("health-backup-restore-confirm").performScrollTo().assertIsEnabled().performClick()
                compose.waitUntil(10_000) { ShadowBiometricPrompt.getCurrentPrompt()!=null }
            }
            prepare()
            compose.runOnIdle { assertTrue("System confirmation is part of the owning health operation",parentBusy) }
            compose.onNodeWithText("Annuler la restauration").performScrollTo().assertIsNotEnabled()
            compose.onNodeWithTag("health-backup-restore-confirm").assertIsNotEnabled()
            assertTrue(target.data.runs().isEmpty())
            compose.runOnIdle { ShadowBiometricPrompt.authenticateCurrentSessionWithError(
                BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED,"SYNTHETIC cancelled system confirmation") }
            compose.waitForIdle()
            compose.waitUntil(10_000) { !parentBusy }
            compose.onNodeWithText("Choisir une sauvegarde santé à vérifier").performScrollTo().assertIsEnabled()
            compose.onAllNodesWithTag("health-backup-restore-confirm").assertCountEquals(0)
            assertTrue(target.data.runs().isEmpty())
            prepare()
            compose.runOnIdle { ShadowBiometricPrompt.authenticateCurrentSessionSuccessfully() }
            compose.waitForIdle()
            compose.waitUntil(30_000) { !parentBusy && compose.onAllNodesWithText("Restauration terminée",substring=true).fetchSemanticsNodes().isNotEmpty() }
            target.reopen()
            assertEquals(record,target.data.history(record.key).single().raw)
            compose.onNodeWithText("Dernière restauration validée",substring=true).performScrollTo().assertIsDisplayed()
            val syntheticExport=System.getenv("PS_HEALTH_SYNTHETIC_EXPORT")
            if(syntheticExport=="/tmp/ProgrammeSport-SYNTHETIC-HEALTH-v1.pshealth") {
                archive.copyTo(File(syntheticExport),overwrite=false)
            }
        } finally { archive.delete();spool.delete();source.helper.close();target.helper.close() }
    }
}
