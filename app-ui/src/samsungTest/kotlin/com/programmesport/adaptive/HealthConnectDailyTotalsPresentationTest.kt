package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SYNTHETIC values only: real store and existing Health2027, no SDK/phone/reference-data copy. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthConnectDailyTotalsPresentationTest {
    @get:Rule val compose=createComposeRule()
    private val zone=ZoneId.systemDefault()
    private val day=LocalDate.of(2026,10,2)
    private val readAt=day.atTime(11,0).atZone(zone).toInstant()
    private fun slice(id:String,minute:Int,count:Int)=RawHealthRecord(
        RecordKey("health_connect","StepsRecord",id),
        MeasureTime(day.atTime(8,minute).atZone(zone).toInstant().toString(),day.atTime(8,minute+5).atZone(zone).toInstant().toString()),
        Provenance("synthetic.health.provider",sdkVersion="SYNTHETIC"),readAt.toString(),
        buildJsonObject {putJsonObject("count") {put("value",count);put("unit","count")}})
    private fun total(type:String,value:Double?,unit:String,at:Instant=readAt,on:LocalDate=day)=
        HealthConnectDailyTotal(type,on.toString(),zone.id,value,unit,at.toString())
    private fun show(data:HealthDataStore)=compose.setContent {
        MaterialTheme(colorScheme=sportColors(false),typography=SportTypography,shapes=SportShapes) {
            Health2027({}, {}, {_,_->},data,clock={day.atTime(12,0).atZone(zone).toInstant()})
        }
    }
    private fun normalized(text:String)=text.replace('\u00a0',' ').replace('\u202f',' ')
    private fun waitText(value:String)=compose.awaitOrDump("Persisted SDK daily total: $value",20_000) {
        compose.onAllNodes(SemanticsMatcher("normalized text $value") {node->
            node.config.getOrNull(SemanticsProperties.Text)?.any {normalized(it.text).contains(value)}==true
        }).fetchSemanticsNodes().isNotEmpty()
    }
    private fun seed(data:HealthDataStore):List<RawHealthRecord> {
        val raw=listOf(slice("SYNTHETIC-slice-A",0,1000),slice("SYNTHETIC-slice-B",5,800))
        data.confirm(EpisodeFixtures.put(data,raw).id,true)
        return raw
    }
    @Test fun homeUsesPersistedProviderTotalsInsteadOfAddingTheRawMinuteSlicesAndResyncReplacesTheOpenDay() {
        val db=SyntheticHealthDatabase();val data=db.data
        val originals=seed(data)
        data.putHealthConnectDailyTotals(listOf(total("StepsRecord",3840.0,"count"),total("DistanceRecord",7200.0,"m"),
            total("ActiveCaloriesBurnedRecord",91.0,"kcal"),total("TotalCaloriesBurnedRecord",1500.0,"kcal")))
        try {
            show(data)
            // Before the UI patch the existing movement view shows received raw slices (1800),
            // although the real persisted provider aggregate differs. This is the causal RED.
            waitText("3 840 pas")
            waitText("7,2 km");waitText("91 kcal");waitText("1 500 kcal")
            waitText("Journée en cours")
            compose.runOnIdle {data.putHealthConnectDailyTotals(listOf(total("StepsRecord",3900.0,"count",readAt.plusSeconds(1800))))}
            waitText("3 900 pas")
            compose.onNodeWithTag("health-hc-total-StepsRecord").assert(SemanticsMatcher("The open day was replaced, never added") {node->
                node.config.getOrNull(SemanticsProperties.Text)?.singleOrNull()?.text?.let(::normalized)=="3 900 pas"
            })
            assertEquals(originals,data.current(day.atStartOfDay(zone).toInstant(),day.plusDays(1).atStartOfDay(zone).toInstant()).records.map {it.raw})
        } finally {db.helper.close()}
    }
    @Test fun anExplicitZeroRemainsKnownButAnAbsentOrNullDayNeverBecomesZero() {
        val db=SyntheticHealthDatabase();val data=db.data
        seed(data)
        data.putHealthConnectDailyTotals(listOf(total("StepsRecord",3840.0,"count"),total("DistanceRecord",0.0,"m"),
            total("StepsRecord",null,"count",on=day.minusDays(1))))
        try {
            show(data);waitText("3 840 pas");waitText("0 km")
            compose.onNodeWithTag("health-hc-total-previous").performScrollTo().performClick()
            compose.awaitOrDump("A missing local day is unknown, not zero",20_000) {
                compose.onAllNodesWithTag("health-hc-total-StepsRecord").fetchSemanticsNodes().any {node->
                    node.config.getOrNull(SemanticsProperties.Text)?.any {it.text=="Non reçu"}==true
                }
            }
            compose.onNodeWithTag("health-hc-total-StepsRecord").assertTextEquals("Non reçu")
            compose.onNodeWithTag("health-hc-total-DistanceRecord").assertTextEquals("Non reçu")
            compose.onNodeWithTag("health-hc-total-ActiveCaloriesBurnedRecord").assertTextEquals("Non reçu")
            compose.onNodeWithTag("health-hc-total-TotalCaloriesBurnedRecord").assertTextEquals("Non reçu")
        } finally {db.helper.close()}
    }
}
