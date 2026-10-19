package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class SportNamesConvergenceTest {
    @get:Rule val compose=createComposeRule()
    @Test fun actualActivitySheetNamesHikeWithoutShowingItsIdentifier() {
        val a=Activity("synthetic-name","hike",1792445400000,"UTC",sources=listOf(Source(Origin.MANUAL,"Saisie synthétique",at=1792445400000)))
        compose.setContent {MaterialTheme {ActivityRecordDetails(a,dismiss={})}}
        compose.onNodeWithText("Randonnée").assertExists()
        compose.onAllNodesWithText("hike").assertCountEquals(0)
        assertEquals("Randonnée",OutdoorPresentation.sport(a.sport))
    }
    @Test fun existingSessionCatalogUsesSameNamesWithoutChangingKindsOrSupport() {
        val rows=sessionChangeSports()
        assertEquals("Marche chargée",rows.single {it.id=="ruck"}.label)
        assertEquals("Marche",rows.single {it.id=="walk"}.label)
        assertEquals(listOf(SessionKind.RUCK),rows.single {it.id=="ruck"}.kinds)
        assertTrue(rows.single {it.id=="ruck"}.enabled)
        assertEquals("strength",rows.first().id)
        assertEquals("Activité sportive",sportName("synthetic-unknown-sport"))
    }
}
