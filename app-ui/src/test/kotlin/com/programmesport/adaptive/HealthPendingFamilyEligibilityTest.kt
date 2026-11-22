package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.healtharchive.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** One private snapshot survives a later change-read failure; it is not a publishable family. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthPendingFamilyEligibilityTest {
    @get:Rule val compose=createComposeRule()
    private fun run(withEmptyCompleteFamily:Boolean):HealthImportRun {
        val id="SYNTHETIC-private-failed-family"
        fun task(type:String,mode:String,failed:Boolean=false,records:Int=0)=HealthImportTask("$type-$mode",buildJsonObject {
            put("channel","health_connect");put("type",type);put("mode",mode)
        },cursor=if(failed)null else ArchiveCursor("$type-$mode",id,null,page=1,complete=true),
            result=if(failed)HealthTaskResult.SOURCE_ERROR else if(records==0)HealthTaskResult.EMPTY else HealthTaskResult.SUCCESS,
            records=records)
        val tasks=listOf(task("WeightRecord","snapshot",records=1),task("WeightRecord","changes",failed=true))+
            if(withEmptyCompleteFamily)listOf(task("DistanceRecord","snapshot"),task("DistanceRecord","changes")) else emptyList()
        return HealthImportRun(id,buildJsonObject {
            put("from","2026-11-01");put("until","2026-11-09");put("zone","UTC")
            putJsonArray("types") {add("WeightRecord");if(withEmptyCompleteFamily)add("DistanceRecord")}
        },tasks,"2026-11-08T12:00:00Z",status=HealthImportStatus.REVIEW,
            pages=if(withEmptyCompleteFamily)2 else 1,records=1,source=HealthImportSource.HEALTH_CONNECT)
    }
    @Test fun aPrivatePageFromTheOnlyFailedFamilyCannotOfferConfirmationButCanBeRetried() {
        val run=run(false)
        var confirmed=0;var resumed:String?=null
        val state=HealthPendingState(PendingHealthImport(run.id,run.source,run.request,run,run.status.name,run.pages),
            HealthImportReport(0,0,0,0,0,0,0))
        compose.setContent {MaterialTheme {
            Page("SYNTHETIC Health Connect","Import") {
                HealthPendingImportPanel(state,run,false,"Health Connect","Reprendre","Importer et conserver",
                    resume={resumed=it},confirm={confirmed++},cancel={},details={})
            }
        }}
        compose.onNodeWithText("Conserver cet import partiel").assertDoesNotExist()
        compose.onNodeWithText("Import Health Connect partiel · à confirmer").assertDoesNotExist()
        compose.onNodeWithText("Réessayer les étapes incomplètes").performScrollTo().performClick()
        compose.runOnIdle {assertEquals(run.id,resumed);assertEquals(0,confirmed)}
    }
    @Test fun anEmptyButCompleteFamilyStillAllowsTheOtherFailedFamilyToRemainPrivate() {
        val run=run(true)
        var confirmed:String?=null
        val state=HealthPendingState(PendingHealthImport(run.id,run.source,run.request,run,run.status.name,run.pages),
            HealthImportReport(0,0,0,0,0,0,0))
        compose.setContent {MaterialTheme {
            Page("SYNTHETIC Health Connect","Import") {
                HealthPendingImportPanel(state,run,false,"Health Connect","Reprendre","Importer et conserver",
                    resume={},confirm={confirmed=it.id},cancel={},details={})
            }
        }}
        compose.onNodeWithText("Conserver cet import partiel").performScrollTo().performClick()
        compose.runOnIdle {assertEquals(run.id,confirmed)}
    }
}
