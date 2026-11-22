package com.programmesport

import java.time.DayOfWeek
import java.time.Instant
import java.time.temporal.TemporalAdjusters
import kotlin.math.max
import kotlin.math.min

/**
 * Cycle de vie, boucles et comparaisons du modèle de soi.
 * Tout est recalculé à l'appel. Aucune mémoire durable, aucune écriture.
 */
internal object SelfLife {
    const val HYPOTHESIS_HORIZON_MIN = 1
    const val HYPOTHESIS_HORIZON_MAX = 1096

    fun chronicle(pack: Pack, snapshots: List<SelfJournal>, now: Long): KnowledgeChronicle {
        if (snapshots.isEmpty()) return KnowledgeChronicle(emptyList(), false, true, "absent", "absent", false)
        if (snapshots.size == 1) {
            val fingerprint = SelfDiff.fingerprint(snapshots.first())
            return KnowledgeChronicle(emptyList(), false, true, fingerprint, fingerprint, false)
        }
        val reports = snapshots.map { SelfModel.read(pack, it, now) }
        val transitions = mutableListOf<KnowledgeTransition>()
        var dataChanged = false
        var reorderOnly = true
        for (index in 0 until snapshots.lastIndex) {
            val leftFingerprint = SelfDiff.fingerprint(snapshots[index])
            val rightFingerprint = SelfDiff.fingerprint(snapshots[index + 1])
            if (leftFingerprint != rightFingerprint) {
                dataChanged = true
                reorderOnly = false
            }
            if (reports[index].findings != reports[index + 1].findings) reorderOnly = false
            transitions += SelfDiff.knowledge(reports[index].findings, reports[index + 1].findings, index + 1)
        }
        return KnowledgeChronicle(
            transitions,
            dataChanged,
            reorderOnly && !dataChanged,
            SelfDiff.fingerprint(snapshots.first()),
            SelfDiff.fingerprint(snapshots.last()),
            persisted = false,
        )
    }

    fun dayBrief(pack: Pack, journal: SelfJournal, now: Long, lastConsultedAt: Long): DayBrief {
        val report = SelfModel.read(pack, journal, now)
        val changed = report.findings.filter { finding ->
            finding.sources.any { source -> source.at != null && source.at > lastConsultedAt && source.at <= now }
        }.sortedBy { it.id }
        val ids = changed.map { it.id }.toSet()
        val decisions = report.suggestions.filter { suggestion -> suggestion.sources.any { it in ids } }
        val short = changed.isEmpty()
        val why = if (short) {
            "Rien de nouveau depuis la dernière consultation."
        } else {
            "Depuis la dernière consultation, ${changed.size} connaissances s'appuient sur des observations de la fenêtre. ${decisions.size} sujets pourraient demander une décision. Rien n'est exécuté. $NOT_A_CAUSE"
        }
        return DayBrief(lastConsultedAt, now, report.zoneId, changed, decisions, short, why, persisted = false, writes = false, scheduled = false)
    }

    /**
     * Réception #209 (`a99de487`) : leur `sundayReview` ré-inline la préparation et
     * recalcule `findings` sur place. Garder [sundayReviewOf]. Ne pas fusionner les
     * deux corps : un seul passage de `findings`, celui que le chapitre réutilise.
     */
    fun sundayReview(pack: Pack, journal: SelfJournal, now: Long): SundayReview =
        sundayReviewOf(SelfCompute.prepare(pack, journal, now))

    /**
     * Même revue que [sundayReview], à partir d'une préparation déjà calculée.
     * Point de réception P8-E : la revue du dimanche ne relance pas Coach.build.
     */
    internal fun sundayReviewOf(prepared: Prepared, findings: List<SelfFinding> = SelfCompute.findings(prepared).sortedBy { it.id }): SundayReview {
        val zone = prepared.zone.id
        val now = prepared.now
        val journal = prepared.journal
        val pack = prepared.pack
        val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val endSunday = if (date.dayOfWeek == DayOfWeek.SUNDAY) date else date.with(TemporalAdjusters.previous(DayOfWeek.SUNDAY))
        val monday = endSunday.minusDays(6)
        val start = monday.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = endSunday.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val previousMonday = monday.minusDays(7)
        val previousStart = previousMonday.atStartOfDay(zone).toInstant().toEpochMilli()
        val observed = prepared.activities.filter { ActivityFacts.isObserved(it) }
        val current = observed.filter { it.at in start until end }
        val previous = observed.filter { it.at in previousStart until start }
        val comparable = current.isNotEmpty() && previous.isNotEmpty()
        val inWindow = findings.filter { finding ->
            finding.sources.any { source -> source.at != null && source.at in start until end }
        }
        val qualities = inWindow.filter { it.method == "QUALITY_EXPOSURE" }.map { it.subject.removePrefix("quality:") }.distinct().sorted()
        val goalIds = inWindow.filter { it.method == "GOAL_LINK" }.map { it.subject.removePrefix("goal:") }.distinct().sorted()
        val availability = availability(pack, journal, prepared, now, zone)
        val comparison = if (comparable) {
            "La semaine précédente est comparable : les deux ont au moins une activité enregistrée, dans le même fuseau déclaré."
        } else {
            "La semaine précédente n'est pas comparable. Une semaine sans enregistrement n'est pas une inactivité."
        }
        return SundayReview(
            start, end, previousStart, start, monday.toString(), endSunday.plusDays(1).toString(), zone.id,
            comparable, current.size, previous.size, qualities, goalIds, availability, inWindow,
            "Revue du dimanche, semaine civile $monday → ${endSunday.plusDays(1)}. " +
                (if (current.isEmpty()) "Aucune activité enregistrée. " else "${current.size} activités enregistrées. ") +
                "$comparison $NOT_A_CAUSE",
            persisted = false, writes = false, scheduled = false,
        )
    }

