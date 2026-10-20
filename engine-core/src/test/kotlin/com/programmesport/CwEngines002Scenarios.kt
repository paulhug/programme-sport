package com.programmesport

/**
 * CW-ENGINES-002 — matrice de scénarios partagée par les tests de non-régression.
 *
 * Chaque scénario est une entrée PURE (pack, journal, douleurs, matériel, réglages, tests,
 * demande). La sortie des moteurs historiques sur cette matrice a été enregistrée AVANT
 * toute modification (base e6723468, `golden-base-e6723468.txt`) : les chemins typés
 * doivent reproduire exactement les mêmes décisions, chaînes comprises.
 */
object CwEngines002Scenarios {
    val pack: Pack by lazy { ContentPack.load() }
    const val NOW = 1_800_000_000_000L
    const val DAY = 86_400_000L

    data class Context(
        val id: String,
        val input: Input,
        val tests: List<TestResult> = emptyList(),
    )

    fun goal(id: String, quality: String, metric: String = "general_$quality") =
        Goal(id, "Objectif $id", quality, metric, null, "qualité", 1.0, NOW + 60 * DAY, GoalStatus.ACTIVE, NOW, NOW)

    val runGoal = Goal("run", "5 km", "run", "run_5k_seconds", null, "s", 1.0, NOW + 60 * DAY, GoalStatus.ACTIVE, NOW, NOW)
    val hybridGoal = goal("gh", "hybrid")
    val aerobicGoal = goal("ga", "aerobic")

    fun activity(
        id: String, sport: String, daysAgo: Double, minutes: Long?,
        origin: Origin = Origin.MANUAL,
        active: Long? = null,
        continuity: EffortContinuity = EffortContinuity.PAR_DEFAULT,
        carriedKg: Double? = null,
    ): Activity {
        val at = NOW - (daysAgo * DAY).toLong()
        return Activity(
            id, sport, at, "Europe/Paris", duration = minutes?.let { it * 60 }, carriedKg = carriedKg,
            sources = listOf(Source(origin, "fixture", at = at)),
            activeDuration = active, effortContinuity = continuity,
        )
    }

    fun strength(id: String, exercise: String, daysAgo: Long, reps: Int, sets: Int = 3, load: Load = Load(LoadKind.BODYWEIGHT), rir: Int? = 3): Activity {
        val at = NOW - daysAgo * DAY
        return Activity(
            id, "strength", at, "Europe/Paris", duration = 2400,
            sources = listOf(Source(Origin.MANUAL, "fixture", at = at)),
            sets = (1..sets).map { n ->
                SetResult("$id-$n", "$id-main", exercise, Block.MAIN, n, at, load, reps = reps, rir = rir, techniqueOk = true)
            },
            planned = mapOf("$id-main" to sets),
        )
    }

    fun leger(daysAgo: Long = 3): TestResult {
        val p = pack.tests.first { it.id == "leger_20m" }
        val s = ShuttleBenchmark.result(6, 9)
        val at = NOW - daysAgo * DAY
        return TestResult(
            "ll-$at", p.id, s.total.toDouble(), at, true, true, attempt = "ll-$at", context = "standardized",
            version = p.version, seconds = (s.total * 20.0 / ShuttleBenchmark.speed(6)),
            distanceM = s.total * 20.0, lowerIsBetter = false,
            shuttle = s, audio = ShuttleBenchmark.VERSION,
            conditions = BenchmarkConditions("Gymnase", warmupDose = 2, sound = true, audioVersion = ShuttleBenchmark.VERSION),
        )
    }

    fun pain(id: String, zone: String, rules: Set<String> = setOf("zone"), redFlag: Boolean = false) =
        Pain(id, zone, "left", 4, NOW - DAY, "normal", rules, redFlag = redFlag)

    private val allEquipment get() = pack.equipment.map { it.copy(confirmed = true) }
    private val noEquipment get() = pack.equipment.map { it.copy(confirmed = false) }

    fun input(
        activities: List<Activity> = emptyList(),
        goals: List<Goal> = listOf(runGoal),
        pain: List<Pain> = emptyList(),
        equipment: List<Equipment> = allEquipment,
        settings: Settings = Settings(easyPace = 390),
        live: Boolean = false,
        declined: Boolean = false,
    ) = Input(activities, goals, pain, equipment, settings, emptyList(), declined, live, emptyList())

    val history: List<Activity> by lazy {
        listOf(
            activity("run45", "run", 3.0, 45),
            activity("walk40", "walk", 4.0, 40),
            activity("ruck50", "ruck", 5.0, 50, carriedKg = 8.0),
            activity("bike40", "bike", 6.0, 40),
            activity("swim25", "swim", 7.0, 25),
            strength("sq", "squat", 2, 10),
            strength("pu", "pushup", 2, 8),
            strength("burpee", "burpee", 2, 8, rir = 4),
        )
    }

