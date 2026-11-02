package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class HeldPathLifecycleTest {
    @Test fun keepingTheHeldDocumentDoesNotHideAnExplicitLaterPainResolution() {
        val pack = ContentPack.load()
        val now = 1_800_000_000_000L
        val protocol = pack.tests.single { it.id == "hang_max" }
        val ambition = AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation.")
        val selections = mapOf("a0/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance",
            scopeId = PathMethods.HANG_SCOPE, metric = protocol.metric, conditions = mapOf("protocol" to protocol.id,
                "protocol_version" to protocol.version, "grip" to "pronation", "load" to "bodyweight")))
        val test = TestResult("synthetic-hang", protocol.id, 40.0, now - 86_400_000L, true, true,
            context = "standardized", version = protocol.version, attempt = "synthetic-hang",
            conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0)
        fun entry(kind: String, id: String, payload: String) = Entry("head-$kind-$id", id, kind, now - 1000, now - 1000, "UTC", payload)
        val baselineHeads = listOf(
            entry("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }))),
            entry("equipment", "pullbar", Codec.json.encodeToString(pack.equipment.single { it.id == "pullbar" }.copy(confirmed = true))),
            entry("test", test.id, Codec.json.encodeToString(test)))
        val baseline = AmbitionAdoption.facts(pack, baselineHeads, now)
        val held = CheminProjector.project(ambition, baseline, selections)
        assertTrue(held.sessions.isNotEmpty())
        val pain = Pain("synthetic-pain", "shoulder", "right", 3, now + 1000, "declared", setOf("no_heavy"))
        val painHead = Entry("active-pain-head", pain.id, "pain", pain.at, now + 1000, "UTC", Codec.json.encodeToString(pain))
        val active = AmbitionAdoption.facts(pack, baselineHeads + painHead, now + 1000)
        val safety = PathRevisionEngine.evaluate(held, baseline.journal, active, selections)!!
        assertEquals(PathRevisionKind.SAFETY_HOLD, safety.decision)
        // KEEP preserves the original document AND baseline. It never treats the active pain as absent.
        assertSame(held, safety.current)
        assertTrue(baseline.journal.input.pain.isEmpty())
        val resolvedHead = painHead.copy(id = "resolved-pain-head", recorded = now + 2000,
            supersedes = painHead.id, payload = Codec.json.encodeToString(pain.copy(status = "resolved")))
        val resolved = AmbitionAdoption.facts(pack, baselineHeads + resolvedHead, now + 2000)
        val assessment = PathRevisionEngine.assess(held, baseline.journal, resolved, selections)
        assertEquals(assessment.reasonsFr.toString(), PathRevisionKind.REVIEW, assessment.kind)
        val review = assessment.proposal!!
        assertSame(held, review.current)
        val cause = review.causes.single { it.kind == RevisionChangeKind.PAIN_RESOLVED }
        assertEquals(resolvedHead.recorded, cause.at)
        assertEquals(resolvedHead.id, cause.references.single().revision)
        assertTrue(review.needsConfirmation)
        assertFalse(review.writes)
        assertTrue(cause.natureFr.contains("jamais automatique"))
    }
}
