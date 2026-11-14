package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

/** Actual move form, canonical write and a newer input while the repository is blocked. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class PlanningMoveDraftOwnershipJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val models=ViewModelStore()
    @After fun clear() {compose.runOnIdle {models.clear()}}
    private val zone=ZoneId.of("Europe/Paris")
    private val now=LocalDate.of(2026,11,2).atTime(8,0).atZone(zone).toInstant().toEpochMilli()
    private val wednesday=LocalDate.of(2026,11,4).atStartOfDay(zone).toInstant().toEpochMilli()
    private val original=SportEngagement("synthetic-reviewed-course", "SYNTHETIC club", "swim", SportEngagement.Recurrence.RECURRENT,
        dayIso=3,startMinute=18*60+30,minutes=60,zoneId=zone.id)

    private fun model():AppModel {
        val vm=AppModel(ApplicationProvider.getApplicationContext<Application>());models.put("planning",vm)
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id)),now)
            vm.repo.saveSportEngagement(original)
        }
        compose.setContent {MaterialTheme {SportPlanningScreen(vm,{},{},nowMillis={now})}}
        settled(vm,"initial course")
        return vm
    }
    private fun settled(vm:AppModel,label:String) {
        compose.awaitOrDump(label,20_000) {
            if(vm.busy.value)return@awaitOrDump false
            val revision=compose.repositoryFixture {vm.repo.sportSnapshot(vm.pack).revision}
            vm.sportState.value?.revision==revision && compose.onAllNodesWithTag("sport-planning-live").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }
    @Test fun aCompletedMoveCannotCloseTheNewerDateAndTimeDraft() {
        val vm=model()
        val gate=org.robolectric.util.ReflectionHelpers.getField<kotlinx.coroutines.sync.Mutex>(vm.repo,"mutex")
        val owner=Any()
        try {
            compose.onNodeWithTag("planning-row-course-${original.id}-$wednesday").performScrollTo().performClick()
            compose.awaitOrDump("real course sheet") {compose.onAllNodesWithTag("planning-course-sheet").fetchSemanticsNodes().isNotEmpty()}
            compose.expandPlanningSheet(compose)
            compose.onNodeWithTag("planning-action-move_day").performScrollTo().assertIsDisplayed().performClick()
            compose.expandPlanningSheet(compose)
            compose.onNodeWithTag("planning-move-date").performScrollTo().assertIsDisplayed().performTextReplacement("05/11/2026")
            compose.onNodeWithTag("planning-move-time").performScrollTo().assertIsDisplayed().performTextReplacement("20:00")
            compose.repositoryFixture {gate.lock(owner)}
            compose.onNodeWithTag("planning-move-submit").performScrollTo().assertIsDisplayed().performClick()
            compose.awaitOrDump("real move write is pending") {vm.busy.value}
            compose.onNodeWithTag("planning-move-time").performTextReplacement("21:00")
            compose.assertTagShowsText("planning-move-time", "21:00")
            compose.runOnIdle {assertTrue("New input must be accepted before the old write completes",vm.busy.value)}
            gate.unlock(owner)
            settled(vm,"first canonical move completed")
            compose.repositoryFixture {
                val saved=vm.repo.sportSnapshot(vm.pack).engagements.single()
                assertEquals(original.id,saved.id)
                assertEquals(1200,saved.exceptions.single().movedStartMinute)
                assertEquals(2,vm.repo.backup().entries.count {it.kind=="sport_engagement"})
                assertTrue(vm.repo.current().none {it.kind in setOf("activity","session")})
            }
            compose.onNodeWithTag("planning-move").assertExists()
            compose.assertTagShowsText("planning-move-time", "21:00")
            compose.onNodeWithTag("planning-move-submit").performScrollTo().assertIsDisplayed().performClick()
            settled(vm,"newer move explicitly submitted")
            compose.onNodeWithTag("planning-move").assertDoesNotExist()
            compose.repositoryFixture {
                val saved=vm.repo.sportSnapshot(vm.pack).engagements.single()
                assertEquals(original.id,saved.id)
                assertEquals(1260,saved.exceptions.single().movedStartMinute)
                assertEquals(3,vm.repo.backup().entries.count {it.kind=="sport_engagement"})
                assertTrue(vm.repo.current().none {it.kind in setOf("activity","session")})
            }
        } finally {if(gate.holdsLock(owner))gate.unlock(owner)}
    }
}
