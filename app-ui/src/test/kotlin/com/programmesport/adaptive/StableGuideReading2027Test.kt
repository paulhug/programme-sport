package com.programmesport.adaptive

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class StableGuideReading2027Test {
    @get:Rule val compose=createComposeRule()
    @Test fun asynchronousGrowthAndShrinkKeepTheParagraphAtTheSameReadingPosition() {
        var height by mutableStateOf(180)
        lateinit var scroll:ScrollState
        compose.setContent {MaterialTheme {
            scroll=rememberScrollState()
            Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                StableGuideReading2027(scroll,0f) {Box(Modifier.height(height.dp))}
                Spacer(Modifier.height(120.dp))
                Text("Consigne à conserver",Modifier.testTag("reading-anchor"))
                Spacer(Modifier.height(1600.dp))
            }
        }}
        compose.onNodeWithTag("reading-anchor").performScrollTo()
        compose.runOnIdle {scroll.dispatchRawDelta(with(compose.density) {300.dp.toPx()})}
        compose.waitForIdle()
        val before=compose.onNodeWithTag("reading-anchor").getUnclippedBoundsInRoot().top
        compose.runOnIdle {height=1100}
        compose.waitForIdle()
        val after=compose.onNodeWithTag("reading-anchor").getUnclippedBoundsInRoot().top
        assertEquals(before.value,after.value,1f)
        compose.onNodeWithTag("reading-anchor").performScrollTo().assertIsDisplayed()
        compose.runOnIdle {height=180}
        compose.waitForIdle()
        assertEquals(before.value,compose.onNodeWithTag("reading-anchor").getUnclippedBoundsInRoot().top.value,1f)
    }
}
