package com.programmesport

internal object SelfContractMaps {
    fun from(prepared: Prepared, findings: List<SelfFinding>): SelfContracts {
        val zone = prepared.zone.id
        val qualities = findings.filter { it.method == "QUALITY_EXPOSURE" }.map { finding ->
            QualityContract(
                finding.subject.removePrefix("quality:"),
                finding.values.firstOrNull { it.code == "activities" }?.amount?.toInt() ?: finding.sample.comparable,
                finding.status,
                finding.whyFr,
                finding.id,
            )
        }
        val exercises = findings.filter { it.method == "STRENGTH_SERIES" }.map { finding ->
            val parts = finding.subject.split("|")
            ExerciseContract(
                parts.getOrNull(0)?.removePrefix("exercise:") ?: finding.subject,
                parts.getOrNull(1)?.removePrefix("load:") ?: "absent",
                parts.getOrNull(2)?.removePrefix("reps:")?.toIntOrNull(),
                finding.values.firstOrNull { it.code == "first" }?.amount,
                finding.values.firstOrNull { it.code == "last" }?.amount,
                finding.values.firstOrNull { it.code == "last" }?.unit ?: "absent",
                finding.status,
                finding.sources.map { it.id },
                finding.whyFr,
                finding.id,
            )
        }
        val frequencies = findings.filter { it.method == "FREQUENCY" }.map { finding ->
            FrequencyContract(
                finding.values.firstOrNull { it.code == "activities" }?.amount?.toInt() ?: 0,
                finding.values.filter { it.code == "family" }.mapNotNull { it.eventId },
                finding.values.firstOrNull { it.code == "interruptions" }?.amount?.toInt() ?: 0,
                finding.status,
                finding.whyFr,
                finding.id,
            )
        }
        val goals = findings.filter { it.method == "GOAL_LINK" }.map { finding ->
            GoalContract(
                finding.subject.removePrefix("goal:"),
                finding.sources.filter { it.kind == "activity" }.map { it.id },
                finding.values.firstOrNull { it.code == "phase" }?.eventId,
                finding.values.firstOrNull { it.code == "days" }?.amount?.toLong(),
                finding.values.firstOrNull { it.code == "coverage" }?.eventId,
                finding.status,
                finding.whyFr,
                finding.id,
            )
        }
        val periods = listOf(
            PeriodContract(
                civilDate(findings.minOfOrNull { it.periodFrom } ?: prepared.now, zone),
                civilDate(findings.maxOfOrNull { it.periodUntil } ?: prepared.now, zone),
                zone.id,
                "Période couverte par les constats calculés, dans le fuseau déclaré. Les jours sans enregistrement ne sont pas des zéros.",
            ),
        )
        val regions = prepared.trajectory?.anatomy?.zones.orEmpty().map { zoneLoad ->
            RegionContract(
                zoneLoad.zone,
                zoneLoad.evidence,
                null,
                zoneLoad.score,
                zoneLoad.status,
                "Sollicitation tirée des séries du journal par AnatomicalLoad. physiologicalMeasurement reste absent : ce n'est pas une mesure physiologique. ${prepared.trajectory?.anatomy?.limitations?.firstOrNull().orEmpty()}",
            )
        }
        val trends = findings
            .filter { it.status == EvidenceStatus.CONSTAT || it.status == EvidenceStatus.TENDANCE_CONDITIONNELLE }
            .map { TrendContract(it.id, it.method, it.status, it.whyFr) }
        val reserves = (prepared.limits + findings.flatMap { it.limits }).distinct().sorted()
        val provenance = findings.map { ProvenanceContract(it.id, it.engine, it.sources.map { source -> source.id }, it.limits) }
        val base = SelfContracts(
            qualities, exercises, frequencies, goals, periods, regions, trends, reserves, provenance, questions(findings, prepared),
        )
        return base.copy(
            contradictions = contradictions(findings),
            freshness = findings.map { FreshnessContract(it.id, it.sample.freshness, it.status) },
            declaredLoads = declaredLoads(prepared),
            preferences = preferences(prepared),
            proposedActions = suggestions(findings),
            progress = progress(findings),
            coverage = coverage(prepared),
            fatigue = fatigue(prepared),
            arbitrationReadings = arbitrationReadings(findings),
            receptions = receptions(prepared),
            conclusions = conclusions(findings),
        )
    }

