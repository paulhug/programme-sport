package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class ConstraintRevisionProvenanceTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val spec = AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation.")
    private val settings = Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 })
    private val bar = pack.equipment.single { it.id == "pullbar" }.copy(confirmed = true)
    private val p = pack.tests.single { it.id == "hang_max" }
    private val selections = mapOf("a0/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance",
        scopeId = PathMethods.HANG_SCOPE, metric = p.metric, conditions = mapOf("protocol" to p.id,
            "protocol_version" to p.version, "grip" to "pronation", "load" to "bodyweight")))
    private fun head(kind: String, id: String, payload: String) = Entry("head-$kind-$id", id, kind,
        now - 5000, now - 4000, "UTC", payload)
    private val heads get() = listOf(head("settings", "preferences", Codec.json.encodeToString(settings)),
        head("equipment", bar.id, Codec.json.encodeToString(bar)),
        head("test", "synthetic-hang", Codec.json.encodeToString(TestResult("synthetic-hang", p.id, 40.0,
            now - 5000, true, true, context = "standardized", version = p.version, attempt = "synthetic-hang",
            conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0))))
    private fun proposal(kind: String, id: String, payload: String): Pair<PathRevisionProposal, Entry> {
        val before = AmbitionAdoption.facts(pack, heads, now)
        val old = heads.singleOrNull { it.kind == kind && it.entity == id }
        val changed = Entry("real-amended-$kind-head", id, kind, old?.at ?: now - 3000, now + 1000,
            "UTC", payload, supersedes = old?.id)
        val after = AmbitionAdoption.facts(pack, heads.filterNot { it.kind == kind && it.entity == id } + changed, now + 2000)
        val held = CheminProjector.project(spec, before, selections)
        val assessed = PathRevisionEngine.assess(held, before.journal, after, selections)
        assertEquals(assessed.reasonsFr.toString(), PathRevisionKind.RECOMPOSE, assessed.kind)
        return requireNotNull(assessed.proposal) { assessed.criticFindings.toString() } to changed
    }
    private fun check(proposal: PathRevisionProposal, head: Entry, kind: RevisionChangeKind) {
        val cause = proposal.causes.single { it.kind == kind }
        assertEquals(head.recorded, cause.at)
        assertEquals(SourceRef(head.kind, head.entity, head.id, head.recorded), cause.references.single())
    }

    @Test fun aBudgetChangePointsToItsActualSettingsHeadAndRecordedDate() {
        val (p, h) = proposal("settings", "preferences", Codec.json.encodeToString(settings.copy(weeklyMinutes = (1..7).associateWith { 170 })))
        check(p, h, RevisionChangeKind.AVAILABILITY_CHANGED)
    }

    @Test fun anEquipmentChangePointsToItsActualEquipmentHeadAndRecordedDate() {
        val (p, h) = proposal("equipment", bar.id, Codec.json.encodeToString(bar.copy(confirmed = false)))
        check(p, h, RevisionChangeKind.AVAILABILITY_CHANGED)
    }

    @Test fun anEngagementUsesItsCanonicalKindAndEditDateInsteadOfItsOccurrenceDate() {
        val engagement = SportEngagement("synthetic-course", "Séance déclarée", "run", SportEngagement.Recurrence.RECURRENT,
            dayIso = 2, startMinute = 12 * 60, minutes = 30, zoneId = "UTC", fromAt = now - 20_000)
        val (p, h) = proposal("sport_engagement", engagement.id, Codec.json.encodeToString(engagement))
        check(p, h, RevisionChangeKind.ENGAGEMENT_CHANGED)
    }
}
