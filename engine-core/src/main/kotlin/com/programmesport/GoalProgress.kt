package com.programmesport

/** Descriptive, comparable facts. Goals and forecasts never become observations or capacities. */
enum class GoalFactSourceType { ACTIVITY, SET, TEST, OBSERVATION }
/** Actual existing record IDs captured with the fact. RAM only, never a serialized journal DTO. */
data class GoalFactSource(val type: GoalFactSourceType, val id: String, val parentId: String? = null,
    val partId: String? = null) {
    fun identity(): String = listOf(type.name,id,parentId.orEmpty(),partId.orEmpty()).joinToString("") {"${it.length}:$it"}
}
data class GoalFact @JvmOverloads constructor(val point: Point, val source: String, val evidence: String,
    val sourceProof: GoalFactSource? = null)
enum class GoalChannel { AUTO, TESTS, WORK, OBSERVATIONS }
data class GoalSeries(val id: String, val label: String, val review: GoalAnalysis)
data class GoalAnalysis(
    val goal: Goal,
    val facts: List<GoalFact>,
    val baseline: Point?,
    val latest: Point?,
    val best: Point?,
    val recentBest: Point?,
    val totalChange: Double?,
    val recentChange: Double?,
    val trend: String,
    val confidence: String,
    val forecast: Forecast?,
    val projection: String,
    val explanation: String,
    val dataIssues: List<String> = emptyList(),
    val remainingToTarget: Double? = null,
    val observedProgress: Double? = null,
    /** Unité de cette série lorsque celle-ci ne mesure pas la cible globale. */
    val valueUnit: String? = null,
    val achievement: GoalAchievement? = null,
)
object GoalProgress {
    private fun actualSource(type:GoalFactSourceType,id:String,parentId:String?=null,partId:String?=null):GoalFactSource? =
        if(id.isBlank() || type==GoalFactSourceType.SET && parentId.isNullOrBlank())null
        else GoalFactSource(type,id,parentId,partId?.takeIf {it.isNotBlank()})
    private const val DAY = 86400000L
    fun series(pack: Pack, goal: Goal, input: Input, tests: List<TestResult>, observations: List<Observation>, now: Long): List<GoalSeries> {
        val result = mutableListOf<GoalSeries>()
        if(goal.exerciseTarget != null) result += GoalSeries("work", "Séries de travail enregistrées", analyze(pack,goal,input,emptyList(),emptyList(),now,GoalChannel.WORK))
        val protocol=RunningGoals.protocol(pack,goal)
        val relevant=pack.tests.filter {p -> goal.exerciseTarget?.let {p.guided?.exercise==it.exercise} ?: (p.id==protocol?.id)}.map {it.id}.toSet()
        tests.filter { it.at <= now && it.protocol in relevant }.groupBy { "${it.protocol}:${it.version}" }.toSortedMap().forEach { (key,_) ->
            val review = analyze(pack,goal,input,tests,emptyList(),now,GoalChannel.TESTS,key)
            if(review.facts.isNotEmpty()) result += GoalSeries("test:$key", review.facts.last().source + " · ${key.substringAfter(':')}", review)
        }
        // BOUCLE RÉELLE (objectifs de course libres) : les courses RÉELLEMENT
        // réalisées sur la distance exacte de l'objectif entrent comme série
        // DISTINCTE (contexte "realized", sourceKey dédié) — jamais confondues
        // avec les relevés manuels ni avec les tests standardisés. Traitement
        // commun à toutes les distances, aucun cas spécial.
        if (goal.exerciseTarget == null) {
            val realizedProofs=hashMapOf<String,GoalFactSource>()
            val realized = RunningGoals.realizedObservations(pack, input.activities, goal, now) {observation,activity ->
                actualSource(GoalFactSourceType.ACTIVITY,activity.id)?.let {realizedProofs[observation.id]=it}
            }
            if (realized.isNotEmpty()) {
                val review = analyzeWithProofs(pack, goal, input, emptyList(), realized, now, GoalChannel.OBSERVATIONS, "realized",realizedProofs)
                if (review.facts.isNotEmpty()) result += GoalSeries("realized:run", "Courses réalisées · ${realized.size}", review)
            }
        }
        if(goal.exerciseTarget == null) observations.filter { it.metric == goal.metric && it.unit == goal.unit && it.at <= now && (it.source.origin != Origin.ESTIMATED ||
            // V1.1 lot 1 : la masse grasse d'une balance est toujours une estimation ; elle suit l'objectif, dite « estimée ».
            goal.metric in setOf("fat", "fat_pct", "body_fat")) }
            .map { "${it.source.origin.name}:${it.source.name}" }.distinct().sorted().forEach { key ->
                val review = analyze(pack,goal,input,emptyList(),observations,now,GoalChannel.OBSERVATIONS,key)
                if(review.facts.isNotEmpty()) result += GoalSeries("observation:$key", key.substringAfter(':') + " · " + if(key.startsWith("MANUAL:")) "saisie" else "import", review)
            }
        // Objectif multisport (triathlon/duathlon/swimrun, qualité hybride) : les séries
        // PAR DISCIPLINE du réalisé multisport entrent dans la vue standard — sans conversion
        // inter-disciplines, chaque série reste sa discipline (MultisportProgress).
        if (goal.exerciseTarget == null && RunningGoals.protocol(pack, goal) == null && goal.quality in setOf("hybrid", "aerobic")) {
            MultisportProgress.byDiscipline(pack, goal, input.activities, now).forEach { ds ->
                result += GoalSeries(
                    "discipline:${ds.discipline}",
                    "Discipline ${ds.discipline} · durée réalisée",
                    analyzeMultisportSeries(goal, ds, now),
                )
            }
        }
        if(result.isEmpty()) result += GoalSeries("none", "Aucune série comparable", analyze(pack,goal,input,tests,observations,now))
        return result.sortedWith(compareByDescending<GoalSeries> { it.review.latest?.at ?: Long.MIN_VALUE }.thenBy { it.id })
    }

