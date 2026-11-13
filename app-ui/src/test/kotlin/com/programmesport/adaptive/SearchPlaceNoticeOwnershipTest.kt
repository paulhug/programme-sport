package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.GeoPoint
import com.programmesport.PlaceResult
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual pointer/semantic callbacks; no native rendering claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class SearchPlaceNoticeOwnershipTest {
    @get:Rule val compose=createComposeRule()
    private val first=PlaceResult("Rue du stade",GeoPoint(45.0,6.0),ignType="housenumber")
    private val corrected=first.copy(point=GeoPoint(45.0001,6.0))
    private val memory=RoutePlannerMapState()
    private fun open() {
        memory.place.value=first;memory.noticeVisible.value=true
        compose.setContent {MaterialTheme {
            memory.place.value?.takeIf {memory.noticeVisible.value}?.let {place ->
                OutdoorSearchPlaceNotice2027(place.label,{},{},{memory.dismiss(place)},PlaceSearchSelection.key(place))
            }
        }}
    }
    @Test fun oldSameNameDismissCannotCloseTheCorrectedPlaceAndCurrentDismissKeepsItsMarker() {
        open()
        val oldDismiss=compose.onNodeWithTag("outdoor-search-place-dismiss").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnIdle {memory.place.value=corrected}
        compose.waitForIdle()
        compose.runOnIdle {oldDismiss()}
        compose.onNodeWithTag("outdoor-search-place").assertExists()
        compose.onNodeWithTag("outdoor-search-place-dismiss").performClick()
        compose.onNodeWithTag("outdoor-search-place").assertDoesNotExist()
        assertSame(corrected,memory.place.value)
        compose.runOnIdle {memory.reopen(first)}
        compose.onNodeWithTag("outdoor-search-place").assertDoesNotExist()
        compose.runOnIdle {memory.reopen(corrected)}
        compose.onNodeWithTag("outdoor-search-place").assertExists()
    }
    @Test fun aDragBegunOnTheOldPlaceDoesNotFinishOnTheNewPlaceOfTheSameName() {
        open()
        compose.onNodeWithTag("outdoor-search-place").performTouchInput {down(center);moveBy(Offset(10f,0f))}
        compose.runOnIdle {memory.place.value=corrected}
        compose.waitForIdle()
        compose.onNodeWithTag("outdoor-search-place").performTouchInput {moveBy(Offset(180f,0f));up()}
        compose.onNodeWithTag("outdoor-search-place").assertExists()
        assertTrue(memory.noticeVisible.value)
        assertSame(corrected,memory.place.value)
        compose.onNodeWithTag("outdoor-search-place").performTouchInput {swipeRight()}
        compose.onNodeWithTag("outdoor-search-place").assertDoesNotExist()
        assertSame(corrected,memory.place.value)
    }
}
