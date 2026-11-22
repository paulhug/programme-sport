package com.programmesport.adaptive

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Same provider ID/entity, corrected payload. Actual Screen/Room; stale rendered preview
 * is submitted to the real confirmation API. Fresh confirmation uses the actual UI. No SDK reads. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1000dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthImporterPreviewIdentityJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @get:Rule val owner=RestoreBackupOwnerRule()
    private val categories=setOf(HealthCategory.WEIGHT)
    private val at=1_799_000_000_000L
    private val window=HealthWindow(at-1,at+10_000,"UTC")
    private inner class Gateway:HealthGateway {
        @Volatile var value=80.0
        val hold=AtomicBoolean(false)
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        fun record()=HealthImport.observation(HealthCategory.WEIGHT,"record/synthetic-corrected-weight",
            "weight",value,"kg",at,"UTC","SYNTHETIC provider",at)
        override suspend fun access():HealthAccess {
            val observed=HealthAccess(HealthAvailability.AVAILABLE,categories)
            if(hold.compareAndSet(true,false)) {
                entered.complete(Unit)
                withContext(NonCancellable) {release.await()}
            }
            return observed
        }
        override suspend fun read(categories:Set<HealthCategory>,window:HealthWindow)=HealthReadResult(listOf(record()))
        override suspend fun disconnect()=Unit
    }
    @Test fun anOldRenderedPreviewCannotImportACorrectedSameEntityFromTheNewRead() {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val repo=app.repo;val db=app.fixtureJournalDatabase;owner.attach(db)
        val gateway=Gateway();val commits=AtomicInteger();val runs=mutableListOf<SyncRun>()
        val shown=mutableStateOf(true)
        val importer=HealthImporter(gateway,repo::healthSnapshot,{review,choices->
            commits.incrementAndGet();repo.importHealth(review,choices)
        })
        try {
            compose.repositoryFixture {importer.read(categories,window)}
            val old=requireNotNull(importer.state.value.review)
            compose.setContent {MaterialTheme {if(shown.value)HealthConnectScreen(importer,
                recordRun={runs+=it},dismiss={})}}
            compose.awaitOrDump("Old rendered confirmation",30_000) {
                !importer.state.value.busy && compose.onAllNodesWithTag("health-confirm").fetchSemanticsNodes().size==1
            }
            compose.onNodeWithTag("health-confirm").performScrollTo().assertIsDisplayed()
            val before=compose.repositoryFixture {repo.backup().entries}
            gateway.value=82.0
            compose.repositoryFixture {importer.read(categories,window)}
            val current=requireNotNull(importer.state.value.review)
            assertNotSame(old,current)
            assertEquals(old.records.single().entity,current.records.single().entity)
            assertNotEquals(old.records.single().payload,current.records.single().payload)
            // Submit the captured rendered request, not a cached Semantics action whose
            // ClickableNode can legitimately replace its callback during recomposition.
            compose.repositoryFixture {importer.confirm(HealthImport.defaults(old),old)}
            compose.awaitOrDump("Old rendered gesture was rejected",30_000) {importer.state.value.skipped && !importer.state.value.busy}
            assertSame(current,importer.state.value.review)
            assertEquals(0,commits.get());assertEquals(before,compose.repositoryFixture {repo.backup().entries})
            compose.runOnIdle {assertTrue(runs.isEmpty())}
            compose.onNodeWithTag("health-confirm").performScrollTo().performClick()
            compose.awaitOrDump("Fresh rendered gesture imports its exact payload",30_000) {commits.get()==1 && runs.size==1 && !importer.state.value.busy}
            assertEquals(current.records.single().payload,
                compose.repositoryFixture {repo.current().single {it.entity==current.records.single().entity}.payload})
            compose.runOnIdle {assertEquals(SyncRunOutcome.COMPLETED.name,runs.single().outcomeName)}
        } finally {compose.runOnIdle {shown.value=false};compose.waitForIdle();db.close()}
    }
    @Test fun retirementDuringNonCooperativePermissionCheckCannotAdmitTheCapturedPreview()=runBlocking<Unit> {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val repo=app.repo;val db=app.fixtureJournalDatabase;owner.attach(db)
        val gateway=Gateway();val commits=AtomicInteger()
        val importer=HealthImporter(gateway,repo::healthSnapshot,{review,choices->
            commits.incrementAndGet();repo.importHealth(review,choices)
        })
        var pending:Deferred<Unit>?=null
        try {
            importer.read(categories,window)
            val old=requireNotNull(importer.state.value.review);val before=repo.backup().entries
            gateway.hold.set(true)
            pending=async(Dispatchers.Default) {importer.confirm(HealthImport.defaults(old),old)}
            withTimeout(10_000) {gateway.entered.await()}
            importer.discardPreviewAfterErasure()
            gateway.release.complete(Unit);withTimeout(10_000) {pending.await()}
            assertTrue(importer.state.value.skipped);assertNull(importer.state.value.review)
            assertEquals(0,commits.get());assertEquals(before,repo.backup().entries)
            gateway.value=83.0;importer.read(categories,window)
            val fresh=requireNotNull(importer.state.value.review)
            importer.confirm(HealthImport.defaults(fresh),fresh)
            assertEquals(1,commits.get());assertFalse(importer.state.value.error)
            assertEquals(fresh.records.single().payload,repo.current().single {it.entity==fresh.records.single().entity}.payload)
        } finally {gateway.release.complete(Unit);pending?.cancelAndJoin();db.close()}
    }
}