    fun evolve(contracts: SelfContracts, chronicle: KnowledgeChronicle): SelfContracts =
        contracts.copy(
            evolution = chronicle.transitions
                .filter { it.kind != TransitionKind.UNCHANGED }
                .map { EvolutionContract(it.step, it.method, it.subject, it.kind.name, it.motivatedBy, it.explanationFr) },
        )

    fun proposals(findings: List<SelfFinding>, contracts: SelfContracts): List<SelfProposal> {
        val out = mutableListOf<SelfProposal>()
        val missing = findings.filter { finding ->
            finding.limits.any { it in setOf("DISTANCE_ABSENT", "REPS_ABSENT", "PACE_NOT_COMPUTABLE", "TERRAIN_UNKNOWN", "TEST_CONDITIONS_UNMET", "TECHNIQUE_UNKNOWN") }
        }
        if (missing.isNotEmpty()) {
            out += proposal("DATA_COMPLETION", missing.map { it.id }, listOf("P4_REQUIRED", "JOURNAL_UNCHANGED"))
        }
        val restrictions = findings.filter { it.method == "CONSTRAINT_DECLARED" }
        if (restrictions.isNotEmpty() && contracts.regions.isNotEmpty()) {
            out += proposal("RESTRICTION_CHECK", restrictions.map { it.id }, listOf("P4_REQUIRED", "DECLARED_RESTRICTION_ONLY", "NOT_A_DIAGNOSIS"))
        }
        val thinGoals = findings.filter { it.method == "GOAL_LINK" && it.status != EvidenceStatus.CONSTAT }
        if (thinGoals.isNotEmpty()) {
            out += proposal("GOAL_REVIEW", thinGoals.map { it.id }, listOf("P4_REQUIRED", "NO_PROGRESS_PROMISE"))
        }
        val progress = findings.filter {
            it.method in setOf("STRENGTH_SERIES", "RUN_SERIES") &&
                (it.status == EvidenceStatus.CONSTAT || it.status == EvidenceStatus.TENDANCE_CONDITIONNELLE)
        }
        if (progress.isNotEmpty()) {
            out += proposal("VERIFY_PROGRESSION", progress.map { it.id }, listOf("P4_REQUIRED", "NOT_A_GLOBAL_PROGRESS"))
        }
        val families = findings.filter { it.method == "FREQUENCY" }.flatMap { finding -> finding.values.filter { it.code == "family" } }
        if (families.size >= 2) {
            out += proposal("REBALANCE_SESSIONS", findings.filter { it.method == "FREQUENCY" }.map { it.id }, listOf("P4_REQUIRED", "OBSERVED_DISTRIBUTION_ONLY"))
        }
        val arbitrations = findings.filter { it.method == "GOAL_ARBITRATION" }
        if (arbitrations.isNotEmpty()) {
            out += proposal("COMPARE_P6", arbitrations.map { it.id }, listOf("P4_REQUIRED", "NO_COMPETING_PRESCRIPTION"))
        }
        val thinEvidence = findings.filter {
            it.status == EvidenceStatus.INSUFFISANT ||
                (it.status == EvidenceStatus.HYPOTHESE && it.method in setOf("STRENGTH_SERIES", "RUN_SERIES", "RUN_TEST"))
        }
        if (thinEvidence.isNotEmpty()) {
            out += proposal("REQUEST_TEST", thinEvidence.map { it.id }, listOf("P4_REQUIRED", "INSUFFICIENT_OBSERVATIONS"))
        }
        return out.map { it.copy(executes = false) }
    }

