package com.programmesport.adaptive

import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.sqlite.db.*
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.healtharchive.HealthDataStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real Compose surfaces/window bits with synthetic storage. Capture and Recents remain physical checks. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class PrivacySurfaceLifecycleTest {
    @get:Rule val compose=createComposeRule()
    private fun secure(window:Window)=window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE!=0
    @Test fun healthAndAssistantContextOwnPrivacyIndependentlyThroughRestoreAndGlobalLock() {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val vm=AppModel(app);compose.repositoryFixture { vm.repo.reset() }
        val helper=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration.builder(app)
            .callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
                override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
                override fun onUpgrade(db:SupportSQLiteDatabase,a:Int,b:Int)=HealthDataStore.upgradeSchema(db,a,b)
            }).build())
        val data=HealthDataStore(helper.writableDatabase)
        var showHealth by mutableStateOf(false);var showAssistant by mutableStateOf(true)
        var window:Window?=null;var request by mutableLongStateOf(0);var incoming by mutableStateOf<AssistantContextSelection?>(null)
        val restoration=StateRestorationTester(compose)
        try {
            restoration.setContent { MaterialTheme {
                val activity=LocalContext.current.healthActivity()!!
                SideEffect { window=activity.window }
                Column {
                    if(showHealth) Box(androidx.compose.ui.Modifier.weight(1f)) { Health2027({},{},{_,_->},dataOverride=data) }
                    if(showAssistant) Box(androidx.compose.ui.Modifier.weight(1f)) { AssistantScreen(vm,Snapshot(emptyList(),true),{},
                        initialContext=incoming,contextRequestId=request) }
                }
            } }
            compose.runOnIdle { HealthWindowPrivacy.lock(window!!,false);assertFalse(secure(window!!));showHealth=true }
            compose.runOnIdle { assertTrue(secure(window!!))
                incoming=AssistantContextSelection("health_metric",healthMetric=AssistantHealthMetricContext("heart_rate",
                    """["health_connect","synthetic.producer",null,null,null]""","bpm",0,3600000));request++ }
            compose.waitForIdle()
            compose.runOnIdle { showHealth=false }
            compose.runOnIdle { assertTrue(secure(window!!)) }
            restoration.emulateSavedInstanceStateRestore()
            compose.runOnIdle { assertTrue(secure(window!!)) }
            var nested:(()->Unit)?=null
            compose.runOnIdle { nested=HealthWindowPrivacy.acquire(window);HealthWindowPrivacy.lock(window!!,true) }
            compose.onNodeWithText("Retirer",useUnmergedTree=true).performClick()
            compose.runOnIdle { assertTrue(secure(window!!));HealthWindowPrivacy.lock(window!!,false);assertTrue(secure(window!!))
                nested!!();nested!!();assertFalse(secure(window!!));showHealth=true;showAssistant=false }
            compose.runOnIdle { assertTrue(secure(window!!));showHealth=false }
            compose.runOnIdle { assertFalse(secure(window!!)) }
        } finally { helper.close() }
    }
}
