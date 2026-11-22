package com.programmesport.adaptive

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProductRowOverflowFadeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun theClippedEdgeFadesAndTheLastFilterRemainsReadableAndSelectable() {
        lateinit var scroll: ScrollState
        var selected = ""
        compose.setContent {
            MaterialTheme {
                scroll = rememberScrollState()
                Box(Modifier.width(240.dp).background(Color.White).testTag("filter-viewport")) {
                    Row(Modifier.fillMaxWidth().rightOverflowFade(scroll).horizontalScroll(scroll),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Toutes", "Course", "CrossFit").forEach { label ->
                            Box(Modifier.size(160.dp, 48.dp).background(Color.Black).clickable { selected = label },
                                contentAlignment = Alignment.Center) { Text(label, color = Color.White) }
                        }
                    }
                }
            }
        }
        compose.runOnIdle { assertTrue(scroll.canScrollForward) }
        val clipped = compose.onNodeWithTag("filter-viewport").captureToImage().toPixelMap()
        assertTrue("The clipped edge should reveal the page beneath it", clipped[clipped.width - 2, 2].red > .85f)
        assertTrue("The row body should remain opaque", clipped[clipped.width / 2, 2].red < .1f)
        compose.runOnIdle { runBlocking { scroll.scrollTo(scroll.maxValue) } }
        compose.runOnIdle { assertFalse(scroll.canScrollForward) }
        val end = compose.onNodeWithTag("filter-viewport").captureToImage().toPixelMap()
        assertTrue("The final filter should lose the fade at the end", end[end.width - 2, 2].red < .1f)
        compose.onNodeWithText("CrossFit").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("CrossFit", selected) }
    }
}
