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
        return SelfContracts(
            qualities, exercises, frequencies, goals, periods, regions, trends, reserves, provenance, questions(findings, prepared),
        )
    }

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
        return out.map { it.copy(executes = false) }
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