    val contexts: List<Context> by lazy {
        listOf(
            Context("empty", input()),
            Context("history", input(history), listOf(leger())),
            Context("history-cooper-none", input(history)),
            Context("no-pace", input(history, settings = Settings()), listOf(leger())),
            Context("no-equipment", input(history, equipment = noEquipment), listOf(leger())),
            Context("knee-pain", input(history, pain = listOf(pain("pk", "genou"))), listOf(leger())),
            Context("shoulder-pain", input(history, pain = listOf(pain("ps", "epaule"))), listOf(leger())),
            Context("no-run-rule", input(history, pain = listOf(pain("pr", "genou", setOf("no_run")))), listOf(leger())),
            Context("red-flag", input(history, pain = listOf(pain("pf", "dos", redFlag = true)))),
            Context("live", input(history, live = true)),
            Context("declined", input(history, declined = true)),
            Context("paused-run-bike", input(history, settings = Settings(easyPace = 390, availability = mapOf("run" to "paused", "bike" to "paused", "swim" to "paused", "walk" to "paused", "hyrox" to "paused")))),
            Context("settings-budget", input(history, settings = Settings(easyPace = 390, coachMaxMinutes = 30)), listOf(leger())),
            Context("hyrox-goal", input(history, goals = listOf(hybridGoal)), listOf(leger())),
            Context("hyrox-goal-empty", input(goals = listOf(hybridGoal))),
            Context("hyrox-goal-no-pace", input(history, goals = listOf(hybridGoal), settings = Settings())),
            Context("aerobic-goal", input(history, goals = listOf(aerobicGoal))),
            Context("no-goal", input(history, goals = emptyList())),
            Context("hyrox-gap", input(listOf(activity("old-run", "run", 20.0, 45), strength("old-b", "burpee", 20, 8, rir = 4)), goals = listOf(hybridGoal))),
            Context("short-run-base", input(listOf(activity("run32", "run", 2.0, 32))), listOf(leger())),
            Context("paused-run-no-active", input(listOf(activity("runp", "run", 2.0, 60, continuity = EffortContinuity.PAUSES_DECLARED)))),
            Context("health-run-par-default", input(listOf(activity("runh", "run", 2.0, 45, origin = Origin.IMPORTED)))),
            Context("manual-continuous", input(listOf(activity("runm", "run", 2.0, 45, continuity = EffortContinuity.CONTINUOUS)))),
            Context("data-gaps", input(listOf(activity("rung", "run", 2.0, 60, continuity = EffortContinuity.DATA_GAPS), activity("walkg", "walk", 2.0, 60, continuity = EffortContinuity.DATA_GAPS)))),
            Context("hike-only", input(listOf(activity("hike90", "hike", 2.0, 90)))),
            Context("ruck-unknown-load", input(listOf(activity("ruck0", "ruck", 2.0, 50)))),
        )
    }

    data class Request(val id: String, val request: SessionOnDemandRequest)

    private fun req(
        kind: SessionKind, minutes: Int?, runKind: RunSessionsOnDemand.Kind? = null,
        multi: MultisportOnDemand.MultisportSessionKind? = null, focus: SessionFocus? = null,
        bodyweightOnly: Boolean = false, gym: Boolean = false, sessionEquipment: Set<String> = emptySet(),
        excluded: Set<String> = emptySet(),
    ) = SessionOnDemandRequest(
        kind = kind, minutes = minutes, bodyweightOnly = bodyweightOnly, gymSetup = gym, focus = focus,
        runKind = runKind, multisportKind = multi, sessionEquipment = sessionEquipment, excludedSports = excluded, at = NOW,
    )

    val requests: List<Request> by lazy {
        buildList {
            for (m in listOf(10, 25, 45, 90)) {
                add(Request("strength-$m", req(SessionKind.STRENGTH, m)))
                add(Request("run-$m", req(SessionKind.RUN, m)))
            }
            add(Request("strength-null", req(SessionKind.STRENGTH, null)))
            add(Request("strength-gym-45", req(SessionKind.STRENGTH, 45, gym = true)))
            add(Request("strength-bw-45", req(SessionKind.STRENGTH, 45, bodyweightOnly = true)))
            add(Request("strength-upper-45", req(SessionKind.STRENGTH, 45, focus = SessionFocus.UPPER_BODY)))
            add(Request("strength-pull-db-45", req(SessionKind.STRENGTH, 45, focus = SessionFocus.PULL, sessionEquipment = setOf("dumbbells", "unknown_eq"))))
            add(Request("calisthenics-30", req(SessionKind.CALISTHENICS, 30)))
            add(Request("mobility-null", req(SessionKind.MOBILITY, null)))
            add(Request("invalid-5", req(SessionKind.STRENGTH, 5)))
            add(Request("excluded-run", req(SessionKind.RUN, 30, excluded = setOf("run"))))
            add(Request("strength-excl-run", req(SessionKind.STRENGTH, 45, excluded = setOf("run"))))
            add(Request("bw-and-gym", req(SessionKind.STRENGTH, 45, bodyweightOnly = true, gym = true)))
            for (k in RunSessionsOnDemand.Kind.entries) for (m in listOf(30, 60)) add(Request("run-${k.name}-$m", req(SessionKind.RUN, m, runKind = k)))
            for (s in listOf(SessionKind.WALK, SessionKind.RUCK, SessionKind.BIKE, SessionKind.SWIM)) {
                add(Request("${s.name}-null-45", req(s, 45)))
                for (t in MultisportOnDemand.MultisportSessionKind.entries) add(Request("${s.name}-${t.name}-60", req(s, 60, multi = t)))
            }
            add(Request("swim-pool-session-45", req(SessionKind.SWIM, 45, sessionEquipment = setOf("pool"))))
            add(Request("bike-session-45", req(SessionKind.BIKE, 45, sessionEquipment = setOf("bike"))))
            add(Request("hyrox-45", req(SessionKind.HYROX, 45)))
            add(Request("hyrox-90", req(SessionKind.HYROX, 90)))
            add(Request("climb-45", req(SessionKind.CLIMB, 45)))
        }
    }

