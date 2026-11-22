package com.programmesport.adaptive

import android.content.ActivityNotFoundException
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.core.app.ActivityOptionsCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.PermissionController
import com.programmesport.healtharchive.HealthDataStore
import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Real Entry + ActivityResultRegistry + Room; synthetic permission service, no SDK data read. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class,qualifiers="fr-rFR-w411dp-h1000dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthPermissionRequestJourneyTest {
    private var database:SyntheticHealthDatabase?=null
    @get:Rule(order=0) val databaseOwner=object:ExternalResource() {override fun after() {database?.helper?.close()}}
    @get:Rule(order=1) val compose=createComposeRule()
    private class Dialogs:ActivityResultRegistry(),ActivityResultRegistryOwner {
        override val activityResultRegistry:ActivityResultRegistry get()=this
        data class Launch(val code:Int,val permissions:Set<String>)
        val launches=mutableListOf<Launch>()
        var unavailable=false
        override fun <I,O> onLaunch(requestCode:Int,contract:ActivityResultContract<I,O>,input:I,options:ActivityOptionsCompat?) {
            @Suppress("UNCHECKED_CAST")
            launches+=Launch(requestCode,(input as Set<String>).toSet())
            if(unavailable)throw ActivityNotFoundException("SYNTHETIC private_token /private/path")
        }
        fun returned(index:Int,permissions:Set<String>) {dispatchResult<Set<String>>(launches[index].code,permissions)}
    }
    private class Fixture {
        val dialogs=Dialogs();val granted=mutableSetOf<String>();var reads=0
        val permissions=object:PermissionController {
            override suspend fun getGrantedPermissions()=granted.toSet()
            override suspend fun revokeAllPermissions() {granted.clear()}
        }
        val features=object:HealthConnectFeatures {override fun getFeatureStatus(feature:Int)=HealthConnectFeatures.FEATURE_STATUS_AVAILABLE}
        val client=Proxy.newProxyInstance(HealthConnectClient::class.java.classLoader,arrayOf(HealthConnectClient::class.java)) {proxy,method,args->
            when(method.name) {
                "getPermissionController"->permissions
                "getFeatures"->features
                "equals"->proxy===args?.firstOrNull()
                "hashCode"->System.identityHashCode(proxy)
                "toString"->"SyntheticPermissionClient"
                else->{reads++;error("Unexpected provider data operation")}
            }
        } as HealthConnectClient
    }
    private fun show(restoration:StateRestorationTester?=null):Pair<HealthDataStore,Fixture> {
        val db=SyntheticHealthDatabase().also {database=it};val data=db.data;val fixture=Fixture()
        val content:@androidx.compose.runtime.Composable ()->Unit={CompositionLocalProvider(LocalActivityResultRegistryOwner provides fixture.dialogs) {
            MaterialTheme {HealthConnectDataEntry(dataOverride=data,clientOverride=fixture.client) {}}
        }}
        if(restoration==null)compose.setContent(content) else restoration.setContent(content)
        compose.awaitOrDump("ready explicit Health permission request",30000) {
            compose.onAllNodesWithText("Importer mes données Santé",substring=false).fetchSemanticsNodes().any {it.config.contains(androidx.compose.ui.semantics.SemanticsActions.OnClick)} &&
                compose.onAllNodesWithText("Aucun import Health Connect en attente. Tu peux lire toute la période.",substring=false).fetchSemanticsNodes().isNotEmpty()
        }
        return data to fixture
    }
    private fun request(fixture:Fixture,count:Int) {
        compose.awaitOrDump("current import gesture ready",10000) {
            compose.onAllNodesWithText("Importer mes données Santé",substring=false).fetchSemanticsNodes().any { !it.config.contains(SemanticsProperties.Disabled) }
        }
        compose.onNodeWithText("Importer mes données Santé",substring=false).performScrollTo().performClick()
        compose.awaitOrDump("registered exact permission ticket",10000) {
            fixture.dialogs.launches.size==count && compose.onAllNodesWithText("7 jours",substring=false).fetchSemanticsNodes().any { !it.config.contains(SemanticsProperties.Disabled) }
        }
    }

    @Test fun editedPeriodRejectsOldResultAndDuplicateCannotConsumeTheNextDialog() {
        val (data,fixture)=show();request(fixture,1)
        compose.onNodeWithText("7 jours",substring=false).performScrollTo().performClick()
        compose.runOnIdle {fixture.granted+=fixture.dialogs.launches[0].permissions;fixture.dialogs.returned(0,fixture.granted)}
        compose.awaitOrDump("old period permission refused",10000) {compose.onAllNodesWithTag("health-permission-result").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("health-permission-result").assertTextContains("La sélection ou les données ont changé",substring=true)
        assertTrue(data.runs().isEmpty());assertEquals(0,fixture.reads)
        compose.runOnIdle {fixture.granted.clear()}
        request(fixture,2)
        assertNotEquals(fixture.dialogs.launches[0].code,fixture.dialogs.launches[1].code)
        compose.runOnIdle {fixture.dialogs.returned(0,emptySet())}
        assertTrue(data.runs().isEmpty());assertEquals(0,fixture.reads)
        compose.runOnIdle {fixture.dialogs.returned(1,emptySet())}
        compose.awaitOrDump("current denial remains visible",10000) {compose.onAllNodesWithTag("health-permission-result").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("health-permission-result").assertTextContains("Autorisation absente ou refusée",substring=true)
        assertTrue(data.runs().isEmpty());assertEquals(0,fixture.reads)
    }

    @Test fun aRealPurgeWhileSystemDialogIsOpenCannotStartAnImport() {
        val (data,fixture)=show();request(fixture,1)
        compose.runOnIdle {data.clear(true);fixture.granted+=fixture.dialogs.launches[0].permissions;fixture.dialogs.returned(0,fixture.granted)}
        compose.awaitOrDump("source epoch invalidated permission return",10000) {compose.onAllNodesWithTag("health-permission-result").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("health-permission-result").assertTextContains("La sélection ou les données ont changé",substring=true)
        assertTrue(data.runs().isEmpty());assertEquals(0,fixture.reads)
    }

    @Test fun recreatedCompositionDoesNotResumeAFormerPermissionIntent() {
        val restoration=StateRestorationTester(compose)
        val (data,fixture)=show(restoration);request(fixture,1)
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle {fixture.granted+=fixture.dialogs.launches[0].permissions;fixture.dialogs.returned(0,fixture.granted)}
        compose.waitForIdle()
        assertTrue(data.runs().isEmpty());assertEquals(0,fixture.reads);assertEquals(1,fixture.dialogs.launches.size)
    }

    @Test fun aPermissionDenialNeverCreatesAPartialOrCompletedRead() {
        val (data,fixture)=show();request(fixture,1)
        compose.runOnIdle {fixture.dialogs.returned(0,emptySet())}
        compose.awaitOrDump("explicit refusal visible after refresh",10000) {compose.onAllNodesWithTag("health-permission-result").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("health-permission-result").assertTextContains("Autorisation absente ou refusée",substring=true)
        assertTrue(data.runs().isEmpty());assertEquals(0,fixture.reads)
    }
    @Test fun unavailableSystemDialogHasAClosedDiagnosticAndAllowsAFreshExplicitRetry() {
        val (data,fixture)=show()
        fixture.dialogs.unavailable=true;request(fixture,1)
        compose.awaitOrDump("unavailable permission dialog is visible",10000) {compose.onAllNodesWithTag("health-permission-result").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("health-permission-result").assertTextEquals("Autorisations indisponibles. Vérifie Health Connect dans les réglages Android.")
        assertTrue(data.runs().isEmpty());assertEquals(0,fixture.reads)
        fixture.dialogs.unavailable=false;request(fixture,2)
        compose.runOnIdle {fixture.dialogs.returned(1,emptySet())}
        compose.awaitOrDump("fresh explicit permission retry refused cleanly",10000) {compose.onAllNodesWithTag("health-permission-result").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("health-permission-result").assertTextContains("Autorisation absente ou refusée",substring=true)
        assertTrue(data.runs().isEmpty());assertEquals(0,fixture.reads)
    }

}