    fun suggestions(findings: List<SelfFinding>): List<SelfSuggestion> {
        val out = mutableListOf<SelfSuggestion>()
        fun add(family: String, ids: List<String>, motive: String, limits: List<String>, recheck: String) {
            if (ids.isEmpty()) return
            val sorted = ids.distinct().sorted()
            out += SelfSuggestion(
                id = "sg-" + sha256(family + "|" + sorted.joinToString(",")).take(16),
                family = family,
                motiveFr = motive,
                sources = sorted,
                limits = limits.distinct().sorted(),
                recheckFr = recheck,
                actionFamily = family,
                confirmation = "P4_REQUIRED",
                executes = false,
                authority = "Codex-P4",
            )
        }
        add(
            "VERIFY_PROGRESSION",
            findings.filter {
                it.method in setOf("STRENGTH_SERIES", "RUN_SERIES") &&
                    (it.status == EvidenceStatus.CONSTAT || it.status == EvidenceStatus.TENDANCE_CONDITIONNELLE)
            }.map { it.id },
            "Une série comparable est déjà là. Vérifier la progression est une relecture, pas une preuve de progression globale.",
            listOf("NOT_A_GLOBAL_PROGRESS", "P4_REQUIRED"),
            "Même protocole, même type de charge, effectif et fraîcheur à recontrôler.",
        )
        add(
            "REVIEW_GOAL",
            findings.filter { it.method == "GOAL_LINK" && it.status != EvidenceStatus.CONSTAT }.map { it.id },
            "Revoir un objectif dont l'exposition ou les tests ne suffisent pas. Aucune promesse de progrès.",
            listOf("NO_PROGRESS_PROMISE", "P4_REQUIRED"),
            "Échéance, qualité et activités réellement reliées.",
        )
        val familyCount = findings.filter { it.method == "FREQUENCY" }.flatMap { it.values.filter { value -> value.code == "family" } }.size
        if (familyCount >= 2) {
            add(
                "REBALANCE_SESSIONS",
                findings.filter { it.method == "FREQUENCY" }.map { it.id },
                "Plusieurs familles ont été observées. Réexaminer la répartition ne change pas le journal.",
                listOf("OBSERVED_DISTRIBUTION_ONLY", "P4_REQUIRED"),
                "Les familles comptées sont celles du journal, pas un agenda souhaité.",
            )
        }
        add(
            "COMPARE_P6",
            findings.filter { it.method == "GOAL_ARBITRATION" }.map { it.id },
            "Des objectifs sont déjà arbitrés par CoachPeriodization. Comparer des hypothèses P6 ne crée pas une prescription concurrente.",
            listOf("NO_COMPETING_PRESCRIPTION", "P4_REQUIRED"),
            "Relire Coach.build et n'appeler TrajectorySimulator que sur demande.",
        )
        add(
            "CLARIFY_RESTRICTION",
            findings.filter { it.method == "CONSTRAINT_DECLARED" }.map { it.id },
            "Clarifier une restriction déclarée. Ce n'est pas un diagnostic.",
            listOf("NOT_A_DIAGNOSIS", "DECLARED_RESTRICTION_ONLY", "P4_REQUIRED"),
            "Période, règles déclarées, et savoir si la restriction est échue.",
        )
        add(
            "REQUEST_TEST",
            findings.filter {
                it.status == EvidenceStatus.INSUFFISANT ||
                    (it.status == EvidenceStatus.HYPOTHESE && it.method in setOf("STRENGTH_SERIES", "RUN_SERIES", "RUN_TEST"))
            }.map { it.id },
            "Les observations ne suffisent pas. Un nouveau test n'est que proposé.",
            listOf("INSUFFICIENT_OBSERVATIONS", "P4_REQUIRED"),
            "Protocole identique, conditions de test, effectif minimal.",
        )
        return out
    }

    private fun contradictions(findings: List<SelfFinding>): List<ContradictionContract> =
        findings.filter { it.sample.coherence == CoherenceLevel.CONTRADICTORY || "CONTRADICTORY_SERIES" in it.limits }
            .map { ContradictionContract(it.id, it.subject, kept = true, it.whyFr) }