    fun comparePeriods(left: ObservedPeriod, right: ObservedPeriod): ComparisonVerdict {
        val criteria = mutableListOf<String>()
        val limits = mutableListOf<String>()
        val leftSpan = left.until - left.from
        val rightSpan = right.until - right.from
        val spansOk = leftSpan > 0 && rightSpan > 0 &&
            max(leftSpan, rightSpan).toDouble() / min(leftSpan, rightSpan).toDouble() <= SelfCriteria.SOLID_SPAN_RATIO + 1e-9
        criteria += if (spansOk) "PERIODS_COMPARABLE" else "PERIODS_NOT_COMPARABLE"
        if (!spansOk) limits += "PERIODS_NOT_COMPARABLE"
        val protocolOk = left.protocol == right.protocol
        criteria += if (protocolOk) "PROTOCOL_IDENTICAL" else "PROTOCOL_MISMATCH"
        if (!protocolOk) limits += "PROTOCOL_MISMATCH"
        val unitOk = left.unit == right.unit
        criteria += if (unitOk) "UNIT_IDENTICAL" else "UNIT_MISMATCH"
        if (!unitOk) limits += "UNIT_MISMATCH"
        val zoneOk = left.zoneId == right.zoneId
        criteria += if (zoneOk) "ZONE_IDENTICAL" else "ZONE_MISMATCH"
        if (!zoneOk) limits += "ZONE_MISMATCH"
        val confoundersOk = left.confounders == right.confounders
        criteria += if (confoundersOk) "CONFOUNDERS_CONTROLLED" else "CONFOUNDERS_UNCONTROLLED"
        if (!confoundersOk) limits += "CONFOUNDERS_UNCONTROLLED"
        val pointsOk = left.points >= SelfCriteria.SOLID_MIN_POINTS && right.points >= SelfCriteria.SOLID_MIN_POINTS
        criteria += if (pointsOk) "MIN_POINTS" else "MIN_POINTS_NOT_MET"
        if (!pointsOk) limits += "MIN_POINTS_NOT_MET"
        val solid = spansOk && protocolOk && unitOk && zoneOk && confoundersOk && pointsOk
        val sentence = if (solid) {
            "Les deux périodes sont comparables : durées proches, protocole identique, unité identique, confondants connus contrôlés, au moins ${SelfCriteria.SOLID_MIN_POINTS} observations chacune. tu progresses mieux ainsi, au seul sens de l'écart entre « ${left.organizationFr} » et « ${right.organizationFr} ». $NOT_A_CAUSE"
        } else {
            "Cette organisation a été observée pendant cette période (${left.organizationFr}). Cette organisation a été observée pendant l'autre période (${right.organizationFr}). La comparaison n'est pas assez solide. $NOT_A_CAUSE"
        }
        return ComparisonVerdict(
            solid,
            if (solid) EvidenceStatus.TENDANCE_CONDITIONNELLE else EvidenceStatus.INSUFFISANT,
            if (solid) listOf("NOT_A_CAUSE") else (limits + "COMPARISON_NOT_SOLID").distinct().sorted(),
            sentence,
            criteria,
        )
    }

