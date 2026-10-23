package com.programmesport.adaptive

import android.net.Uri
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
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
}
