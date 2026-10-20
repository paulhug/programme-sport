package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.outing.*
import java.time.Instant
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", fontScale = 2f, application = RecordingTestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RunningOpponentJourneyTest {
    @get:Rule val compose = createComposeRule()
    @Test fun chooseCorrectRestoreAndRemoveATargetWithoutCreatingAPerformance() {
        val app = ApplicationProvider.getApplicationContext<RecordingTestApplication>()
        var at = Instant.ofEpochMilli(System.currentTimeMillis() - 100_000)
        val runtime = OutdoorRecordingRuntime(app.outdoorRecording.store) { at }
        compose.repositoryFixture {
            app.repo.reset()
            runtime.start(OutdoorKind.RUN, "SYNTHETIC course", null, null, true, true)
            val origin = GeoPoint(48.0, 2.0)
            repeat(21) { n ->
                val p = RouteMath.destination(origin, n * 10.0, 90.0)
                runtime.accept(p.lat, p.lon, at, 3.0, 50.0)
                at = at.plusSeconds(5)
            }
            runtime.finish()
        }
        val id = runtime.state.value.metadata!!.id
        compose.setContent { MaterialTheme { Column(Modifier.verticalScroll(rememberScrollState())) { RunningOpponentPanel(runtime) } } }
        fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()
        click("Choisir ou modifier l’adversaire")
        compose.onNodeWithTag("running-opponent-target").performScrollTo().performClick()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText("Distance : 100 à 100 000 m",substring=true).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(compose.repositoryFixture { app.repo.current().none { it.kind==RunningOpponentEngine.KIND } })
        compose.onNodeWithText("Distance cible (mètres)").performScrollTo().performTextInput("1000")
        compose.onNodeWithText("Temps cible (minutes)").performScrollTo().performTextInput("8")
        compose.onNodeWithTag("running-opponent-target").performScrollTo().performClick()
        compose.waitUntil(20_000) { compose.repositoryFixture { app.repo.current().any { it.kind == RunningOpponentEngine.KIND } } }
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("running-opponent-reading").fetchSemanticsNodes().isNotEmpty() }
        click("Choisir ou modifier l’adversaire")
        compose.onNodeWithText("Distance cible (mètres)").assertTextContains("1000",substring=true)
        compose.onNodeWithText("Temps cible (minutes)").performScrollTo().performTextReplacement("9")
        compose.onNodeWithTag("running-opponent-target").performScrollTo().performClick()
        compose.waitUntil(20_000) {
            compose.repositoryFixture {
                Snapshot(app.repo.current(),true).values<RunningOpponent>(RunningOpponentEngine.KIND).singleOrNull()?.targetSeconds==540
            }
        }
        compose.repositoryFixture {
            val before = Snapshot(app.repo.current(), true)
            assertTrue(before.activities.isEmpty())
            val intent = before.values<RunningOpponent>(RunningOpponentEngine.KIND).single()
            assertEquals(id, intent.recordingId)
            assertEquals(540,intent.targetSeconds)
            val backup = Journal.inspect(Codec.json.encodeToString(app.repo.backup()))
            app.repo.reset(); app.repo.restore(backup); app.repo.restore(backup)
            assertEquals(listOf(intent), Snapshot(app.repo.current(), true).values<RunningOpponent>(RunningOpponentEngine.KIND))
        }
        click("Retirer l’adversaire")
        compose.waitUntil(20_000) { compose.repositoryFixture { app.repo.current().none { it.kind == RunningOpponentEngine.KIND } } }
        assertNotNull(runtime.store.loadRecording(id))
        assertTrue(compose.repositoryFixture { Snapshot(app.repo.current(), true).activities.isEmpty() })
    }
}
