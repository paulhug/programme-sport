package com.programmesport.experience.ambition

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class ProofInspectionSceneTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L

    @Test fun aRealC3ProofKeepsTheCanonicalEventRevisionUntilInspection() {
        val p = pack.tests.single { it.id == "hang_max" }
        val test = TestResult("synthetic-proof", p.id, 40.0, now - 1000, true, true,
            context = "standardized", version = p.version, attempt = "synthetic-proof", seconds = 40.0,
            conditions = BenchmarkConditions("pronation", warmupDose = 1))
        val entry = Entry("actual-test-revision", test.id, "test", test.at, now, "UTC", Codec.json.encodeToString(test))
        val facts = AmbitionAdoption.facts(pack, listOf(entry), now)
        val selection = CapacitySelection("muscle.grip_endurance", scopeId = PathMethods.HANG_SCOPE,
            metric = p.metric, conditions = mapOf("protocol" to p.id, "protocol_version" to p.version,
                "load" to "bodyweight", "grip" to "pronation"))
        val spec = AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation.")
        val project = CheminProjector.project(spec, facts, mapOf("a0/muscle.grip_endurance" to selection))
        val scene = AmbitionScenes.atelier(spec, project, understandingConfirmed = true)
        val source = scene.state.rows.flatMap { it.sources }.single { it.kind == "test" && it.id == test.id }
        assertEquals(entry.id, source.revision)
        assertEquals(test.at, source.at)
        val content = ProofInspectionScenes.content(SourceRef(source.kind, source.id, source.revision, source.at), entry, pack)
        assertTrue(content.fields.any { it.labelFr == "Description des conditions" && it.valueFr == "pronation" })
        assertTrue(content.fields.none { it.labelFr.contains("Meilleur") || it.labelFr.contains("Niveau") })
    }

    @Test fun missingProtocolUnitsAndMissingActivityValuesRemainExplicitlyUnknown() {
        val test = TestResult("old-result", "missing-protocol", 12.34567, now, false, false, version = "missing-version")
        val entry = Entry("old-revision", test.id, "test", now, now, "UTC", Codec.json.encodeToString(test))
        val content = ProofInspectionScenes.content(SourceRef("test", test.id, entry.id, now), entry, pack)
        assertTrue(content.fields.any { it.valueFr == "12.34567 (unité absente de cette version du catalogue)" })
        val activity = Activity("synthetic-unknown-duration", "run", now, "UTC", sources = emptyList())
        val activityEntry = entry.copy(id = "activity-revision", entity = activity.id, kind = "activity", payload = Codec.json.encodeToString(activity))
        val activityContent = ProofInspectionScenes.content(SourceRef("activity", activity.id, activityEntry.id, now), activityEntry, pack)
        assertEquals("Inconnue", activityContent.fields.single { it.labelFr == "Durée enregistrée" }.valueFr)
        assertEquals("Inconnue", activityContent.fields.single { it.labelFr == "Distance enregistrée" }.valueFr)
    }
}
