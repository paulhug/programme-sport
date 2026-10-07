package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.healtharchive.*
import kotlinx.serialization.json.*
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthSleepV2InteractionTest {
    @get:Rule val compose = createComposeRule()
    @Test fun touchingAReceivedSleepPhaseOpensItsActualIntervalAndSource() {
        val start = EpisodeFixtures.t
        val end = start.plusSeconds(7200)
        val raw = EpisodeFixtures.record(1, "SleepType", buildJsonObject {
            putJsonArray("SESSIONS") { add(buildJsonObject {
                put("startTime", start.toString()); put("endTime", end.toString())
                putJsonArray("stages") { listOf("LIGHT", "DEEP").forEachIndexed { index, stage -> add(buildJsonObject {
                    put("stage", stage); put("startTime", start.plusSeconds(index * 3600L).toString())
                    put("endTime", start.plusSeconds((index + 1) * 3600L).toString())
                }) } }
            }) }
        }).copy(time = MeasureTime(start.toString(), end.toString()))
        val episode = HealthEpisodes.build(listOf(VersionedHealthRecord("sleep-original", raw))).single { it.kind == HealthEpisodeKind.SLEEP }
        var opened: String? = null
        compose.setContent { MaterialTheme { SamsungEpisodeDetail(episode, { opened = it }) {} } }
        compose.waitUntil(20000) { compose.onAllNodesWithTag("samsung-sleep-timeline").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("samsung-sleep-timeline").performScrollTo().performTouchInput {
            click(Offset(width * .25f, height * 2.5f / 4f))
        }
        compose.onNodeWithText("Phase inspectée", ignoreCase = true).performScrollTo().assertExists()
        val capture = File("build/screenshots/v2-sleep-phase-SYNTHETIC.png"); capture.parentFile!!.mkdirs()
        capture.outputStream().use { compose.onNode(isDialog()).captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        compose.onNodeWithText("Source de cette phase").performScrollTo().performClick()
        assertEquals("sleep-original", opened)
        assertEquals(raw, episode.seeds.single().raw)
    }
}
