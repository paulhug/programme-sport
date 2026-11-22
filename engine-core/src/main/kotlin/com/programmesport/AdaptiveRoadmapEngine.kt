package com.programmesport

import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

object AdaptiveRoadmapEngine {
    private const val DAY = 86400000L

    fun buildForGoal(
        pack: Pack,
        goal: Goal,
        input: Input,
        tests: List<TestResult>,
        observations: List<Observation>,
        trajectory: CoachTrajectory?,
        now: Long,
        revisions: List<RoadmapRevision> = emptyList(),
    ): AdaptiveRoadmap = buildResolvedGoal(pack,CurrentGoalMetadata.read(goal,input),input,tests,observations,trajectory,now,revisions)

    /** The program entry point supplies its actual parent and resolves these metadata itself. */
    private fun buildResolvedGoal(pack:Pack,goal:Goal,input:Input,tests:List<TestResult>,observations:List<Observation>,
        trajectory:CoachTrajectory?,now:Long,revisions:List<RoadmapRevision> = emptyList()):AdaptiveRoadmap {
        val series = GoalProgress.series(pack, goal, input, tests, observations, now)
        val bestSeries = series.firstOrNull() ?: GoalSeries("none", "Aucun relevé", GoalProgress.analyze(pack, goal, input, tests, observations, now))
        val review = bestSeries.review

        val startingPoint = buildStartingPoint(goal, review, now)
        val target = buildTarget(pack, goal)
        val missingData = buildMissingData(goal, review, input, now)

        val progressFraction = review.observedProgress ?: 0.0
        val (appreciation, explanation) = evaluateTrajectory(goal, review, missingData, now, calendarZone(input))

        val activePain = input.pain.filter { it.status != "resolved" && (it.until == null || (it.until ?: 0L) > now) }
        val risksAndBlockers = buildRisks(goal, activePain, trajectory, missingData, appreciation)

        val chapters = generateChapters(goal, startingPoint, target, progressFraction, now)
        val currentChapterIdx = determineCurrentChapter(progressFraction, missingData.isNotEmpty(), chapters)

        val currentChapter = chapters.getOrNull(currentChapterIdx)
        val nextMilestone = currentChapter?.milestones?.firstOrNull { !it.achieved }
            ?: chapters.flatMap { it.milestones }.firstOrNull { !it.achieved }
            ?: chapters.lastOrNull()?.milestones?.lastOrNull()

        val upcomingSessions = extractUpcomingSessions(goal, trajectory)
        val qualitiesStatus = evaluateQualities(pack, goal, input, trajectory, activePain)

        val canAdvance = appreciation == TrajectoryAppreciation.EN_AVANCE

        return AdaptiveRoadmap(
            id = "roadmap-goal-${goal.id}",
            entityId = goal.id,
            kind = "goal",
            title = goal.name,
            startingPoint = startingPoint,
            target = target,
            deadline = goal.deadline,
            priority = ProgrammingPriority.from(goal.priority),
            missingOrUnreliableData = missingData,
            chapters = chapters.mapIndexed { idx, ch ->
                val status = when {
                    idx < currentChapterIdx -> ChapterStatus.COMPLETED
                    idx == currentChapterIdx -> ChapterStatus.CURRENT
                    else -> ChapterStatus.UPCOMING
                }
                ch.copy(status = status)
            },
            currentChapterIndex = currentChapterIdx,
            nextMilestone = nextMilestone,
            upcomingProbableSessions = upcomingSessions,
            risksAndBlockers = risksAndBlockers,
            trajectoryAppreciation = appreciation,
            trajectoryExplanation = explanation,
            qualitiesStatus = qualitiesStatus,
            revisions = revisions,
            canAdvanceMilestone = canAdvance,
            generatedAt = now,
        )
    }

