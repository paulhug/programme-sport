package com.programmesport

import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.json.*

internal object C3Fixtures {
    val root: File = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }
        .first { File(it, "proposals/le-chemin/c0-v1/ontology.proposal.json").exists() }
    val now = Instant.parse("2026-10-30T12:00:00Z").toEpochMilli()
    const val day = 86_400_000L
    val pack = ContentPack.load()
    private val directory = File(root, "proposals/le-chemin/c0-v1")
    fun registry() = CandidateCapacityRegistry.fromProposals(
        File(directory, "ontology.proposal.json").readText(), File(directory, "bindings.proposal.json").readText(),
        File(directory, "scopes.proposal.json").readText())
    fun context(selections: List<CapacitySelection> = emptyList(), fresh: Boolean = false) = CapacityReadContext(
        Clock.fixed(Instant.ofEpochMilli(now), ZoneId.of("Europe/Paris")), ZoneId.of("Europe/Paris"),
        CapacityReadWindow(now - 5 * 366 * day, now + 1), "synthetic-r1",
        // Test policy ONLY: this deliberately is not a physiological default or C0 amendment.
        validityRules = if (fresh) selections.associate { selectionKey(it) to CapacityValidityRule("fixture-only", 7 * day, "SYNTHETIC_TEST_ONLY") } else emptyMap())
    fun selection() = CapacitySelection("energy.aerobic_base", mapOf("modality" to "run"), metric = "run_5k_seconds")
    fun test(id: String = "t1", value: Double = 1620.0, at: Long = now - day, protocolId: String = "run_5k"): TestResult {
        val protocol = pack.tests.first { it.id == protocolId }
        return TestResult(id, protocolId, value, at, true, true, context = "standardized", version = protocol.version,
            attempt = id, conditions = BenchmarkConditions("synthetic fixed conditions", warmupDose = 1,
                course = if (protocol.guided?.mode?.isRun == true) BenchmarkCourse("road", true, true, 300, 360) else null),
            seconds = if (protocol.unit == "secondes") value else null,
            distanceM = protocol.guided?.distanceM)
    }
    fun activity(id: String = "a1", at: Long = now - day, sport: String = "run", source: Source? = null,
        sets: List<SetResult> = emptyList()) = Activity(id, sport, at, "Europe/Paris", duration = 1620, distanceM = 5000.0,
        sources = listOf(source ?: Source(Origin.MANUAL, "synthetic", id, at, SourceDataDomain.USER_FILE)), sets = sets)
    fun journal(activities: List<Activity> = emptyList(), tests: List<TestResult> = emptyList(),
        observations: List<Observation> = emptyList(), health: HealthReadGrant = HealthReadGrant.absent(),
        access: Boolean = false, entries: List<Entry> = emptyList(), pain: List<Pain> = emptyList()) =
        SelfJournal(Input(settings = Settings(timeZoneId = "Europe/Paris", assistantHealthAccess = access), activities = activities, pain = pain,
            goals = emptyList(), equipment = emptyList()),
            tests = tests, observations = observations, health = health, entries = entries)
    fun read(journal: SelfJournal = journal(), selections: List<CapacitySelection> = listOf(selection()),
        context: CapacityReadContext = context(), registry: CandidateCapacityRegistry = registry()) =
        SelfModel.readCandidateCapacities(pack, journal, registry, selections, context)
    fun demos(): List<Pair<String, List<CapacitySelection>>> =
        Json.parseToJsonElement(File(root, "tools/assistant-bench/corpus/chemin-c3/demos.json").readText()).jsonArray.map { element ->
            val row = element.jsonObject
            row.getValue("phrase").jsonPrimitive.content to row.getValue("requiredScopes").jsonArray.map { requirement ->
                val r = requirement.jsonObject
                CapacitySelection(r.getValue("capacityId").jsonPrimitive.content,
                    r.getValue("facets").jsonObject.mapValues { it.value.jsonPrimitive.content },
                    r.getValue("scopeId").jsonPrimitive.content)
            }
        }
}