    /** Rendu déterministe d'une proposition : tout ce que l'application peut lire. */
    fun render(p: SessionOnDemandProposal): String = buildString {
        appendLine("state=${p.state} acceptable=${p.acceptable()}")
        p.blockers.forEach { appendLine("B|$it") }
        p.notices.forEach { appendLine("N|$it") }
        p.plan?.let { op ->
            appendLine("est=${op.estimatedMinutes} served=${op.goalsServed.map { it.id }}")
            op.adjustments.forEach { appendLine("A|$it") }
            op.reasons.forEach { appendLine("R|$it") }
            appendLine("P|${op.plan.id}|${op.plan.name}|${op.plan.sport}|cal=${op.plan.calibration}")
            op.plan.reasons.forEach { appendLine("PR|$it") }
            op.plan.steps.forEach { appendLine("S|${historicalStep(it)}") }
        }
    }

    fun renderRun(r: RunSessionsOnDemand.Report) = renderParts(r.plan, r.blockers, r.notices)
    fun renderMulti(r: MultisportOnDemand.Report) = renderParts(r.plan, r.blockers, r.notices)
    fun renderHyrox(r: HyroxPrograms.Report) = "goal=${r.goal?.id}\n" + renderParts(r.plan, r.blockers, r.notes)

    private fun renderParts(plan: Plan?, blockers: List<String>, notices: List<String>) = buildString {
        blockers.forEach { appendLine("B|$it") }
        notices.forEach { appendLine("N|$it") }
        plan?.let { pl ->
            appendLine("P|${pl.id}|${pl.name}|${pl.sport}|cal=${pl.calibration}")
            pl.reasons.forEach { appendLine("PR|$it") }
            pl.steps.forEach { appendLine("S|${historicalStep(it)}") }
        }
    }

    /** Le snapshot précède la métadonnée UI facultative. Le moteur doit la laisser absente.
     * Retirer seulement ce suffixe nul maintient chaque valeur métier et les snapshots originaux. */
    fun historicalStep(step: Step): String {
        require(step.presentation == null) { "Le moteur historique ne doit pas produire une présentation UI" }
        val rendered = step.toString()
        val absentPresentation = ", presentation=null)"
        check(rendered.endsWith(absentPresentation)) { "Forme Step modifiée : revoir explicitement le contrat historique" }
        return rendered.removeSuffix(absentPresentation) + ")"
    }

    /** Enregistrement complet de la matrice : clé de scénario → rendu. */
    fun recordAll(
        propose: (Context, Request) -> SessionOnDemandProposal = { c, r -> SessionOnDemand.propose(pack, c.input, NOW, r.request, c.tests) },
        run: (Context, RunSessionsOnDemand.Kind, Int) -> RunSessionsOnDemand.Report = { c, k, b -> RunSessionsOnDemand.build(pack, c.input, c.tests, NOW, k, b) },
        multi: (Context, SessionKind, Int, MultisportOnDemand.MultisportSessionKind?) -> MultisportOnDemand.Report = { c, k, b, t -> MultisportOnDemand.build(pack, c.input, NOW, k, b, sessionType = t) },
        hyrox: (Context) -> HyroxPrograms.Report = { c -> HyroxPrograms.build(pack, c.input, NOW) },
    ): LinkedHashMap<String, String> {
        val out = LinkedHashMap<String, String>()
        for (c in contexts) {
            for (r in requests) out["propose/${c.id}/${r.id}"] = render(propose(c, r))
            for (k in RunSessionsOnDemand.Kind.entries) for (b in listOf(30, 60)) out["run/${c.id}/${k.name}/$b"] = renderRun(run(c, k, b))
            for (s in listOf(SessionKind.WALK, SessionKind.RUCK, SessionKind.BIKE, SessionKind.SWIM, SessionKind.HYROX))
                for (t in listOf(null) + MultisportOnDemand.MultisportSessionKind.entries)
                    out["multi/${c.id}/${s.name}/${t?.name}"] = renderMulti(multi(c, s, 50, t))
            out["hyrox/${c.id}"] = renderHyrox(hyrox(c))
        }
        return out
    }

    fun serialize(map: Map<String, String>): String = buildString {
        map.forEach { (k, v) ->
            appendLine("=== $k")
            append(v)
        }
    }
}