    fun buildForProgram(
        pack: Pack,
        program: GoalProgram,
        goals: List<Goal>,
        input: Input,
        tests: List<TestResult>,
        observations: List<Observation>,
        trajectory: CoachTrajectory?,
        now: Long,
        revisions: List<RoadmapRevision> = emptyList(),
    ): AdaptiveRoadmap {
        val childGoals = goals.filter { it.programId == program.id }.map { raw ->
            GoalPrograms.resolve(program,raw).let {raw.copy(priority=it.priority,deadline=it.deadline)}
        }
        val childRoadmaps = childGoals.map { buildResolvedGoal(pack, it, input, tests, observations, trajectory, now) }

        val effectiveDeadline = program.defaultDeadline
            ?: childGoals.mapNotNull { it.deadline }.minOrNull()
        val effectivePriority = program.defaultPriority?.let { ProgrammingPriority.from(it) }
            ?: ProgrammingPriority.MEDIUM

        val combinedMissing = childRoadmaps.flatMap { it.missingOrUnreliableData }.distinct()
        val combinedRisks = childRoadmaps.flatMap { it.risksAndBlockers }.distinct()

        val overallAppreciation = when {
            childRoadmaps.isEmpty() -> TrajectoryAppreciation.DONNEES_INSUFFISANTES
            childRoadmaps.any { it.trajectoryAppreciation == TrajectoryAppreciation.INSUFFISANTE } -> TrajectoryAppreciation.INSUFFISANTE
            childRoadmaps.any { it.trajectoryAppreciation == TrajectoryAppreciation.MARGE_FAIBLE } -> TrajectoryAppreciation.MARGE_FAIBLE
            childRoadmaps.all { it.trajectoryAppreciation == TrajectoryAppreciation.EN_AVANCE } -> TrajectoryAppreciation.EN_AVANCE
            childRoadmaps.any { it.trajectoryAppreciation == TrajectoryAppreciation.DONNEES_INSUFFISANTES } -> TrajectoryAppreciation.DONNEES_INSUFFISANTES
            else -> TrajectoryAppreciation.CONFORME
        }

        val explanation = when (overallAppreciation) {
            TrajectoryAppreciation.EN_AVANCE -> "L’ensemble des objectifs du programme progresse en avance sur les repères prévus."
            TrajectoryAppreciation.CONFORME -> "Trajectoire équilibrée : les objectifs progressent conformément aux prévisions d’entraînement."
            TrajectoryAppreciation.MARGE_FAIBLE -> "Progression globale conforme mais marge étroite sur un ou plusieurs objectifs rattachés."
            TrajectoryAppreciation.INSUFFISANTE -> "La cadence observée sur certains objectifs nécessite un réajustement pour tenir l’échéance du programme."
            TrajectoryAppreciation.DONNEES_INSUFFISANTES -> "Données de repère insuffisantes sur un ou plusieurs objectifs pour évaluer la trajectoire globale."
        } + if(effectiveDeadline?.let {GoalDates.days(it,now,calendarZone(input))<0}==true)
            " Échéance effective du ${GoalDates.display(effectiveDeadline,calendarZone(input))} à réexaminer avec toi ; aucun rattrapage ni nouvelle date n’est imposé."
        else ""

        val startingPoint = RoadmapStartingPoint(
            metric = "objectifs",
            value = childGoals.size.toDouble(),
            unit = "objectifs",
            at = program.created,
            fresh = true,
            sourceLabel = "Programme « ${program.title} »",
            notes = "${childGoals.count { it.status == GoalStatus.COMPLETE }} atteint(s) sur ${childGoals.size}",
        )

        val target = RoadmapTarget(
            metric = "achèvement",
            value = childGoals.size.toDouble(),
            unit = "objectifs validés",
            description = program.description ?: "Accomplissement coordonné des ${childGoals.size} objectifs du programme",
        )

        val chapters = generateProgramChapters(program, childRoadmaps, now)
        val currentChapterIdx = childRoadmaps.map { it.currentChapterIndex }.minOrNull() ?: 0
        val nextMilestone = childRoadmaps.mapNotNull { it.nextMilestone }.firstOrNull()

        val combinedQualities = childRoadmaps.flatMap { it.qualitiesStatus }
            .groupBy { it.qualityId }
            .map { (id, list) ->
                val worstStatus = list.map { it.status }.maxByOrNull { it.ordinal } ?: QualityStatus.STAGNATING
                RoadmapQualityImpact(id, list.first().qualityName, worstStatus, list.joinToString(" ; ") { it.explanation })
            }

        val upcomingSessions = childRoadmaps.flatMap { it.upcomingProbableSessions }.distinctBy { it.planId }.take(5)

        return AdaptiveRoadmap(
            id = "roadmap-program-${program.id}",
            entityId = program.id,
            kind = "program",
            title = program.title,
            startingPoint = startingPoint,
            target = target,
            deadline = effectiveDeadline,
            priority = effectivePriority,
            missingOrUnreliableData = combinedMissing,
            chapters = chapters.mapIndexed { idx, ch ->
                val status = when {
                    idx < currentChapterIdx -> ChapterStatus.COMPLETED
                    idx == currentChapterIdx -> ChapterStatus.CURRENT
                    else -> ChapterStatus.UPCOMING
                }
                ch.copy(status = status)
            },
            currentChapterIndex = currentChapterIdx,
            nextMilestone = nextMilestone,
            upcomingProbableSessions = upcomingSessions,
            risksAndBlockers = combinedRisks,
            trajectoryAppreciation = overallAppreciation,
            trajectoryExplanation = explanation,
            qualitiesStatus = combinedQualities,
            revisions = revisions,
            canAdvanceMilestone = overallAppreciation == TrajectoryAppreciation.EN_AVANCE,
            generatedAt = now,
        )
    }

