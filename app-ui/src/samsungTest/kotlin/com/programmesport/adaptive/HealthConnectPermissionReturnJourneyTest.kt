package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.healtharchive.*
import java.lang.reflect.Proxy
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Real archive, component and lifecycle; permission service is synthetic, no provider data read. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class,qualifiers="fr-rFR-w411dp-h1000dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthConnectPermissionReturnJourneyTest {
    @get:Rule val compose=createComposeRule()

    @Test fun returningAfterHistoryGrantAndRevocationRefreshesThePlanWithoutStartingAnImport() {
        val db=SyntheticHealthDatabase()
        try {
            val today=LocalDate.now()
            val choice=HealthConnectImportChoice(today.minusYears(2).toString(),today.plusDays(1).toString(),
                ZoneId.systemDefault().id,listOf("DistanceRecord"),automatic=true)
            db.data.setting("hc_auto_choice",choice.json().toString())
            val before=db.data.runs()
            val granted=mutableSetOf(AndroidHealthConnectArchiveTransport.permission("DistanceRecord"))
            val permissions=object:PermissionController {
                override suspend fun getGrantedPermissions()=granted.toSet()
                override suspend fun revokeAllPermissions() { granted.clear() }
            }
            val features=object:HealthConnectFeatures {
                override fun getFeatureStatus(feature:Int)=HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
            }
            val client=Proxy.newProxyInstance(HealthConnectClient::class.java.classLoader,
                arrayOf(HealthConnectClient::class.java)) { proxy,method,args -> when(method.name) {
                    "getPermissionController"->permissions
                    "getFeatures"->features
                    "equals"->proxy===args?.firstOrNull()
                    "hashCode"->System.identityHashCode(proxy)
                    "toString"->"SyntheticPermissionClient"
                    else->error("No provider read is authorized by returning to this screen: ${method.name}")
                }
            } as HealthConnectClient
            var transportCalls=0
            val transport=object:HealthConnectArchiveTransport {
                override suspend fun allowed(type:String):Boolean { transportCalls++;error("No implicit read") }
                override suspend fun reserve(type:String):String { transportCalls++;error("No implicit cursor") }
                override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch { transportCalls++;error("No implicit import") }
                override suspend fun changes(type:String,token:String):HealthConnectSourceChanges { transportCalls++;error("No implicit changes") }
            }
            lateinit var lifecycle:LifecycleRegistry
            compose.setContent {
                val owner=LocalLifecycleOwner.current
                SideEffect { lifecycle=owner.lifecycle as LifecycleRegistry }
                MaterialTheme { HealthConnectDataEntry(dataOverride=db.data,transportOverride=transport,
                    historyCatchUpOnly=true,clientOverride=client) {} }
            }
            compose.awaitOrDump("history permission missing",30000) {
                compose.onAllNodesWithTag("catchup-allow-history").fetchSemanticsNodes().isNotEmpty()
            }
            fun returnWithHistory(allowed:Boolean) {
                compose.runOnIdle {
                    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                    if(allowed)granted.add(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
                    else granted.remove(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
                    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_START)
                    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
                }
            }
            returnWithHistory(true)
            compose.awaitOrDump("newly granted history access reflected on the same screen",10000) {
                compose.onAllNodesWithTag("catchup").fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodesWithTag("catchup-allow-history").fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithTag("catchup-history").assertDoesNotExist()
            returnWithHistory(false)
            compose.awaitOrDump("revoked history access reflected on return",10000) {
                compose.onAllNodesWithTag("catchup-allow-history").fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(0,transportCalls)
            assertEquals(before,db.data.runs())
        } finally { db.helper.close() }
    }
}
