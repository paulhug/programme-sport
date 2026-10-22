package com.programmesport.experience.programs

import com.programmesport.*
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class BatteryJournalBindingTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val zone = ZoneId.of("Europe/Paris")
    private fun battery() = AssessmentBattery("b", "SYNTHETIC", listOf(BatteryItem("one", "pullup_max", 1), BatteryItem("two", "plank_120", 2)), createdAt = now)
    private fun entry(kind: String, id: String, payload: String) = Entry("$kind-$id", id, kind, now, now, zone.id, payload)
    private fun read(score: TestResult? = null, linked: Boolean = false): BatteryInput2027 {
        val rows = mutableListOf(entry("assessment_battery", "b", Codec.json.encodeToString(battery())))
        if (score != null) rows += entry("test", score.id, Codec.json.encodeToString(score))
        if (linked) {
            // Une suppression a une tombe réelle ; un lien orphelin sans historique est refusé.
            if (score == null) rows += entry("test", "score", "null").copy(deleted = true)
            val link = BatteryResultLink("b", "one", "score", now - 120_000)
            rows += entry("battery_result_link", link.entity, Codec.json.encodeToString(link))
        }
        return requireNotNull(BatteryJournalBinding.read(pack, SportJournalSnapshot.fromCurrent(pack, rows), "b", now))
    }
    @Test fun unfinishedAndDeletedScoresNeverBecomeZeroOrSuccess() {
        val empty = Batteries.scene(read())
        assertTrue(empty.trials.none { it.state == TrialState.DONE })
        val deleted = Batteries.scene(read(linked = true))
        assertEquals(TrialState.RESULT_DELETED, deleted.trials.first().state)
        assertEquals("Résultat supprimé : épreuve à refaire.", deleted.reviews.first().missingFr)
        assertNull(deleted.reviews.first().valueFr)
    }
    @Test fun canonicalCorrectionIsReadOnceAndDoesNotFillTheOtherTrial() {
        val score = TestResult("score", "pullup_max", 5.0, now, true, true)
        assertEquals("5 répétitions", Batteries.scene(read(score, true)).reviews.first().valueFr)
        val corrected = Batteries.scene(read(score.copy(value = 8.0), true))
        assertEquals("8 répétitions", corrected.reviews.first().valueFr)
        assertEquals("Pas faite : ni échec, ni zéro.", corrected.reviews.last().missingFr)
    }
    @Test fun typedCauseControlsTheActionIndependentlyOfItsDiagnosticSentence() {
        val p = pack.tests.first { it.id == "pullup_max" }
        val c = BatteryCause(BatteryCauseCode.EASY_MARKER_MISSING, "SYNTHETIC phrase entièrement différente")
        val block = BatteryJournalBinding.blocker(c, p, zone, pack.tests)
        assertEquals(BatteryIntent.FirstMarkers(p.id), block.action)
        assertFalse(block.textFr.contains("SYNTHETIC"))
        val error = BatteryJournalBinding.blocker(BatteryCause(BatteryCauseCode.VERIFICATION_FAILED, "SYNTHETIC exception privée"), p, zone, pack.tests)
        assertEquals(BatteryBlock.CHECK_FAILED, error.kind)
        assertFalse(error.textFr.contains("exception"))
    }
    @Test fun theMirrorRoundTripPreservesOrderRestTargetsAndStatus() {
        val b = battery().copy(items = listOf(BatteryItem("two", "plank_120", 1), BatteryItem("one", "pullup_max", 2, 240,
            BatteryTarget("pullup_max", 8.0, false))), status = AssessmentBattery.Status.PARTIAL)
        assertEquals(b, BatteryJournalBinding.canonical(BatteryJournalBinding.model(b)))
    }
    @Test fun anUnknownProtocolCannotTurnAnExistingScoreIntoAnUnperformedTrial() {
        val b = battery().copy(items = listOf(BatteryItem("old", "removed-protocol", 1)))
        val score = TestResult("old-score", "removed-protocol", 7.0, now, true, true)
        val link = BatteryResultLink(b.id, "old", score.id, now)
        val snapshot = SportJournalSnapshot.fromCurrent(pack, listOf(
            entry("assessment_battery", b.id, Codec.json.encodeToString(b)),
            entry("test", score.id, Codec.json.encodeToString(score)),
            entry("battery_result_link", link.entity, Codec.json.encodeToString(link))))
        val input = requireNotNull(BatteryJournalBinding.read(pack, snapshot, b.id, now))
        val scene = Batteries.scene(input)
        assertEquals(TrialState.NOT_IN_CATALOG, scene.trials.single().state)
        assertEquals("Résultat enregistré et conservé ; protocole indisponible dans le catalogue.", scene.reviews.single().missingFr)
        assertNull(scene.reviews.single().valueFr) // L'unité absente ne se fabrique pas.
        assertEquals(score, snapshot.tests.single())
    }
    @Test fun targetsDoNotCrashOnOverflowOrInventAValue() {
        val run = pack.tests.first { it.guided?.mode == BenchmarkMode.RUN_TIME }
        assertNull(BatteryForm.parseTarget(run, "999999999999999999999999999:00"))
        assertNull(BatteryForm.parseTarget(run, "9223372036854775807:00:00"))
        assertEquals(1500.0, BatteryForm.parseTarget(run, "25:00")!!, 0.0)
        val duplicate = BatteryDraft("SYNTHETIC", listOf(TrialDraft(run.id), TrialDraft(run.id, 240)))
        assertFalse(BatteryForm.check(duplicate, pack.tests).ok)
    }
}