    fun compareHypotheses(
        pack: Pack,
        journal: SelfJournal,
        now: Long,
        hypotheses: List<TrajectoryHypothesis>,
        horizonDays: Int,
    ): HypothesisComparison {
        val ids = hypotheses.map { it.id }
        if (horizonDays !in HYPOTHESIS_HORIZON_MIN..HYPOTHESIS_HORIZON_MAX) {
            return HypothesisComparison(
                hypothesisIds = ids,
                acceptedIds = emptyList(),
                refusedIds = ids,
                comparisonCount = 0,
                executes = false,
                persisted = false,
                writes = false,
                engine = "TrajectorySimulator",
                whyFr = "Horizon demandé : $horizonDays jour(s). La plage lisible est $HYPOTHESIS_HORIZON_MIN..$HYPOTHESIS_HORIZON_MAX. Aucune comparaison n'a été calculée. Aucun horizon de repli n'est appliqué. Aucune proposition n'est exécutée et aucune date n'est ajoutée. $NOT_A_CAUSE",
                simulatorCalled = false,
                refusal = HypothesisRequestRefusal.HORIZON_OUT_OF_RANGE,
            )
        }
        val prepared = SelfCompute.prepare(pack, journal, now)
        val pain = journal.input.pain.map { it.copy(note = null, medicalAdvice = null, perceivedKind = null, trigger = null) }
        val facts = UserTrajectoryFacts(
            journal.input.copy(activities = prepared.activities, pain = pain),
            prepared.tests,
            journal.engagements,
            plannedActivities = journal.entries.asSequence().filter { !it.deleted && it.kind=="activity" }
                .map { Codec.json.decodeFromString<Activity>(it.payload) }
                .filter { it.state==ActivityState.PLANNED }.toList(),
        )
        val simulation = runCatching {
            TrajectorySimulator.simulate(pack, SimulationRequest(facts, hypotheses, now, horizonDays))
        }.getOrNull()
        if (simulation == null) {
            return HypothesisComparison(
                ids, emptyList(), ids, 0, false, false, false, "TrajectorySimulator",
                "Le simulateur n'a pas pu être lu. Aucune proposition n'est exécutée et aucune date n'est ajoutée. $NOT_A_CAUSE",
                simulatorCalled = true,
                refusal = HypothesisRequestRefusal.SIMULATOR_UNAVAILABLE,
            )
        }
        return HypothesisComparison(
            ids,
            simulation.arms.filter { it.accepted }.map { it.hypothesisId },
            simulation.arms.filter { !it.accepted }.map { it.hypothesisId },
            simulation.comparisons.size,
            executes = false,
            persisted = false,
            writes = false,
            engine = "TrajectorySimulator",
            whyFr = "Comparaison demandée des hypothèses ${ids.joinToString(", ").ifEmpty { "aucune" }}. Moteur TrajectorySimulator. Les arbitrages du Coach restent ceux de Coach.build. Aucune date n'est ajoutée à une proposition du Coach. Rien n'est adopté. $NOT_A_CAUSE",
            simulatorCalled = true,
            refusal = null,
            differences = simulation.comparisons.map { row ->
                ComparisonDifference(
                    row.beforeId,
                    row.afterId,
                    row.refused,
                    row.conditionalMinutesAfter - row.conditionalMinutesBefore,
                    row.conditionalSessionsAfter - row.conditionalSessionsBefore,
                )
            },
            uncertainties = simulation.limits,
        )
    }

    private fun availability(pack: Pack, journal: SelfJournal, prepared: Prepared, now: Long, zone: java.time.ZoneId): List<UsedValue> {
        val values = mutableListOf<UsedValue>()
        val minutes = journal.input.settings.weeklyMinutes
        if (minutes.isNullOrEmpty()) {
            values += UsedValue("availability", null, "status", "AVAILABILITY_UNKNOWN", EpistemicNature.DECLARATION)
        } else {
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            for (offset in 0 until 7) {
                val day = today.plusDays(offset.toLong())
                val declared = minutes[day.dayOfWeek.value]
                if (declared != null) values += UsedValue("availability", declared.toDouble(), "min", day.toString(), EpistemicNature.DECLARATION)
            }
            if (values.isEmpty()) values += UsedValue("availability", null, "status", "AVAILABILITY_UNKNOWN", EpistemicNature.DECLARATION)
        }
        if (journal.engagements.isEmpty()) {
            values += UsedValue("future_engagements", null, "status", "ENGAGEMENTS_UNKNOWN", EpistemicNature.DEDUCTION)
        } else {
            val plan = runCatching {
                SportPlanner.plan(
                    pack,
                    journal.input.copy(activities = prepared.activities, settings = journal.input.settings.copy(timeZoneId = zone.id)),
                    journal.engagements,
                    now,
                    7,
                    commitmentsOnly = true,
                )
            }.getOrNull()
            if (plan == null) values += UsedValue("future_engagements", null, "status", "PLANNER_UNAVAILABLE", EpistemicNature.DEDUCTION)
            else values += UsedValue("future_engagements", plan.occurrences.count { (it.movedTo?.startAt ?: it.startAt) >= now }.toDouble(), "count", null, EpistemicNature.DEDUCTION)
        }
        return values
    }
}
