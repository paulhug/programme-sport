package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthDenseSearchJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val zone=ZoneId.systemDefault()
    private val today=LocalDate.now(zone)
    private fun record(id:Int,day:LocalDate,value:Int)=EpisodeFixtures.record(id,"OxygenSaturationRecord",buildJsonObject {
        put("percentage",buildJsonObject {put("value",value);put("unit","%")})
    }).copy(time=MeasureTime(day.atTime(9,0).atZone(zone).toInstant().plusSeconds(id%2000L).toString()))
    private fun waitTag(tag:String)=compose.awaitOrDump(tag,30_000) {compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
    private fun tap(tag:String)=compose.onNodeWithTag(tag).performScrollTo().performClick()
    @Test fun denseSearchOpensAnExactRecentOriginalAndReturnsToTheUnchangedQuery() {
        val db=SyntheticHealthDatabase();val data=db.data
        val last=record(3000,today.minusDays(1),99)
        val raws=(0 until 2001).map {record(it,today.minusYears(6),97)}+last
        data.confirm(EpisodeFixtures.put(data,raws).id,true)
        try {
            compose.setContent {MaterialTheme(colorScheme=sportColors(false),typography=SportTypography,shapes=SportShapes) {
                Health2027({}, {}, {_,_->},data,clock={today.atTime(12,0).atZone(zone).toInstant()})
            }}
            waitTag("health-global-search")
            compose.onNodeWithTag("health-global-search").performTextReplacement("saturation")
            waitTag("health-search-metric")
            compose.onNodeWithTag("health-search-metric").assertTextContains("2002 mesures",substring=true)
            tap("health-search-metric");waitTag("health-period-DAY");tap("health-period-DAY")
            waitTag("health-find-max");tap("health-find-max");waitTag("health-readout")
            compose.onNodeWithTag("health-readout").assertTextContains("99",substring=true)
            tap("health-point-evidence")
            compose.awaitOrDump("original exact") {compose.onAllNodesWithText("Fermer").fetchSemanticsNodes().isNotEmpty()}
            assertEquals(last,data.source(data.current(today.minusDays(1).atStartOfDay(zone).toInstant(),today.atStartOfDay(zone).toInstant()).records.single().revision)!!.raw)
            compose.onNodeWithText("Fermer").performClick();tap("health-back");waitTag("health-search-metric")
            compose.onNodeWithTag("health-global-search").assertTextContains("saturation")
            compose.onNodeWithTag("health-search-metric").assertTextContains("2002 mesures",substring=true)
        } finally {db.helper.close()}
    }
    @Test fun everySourceRemainsReachableBeyondTheFormerSilentFortyRowCutoff() {
        val db=SyntheticHealthDatabase();val data=db.data
        val raws=(0 until 45).map {i -> record(i,today.minusYears(6),97).let {
            it.copy(provenance=it.provenance.copy(application="SYNTHETIC_SOURCE_$i"))
        }}
        data.confirm(EpisodeFixtures.put(data,raws).id,true)
        try {
            compose.setContent {MaterialTheme(colorScheme=sportColors(false),typography=SportTypography,shapes=SportShapes) {
                Health2027({}, {}, {_,_->},data,clock={today.atTime(12,0).atZone(zone).toInstant()})
            }}
            waitTag("health-global-search")
            compose.onNodeWithTag("health-global-search").performTextReplacement("saturation")
            waitTag("health-search-more-metrics")
            compose.onAllNodesWithTag("health-search-metric").assertCountEquals(40)
            tap("health-search-more-metrics")
            compose.onAllNodesWithTag("health-search-metric").assertCountEquals(45)
            compose.onNodeWithTag("health-search-more-metrics").assertDoesNotExist()
            compose.onAllNodesWithTag("health-search-metric").onLast().performScrollTo().performClick()
            waitTag("health-find-max");tap("health-find-max");tap("health-point-evidence")
            compose.awaitOrDump("source au-delà du quarantième résultat") {compose.onAllNodesWithText("Fermer").fetchSemanticsNodes().isNotEmpty()}
            assertEquals(45,data.current(today.minusYears(6).atStartOfDay(zone).toInstant(),today.minusYears(6).plusDays(1).atStartOfDay(zone).toInstant()).records.size)
        } finally {db.helper.close()}
    }

}
