package com.programmesport

/** Lecture immuable des têtes canoniques sous la transaction du dépôt, réutilisable par Android. */
class SportJournalSnapshot private constructor(val entries: List<Entry>, val input: Input,
    val tests: List<TestResult>, val engagements: List<SportEngagement>, val batteries: List<AssessmentBattery>,
    val links: List<BatteryResultLink>, val missingResultLinks: List<BatteryResultLink>,
    val benchmarks: List<BenchmarkRun>, val batteryResumedAt: Map<String, Long>) {
    val revision: List<String> = entries.map { it.id }.sorted()
    /** Calendar reservations are deliberately separate from admissible realized training input. */
    val plannedActivities: List<Activity> get() = entries.asSequence().filter { !it.deleted && it.kind=="activity" }
        .map { Codec.json.decodeFromString<Activity>(it.payload) }.filter { it.state==ActivityState.PLANNED }.toList()

    fun resultsFor(batteryId: String): List<BatteryResult> {
        val battery = batteries.singleOrNull { it.id == batteryId } ?: return emptyList()
        return links.filter { it.batteryId == batteryId }.mapNotNull { link ->
            val item = battery.items.singleOrNull { it.id == link.itemId } ?: return@mapNotNull null
            val test = tests.singleOrNull { it.id == link.testId && it.protocol == item.protocolId } ?: return@mapNotNull null
            BatteryResult(batteryId, item.id, item.protocolId, test, link.attemptedAt)
        }
    }

    fun overview(pack: Pack, now: Long, request: SessionOnDemandRequest? = null, batteryId: String? = null,
        horizonDays: Int = 14): SportDirector.SportOverview = SportDirector.overview(pack, input, tests, now,
        engagements = engagements, onDemandRequest = request, battery = batteries.singleOrNull { it.id == batteryId },
        batteryResults = batteryId?.let(::resultsFor).orEmpty(), horizonDays = horizonDays, plannedActivities=plannedActivities)

    companion object {
        /** Les têtes ne portent pas leurs anciennes révisions ; la validation de l'historique appartient au dépôt. */
        fun fromCurrent(pack: Pack, heads: List<Entry>, batteryHistory: List<Entry> = emptyList()): SportJournalSnapshot {
            require(heads.map { it.kind to it.entity }.distinct().size == heads.size)
            require(Journal.validate(heads.map { it.copy(supersedes = null) }).isEmpty())
            require(SportJournalValidation.referenceIssues(heads).isEmpty())
            val current = heads.filterNot { it.deleted }.toList()
            fun <T> values(kind: String, decode: (String) -> T) = current.filter { it.kind == kind }.map { decode(it.payload) }
            val activities = values("activity") { Codec.json.decodeFromString<Activity>(it) }
            val goals = values("goal") { Codec.json.decodeFromString<Goal>(it) }
            val programs = values("goal_program") { Codec.json.decodeFromString<GoalProgram>(it) }
            val equipment = values("equipment") { Codec.json.decodeFromString<Equipment>(it) }
            val sessions = values("session") { Codec.json.decodeFromString<Session>(it) }
            val benchmarks = values("benchmark") { Codec.json.decodeFromString<BenchmarkRun>(it) }
            val tests = values("test") { Codec.json.decodeFromString<TestResult>(it) }
            val links = values("battery_result_link") { Codec.json.decodeFromString<BatteryResultLink>(it) }
            val input = Input(activities.filter(ActivityFacts::isTrainingInput), GoalPrograms.trainingGoals(programs, goals),
                values("pain") { Codec.json.decodeFromString<Pain>(it) },
                pack.equipment.map { base -> equipment.find { it.id == base.id } ?: base },
                values("settings") { Codec.json.decodeFromString<Settings>(it) }.firstOrNull() ?: Settings(),
                decisions = values("decision") { Codec.json.decodeFromString<Decision>(it) },
                live = sessions.any { it.finished == null } || benchmarks.any { it.finished == null }, sessions = sessions)
            val batteries = values("assessment_battery") { Codec.json.decodeFromString<AssessmentBattery>(it) }.map { battery ->
                // Une suppression, même par catégorie, rend le bilan partiel sans inventer une mesure.
                if (battery.status == AssessmentBattery.Status.COMPLETED && battery.items.any { item ->
                    links.none { link -> link.batteryId == battery.id && link.itemId == item.id && tests.any { it.id == link.testId } }
                }) battery.copy(status = AssessmentBattery.Status.PARTIAL) else battery
            }
            val history = batteryHistory.associateBy { it.id }
            return SportJournalSnapshot(heads.toList(), input, tests,
                values("sport_engagement") { Codec.json.decodeFromString<SportEngagement>(it) },
                batteries, links,
                links.filter { link -> tests.none { it.id == link.testId } },
                benchmarks, batteries.mapNotNull { b ->
                    var entry = heads.singleOrNull { it.kind == "assessment_battery" && it.entity == b.id }
                    val seen = mutableSetOf<String>()
                    var resumed: Long? = null
                    while (entry != null && seen.add(entry.id)) {
                        if (!entry.deleted && entry.source == "manual" && entry.sourceId == "battery-resume:${b.id}") { resumed = entry.recorded; break }
                        entry = entry.supersedes?.let(history::get)
                    }
                    resumed?.let { b.id to it }
                }.toMap())
        }
    }
}
