package com.programmesport

/** Descriptive, comparable facts. Goals and forecasts never become observations or capacities. */
data class GoalFact(val point: Point, val source: String, val evidence: String)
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
)
object GoalProgress {
    private const val DAY = 86400000L
    fun analyze(pack: Pack, goal: Goal, input: Input, tests: List<TestResult>, observations: List<Observation>, now: Long): GoalAnalysis {
        val spec=goal.exerciseTarget
        val protocol=RunningGoals.protocol(pack,goal)
        var explanation="Mesures déclarées de même métrique, unité et provenance ; aucune causalité déduite."
        var effortKnown=true
        val exerciseTests = if(spec==null || spec.load.kind!=LoadKind.BODYWEIGHT || spec.perSide) emptyList() else tests.filter { r ->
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
                val last=exerciseTests.last()
                explanation="Tests standardisés du même exercice, protocole, conditions et contexte de poids corporel connu. Les tests chronométrés, non chronométrés, séries de travail et lest sont séparés."
                BenchmarkReview.comparable(exerciseTests,last).map { r ->
                    val value=if(spec!!.measure==GoalMeasure.DENSITY) r.value*60.0/r.seconds!! else r.value
                    GoalFact(Point(r.at,value),"Test standardisé · ${pack.tests.first { it.id==r.protocol }.name}",r.id)
                }
            }
            spec!=null -> {
                explanation="Meilleure série par séance, exercice, charge ou convention de charge, côté, fenêtre et effort comparables. Les séries d’échauffement sont exclues. Ce sont des résultats enregistrés, pas des maxima estimés."
                val rows=input.activities.filter { it.at<=now && it.context=="normal" }.distinctBy { it.id }.flatMap { a ->
                    a.sets.filter { r -> r.at<=now && r.block in setOf(Block.MAIN,Block.CORE,Block.MOBILITY) && r.exercise==spec.exercise && r.context=="normal" && r.techniqueOk==true && r.perSide==spec.perSide &&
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
                val lastRecorded=input.activities.filter { it.at<=now }.flatMap { a -> a.sets.filter { r ->
                    r.at<=now && r.exercise==spec.exercise && r.block in setOf(Block.MAIN,Block.CORE,Block.MOBILITY) && r.perSide==spec.perSide &&
                        (if(spec.measure==GoalMeasure.LOAD) r.load.copy(kg=spec.load.kg)==spec.load && r.reps==spec.reps else r.load==spec.load) &&
                        (spec.windowSeconds==null || r.seconds==spec.windowSeconds)
                }.map { a to it } }.maxWithOrNull(compareBy<Pair<Activity,SetResult>> {it.second.at}.thenBy {it.second.id})
                effortKnown=last?.second?.let { it.rir!=null || it.rpe!=null }==true &&
                    lastRecorded?.let { it.first.context=="normal" && it.second.context=="normal" && it.second.techniqueOk==true && (it.second.rir!=null || it.second.rpe!=null) }==true
                rows.filter { it.second.rir==last?.second?.rir && it.second.rpe==last?.second?.rpe &&
                    (spec.measure !in setOf(GoalMeasure.REPS,GoalMeasure.DENSITY) || it.second.seconds==last?.second?.seconds) }
                    .groupBy { it.first.id }.values.map { group ->
                        val row=group.maxBy { it.third }
                        GoalFact(Point(row.second.at,row.third,"normal",effortKnown),row.first.sources.joinToString { it.name }.ifBlank { "Série saisie" },row.second.id)
                    }
            }
            protocol!=null && tests.any { RunningGoals.eligible(protocol,it,now) } -> {
                val eligible=tests.filter { RunningGoals.eligible(protocol,it,now) }.distinctBy { it.id }.sortedWith(compareBy<TestResult> { it.at }.thenBy { it.id })
                val last=eligible.last()
                explanation="Tests standardisés de la même épreuve, même version et mêmes conditions comparables. Les autres distances et résultats libres restent séparés."
                BenchmarkReview.comparable(eligible,last).map { GoalFact(Point(it.at,it.value),"Test standardisé · ${protocol.name}",it.id) }
            }
            else -> {
                val rows=observations.filter { it.at<=now && it.metric==goal.metric && it.unit==goal.unit && it.source.origin!=Origin.ESTIMATED && (it.context==null || it.context=="normal") }
                    .distinctBy { it.id }.sortedWith(compareBy<Observation> { it.at }.thenBy { it.id })
                val source=rows.lastOrNull()?.source
                if(protocol!=null) explanation="Relevés déclarés pour cette distance exacte ; ils ne remplacent pas un test standardisé et ne débloquent pas les allures spécifiques."
                rows.filter { it.source.name==source?.name && it.source.origin==source.origin }
                    .map { GoalFact(Point(it.at,it.value),it.source.name,it.id) }
            }
        }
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
        val projection=when {
            achieved -> "Cible atteinte dans le dernier relevé comparable ; le statut reste à votre choix."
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
        return GoalAnalysis(goal,facts,points.firstOrNull(),latest,best(points),best(recent),change,recentChange,trend,
            if(!fresh || !effortKnown || points.size<3) "Faible" else "Moyenne",forecast,projection,
            explanation + if(!effortKnown && spec!=null) " Effort réel, technique ou contexte récent insuffisants : aucune tendance ni projection n’est déduite." else "")
    }
}
