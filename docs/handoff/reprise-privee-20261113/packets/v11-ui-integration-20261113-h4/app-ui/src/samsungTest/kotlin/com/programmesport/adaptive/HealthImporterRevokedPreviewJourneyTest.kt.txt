package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.KeyGenerator
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Existing preview + observed revocation + suspended real staging cleanup, not merely a
 * late first read. Actual encrypted Room checkpoint and journal; software fixture AES only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthImporterRevokedPreviewJourneyTest {
    @get:Rule val compose=createComposeRule()
    @get:Rule val owner=RestoreBackupOwnerRule()
    private val categories=setOf(HealthCategory.WEIGHT)
    private val at=1_799_000_000_000L
    private val window=HealthWindow(at-1,at+10_000,"UTC")
    private val secret="SYNTHETIC_PRIVATE_PREVIEW_74281"
    private inner class Gateway:HealthGateway {
        @Volatile var granted=categories
        override suspend fun access()=HealthAccess(HealthAvailability.AVAILABLE,granted)
        override suspend fun read(categories:Set<HealthCategory>,window:HealthWindow):HealthReadResult=error("Refresh must not read provider records")
        override suspend fun disconnect() {granted=emptySet()}
    }
    private fun record(id:String,value:Double)=HealthImport.observation(HealthCategory.WEIGHT,
        "record/$id","weight",value,"kg",at,"UTC",secret,at)

    private fun scenario(confirm:Boolean)=runBlocking<Unit> {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val repo=app.repo;val db=app.fixtureJournalDatabase
        owner.attach(db)
        val key=KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()
        val encrypted=EncryptedHealthSyncStore(repo,HealthSyncCipher {key})
        val gateway=Gateway()
        val hold=AtomicBoolean(false);val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        val store=object:HealthSyncStore {
            override suspend fun load():HealthSyncCheckpoint {
                if(hold.get()) {entered.complete(Unit);release.await()}
                return encrypted.load()
            }
            override suspend fun save(expectedRevision:String,state:HealthSyncState)=encrypted.save(expectedRevision,state)
            override suspend fun clear()=encrypted.clear()
        }
        var work:Deferred<Unit>?=null
        try {
            val local=HealthImport.review(listOf(record("already-confirmed",79.0)),repo.healthSnapshot())
            repo.importHealth(local,HealthImport.defaults(local))
            val confirmed=repo.backup().entries
            val pending=record("pending",80.0)
            val checkpoint=encrypted.load()
            encrypted.save(checkpoint.revision,HealthSyncState(records=listOf(pending),selected=categories,
                window=window,checkedAt=window.until))
            val before=encrypted.load()
            var commits=0
            val importer=HealthImporter(gateway,{repo.healthSnapshot()},{_,_->commits++;error("A revoked confirmation must not commit")},
                HealthSynchronizer(gateway,store))
            importer.refresh()
            val preview=requireNotNull(importer.state.value.review)
            assertTrue(preview.records.any {it.sourceId==pending.sourceId})
            compose.setContent {MaterialTheme {
                val state by importer.state.collectAsState()
                HealthConnectContent(state,dismiss={},authorize={},refresh={},read={_,_->},confirm={},
                    disconnect={},discard={},settings={})
            }}
            compose.onNodeWithText("Aperçu de l’import").assertExists()
            gateway.granted=emptySet();hold.set(true)
            work=async(Dispatchers.Default) {
                if(confirm)importer.confirm(HealthImport.defaults(preview)) else importer.refresh()
            }
            withTimeout(10_000) {entered.await()}
            assertTrue(importer.state.value.busy)
            assertNull("Known revocation retires the old preview BEFORE cleanup awaits",importer.state.value.review)
            assertTrue(requireNotNull(importer.state.value.access).granted.isEmpty())
            compose.awaitOrDump("No old preview while cleanup is suspended",30_000) {
                compose.onAllNodesWithText("Aperçu de l’import").fetchSemanticsNodes().isEmpty()
            }
            compose.onAllNodesWithText(secret,substring=true).assertCountEquals(0)
            // Closing the screen/operation while cleanup waits must not leave the old preview.
            work.cancelAndJoin();gateway.granted=categories;release.complete(Unit);hold.set(false)
            assertFalse(importer.state.value.busy);assertNull(importer.state.value.review)
            assertEquals(0,commits);assertEquals(confirmed,repo.backup().entries)
            assertEquals("Cancellation before cleanup made no late staging write",before,encrypted.load())
            // Regrant alone has no publication side effect. A fresh explicit refresh remains usable.
            importer.refresh()
            assertNotNull(importer.state.value.review);assertFalse(importer.state.value.error)
            assertEquals(confirmed,repo.backup().entries)
        } finally {release.complete(Unit);work?.cancelAndJoin()}
    }
    @Test fun refreshHidesAnExistingRevokedPreviewBeforeSuspendedCleanupAndAfterCancellation() {
        scenario(confirm=false)
    }
    @Test fun confirmationHidesAnExistingRevokedPreviewBeforeSuspendedCleanupWithoutJournalWrites() {
        scenario(confirm=true)
    }
}