    private fun buildStartingPoint(goal: Goal, review: GoalAnalysis, now: Long): RoadmapStartingPoint {
        val point = review.baseline ?: review.facts.firstOrNull()?.point
        val fresh = point?.let { now - it.at in 0 until 28 * DAY } == true
        return RoadmapStartingPoint(
            metric = goal.metric,
            value = point?.value ?: goal.baseline,
            unit = goal.unit,
            at = point?.at ?: goal.baselineAt ?: goal.created,
            fresh = fresh,
            sourceLabel = review.facts.firstOrNull()?.source ?: "Relevé initial",
            notes = if (!fresh) "Dernier repère datant de plus de 28 jours" else null,
        )
    }

    /** Pace and duration are formatted by RunningGoals, which is also what the assistant
     *  review and the goal drafts use: one implementation, so a pace can never be written
     *  two different ways in the product. */
    private fun paceLabel(secondsPerKm: Double): String = RunningGoals.paceLabel(secondsPerKm)

    private fun durationLabel(totalSeconds: Double): String = RunningGoals.durationLabel(totalSeconds)

    /** Meters for any running time-goal: freely-typed custom distances, and named presets
     *  (5 km, 10 km, semi, marathon…) whose distance lives on their TestProtocol in the pack.
     *  Reuses the canonical resolver so a metric naming edge case is fixed once, not twice. */
    private fun raceDistanceMeters(pack: Pack, goal: Goal): Double? =
        RunningGoals.protocol(pack, goal)?.guided
            ?.takeIf { it.mode == BenchmarkMode.RUN_TIME }?.distanceM

    private fun buildTarget(pack: Pack, goal: Goal): RoadmapTarget {
        val spec = goal.exerciseTarget
        val raceMeters = raceDistanceMeters(pack, goal)
        val targetSeconds = goal.target
        val desc = when {
            spec != null -> {
                "${spec.exercise} · ${spec.measure.label}" +
                    (spec.reps?.let { " · $it reps" } ?: "") +
                    (spec.windowSeconds?.let { " · fenêtre ${it}s" } ?: "") +
                    (if (spec.perSide) " · par côté" else "")
            }
            raceMeters != null && raceMeters > 0 && targetSeconds != null && targetSeconds > 0 -> {
                val km = raceMeters / 1000.0
                val secondsPerKm = targetSeconds / km
                "${number(km)} km en ${durationLabel(targetSeconds)} · allure cible ${paceLabel(secondsPerKm)}"
            }
            goal.target != null -> "${goal.target} ${goal.unit}"
            else -> "Progrès mesuré séance après séance"
        }
        return RoadmapTarget(
            metric = goal.metric,
            value = goal.target,
            unit = goal.unit,
            description = desc,
        )
    }