    private fun declaredLoads(prepared: Prepared): List<DeclaredLoadContract> {
        val zone = prepared.zone.id
        return prepared.activities.flatMap { activity ->
            activity.sets.filter { it.block == Block.MAIN }.map { set ->
                DeclaredLoadContract(set.exercise, weekCivil(set.at, zone), set.load.kind.name, set.load.kg, set.reps, activity.id)
            }
        }.sortedWith(compareBy({ it.weekCivil }, { it.exerciseId }, { it.activityId }, { it.loadKind }))
    }

    private fun preferences(prepared: Prepared): List<PreferenceContract> {
        val settings = prepared.journal.input.settings
        if (settings.coachPreferredPlan == null && settings.coachPreferredQuality == null) return emptyList()
        return listOf(
            PreferenceContract(
                settings.coachPreferredPlan,
                settings.coachPreferredQuality,
                settings.coachPreferenceAt,
                observedHabit = false,
                "Préférence explicitement choisie. Une habitude observée ne la remplace pas et n'est pas écrite dans les réglages.",
            ),
        )
    }

    private fun proposal(family: String, findingIds: List<String>, constraints: List<String>): SelfProposal {
        val ids = findingIds.distinct().sorted()
        return SelfProposal(
            id = "sp-" + sha256(family + "|" + ids.joinToString(",")).take(16),
            family = family,
            findingIds = ids,
            constraints = constraints,
            confirmation = "P4_REQUIRED",
            executes = false,
            authority = "Codex-P4",
        )
    }

    private fun conclusions(findings: List<SelfFinding>): List<ConclusionReading> =
        findings.filter { it.method in setOf("STRENGTH_SERIES", "RUN_SERIES", "RUN_TEST") }.map { finding ->
            val first = finding.values.firstOrNull { it.code == "first" }?.amount
            val last = finding.values.firstOrNull { it.code == "last" }?.amount
            val span = ((finding.periodUntil - finding.periodFrom) / 86_400_000L).coerceAtLeast(0)
            val comparable = finding.sample.comparable
            val enough = comparable >= SelfCriteria.STAGNATION_MIN_COMPARABLE &&
                span >= SelfCriteria.STAGNATION_MIN_SPAN_DAYS &&
                finding.sample.freshness == FreshnessLevel.FRESH &&
                finding.sample.comparability != ComparabilityLevel.NOT_COMPARABLE
            val scale = if (first == null || last == null) null else maxOf(kotlin.math.abs(first), kotlin.math.abs(last))
            val relative = if (scale == null || scale == 0.0 || first == null || last == null) null else kotlin.math.abs(last - first) / scale
            val kind = when {
                !enough || relative == null -> ConclusionKind.INSUFFICIENT
                relative <= SelfCriteria.STAGNATION_RELATIVE_BAND -> ConclusionKind.STAGNATION
                finding.sample.coherence == CoherenceLevel.COHERENT -> ConclusionKind.PROGRESSION_OBSERVED
                else -> ConclusionKind.INSUFFICIENT
            }
            val why = when (kind) {
                ConclusionKind.PROGRESSION_OBSERVED ->
                    "Écart constaté entre la première et la dernière valeur comparable, au-delà de la bande relative de ${SelfCriteria.STAGNATION_RELATIVE_BAND}. Ce n'est pas une cause et ce n'est pas une promesse."
                ConclusionKind.STAGNATION ->
                    "Stagnation au sens du logiciel : au moins ${SelfCriteria.STAGNATION_MIN_COMPARABLE} points comparables, ${SelfCriteria.STAGNATION_MIN_SPAN_DAYS} jours, protocole ${finding.sample.comparability}, amplitude dans la bande relative de ${SelfCriteria.STAGNATION_RELATIVE_BAND}. Ce n'est pas une mesure physiologique."
                ConclusionKind.INSUFFICIENT ->
                    "Données insuffisantes pour distinguer une progression constatée d'une stagnation : il faut au moins ${SelfCriteria.STAGNATION_MIN_COMPARABLE} points comparables, ${SelfCriteria.STAGNATION_MIN_SPAN_DAYS} jours, un protocole comparable, des valeurs fraîches, et une amplitude lisible."
            }
            ConclusionReading(
                finding.id, kind, EpistemicNature.DEDUCTION, comparable, span,
                finding.sample.comparability, SelfCriteria.STAGNATION_RELATIVE_BAND, why,
            )
        }

