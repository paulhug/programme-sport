package com.programmesport.adaptive

import android.app.Application
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Actual picker host/VM/Repo with synthetic registry, auth approval and document provider. SDK CI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class CsvExportPickerJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val app get()=ApplicationProvider.getApplicationContext<Application>()
    private val vm by lazy {AppModel(app).also {store.put("SYNTHETIC-csv-model",it)}}
    private val store=ViewModelStore()
    @After fun after() {store.clear()}
    private class Documents:ActivityResultRegistry(),ActivityResultRegistryOwner {
        override val activityResultRegistry:ActivityResultRegistry get()=this
        val requests=mutableListOf<Int>()
        override fun <I,O> onLaunch(requestCode:Int,contract:ActivityResultContract<I,O>,input:I,options:ActivityOptionsCompat?) {requests+=requestCode}
        fun returned(index:Int,uri:Uri?) {dispatchResult<Uri?>(requests[index],uri)}
    }
    private val documents=Documents()
    private val approvals=mutableListOf<()->Unit>()
    private val output=ByteArrayOutputStream()
    private val opens=AtomicInteger()
    private val uri=Uri.parse("content://SYNTHETIC-csv-fixture/current.csv")
    private fun seed(id:String) {
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.saveActivity(Activity(id,"run",1000,"UTC",duration=60,sources=emptyList()))
        }
    }
    private fun show(restoration:StateRestorationTester?=null) {
        vm
        EditorialInterimMigration.preferences(app).edit().clear().commit()
        seed("SYNTHETIC-source-A")
        shadowOf(app.contentResolver).registerOutputStreamSupplier(uri) {opens.incrementAndGet();output}
        shadowOf(app.contentResolver).registerInputStreamSupplier(uri) {ByteArrayInputStream(output.toByteArray())}
        val content:@androidx.compose.runtime.Composable ()->Unit={CompositionLocalProvider(LocalActivityResultRegistryOwner provides documents) {
            val start=rememberCsvExportPicker(vm) {approvals+=it}
            MaterialTheme {Button(onClick=start) {Text("SYNTHETIC CSV export")}}
        }}
        if(restoration==null)compose.setContent(content) else restoration.setContent(content)
    }
    private fun request(count:Int) {
        compose.onNodeWithText("SYNTHETIC CSV export").performClick()
        compose.awaitOrDump("explicit current CSV document request",10000) {documents.requests.size==count}
    }
    private fun returnForApproval(index:Int,count:Int) {
        compose.runOnIdle {documents.returned(index,uri)}
        compose.awaitOrDump("current CSV authentication requested",10000) {approvals.size==count}
    }
    private fun complete() {
        compose.awaitOrDump("actual CSV export finishes",15000) {!vm.busy.value && vm.message.value=="CSV non chiffré exporté à ta demande."}
    }
    private fun addConversation()=compose.repositoryFixture {
        val conversation="SYNTHETIC-private-conversation"
        vm.repo.commitAssistantTurn(vm.repo.beginAssistantCommit(conversation),AssistantTurn("SYNTHETIC-private-turn",conversation,1000,
            "SYNTHETIC private question","SYNTHETIC private reply","synthetic"))
        conversation
    }

    @Test fun oldPickerAfterRealResetNeverExportsReplacementAndFreshExplicitRequestWorks() {
        show();request(1)
        seed("SYNTHETIC-source-B")
        compose.runOnIdle {documents.returned(0,uri)};compose.waitForIdle()
        assertTrue(approvals.isEmpty());assertEquals(0,opens.get());assertEquals(0,output.size())
        request(2);returnForApproval(1,1)
        val expected=compose.repositoryFixture {Journal.csv(vm.repo.backup().entries)}
        compose.runOnIdle {approvals.single()()};complete()
        assertEquals(1,opens.get());assertEquals(expected,output.toString(Charsets.UTF_8.name()))
        assertFalse(output.toString(Charsets.UTF_8.name()).contains("SYNTHETIC-source-A"))
    }

    @Test fun aDeferredAuthCallbackAfterActualConversationErasureOpensNoDocument() {
        show();val conversation=addConversation();request(1);returnForApproval(0,1)
        compose.repositoryFixture {vm.repo.deleteConversation(conversation)}
        compose.runOnIdle {approvals.single()()};compose.waitForIdle()
        assertEquals(0,opens.get());assertEquals(0,output.size());assertFalse(vm.busy.value)
        assertTrue(compose.repositoryFixture {vm.repo.conversation(conversation).isEmpty()})
    }

    @Test fun cancellationAndOldDuplicateResultCannotAdmitTheNextRequestTwice() {
        show();request(1)
        compose.runOnIdle {documents.returned(0,null)};compose.waitForIdle()
        assertTrue(approvals.isEmpty());assertEquals(0,opens.get())
        request(2)
        compose.runOnIdle {documents.returned(0,uri)};compose.waitForIdle()
        assertTrue(approvals.isEmpty());assertEquals(0,opens.get())
        returnForApproval(1,1)
        compose.runOnIdle {approvals.single()();approvals.single()()};complete()
        assertEquals(1,opens.get())
    }

    @Test fun recreationDropsOldPickerConsentAndAUserCanStartANewRequest() {
        val restore=StateRestorationTester(compose);show(restore);request(1)
        restore.emulateSavedInstanceStateRestore()
        compose.runOnIdle {documents.returned(0,uri)};compose.waitForIdle()
        assertTrue(approvals.isEmpty());assertEquals(0,opens.get())
        request(2);returnForApproval(1,1)
        compose.runOnIdle {approvals.single()()};complete();assertEquals(1,opens.get())
    }

    @Test fun privacyErasureWhileProviderOpensCannotFlushAnyPrivateBody() {
        show();val conversation=addConversation();request(1);returnForApproval(0,1)
        shadowOf(app.contentResolver).registerOutputStreamSupplier(uri) {
            opens.incrementAndGet()
            runBlocking {vm.repo.deleteConversation(conversation)}
            output
        }
        compose.runOnIdle {approvals.single()()}
        compose.awaitOrDump("retired CSV closes its provider handle",15000) {!vm.busy.value}
        assertEquals(1,opens.get());assertEquals(0,output.size())
        assertNotEquals("CSV non chiffré exporté à ta demande.",vm.message.value)
        assertTrue(compose.repositoryFixture {vm.repo.conversation(conversation).isEmpty()})
    }
}