    /**
     * Vue standard d'une série PAR DISCIPLINE : les faits datés (durée réalisée) de cette
     * discipline uniquement ; aucune conversion, aucune extrapolation ; la tendance reprend
     * celle, honnête, du module multisport. Valeur suivie : la durée réalisée (s).
     */
    private fun analyzeMultisportSeries(goal: Goal, series: MultisportProgress.DisciplineSeries, now: Long): GoalAnalysis {
        val facts = series.facts.sortedBy { it.at }.map { GoalFact(Point(it.at, it.seconds.toDouble()), "Phase réalisée · ${series.discipline}", "${it.activityId}:${it.phaseId}",
            actualSource(GoalFactSourceType.ACTIVITY,it.activityId,partId=it.phaseId)) }
        val points = facts.map { it.point }
        val recent = points.filter { it.at >= now - 28 * DAY }
        val analysis = GoalAnalysis(
            goal = goal,
            facts = facts,
            baseline = points.firstOrNull(),
            latest = points.lastOrNull(),
            best = points.maxByOrNull { it.value },
            recentBest = recent.maxByOrNull { it.value },
            totalChange = if (points.size >= 2) points.last().value - points.first().value else null,
            recentChange = null,
            trend = series.trend,
            confidence = if (points.size < 3) "Faible" else "Moyenne",
            forecast = null,
            projection = "Progression de la discipline ${series.discipline} uniquement ; aucune conversion vers une autre discipline, aucune extrapolation.",
            explanation = series.explanation,
            valueUnit = "s",
            dataIssues = if (points.isEmpty()) listOf("Aucune exposition réalisée à cette discipline.") else emptyList(),
        )
        return analysis
    }

    fun analyze(pack: Pack, goal: Goal, input: Input, tests: List<TestResult>, observations: List<Observation>, now: Long,
                channel: GoalChannel = GoalChannel.AUTO, sourceKey: String? = null): GoalAnalysis =
        analyzeWithProofs(pack,goal,input,tests,observations,now,channel,sourceKey,emptyMap())

