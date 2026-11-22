package com.programmesport.adaptive

import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.training.SessionPreviewAuthority
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Audit du 21/11 : un tour d'Assistant entre l'aperçu et le départ ne rend plus la séance non démarrable. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class SessionPreviewAssistantTurnTest {
    private fun entry(id: String, kind: String) = Entry(id, id, kind, 1L, 1L, "UTC", "{}")

    @Test fun anAssistantTurnDoesNotStaleTheSessionPreviewButASportFactDoes() {
        val vm = AppModel(ApplicationProvider.getApplicationContext())
        val plan = Plan("SYNTHETIC-plan", "Prise de repères", "strength", emptyList())
        val zone = ZoneId.of("UTC"); val now = 1_800_000_000_000L; val digest = "0".repeat(64)
        val before = listOf(entry("a1", "activity"), entry("s1", "settings"))
        val review = SessionPreviewAuthority.capture(plan, vm.previewHeadIds(before), now, zone, digest, 0)
        val afterChat = before + entry("t1", "assistant_turn")
        assertTrue("un tour d'Assistant ne périme pas l'aperçu",
            SessionPreviewAuthority.isCurrent(review, plan, vm.previewHeadIds(afterChat), now, zone, digest, 0))
        val afterActivity = before + entry("a2", "activity")
        assertFalse("une nouvelle activité, si",
            SessionPreviewAuthority.isCurrent(review, plan, vm.previewHeadIds(afterActivity), now, zone, digest, 0))
    }

    @Test fun anOutdoorProofOrLinkWrittenAfterThePreviewDoesNotStaleIt() {
        val vm = AppModel(ApplicationProvider.getApplicationContext())
        val plan = Plan("SYNTHETIC-plan", "Prise de repères", "strength", emptyList())
        val zone = ZoneId.of("UTC"); val now = 1_800_000_000_000L; val digest = "0".repeat(64)
        val dashboard = listOf(entry("a1", "activity"))
        val review = SessionPreviewAuthority.capture(plan, vm.previewHeadIds(dashboard), now, zone, digest, 0)
        // Le départ relit le journal complet, avec les preuves que le tableau de bord n'affiche jamais.
        val journal = dashboard + entry("r1", "raw_activity") + entry("l1", "outdoor_activity_link") + entry("p1", "route")
        assertTrue(SessionPreviewAuthority.isCurrent(review, plan, vm.previewHeadIds(journal), now, zone, digest, 0))
    }
}
