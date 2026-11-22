package com.programmesport.adaptive

import android.net.Uri
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.room.withTransaction
import com.programmesport.LocalDatabase
import kotlinx.coroutines.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** ContentResolver streams and ViewModel ownership; no process-death persistence claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=TestSportApplication::class)
class ActivityFileReadOwnershipTest {
    @get:Rule val compose=createComposeRule()
    private val xml="""<TrainingCenterDatabase><Activities><Activity Sport="Running"><Id>2026-01-02T10:00:00Z</Id><Lap><TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>2000</DistanceMeters></Lap></Activity></Activities></TrainingCenterDatabase>""".toByteArray()

    @Test fun aFailedReplacementKeepsTheReviewedActivitiesAndSelection() {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val vm=AppModel(app)
        val good=Uri.parse("content://synthetic-tcx/valid")
        val broken=Uri.parse("content://synthetic-tcx/broken")
        shadowOf(app.contentResolver).registerInputStream(good,ByteArrayInputStream(xml))
        shadowOf(app.contentResolver).registerInputStream(broken,object:InputStream() {
            override fun read():Int=throw IOException("synthetic interrupted provider")
        })
        compose.runOnIdle { vm.readActivityFile(good) }
        compose.waitUntil(20_000) { pumpDueMainTask(); !vm.activityImportReading.value }
        val reviewed=vm.activityImportPreview.value
        assertEquals(1,reviewed.size)
        compose.runOnIdle { vm.activityImportSelected.value=emptySet();vm.readActivityFile(broken) }
        compose.waitUntil(20_000) { pumpDueMainTask(); !vm.activityImportReading.value }
        assertEquals(reviewed,vm.activityImportPreview.value)
        assertTrue(vm.activityImportSelected.value.isEmpty())
        assertTrue(vm.activityImportError.value.orEmpty().contains("Lecture interrompue"))
    }

    @Test fun aCancelledProviderCannotReplaceTheNextPreviewWhenItsReadEventuallyReturns() {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val vm=AppModel(app)
        val entered=CountDownLatch(1);val release=CountDownLatch(1)
        val slow=Uri.parse("content://synthetic-tcx/slow")
        val next=Uri.parse("content://synthetic-tcx/next")
        shadowOf(app.contentResolver).registerInputStream(slow,object:ByteArrayInputStream(xml) {
            override fun read(b:ByteArray,off:Int,len:Int):Int {
                entered.countDown()
                check(release.await(10,TimeUnit.SECONDS))
                return super.read(b,off,len)
            }
        })
        shadowOf(app.contentResolver).registerInputStream(next,ByteArrayInputStream(xml.toString(Charsets.UTF_8).replace("2000","3000").toByteArray()))
        try {
            compose.runOnIdle { vm.readActivityFile(slow) }
            assertTrue(entered.await(10,TimeUnit.SECONDS))
            compose.runOnIdle { vm.cancelActivityFileRead();vm.readActivityFile(next) }
            compose.waitUntil(20_000) { pumpDueMainTask(); !vm.activityImportReading.value }
            release.countDown()
            compose.waitForIdle()
            assertEquals(3000.0,vm.activityImportPreview.value.single().activity.distanceM!!,0.0)
            assertNull(vm.activityImportError.value)
        } finally { release.countDown();vm.cancelActivityFileRead() }
    }
    @Test
    @Config(application=ActivityFileImportTestApplication::class,qualifiers="fr-rFR-w411dp-h1000dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aCommittedReviewCannotEraseANewerProviderPreview() {
        val app=ApplicationProvider.getApplicationContext<ActivityFileImportTestApplication>()
        val vm=AppModel(app)
        val first=Uri.parse("content://synthetic-tcx/first-commit")
        val next=Uri.parse("content://synthetic-tcx/next-review")
        shadowOf(app.contentResolver).registerInputStream(first,ByteArrayInputStream(xml))
        shadowOf(app.contentResolver).registerInputStream(next,ByteArrayInputStream(xml.toString(Charsets.UTF_8)
            .replace("2000","3000").replace("2026-01-02","2026-01-03").toByteArray()))
        compose.runOnIdle { vm.readActivityFile(first) }
        compose.waitUntil(20_000) { pumpDueMainTask(); !vm.activityImportReading.value }
        val reviewed=vm.activityImportPreview.value
        compose.setContent { MaterialTheme { ActivityFileImportScreen(vm) {} } }
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        val blocker=CoroutineScope(Dispatchers.IO).launch {
            app.importDatabase.withTransaction { entered.complete(Unit);release.await() }
        }
        try {
            runBlocking { withTimeout(10_000) {entered.await()} }
            compose.onNodeWithText("Confirmer l’import").performScrollTo().assertIsDisplayed().performClick()
            compose.runOnIdle { assertTrue(vm.busy.value) }
            compose.onNodeWithText("Fermer").performClick()
            compose.onNodeWithText("Choisir un fichier TCX").assertIsNotEnabled()
            // A result already in flight can still arrive while the confirmed batch is waiting for storage.
            compose.runOnIdle { vm.readActivityFile(next) }
            compose.waitUntil(20_000) { pumpDueMainTask(); !vm.activityImportReading.value }
            val newer=vm.activityImportPreview.value
            assertEquals(3000.0,newer.single().activity.distanceM!!,0.0)
            release.complete(Unit)
            compose.waitUntil(20_000) { pumpDueMainTask(); !vm.busy.value }
            assertSame(newer,vm.activityImportPreview.value)
            assertEquals(newer.map {it.id}.toSet(),vm.activityImportSelected.value)
            val facts=compose.repositoryFixture { vm.repo.current().filter {it.kind=="raw_activity"} }
            assertEquals(listOf(reviewed.single().id),facts.map {it.sourceId})
            compose.onNodeWithText("Confirmer l’import").assertIsEnabled()
        } finally {
            release.complete(Unit)
            runBlocking { withTimeout(10_000) {blocker.join()} }
            vm.cancelActivityFileRead()
        }
    }

}


/** Real Room storage exposed only to hold the commit boundary in this journey. */
class ActivityFileImportTestApplication : TestSportApplication() {
    lateinit var importDatabase:LocalDatabase
        private set
    override fun createDatabase():LocalDatabase=super.createDatabase().also {importDatabase=it}
}