    private fun analyzeWithProofs(pack: Pack, goal: Goal, input: Input, tests: List<TestResult>, observations: List<Observation>, now: Long,
        channel: GoalChannel, sourceKey: String?, sourceProofs: Map<String,GoalFactSource>): GoalAnalysis {
        val spec=goal.exerciseTarget
        val protocol=RunningGoals.protocol(pack,goal)
        var explanation="Mesures déclarées de même métrique, unité et provenance ; aucune causalité déduite."
        var effortKnown=true
        val contradictoryTestIds=tests.groupBy {it.id}.filterValues {it.distinct().size>1}.keys
        val relevantConflict=channel in setOf(GoalChannel.AUTO,GoalChannel.TESTS) && tests.any {r ->
            r.id in contradictoryTestIds && (r.protocol==protocol?.id || spec?.let {sp ->
                pack.tests.any {it.id==r.protocol && it.guided?.exercise==sp.exercise} }==true)
        }
        val scopedTests = tests.filter { it.id !in contradictoryTestIds && (sourceKey == null || "${it.protocol}:${it.version}" == sourceKey) }
        var factKind="observation"
        val exerciseTests = if(channel !in setOf(GoalChannel.AUTO,GoalChannel.TESTS) || spec==null || spec.load.kind!=LoadKind.BODYWEIGHT || spec.perSide) emptyList() else scopedTests.filter { r ->
            val p=pack.tests.find { it.id==r.protocol && it.version==r.version }?.guided
            val modeMatches=p?.exercise==spec.exercise && when(spec.measure) {
                GoalMeasure.REPS -> if(spec.windowSeconds==null) p?.mode==BenchmarkMode.MAX_REPS else p?.mode==BenchmarkMode.FIXED_REPS && p.capSeconds==spec.windowSeconds && r.seconds==spec.windowSeconds!!.toDouble()
                GoalMeasure.DENSITY -> spec.windowSeconds!=null && p?.mode==BenchmarkMode.FIXED_REPS && p.capSeconds==spec.windowSeconds && r.seconds==spec.windowSeconds!!.toDouble()
                GoalMeasure.SECONDS -> p?.mode==BenchmarkMode.HOLD && r.seconds==r.value && (p.capSeconds==null || r.value<=p.capSeconds!!)
                else -> false
            }
            modeMatches && r.at in 0..now && r.attempt==r.id && !r.lowerIsBetter && BenchmarkReducer.validResult(r) &&
                r.context=="standardized" && r.warmupDone && r.respected && r.deviations.isEmpty() &&
                (spec.measure==GoalMeasure.SECONDS || r.value%1.0==0.0) &&
                r.conditions?.bodyWeight?.let { !it.estimated && r.at-it.observedAt in 0..DAY }==true
        }.distinctBy { it.id }.sortedWith(compareBy<TestResult> { it.at }.thenBy { it.id })
        val raw: List<GoalFact> = when {
            exerciseTests.isNotEmpty() -> {
                factKind="test"
                val last=exerciseTests.last()
                explanation="Tests standardisés du même exercice, protocole, conditions et contexte de poids corporel connu. Les tests chronométrés, non chronométrés, séries de travail et lest sont séparés."
                BenchmarkReview.comparable(exerciseTests,last).map { r ->
                    val value=if(spec!!.measure==GoalMeasure.DENSITY) r.value*60.0/r.seconds!! else r.value
                    GoalFact(Point(r.at,value),"Test standardisé · ${pack.tests.first { it.id==r.protocol }.name}",r.id,
                        actualSource(GoalFactSourceType.TEST,r.id))
                }
            }
            spec!=null && channel in setOf(GoalChannel.AUTO,GoalChannel.WORK) -> {
                factKind="set"
                explanation="Meilleure série par séance terminée, exercice, charge ou convention de charge, côté, fenêtre et effort comparables. Les séries d’échauffement et séances partielles ne valident pas un repère ni une cible ; leur réalisé reste dans le journal. Ce sont des résultats enregistrés, pas des maxima estimés."
                val rows=input.activities.filter { it.at<=now && ActivityFacts.isCompleted(it) && ActivityFacts.isTrainingInput(it) && it.context=="normal" }.distinctBy { it.id }.flatMap { a ->
                    a.sets.filter { r -> r.at in a.at..now && ResultValidation.valid(r) && r.block in setOf(Block.MAIN,Block.CORE,Block.MOBILITY) && r.exercise==spec.exercise && r.context=="normal" && r.techniqueOk==true && r.perSide==spec.perSide &&
                        (if(spec.measure==GoalMeasure.LOAD) r.load.copy(kg=spec.load.kg)==spec.load && r.reps==spec.reps else r.load==spec.load) &&
                        (spec.windowSeconds==null || r.seconds==spec.windowSeconds)
                    }.mapNotNull { r ->
                        val value=when(spec.measure) {
                            GoalMeasure.REPS -> r.reps?.toDouble()
                            GoalMeasure.LOAD -> r.load.kg
                            GoalMeasure.SECONDS -> r.seconds?.toDouble()
                            GoalMeasure.DISTANCE -> r.distanceM
                            GoalMeasure.DENSITY -> if(r.seconds!=null && r.seconds!!>0 && r.reps!=null) r.reps!!*60.0/r.seconds!! else null
                        }
                        value?.takeIf { it.isFinite() && it>0 }?.let { Triple(a,r,it) }
                    }
                }.sortedWith(compareBy<Triple<Activity,SetResult,Double>> { it.second.at }.thenBy { it.second.id })
                val last=rows.lastOrNull()
                val lastRecorded=input.activities.filter { it.at<=now && ActivityFacts.isTrainingInput(it) }.flatMap { a -> a.sets.filter { r ->
                    r.at<=now && r.exercise==spec.exercise && r.block in setOf(Block.MAIN,Block.CORE,Block.MOBILITY) && r.perSide==spec.perSide &&
                        (if(spec.measure==GoalMeasure.LOAD) r.load.copy(kg=spec.load.kg)==spec.load && r.reps==spec.reps else r.load==spec.load) &&
                        (spec.windowSeconds==null || r.seconds==spec.windowSeconds)
                }.map { a to it } }.maxWithOrNull(compareBy<Pair<Activity,SetResult>> {it.second.at}.thenBy {it.second.id})
                effortKnown=last?.second?.let { it.rir!=null || it.rpe!=null }==true &&
                    lastRecorded?.let { ActivityFacts.isCompleted(it.first) && ResultValidation.valid(it.second) && it.first.context=="normal" && it.second.context=="normal" && it.second.techniqueOk==true && (it.second.rir!=null || it.second.rpe!=null) }==true
                rows.filter { it.second.rir==last?.second?.rir && it.second.rpe==last?.second?.rpe &&
                    (spec.measure !in setOf(GoalMeasure.REPS,GoalMeasure.DENSITY) || it.second.seconds==last?.second?.seconds) }
                    .groupBy { it.first.id }.values.map { group ->
                        val row=group.maxBy { it.third }
                        GoalFact(Point(row.second.at,row.third,"normal",effortKnown),row.first.sources.joinToString { it.name }.ifBlank { "Série saisie" },row.second.id,
                            actualSource(GoalFactSourceType.SET,row.second.id,row.first.id))
                    }
            }
            channel in setOf(GoalChannel.AUTO,GoalChannel.TESTS) && protocol!=null && scopedTests.any { RunningGoals.eligible(protocol,it,now) } -> {
                factKind="test"
                val eligible=scopedTests.filter { RunningGoals.eligible(protocol,it,now) }.distinctBy { it.id }.sortedWith(compareBy<TestResult> { it.at }.thenBy { it.id })
                val last=eligible.last()
                explanation="Tests standardisés de la même épreuve, même version et mêmes conditions comparables. Les autres distances et résultats libres restent séparés."
                BenchmarkReview.comparable(eligible,last).map { GoalFact(Point(it.at,it.value),"Test standardisé · ${protocol.name}",it.id,actualSource(GoalFactSourceType.TEST,it.id)) }
            }
            else -> {
                val rows=observations.filter { spec==null && channel in setOf(GoalChannel.AUTO,GoalChannel.OBSERVATIONS) &&
                    (sourceKey==null || sourceKey=="realized" || "${it.source.origin.name}:${it.source.name}"==sourceKey) && it.at<=now && it.metric==goal.metric && it.unit==goal.unit && it.source.origin!=Origin.ESTIMATED && (sourceKey=="realized" || (it.context==null || it.context=="normal")) }
                    .distinctBy { it.id }.sortedWith(compareBy<Observation> { it.at }.thenBy { it.id })
                val source=rows.lastOrNull()?.source
                if(protocol!=null) explanation="Relevés déclarés pour cette distance exacte ; ils ne remplacent pas un test standardisé et ne débloquent pas les allures spécifiques."
                rows.filter { it.source.name==source?.name && it.source.origin==source.origin }
                    .map { GoalFact(Point(it.at,it.value),it.source.name,it.id,
                        if(sourceKey=="realized")sourceProofs[it.id] else actualSource(GoalFactSourceType.OBSERVATION,it.id)) }
            }
        }
        if(relevantConflict) effortKnown=false
        val facts=raw.sortedWith(compareBy<GoalFact> { it.point.at }.thenBy { it.evidence }).distinctBy { it.point.at }
        val points=facts.map { it.point }
        val latest=points.lastOrNull()
        val lower=goal.lowerIsBetter ?: (protocol?.guided?.mode==BenchmarkMode.RUN_TIME || goal.metric in setOf("weight","waist","run_5k_seconds"))
        fun best(p:List<Point>)=if(lower) p.minByOrNull { it.value } else p.maxByOrNull { it.value }
        val recent=points.filter { now-it.at in 0 until 28*DAY }
        val change=if(points.size>=2) points.last().value-points.first().value else null
        val recentChange=if(recent.size>=3) recent.last().value-recent.first().value else null
        val fresh=latest?.let { now-it.at in 0 until 28*DAY }==true
        val trend=when {
            !fresh -> "Données récentes insuffisantes"
            !effortKnown || recentChange==null -> "Tendance non établie"
            kotlin.math.abs(recentChange)<0.000001 -> "Stable sur les relevés comparables"
            (recentChange<0)==lower -> "Évolution favorable observée"
            else -> "Évolution défavorable observée"
        }
        val achieved=goal.target?.let { t -> latest?.let { if(lower) it.value<=t else it.value>=t } }==true
        val forecast=if(fresh && effortKnown && !achieved) goal.target?.let { Analytics.forecast(points,it,pack.policy) } else null
        val achievement=GoalAchievementReview.read(goal,facts,lower,fresh && effortKnown)
        val defaultZone=runCatching {java.time.ZoneId.of(input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id)}.getOrElse {java.time.ZoneId.systemDefault()}
        fun factZone(fact:GoalFact):java.time.ZoneId = when(factKind) {
            "set" -> input.activities.singleOrNull {a ->a.sets.any {it.id==fact.evidence && it.at==fact.point.at}}?.let {ActivityCivilTime.zone(it,defaultZone)} ?: defaultZone
            "observation" -> observations.singleOrNull {it.id==fact.evidence && it.at==fact.point.at}?.let {runCatching {java.time.ZoneId.of(it.zone)}.getOrDefault(defaultZone)} ?: defaultZone
            else -> defaultZone
        }
        val projection=when {
            achievement!=null -> GoalAchievementReview.lineFr(achievement,factZone(achievement.fact))
            forecast==null -> "Données insuffisantes pour une projection fiable."
            goal.deadline==null -> "Projection conditionnelle disponible ; aucune date de réussite promise."
            else -> {
                val remaining=(goal.deadline!!-latest!!.at)/DAY
                when {
                    remaining<0 -> "Échéance à réviser ; aucun rattrapage imposé."
                    forecast.favorable>remaining -> "La tendance actuelle paraît insuffisante pour cette échéance."
                    forecast.prudent<=remaining -> "Tendance compatible avec l’échéance sous les hypothèses indiquées, sans garantie."
                    else -> "Compatibilité incertaine avec l’échéance."
                }
            }
        }
        val issues = buildList {
            if(relevantConflict) add("Résultats contradictoires du même identifiant : résoudre les sources avant de confirmer le niveau actuel ou une prévision.")
            if(points.isEmpty()) add("Aucun relevé comparable dans cette série de données.")
            else if(!fresh) add("Le dernier relevé comparable date de plus de 28 jours.")
            if(!effortKnown && spec!=null) add("Marge d’effort, technique ou contexte récent non confirmés.")
            if(points.size < pack.policy.minProjectionPoints) add("Projection : ${points.size}/${pack.policy.minProjectionPoints} relevés comparables disponibles.")
            if(points.size>=2 && (points.last().at-points.first().at)/DAY < pack.policy.minProjectionDays) add("Projection : historique comparable inférieur à ${pack.policy.minProjectionDays} jours.")
            if(goal.target==null) add("Aucune cible chiffrée ; le suivi reste descriptif.")
            if(forecast==null && fresh && effortKnown && !achieved && goal.target!=null && points.size>=pack.policy.minProjectionPoints &&
                (points.last().at-points.first().at)/DAY>=pack.policy.minProjectionDays) add("La tendance n’est pas assez régulière dans le sens de la cible, ou dépasse l’horizon maximal ; aucune date n’est extrapolée.")
        }
        val remaining=goal.target?.let { target -> latest?.let { if(lower) it.value-target else target-it.value } }
        val progress=goal.target?.let { target -> if(points.size<2) null else {
            val start=points.first().value
            val denominator=target-start
            if(denominator==0.0 || (denominator<0)!=lower) null else ((points.last().value-start)/denominator).takeIf {it.isFinite()}
        } }
        return GoalAnalysis(goal,facts,points.firstOrNull(),latest,best(points),best(recent),change,recentChange,trend,
            if(!fresh || !effortKnown || points.size<3) "Faible" else "Moyenne",forecast,projection,
            explanation + (if(!effortKnown && spec!=null) " Effort réel, technique ou contexte récent insuffisants : aucune tendance ni projection n’est déduite." else ""),issues,remaining,progress,achievement=achievement)
    }
}
