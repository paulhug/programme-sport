package com.programmesport.adaptive

import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V2InteractionsTest {
    @get:Rule val compose = createComposeRule()
    @org.junit.After fun restoreSettings() {
        RuntimeEnvironment.setFontScale(1f)
        Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }
    @Test fun largeTypeNavigationAndMetricUnitsFitInBothThemesAndChartGapsRemainInspectable() {
        RuntimeEnvironment.setFontScale(1.3f)
        var dark by mutableStateOf(false)
        var selected by mutableStateOf<ProductChartPoint?>(null)
        val points = listOf(
            ProductChartPoint("first", "10:00", 62.0, "62 bpm", 0L),
            ProductChartPoint("gap", "11:00", null, "Donnée absente", 3600000L),
            ProductChartPoint("last", "12:00", 84.0, "84 bpm", 7200000L),
        )
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Metric("7 h 42", "min renseignées", modifier = Modifier.weight(1f))
                        Metric("4:35", "/km", modifier = Modifier.weight(1f))
                    }
                    ProductChart(points, "bpm", onInspect = { selected = it })
                    Dock2027(listOf(Space2027(0, "Jour", SportIcons.Today, Universe.TODAY, "today"),
                        Space2027(5, "Entraîner", SportIcons.Library, Universe.TRAINING, "training"),
                        Space2027(3, "Explorer", SportIcons.Routes, Universe.OUTDOOR, "map"),
                        Space2027(6, "Corps", SportIcons.Body, Universe.HEALTH, "health")), 0, {}, OrbState.Start, {})
                }
                }
            }
        }
        fun checkText(tag: String) {
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertTrue(layouts.isNotEmpty())
            assertTrue(layouts.all { !it.didOverflowHeight && (0 until it.lineCount).all { line ->
                !it.isLineEllipsized(line) && it.getLineRight(line) <= it.size.width + 1f
            } })
        }
        listOf(false, true).forEach { theme ->
            compose.runOnIdle { dark = theme }
            listOf("nav-today", "nav-training", "nav-health", "nav-map").forEach(::checkText)
            compose.onNodeWithTag("product-chart").performTouchInput { click(center) }
            compose.runOnIdle { assertEquals("gap", selected?.id); assertNull(selected?.value) }
            compose.onNodeWithTag("product-chart-inspected").assertTextContains("Donnée absente", substring = true)
            val output = File("build/screenshots/v2-interactions-${if (theme) "dark" else "light"}-SYNTHETIC.png")
            output.parentFile!!.mkdirs()
            output.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        compose.onNodeWithTag("product-chart").performTouchInput { swipeLeft() }
        compose.runOnIdle { assertNotNull(selected); assertTrue(selected!!.id in points.map { it.id }) }
    }

    @Test fun systemAnimationSettingIsObservedWhileTheScreenIsOpen() {
        Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        lateinit var resolver: android.content.ContentResolver
        var enabled: Boolean? = null
        compose.setContent {
            resolver = androidx.compose.ui.platform.LocalContext.current.contentResolver
            enabled = rememberSportMotion()
        }
        compose.runOnIdle { assertEquals(true, enabled) }
        compose.runOnIdle {
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
            // Robolectric's Settings shadow omits the provider notification delivered by Android.
            resolver.notifyChange(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), null)
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        compose.waitUntil(5000) { enabled == false }
    }
}