    private fun progress(findings: List<SelfFinding>): List<ProgressReading> =
        findings.filter { it.method in setOf("STRENGTH_SERIES", "RUN_SERIES", "RUN_TEST", "GOAL_LINK") }
            .map { ProgressReading(it.id, it.method, it.nature, it.status, it.engine) }

    private fun coverage(prepared: Prepared): List<CoverageReading> =
        prepared.trajectory?.coverage.orEmpty().map {
            CoverageReading(it.goal.id, it.status, it.compatiblePlans, "CoachCoverage")
        }

    private fun fatigue(prepared: Prepared): List<FatigueReading> {
        val anatomy = prepared.trajectory?.anatomy?.zones.orEmpty().map { zone ->
            FatigueReading(
                zone.zone,
                zone.score,
                physiologicalMeasurement = null,
                declaredRestrictionIds = emptyList(),
                nature = EpistemicNature.DEDUCTION,
                engine = "AnatomicalLoad",
            )
        }
        val declared = prepared.journal.input.pain.filter { it.at <= prepared.now }.sortedBy { it.id }.map { pain ->
            FatigueReading(
                pain.zone,
                softwareIndex = null,
                physiologicalMeasurement = null,
                declaredRestrictionIds = listOf(pain.id),
                nature = EpistemicNature.DECLARATION,
                engine = "journal",
            )
        }
        return anatomy + declared
    }

    private fun arbitrationReadings(findings: List<SelfFinding>): List<ArbitrationReading> =
        findings.filter { it.method == "GOAL_ARBITRATION" }
            .map { ArbitrationReading(it.id, it.subject, "CoachPeriodization", it.whyFr) }

    private fun receptions(prepared: Prepared): List<EngineReception> {
        val coach = prepared.trajectory != null
        return listOf(
            EngineReception("CoachCoverage", coach, "Lecture de trajectory.coverage déjà produit par Coach.build. Pas un second calcul."),
            EngineReception("AnatomicalLoad", coach, "Indice logiciel déjà produit. physiologicalMeasurement reste absent."),
            EngineReception("CoachPeriodization", coach, "Arbitrages déjà produits par Coach.build. Pas un second moteur de programmation."),
            EngineReception("TrajectorySimulator", false, "Non appelé par read. Seulement compareHypotheses, sur demande explicite."),
            EngineReception("SportPlanner", false, "Non appelé par read. La semaine et la revue du dimanche l'appellent explicitement."),
        )
    }

    private fun questions(findings: List<SelfFinding>, prepared: Prepared): List<SelfQuestion> {
        val out = mutableListOf<SelfQuestion>()
        findings.forEach { finding ->
            if ("TERRAIN_UNKNOWN" in finding.limits) {
                out += SelfQuestion("q-terrain-${finding.id}", finding.subject, "Le parcours comparé était-il le même, mesuré et plat ?", finding.id)
            }
            if (finding.sample.repetition == RepetitionLevel.ISOLATED) {
                out += SelfQuestion("q-isolee-${finding.id}", finding.subject, "Quels autres enregistrements comparables manquent pour quitter le statut d'observation isolée ?", finding.id)
            }
            if (finding.status == EvidenceStatus.INSUFFISANT) {
                out += SelfQuestion("q-insuffisant-${finding.id}", finding.subject, "Quelles données manquent pour conclure sur ce sujet ?", finding.id)
            }
        }
        if (prepared.withheldHealth > 0) {
            out += SelfQuestion(
                "q-sante",
                "health",
                "Le consentement Santé couvre-t-il la période demandée ? Les mesures hors fenêtre ne sont pas lues.",
                null,
            )
        }
        return out.distinctBy { it.id }
    }
}
