package com.programmesport.adaptive

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.HealthDataStore
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthBackupLaunchFailureTest {
    @get:Rule val compose=createComposeRule()
    private class Documents : ActivityResultRegistry(), ActivityResultRegistryOwner {
        override val activityResultRegistry:ActivityResultRegistry get()=this
        var unavailable=true
        var launches=0
        override fun <I,O> onLaunch(requestCode:Int,contract:ActivityResultContract<I,O>,input:I,
            options:ActivityOptionsCompat?) {
            launches++
            if(unavailable) throw ActivityNotFoundException("SYNTHETIC document picker unavailable")
            dispatchResult<Uri?>(requestCode,null)
        }
    }
    private fun database():SupportSQLiteOpenHelper {
        val context=ApplicationProvider.getApplicationContext<Context>()
        return FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration.builder(context)
            .callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
                override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
                override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
                override fun onUpgrade(db:SupportSQLiteDatabase,old:Int,next:Int)=Unit
            }).build())
    }
    private fun openPanel(data:HealthDataStore,documents:Documents) {
        compose.setContent {CompositionLocalProvider(LocalActivityResultRegistryOwner provides documents) {
            MaterialTheme {Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                HealthBackupPanel(data)
            }}
        }}
        compose.onNodeWithTag("health-backup-open").performClick()
    }
    private val importLabel="Choisir une sauvegarde santé à vérifier"
    private val exportLabel="Créer une sauvegarde santé chiffrée"
    private fun password() {
        compose.onNodeWithText(exportLabel).performScrollTo().performClick()
        val inputs=compose.onAllNodes(hasSetTextAction())
        inputs[0].performTextInput("SYNTHETIC recovery phrase")
        inputs[1].performTextInput("SYNTHETIC recovery phrase")
        compose.onNodeWithText("Choisir le fichier").performClick()
    }
    private fun failure()=compose.onNodeWithTag("health-backup-status")
        .assertTextContains("Le sélecteur de fichier n'a pas pu être ouvert.",substring=true)

    @Test fun unavailableImportPickerReportsFailureAndAllowsAnExplicitRetry() {
        val helper=database()
        try {
            val documents=Documents()
            openPanel(HealthDataStore(helper.writableDatabase),documents)
            compose.onNodeWithText(importLabel).performScrollTo().performClick()
            failure()
            compose.onNodeWithText(importLabel).assertIsEnabled()
            compose.onNodeWithText(exportLabel).assertIsEnabled()
            compose.runOnIdle {documents.unavailable=false}
            compose.onNodeWithText(importLabel).performScrollTo().performClick()
            compose.onNodeWithText(importLabel).assertIsEnabled()
            assertEquals(2,documents.launches)
        } finally {helper.close()}
    }

    @Test fun unavailableExportPickerDiscardsPreparationAndAllowsANewPhraseAndRetry() {
        val helper=database()
        try {
            val documents=Documents()
            openPanel(HealthDataStore(helper.writableDatabase),documents)
            password()
            failure()
            compose.onNodeWithText(exportLabel).assertIsEnabled()
            compose.runOnIdle {documents.unavailable=false}
            // The next attempt uses the real password form again; no old phrase or document
            // target is replayed when the picker becomes available and the user cancels it.
            password()
            compose.onNodeWithText(exportLabel).assertIsEnabled()
            compose.onNodeWithText(importLabel).assertIsEnabled()
            assertEquals(2,documents.launches)
        } finally {helper.close()}
    }
}
