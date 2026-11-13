package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.healtharchive.*
import java.time.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real persisted daily receipts and unchanged Health2027 UI. No provider permission/read
 * is needed to keep an older receipt's partial status; no S25 timing/device claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthDailyPartialReceiptJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val zone=ZoneId.systemDefault()
    private val day=LocalDate.of(2026,10,2)
    private val beforeEnd=day.atTime(11,0).atZone(zone).toInstant()
    private val afterEnd=day.plusDays(1).atTime(4,0).atZone(zone).toInstant()
    private fun row(type:String,value:Double?,unit:String,at:Instant=beforeEnd,on:LocalDate=day,z:ZoneId=zone)=
        HealthConnectDailyTotal(type,on.toString(),z.id,value,unit,at.toString())
    private fun waitTag(tag:String)=compose.awaitOrDump(tag,30_000) {compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
    @Test fun yesterdayReceiptKeepsPerFamilyPartialStatusWhenAnotherFamilyHasANewerClosedDayRead() {
        val db=SyntheticHealthDatabase();val data=db.data
        data.putHealthConnectDailyTotals(listOf(row("StepsRecord",0.0,"count"),row("DistanceRecord",1250.0,"m"),
            row("ActiveCaloriesBurnedRecord",40.0,"kcal",afterEnd),
            row("StepsRecord",7.0,"count",day.plusDays(1).atTime(10,0).atZone(zone).toInstant(),on=day.plusDays(1))))
        try {
            compose.setContent {MaterialTheme {
                Health2027({}, {}, {_,_->},data,clock={day.plusDays(1).atTime(12,0).atZone(zone).toInstant()})
            }}
            waitTag("health-hc-total-previous")
            compose.onNodeWithTag("health-hc-total-previous").performScrollTo().performClick()
            compose.awaitOrDump("Old receipt is selected",30_000) {
                compose.onAllNodes(hasTestTag("health-hc-total-StepsRecord") and hasText("0 pas")).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("health-hc-total-StepsRecord").assertTextEquals("0 pas")
            compose.onNodeWithText("Distance · total partiel").assertExists()
            compose.onNodeWithText("Énergie active · total partiel").assertDoesNotExist()
            compose.onAllNodesWithText("Journée en cours",substring=true).assertCountEquals(0)
            val stored=data.healthConnectDailyTotals(day,day.plusDays(1),zone)
            assertEquals(beforeEnd.toString(),stored.single {it.type=="StepsRecord"}.readAt)
            assertEquals(afterEnd.toString(),stored.single {it.type=="ActiveCaloriesBurnedRecord"}.readAt)
        } finally {db.helper.close()}
    }
    @Test fun explicitClosedDayRereadReplacesThePartialLabelWithoutAddingTheValue() {
        val db=SyntheticHealthDatabase();val data=db.data
        data.putHealthConnectDailyTotals(listOf(row("StepsRecord",5.0,"count")))
        try {
            val old=HealthConnectDailyPresentation.labels(data.healthConnectDailyTotals(day,day.plusDays(1),zone),day,zone)
            assertEquals("Pas · total partiel",old.first().first);assertEquals("5 pas",old.first().second)
            data.putHealthConnectDailyTotals(listOf(row("StepsRecord",7.0,"count",afterEnd)))
            val actual=HealthConnectDailyPresentation.labels(data.healthConnectDailyTotals(day,day.plusDays(1),zone),day,zone)
            assertEquals("Pas",actual.first().first);assertEquals("7 pas",actual.first().second)
            assertEquals(1,data.healthConnectDailyTotals(day,day.plusDays(1),zone).size)
            data.putHealthConnectDailyTotals(listOf(row("StepsRecord",null,"count",afterEnd.plusSeconds(1))))
            val absent=HealthConnectDailyPresentation.labels(data.healthConnectDailyTotals(day,day.plusDays(1),zone),day,zone)
            assertEquals("Pas",absent.first().first);assertEquals("Non reçu",absent.first().second)
        } finally {db.helper.close()}
    }
    @Test fun civilDayEndUsesDstAndDoesNotApplyAnotherZonesReceipt() {
        val paris=ZoneId.of("Europe/Paris")
        for(date in listOf(LocalDate.of(2026,3,29),LocalDate.of(2026,10,25))) {
            val end=date.plusDays(1).atStartOfDay(paris).toInstant()
            val partial=row("StepsRecord",0.0,"count",end.minusNanos(1),date,paris)
            assertEquals("Pas · total partiel",HealthConnectDailyPresentation.labels(listOf(partial),date,paris).first().first)
            val closed=partial.copy(readAt=end.toString())
            assertEquals("Pas",HealthConnectDailyPresentation.labels(listOf(closed),date,paris).first().first)
            val other=HealthConnectDailyPresentation.labels(listOf(partial),date,ZoneId.of("America/New_York"))
            assertTrue(other.all {it.second=="Non reçu"})
            assertTrue(other.none {it.first.contains("partiel")})
        }
    }
}