    private fun buildMissingData(goal: Goal, review: GoalAnalysis, input: Input, now: Long): List<String> {
        val issues = mutableListOf<String>()
        issues.addAll(review.dataIssues)
        val latest = review.latest
        if (latest != null && now - latest.at > 28 * DAY && review.dataIssues.none { it.contains("28 jours") }) {
            issues += "Le dernier repère comparable date de plus de 28 jours (${GoalDates.display(latest.at)})."
        }
        if (goal.target == null && review.dataIssues.none { it.contains("cible") }) {
            issues += "Aucune cible chiffrée définie : l’évaluation reste qualitative."
        }
        return issues.distinct()
    }

    private fun calendarZone(input:Input):ZoneId = runCatching {
        ZoneId.of(input.settings.timeZoneId ?: ZoneId.systemDefault().id)
    }.getOrDefault(ZoneId.systemDefault())

    private fun evaluateTrajectory(
        goal: Goal,
        review: GoalAnalysis,
        missingData: List<String>,
        now: Long,
        zone:ZoneId,
    ): Pair<TrajectoryAppreciation, String> {
        val target = goal.target
        val latest = review.latest
        val achievement=review.achievement
        val calendar=CoachPeriodization.review(goal,now,zone)
        fun datedFact()=if(achievement!=null) " "+review.projection else ""
        if(calendar.phase==CoachPhase.REVIEW) return TrajectoryAppreciation.DONNEES_INSUFFISANTES to
            ("Échéance du ${GoalDates.display(requireNotNull(goal.deadline),zone)} (${zone.id}) passée : à réexaminer avec toi, sans rattrapage ni nouvelle date automatique."+datedFact())
        if(calendar.phase==CoachPhase.EVENT_DAY && achievement?.currentComparable!=true)
            return TrajectoryAppreciation.DONNEES_INSUFFISANTES to
                ("Échéance aujourd’hui (${zone.id}) : résultat à confirmer ; aucune date future n’est ramenée automatiquement à cette journée."+datedFact())

        if (target == null || latest == null) {
            // V1.1 : « Données insuffisantes » laissait croire que l'ambition n'était pas prise en compte.
            return TrajectoryAppreciation.DONNEES_INSUFFISANTES to if (goal.ambitionConfiguration != null)
                "Ton ambition est en route : ouvre-la pour voir les séances de ton chemin, place-les dans ton planning et enregistre-les. La prévision apparaîtra après quelques séances."
            else "Les données actuelles ne permettent pas d’établir une prévision objective. Complète tes repères."
        }

        if(achievement?.currentComparable==true) {
            return TrajectoryAppreciation.EN_AVANCE to review.projection
        }
        // A dated achievement survives a later partial, but cannot validate today's trajectory.
        if(achievement!=null && achievement.fact.point==latest) {
            return TrajectoryAppreciation.DONNEES_INSUFFISANTES to review.projection
        }

        if (missingData.size >= 2) {
            return TrajectoryAppreciation.DONNEES_INSUFFISANTES to
                "Les données actuelles ne permettent pas d’établir une prévision objective. Complète tes repères."
        }

        val deadline = goal.deadline
        val forecast = review.forecast

        if (deadline == null) {
            return when (review.trend) {
                "Évolution favorable observée" -> TrajectoryAppreciation.CONFORME to "Tendance favorable observée sur les relevés récents."
                "Stable sur les relevés comparables" -> TrajectoryAppreciation.MARGE_FAIBLE to "Progression en plateau : la charge ou le stimulus peut nécessiter une adaptation."
                "Évolution défavorable observée" -> TrajectoryAppreciation.INSUFFISANTE to "Régression observée sur les derniers relevés comparables."
                else -> TrajectoryAppreciation.DONNEES_INSUFFISANTES to "Données trop dispersées pour dégager une tendance ferme."
            }
        }

        val remainingDays = GoalDates.days(deadline,now,zone).toDouble()

        if (forecast != null) {
            return when {
                forecast.prudent <= remainingDays * 0.8 -> TrajectoryAppreciation.EN_AVANCE to
                    "Progression en avance sur l’échéance : atteinte estimée avec une marge de sécurité."
                forecast.prudent <= remainingDays -> TrajectoryAppreciation.CONFORME to
                    "Trajectoire régulière en ligne avec l’échéance fixée."
                forecast.favorable <= remainingDays -> TrajectoryAppreciation.MARGE_FAIBLE to
                    "Marge étroite : l’objectif reste atteignable sous condition de régularité absolue."
                else -> TrajectoryAppreciation.INSUFFISANTE to
                    "La progression actuelle est insuffisante pour atteindre la cible à la date prévue (${GoalDates.display(deadline,zone)})."
            }
        }

        return when (review.trend) {
            "Évolution favorable observée" -> TrajectoryAppreciation.CONFORME to "Tendance positive, estimation de date conditionnelle."
            "Stable sur les relevés comparables" -> TrajectoryAppreciation.MARGE_FAIBLE to "Stabilisation observée ; l’échéance dans ${(remainingDays).roundToInt()} jours impose une reprise de dynamique."
            "Évolution défavorable observée" -> TrajectoryAppreciation.INSUFFISANTE to "Trajectoire descendante constatée par rapport à l’échéance."
            else -> TrajectoryAppreciation.DONNEES_INSUFFISANTES to "Données comparables insuffisantes pour statuer."
        }
    }

