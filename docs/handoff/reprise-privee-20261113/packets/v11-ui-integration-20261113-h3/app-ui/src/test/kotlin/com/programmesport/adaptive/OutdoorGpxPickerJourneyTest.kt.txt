package com.programmesport.adaptive

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.outing.OutdoorKind
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Actual registry/resolver/controller/core GPX encoders; synthetic records and auth approval only. SDK CI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=RecordingTestApplication::class)
class OutdoorGpxPickerJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val app get()=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val controller=RouteController(scope,RouteService {error("SYNTHETIC no network")})
    @After fun close() {controller.cancel();scope.cancel()}
    private class Documents:ActivityResultRegistry(),ActivityResultRegistryOwner {
        override val activityResultRegistry:ActivityResultRegistry get()=this
        val requests=mutableListOf<Pair<Int,String>>()
        override fun <I,O> onLaunch(code:Int,contract:ActivityResultContract<I,O>,input:I,options:ActivityOptionsCompat?) {requests+=code to input.toString()}
        fun returned(index:Int,uri:Uri?) {dispatchResult<Uri?>(requests[index].first,uri)}
    }
    private val documents=Documents()
    private val approvals=mutableListOf<()->Unit>()
    private val opens=AtomicInteger()
    private val output=ByteArrayOutputStream()
    private val uri=Uri.parse("content://SYNTHETIC-outdoor-gpx/picked.gpx")
    private var epoch by mutableLongStateOf(0L)
    private var shown by mutableStateOf(true)
    private var notice=""
    private fun route(id:String="same-id",latitude:Double=45.0,count:Int=2):RunningRoute {
        val points=List(count) {GeoPoint(latitude,6.0+it*.00001)}
        return RunningRoute(id,"SYNTHETIC prévu",points.first(),points,15000.0,null,null,mode=RunMode.EASY,computedAt=1)
    }
    private fun installOutput() {
        shadowOf(app.contentResolver).registerOutputStreamSupplier(uri) {opens.incrementAndGet();output}
    }
    private fun show(initial:RunningRoute=route(),restore:StateRestorationTester?=null) {
        installOutput();controller.showImported(listOf(initial))
        val content:@Composable ()->Unit={CompositionLocalProvider(LocalActivityResultRegistryOwner provides documents) {
            val state by controller.state.collectAsState()
            if(shown) {
                val picker=rememberOutdoorGpxDocumentPicker<OutdoorPlannedGpxSource>({epoch},
                    {source -> controller.state.value.selected===source.route && controller.isCurrent(source.operation)},
                    {plannedOutdoorGpxFiles(it.route)},"SYNTHETIC planned confirmation",{notice=it}) {approvals+=it}
                MaterialTheme {Button({state.selected?.let {picker.start(OutdoorPlannedGpxSource(it,state.operation))}}) {Text("Exporter prévu")}}
            }
        }}
        if(restore==null)compose.setContent(content) else restore.setContent(content)
    }
    private fun request(expected:Int) {
        compose.onNodeWithText("Exporter prévu").performClick()
        compose.awaitOrDump("source-specific GPX picker") {documents.requests.size==expected}
    }
    private fun approveReturn(index:Int,expected:Int) {
        compose.runOnIdle {documents.returned(index,uri)}
        compose.awaitOrDump("specific returned GPX consent") {approvals.size==expected}
    }
    private fun finish(expected:ByteArray) {
        compose.awaitOrDump("actual scoped GPX write") {opens.get()>0 && output.size()==expected.size && notice.contains("exporté")}
        assertArrayEquals(expected,output.toByteArray())
    }
    @Test fun oldPickerCannotConsumeTheNextRoutePreparationAndFreshPickerWritesExactlyB() {
        val a=route(latitude=45.0);val b=route(id="B",latitude=46.0)
        show(a);request(1)
        compose.runOnIdle {controller.showImported(listOf(b))}
        request(2)
        compose.runOnIdle {documents.returned(0,uri)}
        compose.waitForIdle();assertEquals(0,opens.get());assertTrue(approvals.isEmpty())
        approveReturn(1,1);compose.runOnIdle {approvals.single().invoke()}
        finish(RouteMath.gpx(b).toByteArray())
        assertFalse(notice.contains("trace GPS"))
    }
    @Test fun sameIdCorrectedGeometryExpiresBothOldPickerAndOldAuthentication() {
        val a=route();val corrected=route(latitude=45.2)
        show(a);request(1);approveReturn(0,1)
        compose.runOnIdle {controller.showImported(listOf(corrected));approvals[0].invoke()}
        compose.waitForIdle();assertEquals(0,opens.get())
        request(2);approveReturn(1,2);compose.runOnIdle {approvals[1].invoke()}
        finish(RouteMath.gpx(corrected).toByteArray())
    }
    @Test fun purgeEpochBeforeAuthenticationNeverOpensTheExternalDocument() {
        show();request(1);approveReturn(0,1)
        compose.runOnIdle {epoch++;approvals[0].invoke()}
        compose.waitForIdle();assertEquals(0,opens.get());assertEquals(0,output.size())
    }
    @Test fun closureAndRotationNeverRebindAnOldResultToTheNewHost() {
        val restore=StateRestorationTester(compose)
        val a=route();show(a,restore);request(1)
        restore.emulateSavedInstanceStateRestore()
        compose.runOnIdle {documents.returned(0,uri)}
        compose.waitForIdle();assertEquals(0,opens.get())
        request(2);approveReturn(1,1)
        compose.runOnIdle {shown=false}
        compose.waitForIdle();compose.runOnIdle {approvals[0].invoke()}
        compose.waitForIdle();assertEquals(0,opens.get())
        compose.runOnIdle {shown=true};request(3);approveReturn(2,2)
        compose.runOnIdle {approvals[1].invoke()}
        finish(RouteMath.gpx(a).toByteArray())
    }
    @Test fun multipartOldPartApprovalCannotCancelOrOverwriteTheNextPartAndSourceChangeStopsIt() {
        val a=route(count=20_001)
        show(a);request(1);approveReturn(0,1)
        compose.runOnIdle {approvals[0].invoke()}
        compose.awaitOrDump("next real GPX part requested") {documents.requests.size==2}
        assertEquals(1,opens.get())
        val firstBytes=output.toByteArray()
        assertTrue(firstBytes.isNotEmpty())
        compose.runOnIdle {approvals[0].invoke();documents.returned(0,uri)}
        compose.waitForIdle();assertEquals(1,opens.get())
        approveReturn(1,2)
        compose.runOnIdle {controller.showImported(listOf(route(id="B",latitude=46.0)));approvals[1].invoke()}
        compose.waitForIdle();assertEquals(1,opens.get());assertArrayEquals(firstBytes,output.toByteArray())
        assertFalse(notice.contains("partie(s) enregistrée(s). Aucune activité"))
        assertTrue(documents.requests[0].second.contains("partie-1-sur-2"))
        assertTrue(documents.requests[1].second.contains("partie-2-sur-2"))
    }
    @Test fun duplicateConfirmationOnlyWritesTheActualChosenSourceOnce() {
        val a=route();show(a);request(1);approveReturn(0,1)
        compose.runOnIdle {approvals[0].invoke();approvals[0].invoke()}
        finish(RouteMath.gpx(a).toByteArray());assertEquals(1,opens.get())
    }
    @Test fun sourceRetiredDuringProviderWriteStopsRemainingBytesAndFlushWithoutDeletingTheDocument() {
        val a=route(count=10_000);show(a)
        val expected=RouteMath.gpx(a).toByteArray()
        val partial=ByteArrayOutputStream();val writes=AtomicInteger();val flushes=AtomicInteger()
        shadowOf(app.contentResolver).registerOutputStreamSupplier(uri) {
            opens.incrementAndGet()
            object:java.io.OutputStream() {
                override fun write(value:Int) {error("SYNTHETIC bulk provider only")}
                override fun write(bytes:ByteArray,offset:Int,count:Int) {
                    partial.write(bytes,offset,count)
                    if(writes.incrementAndGet()==1)epoch++
                }
                override fun flush() {flushes.incrementAndGet()}
            }
        }
        request(1);approveReturn(0,1);compose.runOnIdle {approvals[0].invoke()}
        compose.awaitOrDump("retirement stops the actual provider stream") {writes.get()>0 && notice.contains("source")}
        compose.waitForIdle()
        assertEquals(1,writes.get());assertEquals(0,flushes.get());assertEquals(1,opens.get())
        assertTrue(partial.size() in 1 until expected.size)
        assertArrayEquals(expected.copyOfRange(0,partial.size()),partial.toByteArray())
        assertFalse(notice.contains("GPX exporté"))
    }

    @Test fun measuredExportUsesOnlyTheFinishedRecordingAndNewOutingExpiresOldConsent() {
        installOutput()
        var now=Instant.parse("2026-11-13T09:00:00Z")
        val key=javax.crypto.KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()
        val store=com.programmesport.outing.OutingStore(com.programmesport.outing.EncryptedOutingPersistence(
            java.nio.file.Files.createTempDirectory("SYNTHETIC-measured-gpx").toFile()){key})
        val runtime=OutdoorRecordingRuntime(store) {now}
        runBlocking {
            runtime.start(OutdoorKind.WALK,"SYNTHETIC GPS",15000.0,"SYNTHETIC planned route",true,true)
            runtime.accept(45.0,6.0,now,4.0,null);now=now.plusSeconds(10)
            runtime.accept(45.0001,6.0,now,4.0,null);runtime.finish()
        }
        val metadata=requireNotNull(runtime.state.value.metadata)
        val expected=runBlocking {runtime.export(metadata.id)}.toByteArray()
        compose.setContent {CompositionLocalProvider(LocalActivityResultRegistryOwner provides documents) {
            val view by runtime.state.collectAsState()
            val picker=rememberOutdoorGpxDocumentPicker<OutdoorMeasuredGpxSource>({epoch},
                {source ->runtime.matchesCommandTarget(source.target) && runtime.state.value.metadata===source.metadata && runtime.state.value.phase==OutdoorRecordingPhase.FINISHED},
                {measuredOutdoorGpxFiles(runtime,it)},"SYNTHETIC measured confirmation",{notice=it}) {approvals+=it}
            val shown=view.metadata
            val target=runtime.commandTarget(shown?.id)
            MaterialTheme {Button({if(shown!=null && target!=null)picker.start(OutdoorMeasuredGpxSource(shown,target))}) {Text("Exporter mesuré")}}
        }}
        compose.onNodeWithText("Exporter mesuré").performClick()
        compose.awaitOrDump("real measured source picker") {documents.requests.size==1}
        approveReturn(0,1);compose.runOnIdle {approvals[0].invoke()}
        finish(expected)
        assertTrue(notice.contains("Trace GPS exportée"))
        output.reset();opens.set(0)
        compose.onNodeWithText("Exporter mesuré").performClick()
        compose.awaitOrDump("second measured source picker") {documents.requests.size==2}
        approveReturn(1,2)
        runBlocking {runtime.start(OutdoorKind.WALK,"SYNTHETIC nouvelle sortie",null,null,true,true)}
        compose.runOnIdle {approvals[1].invoke()}
        compose.waitForIdle();assertEquals(0,opens.get());assertEquals(0,output.size())
        assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
        assertEquals(setOf(metadata.id,runtime.state.value.metadata!!.id),runtime.store.ids().toSet())
    }
}
