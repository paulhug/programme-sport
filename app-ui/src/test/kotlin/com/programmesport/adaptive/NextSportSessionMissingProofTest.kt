package com.programmesport.adaptive

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.training.NextSportSessionStart
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real AppModel/repository and recreated volatile owner, not a claimed Android process-death test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class NextSportSessionMissingProofTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aRestoredPlanCannotStartAfterItsVolatilePreviewOwnerIsRecreated() {
        compose.setContent { Text("SYNTHETIC next-session proof recovery") }
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val first = AppModel(app)
        val firstOwner = ViewModelStore().apply { put("original-preview", first) }
        val secondOwner = ViewModelStore()
        try {
            compose.awaitOrDump("initial owner loaded") { first.state.value.loaded && !first.busy.value }
            val now = System.currentTimeMillis()
            val source = Session("synthetic-missing-proof-source", Plan("synthetic-source", "Force", "strength", emptyList()),
                now - 3_600_000, null, stage = Stage.COMPLETE, finished = now - 1_800_000)
            compose.repositoryFixture {
                first.repo.reset()
                first.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC")), now)
                first.repo.put("session", source.id, Codec.json.encodeToString(source), source.started)
            }
            val snapshot = compose.repositoryFixture { Snapshot(first.repo.current(), true) }
            val proposal = NextSportSession.propose(first.pack, snapshot.input(first.pack), now, 45,
                NextSportSession.kindOf(source), snapshot.tests, NextSportSession.observedMinutes(source))
            assertTrue("The restored preview must originate in a real accepted solver proposal", proposal.accepted)
            val shown = NextSportSessionStart.identify(requireNotNull(proposal.plan), NextSportSession.kindOf(source), 45, now)
            val encoded = Codec.json.encodeToString(shown)
            val before = compose.repositoryFixture { first.repo.backup().entries }
            compose.runOnIdle {
                first.prepareNextSportSessionPreview(source, 45, shown, actionVisibleHeads(snapshot.entries).toSet())
            }
            assertEquals(before, compose.repositoryFixture { first.repo.backup().entries })
            compose.runOnIdle { firstOwner.clear() }
            val recreated = AppModel(app)
            secondOwner.put("recreated-preview", recreated)
            compose.awaitOrDump("recreated owner loaded") { recreated.state.value.loaded && !recreated.busy.value }
            val restored = Codec.json.decodeFromString<Plan>(encoded)
            assertEquals(shown, restored)
            var refusal: String? = null
            var started = false
            compose.runOnIdle {
                recreated.start(restored, onError = { refusal = it }, onSaved = { started = true })
            }
            compose.awaitOrDump("missing preview proof explicitly refused") { !recreated.busy.value && refusal != null }
            assertEquals("Rouvre le bilan pour relire cette proposition avant de commencer.", refusal)
            assertFalse(started)
            assertEquals(before, compose.repositoryFixture { recreated.repo.backup().entries })
            assertEquals(listOf(source), compose.repositoryFixture { Snapshot(recreated.repo.current(), true).sessions })
            assertFalse(compose.repositoryFixture { Snapshot(recreated.repo.current(), true).input(recreated.pack).live })
        } finally {
            compose.runOnIdle { firstOwner.clear(); secondOwner.clear() }
        }
    }
}
