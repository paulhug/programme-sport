package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.KeyGenerator
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A keeps the actual mutex until it returns. B is only a skipped contender, never a
 * fabricated concurrent owner. Source retirement independently fences A's presentation. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthImporterPresentationOwnerJourneyTest {
    @get:Rule val compose=createComposeRule()
    @get:Rule val owner=RestoreBackupOwnerRule()
    private val categories=setOf(HealthCategory.WEIGHT)
    private val at=1_799_000_000_000L
    private val window=HealthWindow(at-1,at+10_000,"UTC")
    private val secret="SYNTHETIC_PRIVATE_LATE_FAILURE_43721"
    private fun record(id:String,value:Double)=HealthImport.observation(HealthCategory.WEIGHT,
        "record/$id","weight",value,"kg",at,"UTC","SYNTHETIC provider",at)
    private inner class Gateway:HealthGateway {
        val reads=AtomicInteger()
        override suspend fun access()=HealthAccess(HealthAvailability.AVAILABLE,categories)
        override suspend fun read(categories:Set<HealthCategory>,window:HealthWindow):HealthReadResult {
            reads.incrementAndGet();return HealthReadResult(listOf(record("pending",83.0)))
        }
        override suspend fun changesToken(category:HealthCategory)="SYNTHETIC-token"
        override suspend fun changes(category:HealthCategory,token:String,window:HealthWindow,knownSources:Set<String>)=
            HealthChangesPage(emptyList(),"SYNTHETIC-next",false)
        override suspend fun disconnect()=Unit
    }
    private fun lateRefresh(fail:Boolean,cancel:Boolean,erasure:Boolean)=runBlocking<Unit> {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val repo=app.repo;val db=app.fixtureJournalDatabase;owner.attach(db)
        val gateway=Gateway();val hold=AtomicBoolean(false)
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        val key=KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()
        val store=EncryptedHealthSyncStore(repo,HealthSyncCipher {key})
        var work:Deferred<Unit>?=null
        try {
            val local=HealthImport.review(listOf(record("confirmed",79.0)),repo.healthSnapshot())
            repo.importHealth(local,HealthImport.defaults(local))
            val confirmed=repo.backup().entries
            val initial=store.load()
            store.save(initial.revision,HealthSyncState(records=listOf(record("pending",80.0)),selected=categories,
                window=window,checkedAt=window.until))
            val checkpoint=store.load()
            val importer=HealthImporter(gateway,{
                val journal=repo.healthSnapshot()
                if(hold.compareAndSet(true,false)) {
                    entered.complete(Unit)
                    withContext(NonCancellable) {release.await()}
                    if(fail)throw IllegalStateException(secret)
                }
                journal
            },{_,_->error("No confirmation in this scenario")},HealthSynchronizer(gateway,store))
            importer.refresh();assertNotNull(importer.state.value.review)
            compose.setContent {MaterialTheme {
                val state by importer.state.collectAsState()
                HealthConnectContent(state,dismiss={},authorize={},refresh={},read={_,_->},confirm={},
                    disconnect={},discard={},settings={})
            }}
            compose.onNodeWithText("Aperçu de l’import").assertExists()
            hold.set(true);work=async(Dispatchers.Default) {importer.refresh()}
            withTimeout(10_000) {entered.await()}
            if(erasure)importer.discardPreviewAfterErasure() else importer.discardPreview()
            assertTrue("Retirement never releases an in-use read gate",importer.state.value.busy)
            assertNull(importer.state.value.review)
            compose.awaitOrDump("Retired source preview disappears before A returns",30_000) {
                compose.onAllNodesWithText("Aperçu de l’import").fetchSemanticsNodes().isEmpty()
            }
            val nextWindow=window.copy(from=at-5_000,until=at+5_000)
            importer.read(categories,nextWindow)
            val contender=importer.state.value
            assertTrue(contender.skipped);assertTrue(contender.busy);assertEquals(0,gateway.reads.get())
            if(cancel)work.cancel()
            release.complete(Unit);withTimeout(10_000) {work.join()}
            if(!cancel)work.await()
            val after=importer.state.value
            assertFalse(after.busy);assertNull(after.review);assertFalse(after.error)
            assertTrue(after.skipped);assertEquals(contender.message,after.message)
            assertEquals(checkpoint,store.load());assertEquals(confirmed,repo.backup().entries)
            compose.onAllNodesWithText(secret,substring=true).assertCountEquals(0)
            // A later explicit B can acquire the unchanged gate and publish its actual period.
            importer.read(categories,nextWindow)
            assertFalse(importer.state.value.busy);assertFalse(importer.state.value.skipped)
            assertFalse(importer.state.value.error);assertNotNull(importer.state.value.review)
            assertEquals(nextWindow,importer.state.value.window);assertTrue(gateway.reads.get()>0)
            assertEquals(confirmed,repo.backup().entries)
        } finally {release.complete(Unit);work?.cancelAndJoin()}
    }
    @Test fun retiredRefreshSuccessCannotReinstallPreviewAndAStillReleasesItsOwnGate() {
        lateRefresh(fail=false,cancel=false,erasure=false)
    }
    @Test fun retiredRefreshFailureCannotReplaceTheContendersStatusOrExposeItsPrivateMessage() {
        lateRefresh(fail=true,cancel=false,erasure=false)
    }
    @Test fun erasureRetirementAndCancellationRejectANonCooperativeRefreshWithoutBlockingFreshReads() {
        lateRefresh(fail=false,cancel=true,erasure=true)
    }
    @Test fun alreadyAdmittedRealJournalTransactionFinishesWithoutReinstallingItsRetiredPresentation()=runBlocking<Unit> {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val repo=app.repo;val db=app.fixtureJournalDatabase;owner.attach(db)
        val gateway=Gateway();val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        val importer=HealthImporter(gateway,repo::healthSnapshot,{review,choices->
            repo.importHealth(review,choices,beforeMutation={
                entered.complete(Unit)
                withContext(NonCancellable) {release.await()}
            })
        })
        var commit:Deferred<Unit>?=null
        try {
            importer.read(categories,window)
            val rendered=requireNotNull(importer.state.value.review)
            commit=async(Dispatchers.Default) {importer.confirm(HealthImport.defaults(rendered),rendered)}
            withTimeout(10_000) {entered.await()}
            importer.discardPreviewAfterErasure()
            release.complete(Unit);withTimeout(10_000) {commit.await()}
            assertEquals(rendered.records.single().payload,repo.current().single {it.entity==rendered.records.single().entity}.payload)
            assertNull(importer.state.value.review);assertFalse(importer.state.value.busy)
            assertFalse(importer.state.value.error);assertTrue(importer.state.value.skipped)
        } finally {release.complete(Unit);commit?.cancelAndJoin()}
    }
}
