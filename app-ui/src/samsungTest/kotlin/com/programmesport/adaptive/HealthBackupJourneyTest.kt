package com.programmesport.adaptive

import android.graphics.Bitmap
import android.view.Window
import android.view.WindowManager
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.unit.Density
import com.programmesport.healtharchive.*
import java.io.File
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h640dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthBackupJourneyTest {
    @get:Rule val compose=createComposeRule()
    private fun capture(name:String) {
        val file=File("build/screenshots/samsung-run50-$name.png");file.parentFile!!.mkdirs()
        file.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    @Test fun replacementPhoneCanOpenBackupWithoutSamsungOrHcPermissionAndScreenIsProtected() {
        val db=SyntheticHealthDatabase();val data=db.data;var window:Window?=null;var shown by mutableStateOf(true)
        try {
            compose.setContent { MaterialTheme { CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density,1.3f)) {
                val activity=LocalContext.current.healthActivity();SideEffect { window=activity?.window }
                if(shown)HealthBackupScreen(dataOverride=data) { shown=false } else Text("SYNTHETIC retour")
            } } }
            compose.waitUntil(20000) { compose.onAllNodesWithTag("health-backup-open").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("health-backup-open").performScrollTo().performClick()
            compose.onNodeWithText("Créer une sauvegarde santé chiffrée").performScrollTo().assertIsDisplayed()
            compose.runOnIdle { assertTrue(window!!.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE!=0) }
            capture("backup-actions-130")
            compose.onNodeWithText("Retour").performScrollTo().performClick()
            compose.onNodeWithText("SYNTHETIC retour").assertExists()
            compose.runOnIdle { assertEquals(0,window!!.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) }
        } finally { db.helper.close() }
    }
    @Test fun restoreReviewShowsExistingVersionsPolicyAndRequiresSystemAuthentication() {
        var committed=false
        val report=HealthRestoreReport(HealthBackupInventory(createdAt="2026-10-01T10:00:00Z",pages=9,revisions=300,heads=270,deleted=10,links=2,corrections=4),280,20,250,7,3)
        compose.setContent { MaterialTheme { CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density,1.3f)) {
            var message by remember { mutableStateOf("") }
            val authentication=rememberProtectedAction { message=it }
            Page("SYNTHETIC restauration","Simulation") {
                if(message.isNotEmpty())Text(message)
                HealthBackupReview(report,false,confirm={authentication.request("Restaurer les données santé") { committed=true }},cancel={})
            }
        } } }
        compose.onNodeWithText("7 versions locales gardées",substring=true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("health-backup-restore-confirm").performScrollTo().assertIsDisplayed()
        capture("backup-restore-review-130")
        compose.onNodeWithTag("health-backup-restore-confirm").performClick()
        compose.waitForIdle();assertFalse(committed)
        compose.onNodeWithText("Configurez un verrouillage système Android",substring=true).performScrollTo().assertIsDisplayed()
    }
    @Test fun restoringUiStateNeverRestoresThePasswordOrSilentlyResumesExport() {
        val db=SyntheticHealthDatabase();val data=db.data;val restoration=StateRestorationTester(compose)
        try {
            restoration.setContent { MaterialTheme { Page("SYNTHETIC sauvegarde","Recréation") { HealthBackupPanel(data) } } }
            compose.onNodeWithTag("health-backup-open").performScrollTo().performClick()
            compose.onNodeWithText("Créer une sauvegarde santé chiffrée").performScrollTo().performClick()
            compose.onNodeWithText("Mot de passe").performTextInput("SYNTHETIC never restore me")
            restoration.emulateSavedInstanceStateRestore()
            compose.onAllNodes(isDialog()).assertCountEquals(0)
            compose.onNodeWithText("Choisis à nouveau le fichier ou sa phrase de récupération.",substring=true).performScrollTo().assertIsDisplayed()
            compose.onAllNodesWithText("SYNTHETIC never restore me",substring=true).assertCountEquals(0)
            assertTrue(data.runs().isEmpty())
        } finally { db.helper.close() }
    }
    @Test fun passwordDialogIsScrollableAndAcceptsInputOnASmallPhone() {
        compose.setContent { MaterialTheme { BackupPasswordDialog(true,false,{}, submit={}) } }
        compose.onNodeWithText("Mot de passe").performScrollTo().performTextInput("SYNTHETIC password text")
        compose.onNodeWithText("Confirmer le mot de passe").performScrollTo().performTextInput("SYNTHETIC password text")
        compose.onNodeWithText("Choisir le fichier").assertIsEnabled()
    }
}
