package com.programmesport.chemin.c6

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class D37CanonicalProtocolBridgeTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-02T00:00:00Z").toEpochMilli()
    private val spec = AmbitionUnderstanding.understand("Je veux courir 10 km sur route en moins de 50 minutes et réussir un trail de nuit.")
    private fun entry(kind: String, id: String, payload: String) = Entry("SYNTHETIC-head-" + id, id, kind, now, now, "UTC", payload)
    private data class Fixture(val initial: PathFacts, val base: PathProject, val requirement: PathRequirement,
        val choice: AmbitionProtocolChoice, val configuration: AmbitionConfiguration, val goal: Goal,
        val head: Entry, val current: PathFacts, val legacy: Goal, val legacyFacts: PathFacts)
    private fun fixture(): Fixture {
        val p = pack.tests.single { it.id == "run_10k" }
        val test = TestResult("SYNTHETIC-reference", p.id, 3600.0, now - 172800000, true, true,
            context = "standardized", version = p.version, attempt = "SYNTHETIC-reference",
            conditions = BenchmarkConditions("route mesurée", warmupDose = 1,
                course = BenchmarkCourse("road", true, true, 300, 390)), seconds = 3600.0, distanceM = 10000.0, lowerIsBetter = true)
        val easy = Activity("SYNTHETIC-easy", "run", now - 345600000, "UTC", duration = 2700,
            distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "synthetic", at = now - 345600000)))
        val heads = listOf(entry("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390,
            timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59")))),
            entry("test", test.id, Codec.json.encodeToString(test)), entry("activity", easy.id, Codec.json.encodeToString(easy)))
        val initial = AmbitionAdoption.facts(pack, heads, now)
        val proposed = CheminProjector.project(spec, initial)
        val legacyGoal = AmbitionAdoption.goal(proposed, 0, now)
        val businessHead = entry("goal", legacyGoal.id, Codec.json.encodeToString(legacyGoal)).copy(id = "SYNTHETIC-original-goal-event")
        val adoptedFacts = AmbitionAdoption.facts(pack, heads + businessHead, now)
        val base = CheminProjector.project(spec, adoptedFacts)
        val decision = HeldPathDecision("SYNTHETIC-adoption", "SYNTHETIC-proposal", PathDecision.ADOPT, now,
            com.programmesport.chemin.c7.JournalFingerprint.of(adoptedFacts.journal), AmbitionProtocols.packFingerprint(pack),
            "Document canonique synthétique déjà confirmé.")
        val held = HeldPathCodec.capture(base, adoptedFacts.journal, pack, now, decision)
        assertEquals(adoptedFacts.journal, HeldPathCodec.readBefore(held, adoptedFacts.journal.entries))
        val legacy = legacyGoal.copy(heldPath = held)
        val legacyHead = entry("goal", legacy.id, Codec.json.encodeToString(legacy)).copy(
            id = "SYNTHETIC-held-metadata-event", supersedes = businessHead.id)
        val legacyFacts = AmbitionAdoption.facts(pack, heads + legacyHead, now).copy(practiceRuntime =
            D37PracticeRuntime("SYNTHETIC-live-privacy", now, D37PracticeRuntime.Mode.NOT_READ))
        val candidate = base.sessions.first { it.plan.id.startsWith("custom-running-easy-") }
        val requirement = CheminProjector.requirements(listOf(spec), pack).single { it.selection.capacityId == "terrain.night" }
        val day = LocalDate.parse(candidate.envelope!!.civilDay)
        val request = NightRehearsal.Request(day.atTime(20, 17).toInstant(ZoneOffset.UTC).toEpochMilli(), "UTC",
            "SYNTHETIC-known-loop", day, true, NightRehearsal.Checklist(true, true, true, true), NightRehearsal.Fatigue.UNKNOWN)
        val choice = D37PracticeDeclaration.nightChoice(requirement.id, candidate, request, now)
        val configuration = AmbitionProtocols.configure(spec.phrase, pack, listOf(choice))
        val goal = legacyGoal.copy(ambitionConfiguration = configuration, heldPath = held)
        val head = entry("goal", goal.id, Codec.json.encodeToString(goal)).copy(supersedes = businessHead.id)
        val current = AmbitionAdoption.facts(pack, heads + head, now).copy(practiceRuntime =
            D37PracticeRuntime("SYNTHETIC-live-privacy", now, D37PracticeRuntime.Mode.NOT_READ))
        return Fixture(initial, base, requirement, choice, configuration, goal, head, current, legacy, legacyFacts)
    }

    @Test fun aClosedDraftCannotBorrowARealHeadAndOnlyTheExactPersistedGoalResolves() {
        val f = fixture()
        val draft = AmbitionProtocols.selections(spec.phrase, f.current, f.configuration).getValue(f.requirement.id)
        assertNull(draft.scopeId)
        assertTrue(draft.conditions.isEmpty())
        val missing = AmbitionProtocols.selections(f.goal, f.initial).getValue(f.requirement.id)
        assertNull(missing.scopeId)
        val actual = AmbitionProtocols.selections(f.goal, f.current).getValue(f.requirement.id)
        assertEquals(D37PracticeDeclaration.selection(f.head, f.goal, f.choice), actual)
        assertEquals(f.head.id, actual.conditions["declaration_revision"])
        val changedChoice = f.choice.copy(conditions = f.choice.conditions + ("route_id" to "SYNTHETIC-other-loop"))
        val changed = AmbitionProtocols.configure(spec.phrase, pack, listOf(changedChoice))
        val unpersisted = AmbitionProtocols.selections(f.goal.copy(ambitionConfiguration = changed), f.current).getValue(f.requirement.id)
        assertNull(unpersisted.scopeId)
        assertTrue(unpersisted.conditions.isEmpty())
    }

    @Test fun wrongRequirementAndCapacityAreRejectedBeforeP4AndTheSummaryContainsNoReplayIdentifiers() {
        val f = fixture()
        val other = CheminProjector.requirements(listOf(spec), pack).first { it.selection.capacityId != "terrain.night" }
        assertThrows(IllegalArgumentException::class.java) {
            AmbitionProtocols.configure(spec.phrase, pack, listOf(f.choice.copy(requirementId = other.id)))
        }
        val summary = AmbitionProtocols.describe(f.configuration, pack)
        assertTrue(summary.contains("Fatigue déclarée : inconnue"))
        assertEquals(listOf("• ☑ Éclairages chargés", "• ☑ Itinéraire parcouru de jour",
            "• ☑ Contact et heure de retour", "• ☑ Vêtement chaud"), summary.lines().filter { it.startsWith("• ") })
        listOf("scope_id", "candidate_id", "base_hash", "confirmed_at", f.head.id).forEach { assertFalse(summary.contains(it)) }
    }

    @Test fun technicalSafetySummaryUsesOneCheckPerLineAndNeverChecksAnUnconfirmedCondition() {
        val f = fixture()
        val candidate = f.base.sessions.first { it.plan.id.startsWith("custom-running-easy-") }
        val segment = candidate.plan.steps.first { it.block == Block.MAIN && it.exercise == "run" }
        val request = TechnicalDescent.Request(f.choice.conditions.getValue("start_at")!!.toLong(), "UTC", segment.id,
            "SYNTHETIC-known-descent", true, true, false, TechnicalDescent.TerrainStage.DRY_ROLLING, true, false)
        val choice = D37PracticeDeclaration.technicalChoice("SYNTHETIC-technical-requirement", candidate, request, now)
        val before = choice.conditions.toMap()
        val summary = requireNotNull(D37PracticeDeclaration.describeChoice(choice))
        assertEquals(listOf("• ☑ Descente existante", "• ☑ Sentier balisé", "• ☐ Sol sec : non confirmé",
            "• ☑ Palier choisi"), summary.lines().filter { it.startsWith("• ") })
        assertTrue(summary.lines().contains("Terrain choisi : sec et roulant."))
        assertTrue(summary.lines().contains("Sans bâtons."))
        assertFalse(summary.contains("• ☑ Sol sec"))
        assertEquals(before, choice.conditions)
    }

    @Test fun addingOnlyPracticeToALegacyConfigurationMustNotSilentlyLoseItsExistingEasyCandidate() {
        val f = fixture()
        assertTrue(f.base.sessions.any { it.plan.id.startsWith("custom-running-easy-") })
        assertEquals(f.base, HeldPathCodec.readProject(requireNotNull(f.goal.heldPath)))
        val draft = AmbitionProtocols.configurePractice(f.legacy, f.base, f.legacyFacts, f.choice)
        val beforeWrite = AmbitionProtocols.selections(spec.phrase, f.legacyFacts, draft)
        assertNull(beforeWrite.getValue(f.requirement.id).scopeId)
        val preview = CheminProjector.project(spec, f.legacyFacts, beforeWrite)
        assertEquals(f.base.sessions, preview.sessions)
        val actualGoal = f.legacy.copy(ambitionConfiguration = draft)
        val actualHead = entry("goal", actualGoal.id, Codec.json.encodeToString(actualGoal)).copy(
            id = "SYNTHETIC-confirmed-conditions-event", supersedes = "SYNTHETIC-held-metadata-event")
        val current = AmbitionAdoption.facts(pack, f.legacyFacts.journal.entries.filterNot { it.kind == "goal" } + actualHead, now)
            .copy(practiceRuntime = f.legacyFacts.practiceRuntime)
        val project = CheminProjector.project(spec, current, AmbitionProtocols.selections(actualGoal, current))
        val practiced = project.sessions.single { it.plan.steps.any { step -> step.id.startsWith(D37PracticeHistory.NIGHT) } }
        val original = f.base.sessions.single { it.id == practiced.id }
        assertEquals(original.envelope, practiced.envelope)
        assertEquals(original.plan.steps.map { it.seconds }, practiced.plan.steps.map { it.seconds })
        assertTrue(practiced.sources.any { it.kind == "goal" && it.revision == actualHead.id })
    }
    @Test fun missingOrDifferentAdoptedOriginIsRefusedAndExplicitUnknownsStayUnknown() {
        val f = fixture()
        val unheld = f.legacy.copy(heldPath = null)
        val actual = entry("goal", unheld.id, Codec.json.encodeToString(unheld)).copy(id = "SYNTHETIC-legacy-without-held")
        val missing = AmbitionAdoption.facts(pack, f.initial.journal.entries + actual, now)
        assertThrows(IllegalArgumentException::class.java) {
            AmbitionProtocols.configurePractice(unheld, null, missing, f.choice)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AmbitionProtocols.configurePractice(f.legacy, f.base.copy(reasonsFr = listOf("SYNTHETIC-altered-document")), f.legacyFacts, f.choice)
        }
        val explicit = AmbitionProtocols.configurePractice(f.goal, f.base, f.current, f.choice)
        assertEquals(listOf(f.choice), explicit.choices)
        val selections = AmbitionProtocols.selections(spec.phrase, f.current, explicit)
        assertTrue(selections.filterKeys { it != f.requirement.id }.values.all { it.scopeId == null && it.conditions.isEmpty() })
    }

}
