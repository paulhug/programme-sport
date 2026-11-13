package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.HealthAutoStatus
import com.programmesport.experience.health.*
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=TestSportApplication::class, qualifiers="fr-rFR-w411dp-h1000dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthSyncVisibleFamiliesTest {
    @get:Rule val compose=createComposeRule()

    @Test fun emptyFamiliesStayHiddenWhileTheirPermissionFailureRemainsVisible() {
        val now=Instant.parse("2026-11-08T17:19:00Z").toEpochMilli()
        val measured=Instant.parse("2026-11-08T06:00:00Z").toEpochMilli()
        val families=listOf(
            SyncFamilyResult("sleep","Sommeil",measured,true,true,hasData=true),
            SyncFamilyResult("empty","Famille synthétique vide",null,true,true,hasData=false),
            SyncFamilyResult("unknown-date","Données sans date disponible",null,true,true,hasData=true),
            SyncFamilyResult("unknown","Présence non encore connue",null,true,true),
            SyncFamilyResult("denied","Famille synthétique non autorisée",null,false,false,"autorisation retirée",hasData=false),
        )
        val facts=SyncFacts(SyncAvailability.AVAILABLE,emptyList(),true,HealthAutoStatus.READY,
            false,false,false,now,now,0,false,false,null,null,now,ZoneId.of("UTC"),
            result=SyncResultFacts("Health Connect",measured,now,families))
        var synchronizations=0
        compose.setContent { MaterialTheme { Column {
            HealthSyncOverview2027(HealthSync.scene(facts),{synchronizations++},{})
        } } }
        compose.onNodeWithTag("health-sync-family-sleep").assertExists()
        compose.onNodeWithTag("health-sync-family-unknown-date").assertExists()
        compose.onNodeWithTag("health-sync-family-unknown").assertExists()
        compose.onNodeWithText("vérification de la dernière date",substring=true).assertDoesNotExist()
        compose.onNodeWithTag("health-sync-family-empty").assertDoesNotExist()
        compose.onNodeWithTag("health-sync-family-denied").assertDoesNotExist()
        compose.onNodeWithTag("health-sync-glance").assertContentDescriptionContains("Accès à autoriser",substring=true)
        assertEquals(0,synchronizations)
        compose.onNodeWithTag("health-sync-primary").performClick()
        assertEquals(1,synchronizations)
    }
}
