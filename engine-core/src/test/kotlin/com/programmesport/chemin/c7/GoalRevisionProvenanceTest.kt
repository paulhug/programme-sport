package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class GoalRevisionProvenanceTest {
    @Test fun configurationOnlyAndRenamedGoalsCarryTheActualNewCanonicalHeadAndDate() {
        val pack = ContentPack.load()
        val now = 1_800_000_000_000L
        val p = pack.tests.single { it.id == "hang_max" }
        val phrase = "Je veux tenir un dead hang de 60 secondes en pronation."
        val spec = AmbitionUnderstanding.understand(phrase)
        val choice = AmbitionProtocolChoice("a0/muscle.grip_endurance", p.id, p.version,
            mapOf("load" to "bodyweight", "grip" to "pronation"))
        val configuration = AmbitionProtocols.configure(phrase, pack, listOf(choice))
        val goal = Goal("ambition-00000000-0000-0000-0000-000000000001", phrase, null, "free", null, "", 1.0, null,
            GoalStatus.ACTIVE, now - 5000, now - 5000, ambitionConfiguration = configuration)
        val test = TestResult("synthetic-hang", p.id, 40.0, now - 86_400_000L, true, true,
            context = "standardized", version = p.version, attempt = "synthetic-hang",
            conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0)
        fun entry(kind: String, id: String, payload: String) = Entry("head-$kind-$id", id, kind,
            now - 5000, now - 1000, "UTC", payload)
        val goalHead = entry("goal", goal.id, Codec.json.encodeToString(goal))
        val heads = listOf(goalHead,
            entry("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }))),
            entry("equipment", "pullbar", Codec.json.encodeToString(pack.equipment.single { it.id == "pullbar" }.copy(confirmed = true))),
            entry("test", test.id, Codec.json.encodeToString(test)))
        val before = AmbitionAdoption.facts(pack, heads, now)
        val held = CheminProjector.project(spec, before, AmbitionProtocols.selections(phrase, pack, configuration))
        assertTrue(held.sessions.isNotEmpty())
        val changedConfiguration = AmbitionProtocols.configure(phrase, pack, listOf(choice.copy(conditions = choice.conditions + ("grip" to "supination"))))
        val renamedPhrase = "Je veux tenir un dead hang de 90 secondes en pronation."
        listOf(goal.copy(ambitionConfiguration = changedConfiguration, modified = now),
            goal.copy(name = renamedPhrase, ambitionConfiguration = null, modified = now)).forEach { current ->
            val event = goalHead.copy(id = "actual-amended-goal-head", recorded = now + 1000,
                supersedes = goalHead.id, payload = Codec.json.encodeToString(current))
            val after = AmbitionAdoption.facts(pack, heads.filterNot { it.kind == "goal" } + event, now + 2000)
            val understanding = AmbitionUnderstanding.understand(current.name)
            val assessment = PathRevisionEngine.assess(held, before.journal, after,
                AmbitionProtocols.selections(current, pack), afterAmbitions = listOf(understanding))
            assertEquals(assessment.reasonsFr.toString(), PathRevisionKind.RECOMPOSE, assessment.kind)
            val proposal = assessment.proposal!!
            val cause = proposal.causes.single { it.kind == RevisionChangeKind.AMBITION_CHANGED }
            assertEquals(goal.id, cause.cause)
            assertEquals(event.recorded, cause.at)
            assertEquals(SourceRef("goal", goal.id, event.id, event.recorded), cause.references.single())
            assertEquals(listOf(spec), proposal.current!!.ambitions)
            assertEquals(listOf(understanding), proposal.recomposed!!.ambitions)
            assertEquals(after.canonicalRevision, proposal.proposedCanonicalRevision)
        }
    }
}