    private fun buildRisks(
        goal: Goal,
        painList: List<Pain>,
        trajectory: CoachTrajectory?,
        missingData: List<String>,
        appreciation: TrajectoryAppreciation,
    ): List<String> {
        val risks = mutableListOf<String>()

        if (painList.isNotEmpty()) {
            painList.forEach { p ->
                val flag = if (p.redFlag) " [SIGNAL D’ALERTE]" else ""
                risks += "Douleur active en zone ${BodyLocation.zones[p.zone] ?: p.zone} (${p.side}) : intensité ${p.intensity ?: "?"}/10$flag."
            }
        }

        trajectory?.anatomy?.zones?.filter { it.score >= 1.0 }?.forEach {
            risks += "Charge anatomique élevée sur ${BodyLocation.zones[it.zone] ?: it.zone} : vigilance sur les intensités maximales."
        }

        if (appreciation == TrajectoryAppreciation.INSUFFISANTE) {
            risks += "Rythme de progression en retard par rapport à l'échéance : ajuster le volume ou décaler l'échéance."
        }

        if (missingData.isNotEmpty()) {
            risks += "Manque de repères récents : risque d'inadéquation des charges proposées."
        }

        return risks
    }

    private fun generateChapters(
        goal: Goal,
        starting: RoadmapStartingPoint,
        target: RoadmapTarget,
        progress: Double,
        now: Long,
    ): List<RoadmapChapter> {
        val isRun = goal.quality == "run" || goal.metric.contains("run") || goal.metric.contains("5k") || goal.metric.contains("10k")
        val isStrength = goal.exerciseTarget != null || goal.metric in setOf("load", "reps", "weight")

        val startVal = starting.value ?: 0.0
        val targetVal = target.value ?: (startVal * 1.3)
        val step1 = startVal + (targetVal - startVal) * 0.25
        val step2 = startVal + (targetVal - startVal) * 0.55
        val step3 = startVal + (targetVal - startVal) * 0.85
        // V1.1 : sans point de départ ni cible chiffrés, aucun palier n'est inventé (« Atteindre 0 »).
        val numeric = starting.value != null && target.value != null

        val ch1 = RoadmapChapter(
            id = "ch-1",
            order = 1,
            title = "Fondations & Calibrage",
            objective = if (isRun) "Installer le volume aérobie de base et tester les allures confortables."
            else if (isStrength) "Consolider les placements techniques, les tempos et établir des repères fiables."
            else "Mettre en place la régularité et poser les bases physiologiques.",
            sessionFamilies = if (isRun) listOf("Footing endurance fondamentale", "Lignes droites techniques", "Gainage & Mobilité")
            else listOf("Séries sous-maximales guidées", "Renforcement postural", "Mobilité articulaire"),
            entryPrerequisites = listOf("Absence de douleur aiguë ou contre-indication"),
            exitCriteria = listOf("Au moins 3 relevés comparables avec RPE documenté"),
            milestones = listOf(
                RoadmapMilestone(
                    id = "m-1-1",
                    title = "Repère initial validé",
                    targetValue = if (numeric) step1 else null,
                    unit = goal.unit,
                    achieved = progress >= 0.25,
                    criteria = if (numeric) "Enregistrer un repère technique stable à ${formatNumber(step1)} ${goal.unit}" else "Faire une première séance de repères et enregistrer ce que tu as réellement fait",
                )
            ),
            estimatedDurationRange = "2 à 3 semaines",
            confidence = RoadmapConfidence.HIGH,
        )

        val ch2 = RoadmapChapter(
            id = "ch-2",
            order = 2,
            title = "Développement Général & Volume",
            objective = if (isRun) "Développer l’endurance aérobie et tolérer l’augmentation progressive du kilométrage."
            else if (isStrength) "Construire la capacité de travail et la masse musculaire stabilisatrice."
            else "Accroître la charge de travail globale de manière assimilable.",
            sessionFamilies = if (isRun) listOf("Sorties longues modérées", "Tempo / Seuil aérobie", "Renforcement des appuis")
            else listOf("Séries de volume contrôlé", "Exercices accessoires complémentaires", "Gainage dynamique"),
            entryPrerequisites = listOf("Phase 1 validée", "Tolérance confirmée aux séances de reprise"),
            exitCriteria = listOf("Passage du cap des 50 % de progression vers la cible"),
            milestones = listOf(
                RoadmapMilestone(
                    id = "m-2-1",
                    title = "Jalon intermédiaire de travail",
                    targetValue = if (numeric) step2 else null,
                    unit = goal.unit,
                    achieved = progress >= 0.55,
                    criteria = if (numeric) "Atteindre ${formatNumber(step2)} ${goal.unit} avec une technique conforme" else "Progresser séance après séance avec une technique conforme",
                )
            ),
            estimatedDurationRange = "3 à 5 semaines",
            confidence = RoadmapConfidence.MEDIUM,
        )

        val ch3 = RoadmapChapter(
            id = "ch-3",
            order = 3,
            title = "Développement Spécifique",
            objective = if (isRun) "Travailler les allures spécifiques et le soutien à haute intensité."
            else if (isStrength) "Augmenter l'intensité relative et cibler le recrutement moteur maximal."
            else "Développer les qualités spécifiques requises par la cible.",
            sessionFamilies = if (isRun) listOf("Fractionné à allure cible", "Sorties spécifiques au seuil", "Rappels de force")
            else listOf("Séries lourdes ciblées", "Travail dynamique", "Répétitions avec marge faible"),
            entryPrerequisites = listOf("Base d’endurance ou volume solide sans fatigue résiduelle excessive"),
            exitCriteria = listOf("Cap des 85 % validé en condition de test ou série de travail"),
            milestones = listOf(
                RoadmapMilestone(
                    id = "m-3-1",
                    title = "Répétition / Allure spécifique clé",
                    targetValue = if (numeric) step3 else null,
                    unit = goal.unit,
                    achieved = progress >= 0.85,
                    criteria = if (numeric) "Tenue de ${formatNumber(step3)} ${goal.unit} sur protocole standardisé" else "Refaire les repères et constater le progrès",
                )
            ),
            estimatedDurationRange = "3 à 6 semaines",
            confidence = RoadmapConfidence.INDICATIVE,
        )

        val ch4 = RoadmapChapter(
            id = "ch-4",
            order = 4,
            title = "Intensification & Affûtage",
            objective = "Dissiper la fatigue tout en maintenant l'activation neuro-musculaire et la fraîcheur.",
            sessionFamilies = listOf("Rappels brefs à intensité cible", "Récupération active", "Mobilité et souplesse"),
            entryPrerequisites = listOf("Phase spécifique complétée", "Niveau de fatigue générale modéré"),
            exitCriteria = listOf("Fraîcheur confirmée et sensations optimales"),
            milestones = listOf(
                RoadmapMilestone(
                    id = "m-4-1",
                    title = "Test de confirmation sous-maximal",
                    targetValue = if (numeric) targetVal * 0.95 else null,
                    unit = goal.unit,
                    achieved = progress >= 0.95,
                    criteria = "Confirmation de l'aisance à 95 % de la cible",
                )
            ),
            estimatedDurationRange = "1 à 2 semaines",
            confidence = RoadmapConfidence.INDICATIVE,
        )

        val ch5 = RoadmapChapter(
            id = "ch-5",
            order = 5,
            title = "Réalisation & Validation",
            objective = "Réaliser la performance cible dans les conditions optimales.",
            sessionFamilies = listOf("Épreuve cible ou test standardisé", "Séance de récupération et bilan"),
            entryPrerequisites = listOf("Affûtage terminé", "Indicateurs de forme au vert"),
            exitCriteria = listOf("Cible atteinte et validée dans le journal"),
            milestones = listOf(
                RoadmapMilestone(
                    id = "m-5-1",
                    title = "Cible finale : ${goal.name}",
                    targetValue = if (numeric) targetVal else null,
                    unit = goal.unit,
                    achieved = progress >= 1.0,
                    criteria = if (numeric) "Atteindre ${formatNumber(targetVal)} ${goal.unit}" else "Atteindre ce que tu as décrit dans ton ambition",
                )
            ),
            estimatedDurationRange = "1 semaine",
            confidence = RoadmapConfidence.INDICATIVE,
        )

        return listOf(ch1, ch2, ch3, ch4, ch5)
    }

    private fun generateProgramChapters(
        program: GoalProgram,
        childRoadmaps: List<AdaptiveRoadmap>,
        now: Long,
    ): List<RoadmapChapter> {
        return listOf(
            RoadmapChapter(
                id = "prog-ch-1",
                order = 1,
                title = "Phase 1 : Mise en place & Repères synchronisés",
                objective = "Établir les repères initiaux pour chaque objectif rattaché au programme.",
                sessionFamilies = listOf("Séances d'évaluation sous-max", "Travail polyvalent général", "Mobilité globale"),
                entryPrerequisites = listOf("Objectifs rattachés validés"),
                exitCriteria = listOf("Repères établis sur chaque composante"),
                milestones = childRoadmaps.mapNotNull { it.chapters.getOrNull(0)?.milestones?.firstOrNull() },
                estimatedDurationRange = "2 à 3 semaines",
                confidence = RoadmapConfidence.HIGH,
            ),
            RoadmapChapter(
                id = "prog-ch-2",
                order = 2,
                title = "Phase 2 : Développement croisé & Synergies",
                objective = "Progresser sur les qualités motrices communes en évitant les conflits de fatigue.",
                sessionFamilies = listOf("Séances mixtes / combinées", "Alternance volume et intensité"),
                entryPrerequisites = listOf("Phase 1 validée sur l’ensemble des objectifs"),
                exitCriteria = listOf("Au moins la moitié des jalons intermédiaires validés"),
                milestones = childRoadmaps.mapNotNull { it.chapters.getOrNull(1)?.milestones?.firstOrNull() },
                estimatedDurationRange = "4 à 6 semaines",
                confidence = RoadmapConfidence.MEDIUM,
            ),
            RoadmapChapter(
                id = "prog-ch-3",
                order = 3,
                title = "Phase 3 : Spécificité & Approche de l’échéance",
                objective = "Intensification ciblée et préparation aux tests clés du programme.",
                sessionFamilies = listOf("Séances clés spécifiques", "Tests partiels en conditions réelles"),
                entryPrerequisites = listOf("Absence de blessure ou limitation articulaire"),
                exitCriteria = listOf("Jalons avancés validés"),
                milestones = childRoadmaps.mapNotNull { it.chapters.getOrNull(2)?.milestones?.firstOrNull() },
                estimatedDurationRange = "3 à 5 semaines",
                confidence = RoadmapConfidence.INDICATIVE,
            ),
            RoadmapChapter(
                id = "prog-ch-4",
                order = 4,
                title = "Phase 4 : Validation finale du programme",
                objective = "Accomplissement et test complet du programme global.",
                sessionFamilies = listOf("Épreuves finales", "Bilan de progression"),
                entryPrerequisites = listOf("Ensemble des chapitres préparatoires complétés"),
                exitCriteria = listOf("Cibles du programme atteintes"),
                milestones = childRoadmaps.mapNotNull { it.chapters.lastOrNull()?.milestones?.firstOrNull() },
                estimatedDurationRange = "1 à 2 semaines",
                confidence = RoadmapConfidence.INDICATIVE,
            ),
        )
    }

    private fun determineCurrentChapter(progress: Double, hasMissingData: Boolean, chapters: List<RoadmapChapter>): Int {
        if (hasMissingData || progress < 0.20) return 0
        if (progress < 0.50) return 1
        if (progress < 0.80) return 2
        if (progress < 0.95) return 3
        return chapters.size - 1
    }

    private fun extractUpcomingSessions(goal: Goal, trajectory: CoachTrajectory?): List<RoadmapProbableSession> {
        if (trajectory == null || trajectory.sessions.isEmpty()) return emptyList()
        val relevant = trajectory.sessions.filter { s -> s.goals.any { it.id == goal.id } }
        val sessions = if (relevant.isNotEmpty()) relevant else trajectory.sessions
        return sessions.take(5).mapIndexed { idx, s ->
            RoadmapProbableSession(
                id = "upcoming-${goal.id}-$idx",
                planId = s.plan.id,
                title = s.plan.name,
                sport = s.plan.sport,
                stability = s.stability,
                estimatedMinutes = s.estimatedMinutes,
                reasons = s.reasons,
                primaryQualities = s.qualities.toList(),
                intensity = s.intensity,
            )
        }
    }

    private fun evaluateQualities(
        pack: Pack,
        goal: Goal,
        input: Input,
        trajectory: CoachTrajectory?,
        activePain: List<Pain>,
    ): List<RoadmapQualityImpact> {
        val spec = goal.exerciseTarget
        val targetQualities = when {
            spec != null -> {
                pack.exercises.find { it.id == spec.exercise }?.transfers?.keys.orEmpty()
            }
            goal.quality != null -> setOfNotNull(goal.quality)
            else -> emptySet()
        }

        return targetQualities.mapNotNull { qId ->
            val qualityDef = pack.qualities.find { it.id == qId }
            val qName = qualityDef?.name ?: qId
            val qState = trajectory?.qualities?.get(qId)
            val painOverlap = activePain.any { p ->
                p.redFlag || (qId == "run" && p.zone in setOf("knee", "ankle", "calf", "hip", "quads", "hamstrings"))
            }

            val status: QualityStatus
            val explanation: String

            when {
                painOverlap -> {
                    status = QualityStatus.LIMITING
                    explanation = "Douleur signalée sur une zone biomécanique sollicitée par cette qualité."
                }
                qState != null && qState.urgency >= 0.8 -> {
                    status = QualityStatus.LIMITING
                    explanation = "Exposition récente insuffisante : facteur limitant identifié dans la trajectoire."
                }
                qState != null && qState.last != null && input.activities.any { it.at == qState.last } -> {
                    status = QualityStatus.PROGRESSING
                    explanation = "Exposition régulière confirmée dans les séances récentes."
                }
                else -> {
                    status = QualityStatus.STAGNATING
                    explanation = "Niveau d’entretien observé, pas de surcharge spécifique récente."
                }
            }

            RoadmapQualityImpact(qId, qName, status, explanation)
        }
    }

    private fun formatNumber(v: Double): String {
        return if (v % 1.0 == 0.0) v.toInt().toString()
        else "%.1f".format(java.util.Locale.US, v)
    }
}
