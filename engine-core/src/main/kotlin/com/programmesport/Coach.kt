package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.ceil
import kotlin.math.roundToInt

/** A view of the existing engine's candidates. Forecast slots never enter Input or the journal. */
data class TrajectorySession(
    val plan: Plan,
    val priority: ProgrammingPriority,
    val intensity: String,
    val stability: String,
    val estimatedMinutes: Int,
    val goals: List<Goal>,
    val qualities: Set<String>,
    val reasons: List<String>,
)
data class CoachTrajectory(
    val sessions: List<TrajectorySession>,
    val candidates: List<Plan>,
    val qualities: Map<String, QualityState>,
    val excluded: Map<String, List<String>>,
    val notices: List<String>,
    val relationships: List<String>,
    val periodization: List<GoalPeriodization> = emptyList(),
    val arbitrations: List<GoalArbitration> = emptyList(),
    val recovery: List<GoalRecovery> = emptyList(),
    val anatomy: AnatomicalReview = AnatomicalReview(emptyList(),emptyList(),emptyList()),
    val coverage: List<GoalCoverage> = emptyList(),
)

object Coach {
    private const val DAY = 86400000L
    fun active(goal: Goal) = goal.status in setOf(GoalStatus.ACTIVE, GoalStatus.MAINTAIN)
    /** A null selection preserves old journals: every active goal participates. */
    fun focusedGoals(input: Input): List<Goal> {
        val selected = input.settings.coachGoalIds
        return input.goals.filter(::active).filter { selected == null || it.id in selected }.sortedBy { it.id }
    }
    fun mainQualities(pack: Pack, plan: Plan): Set<String> = plan.steps
        .filter { it.block == Block.MAIN }.flatMap { step -> pack.exercises.find { it.id == step.exercise }?.transfers?.keys.orEmpty() }.toSet()
    fun serves(pack: Pack, plan: Plan, goal: Goal): Boolean {
        if (goal.exerciseTarget != null) return plan.steps.any { it.block == Block.MAIN && it.exercise == goal.exerciseTarget!!.exercise }
        if (plan.id.startsWith("custom-running-specific-")) return goal.id == plan.id.removePrefix("custom-running-specific-")
        return goal.quality != null && plan.steps.filter { it.block in setOf(Block.MAIN,Block.CORE,Block.MOBILITY) }.any { step ->
            goal.quality in pack.exercises.find { it.id==step.exercise }?.transfers.orEmpty()
        }
    }
    private fun fingerprint(plan: Plan) = plan.sport + ":" + plan.steps.joinToString("|") {
        listOf(it.exercise,it.block,it.sets,it.reps,it.seconds,it.distanceM,it.load,it.rest,it.tempo,it.rir,it.paceLow,it.paceHigh,it.perSide,it.hard).joinToString(";")
    }
    fun estimateMinutes(plan: Plan): Int = ceil(plan.steps.sumOf { s ->
        val effort = s.seconds?.toDouble() ?: s.distanceM?.let { it / 1000 * (s.paceHigh ?: 600) }
            ?: ((s.reps ?: 0) * 4.0)
        effort * s.sets * (if (s.perSide) 2 else 1) + s.rest.toDouble() * (s.sets - 1).coerceAtLeast(0)
    } / 60).toInt().coerceAtLeast(1)

    fun build(
        pack: Pack,
        input: Input,
        tests: List<TestResult>,
        now: Long,
        withoutEquipment: Boolean = false,
        declaredRides: List<BikeReferences.DeclaredRide> = emptyList(),
        /**
         * Fuseau des échéances. Le défaut reste le fuseau de la JVM : les appelants
         * existants ne changent pas. Le simulateur passe le fuseau déclaré.
         */
        zone: ZoneId = ZoneId.systemDefault(),
    ): CoachTrajectory {
        val clock = Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)
        val engine = Engine(pack, clock)
        val rec = engine.recommend(input)
        val goals = focusedGoals(input)
        val periodization = goals.map { CoachPeriodization.review(it, now, zone) }
        val recovery = goals.map { CoachRecovery.review(pack,input,it,now) }
        val recoveryByGoal = recovery.associateBy { it.goal.id }
        val anatomy = AnatomicalLoad.review(pack,input,now)
        val periodizationByGoal = periodization.associateBy {it.goal.id}
        val notices = mutableListOf<String>()
        if (input.live || input.declined || input.pain.any { it.redFlag && it.status != "resolved" && (it.until == null || it.until!! > now) })
            return CoachTrajectory(emptyList(), emptyList(), rec.qualities, rec.excluded, listOf(rec.message), emptyList(),periodization,recovery=recovery,anatomy=anatomy)
        val running = goals.filter { RunningGoals.protocol(pack,it) != null }.map { RunningPrograms.build(pack,input,tests,now,it.id) }
        running.forEach { r -> notices += r.blockers.map { "${r.goal?.name ?: "Course"} : $it" } }
        // Les familles hybride et préhension entrent dans la même trajectoire glissante : un
        // objectif actif reçoit sa proposition par son générateur dédié, ses blocages
        // deviennent des notices lisibles — jamais une séance inventée pour couvrir l'objectif.
        val hyroxGoals = goals.filter { g ->
            g.exerciseTarget == null && pack.sports.firstOrNull { it.id == "hyrox" }?.qualities?.get(g.quality)?.let { it > 0 } == true
        }
        val hyrox = hyroxGoals.map { HyroxPrograms.build(pack, input, now, it.id) }
        hyrox.forEach { r -> notices += r.blockers.map { "${r.goal?.name ?: "Hybride"} : $it" } }
        val gripGoals = goals.filter { g ->
            g.exerciseTarget?.exercise == "dead_hang" || (g.exerciseTarget == null && g.quality == "grip")
        }
        val grip = gripGoals.map { GripPrograms.build(pack, input, tests, now, it.id) }
        grip.forEach { r -> notices += r.blockers.map { "${r.goal?.name ?: "Préhension"} : $it" } }
        // Enchaînements (brick) : un objectif course actif peut être servi par une séance
        // enchaînée vélo→course en plus des propositions course pures ; les blocages deviennent
        // des notices, aucune séance inventée pour couvrir.
        // Enchaînements : les objectifs COURSE (brick vélo-course) et les objectifs
        // MULTISPORT (qualité hybride — triathlon, duathlon, swimrun) reçoivent leurs
        // propositions d'enchaînement ; les blocages deviennent des notices nommées.
        val brick = goals.filter { g ->
            RunningGoals.protocol(pack, g) != null ||
                (g.exerciseTarget == null && g.quality in setOf("hybrid", "aerobic") && g.quality != "run")
        }.map { g ->
            val kind = if (RunningGoals.protocol(pack, g) != null) BrickPrograms.Kind.BIKE_RUN else BrickPrograms.Kind.TRIATHLON
            BrickPrograms.build(pack, input, now, g.id, kind, declaredRides = declaredRides)
        }
        brick.forEach { r -> notices += r.blockers.map { "${r.goal?.name ?: "Enchaînement"} : $it" } }
        // Préparation longue distance (famille 5) : un objectif hybride actif reçoit le
        // calibrage IRONMAN par discipline (faits réels, palier unique, distances plafonnées) ;
        // les notes de calibrage deviennent des notices nommées, jamais des séances inventées.
        val longDistance = goals.filter { g -> g.exerciseTarget == null && g.quality == "hybrid" }
            .map { g -> g to LongDistanceCalibration.calibrate(pack, input, now) }
        longDistance.forEach { (g, cal) ->
            cal.calibrations.forEach { c ->
                notices += "${g.name} · ${c.discipline} : ${c.reason}"
            }
            cal.notes.forEach { n -> notices += "${g.name} : $n" }
        }
        // Substitution par douleur (famille 3) : chaque étape MAIN des plans proposés dont
        // une zone anatomique est douloureuse reçoit sa substitution DITE en notice —
        // remplaçant direct, sans zone douloureuse, matériel confirmé ; sans remplaçant
        // honnête, aucune notice : le moteur n'invente ni substitution ni absence expliquée.
        // Constat du pack actuel : la seule paire substituable réelle est pullup→low_row
        // (douleur poignet, cable confirmé) et aucun template Coach ne contient pullup en
        // MAIN — ce raccord restera silencieux tant que le pack n'évolue pas, ce qui est
        // le comportement correct (aucune fabrication).
        val proposed = (running.flatMap { it.plans } + hyrox.mapNotNull { it.plan } + grip.mapNotNull { it.plan })
        proposed.forEach { plan ->
            plan.steps.filter { it.block == Block.MAIN }.forEach { step ->
                PlateauResponse.substitution(pack, step, input.pain, input.equipment, now)?.let { sub ->
                    notices += "${plan.name} : ${sub.reason}"
                }
            }
        }
        // All recorded sessions relevant to an exercise goal participate, not just the last three.
        // Their original warmup and work remain together; no independent doses are stacked.
        val relevant = input.sessions.filter { s -> s.finished?.let { it <= now } == true && goals.any { g ->
            g.exerciseTarget?.let { spec -> s.plan.steps.any { it.exercise == spec.exercise && it.block == Block.MAIN } } == true
        } }.sortedByDescending { it.started }.take(20).mapNotNull { s ->
            input.activities.find { it.id == s.id && it.at <= now }?.let { PrescriptionPlanning(pack,now).repeat(s,it) }
        }
        val extra = if (relevant.isEmpty()) emptyList() else Engine(pack.copy(templates=relevant),clock).recommend(input).plans
        val runningActive = running.isNotEmpty()
        val all = (rec.plans.filterNot { runningActive && it.id == "easy_run" } + extra + running.flatMap { it.plans } + hyrox.mapNotNull { it.plan } + grip.mapNotNull { it.plan } + brick.mapNotNull { it.plan })
            .mapNotNull { plan ->
                val extraBlocks = listOf(Block.CORE,Block.MOBILITY).filter { block -> plan.steps.none { it.block==block } }
                    .flatMap { block -> pack.templates.first { it.id=="foundation" }.steps.filter { it.block==block } }
                    .map { it.copy(id="coach-${plan.id}-${it.id}",dependsOn=emptySet(),prepares=null) }
                val candidate=if(extraBlocks.isEmpty()) plan else plan.copy(
                    steps=plan.steps.filter {it.block!=Block.COOLDOWN}+extraBlocks+plan.steps.filter {it.block==Block.COOLDOWN},
                    reasons=plan.reasons+"Tronc et mobilité conservés dans cette séance ; leur durée s’ajoute au travail principal.")
                val errors=extraBlocks.flatMap { engine.stepSafetyErrors(it,input,plan.calibration,rec.qualities) }+Validator(pack).errors(candidate,input.equipment)
                if(errors.isEmpty()) candidate else {notices += "${plan.name} : ${errors.distinct().joinToString(" ; ")}";null}
            }.distinctBy(::fingerprint)
        val deferred = input.decisions.filter { d -> !d.applied && d.deferredPlan != null && now-d.at in 0 until DAY &&
            input.activities.none { it.at > d.at && it.at <= now } }.mapNotNull { it.deferredPlan }.toSet()
        val maxMinutes = input.settings.coachMaxMinutes
        val compatible = all.filter { p -> p.id !in deferred && (maxMinutes == null || estimateMinutes(p) <= maxMinutes) && (!withoutEquipment || p.steps.all { s ->
            s.load.kind == LoadKind.BODYWEIGHT && pack.exercises.find { it.id==s.exercise }?.equipment.orEmpty().isEmpty()
        }) }
        val pool = compatible.filterNot { plan ->
            AnatomicalLoad.hardOverlap(pack,plan,anatomy).isNotEmpty() || plan.steps.any {it.hard} && goals.any { goal ->
                (CoachPeriodization.blocksDirectHardWork(periodizationByGoal.getValue(goal.id)) || recoveryByGoal.getValue(goal.id).blocksHardWork) && serves(pack,plan,goal)
            }
        }
        if(pool.size<compatible.size) notices += "Échéance très proche : ${compatible.size-pool.size} proposition(s) difficile(s) directement concurrente(s) écartée(s). Aucun résultat ni état de récupération n’est supposé."
        recovery.filter { it.blocksHardWork }.forEach { notices += "${it.goal.name} · ${it.stage} : travail difficile ou spécifique suspendu jusqu’à une exposition réelle compatible." }
        anatomy.zones.filter {it.score>=1.0}.forEach { notices += "${BodyLocation.zones[it.zone] ?: it.zone} : charge récente élevée dans le modèle ; les propositions difficiles qui recouvrent cette zone sont écartées." }
        if (deferred.isNotEmpty()) notices += "Pas aujourd’hui : proposition écartée, besoins recalculés ; aucune séance déplacée automatiquement et aucune dette."
        if (withoutEquipment) notices += "Contexte sans matériel : seuls les exercices sans équipement requis sont proposés."
        if (maxMinutes != null) notices += "Budget indicatif : $maxMinutes min hors transitions. Les séances complètes trop longues sont écartées ; aucun bloc n’est supprimé pour les faire entrer."
        val preference = CoachPreferences.active(input, now)
        val preferred = pool.filter { it.id == input.settings.coachPreferredPlan || input.settings.coachPreferredQuality in mainQualities(pack,it) }
        if (preference) notices += if (preferred.isEmpty()) "Votre préférence reste enregistrée, mais aucune proposition compatible ne permet de la suivre maintenant." else "Votre préférence est prise en compte pour la prochaine séance compatible ; elle expire après une nouvelle activité ou après 24 h."
        goals.filter { g -> pool.none { serves(pack,it,g) } }.forEach { g ->
            notices += "${g.name} : aucune séance spécifique compatible pour l’instant. Vérifiez les repères, le matériel et les restrictions ; l’objectif reste conservé."
        }
        val planned = mutableMapOf<String,Int>()
        val used = mutableMapOf<String,Int>()
        val horizon = mutableListOf<TrajectorySession>()
        repeat(if(pool.size < 2) pool.size else 5) { slot ->
            val choices = pool.filter { it.id != horizon.lastOrNull()?.plan?.id }
            fun score(p: Plan): Double {
                val served = goals.filter { serves(pack,p,it) }
                val keys = mainQualities(pack,p)
                val need = keys.mapNotNull { rec.qualities[it] }.map { ((it.urgency-it.fatigue)*10).roundToInt()/10.0 }.average().takeIf { it.isFinite() } ?: 0.0
                val goalNeed = served.sumOf { g ->
                    val due = g.deadline?.let { GoalDates.days(it, now, zone) }
                    g.priority * (if(g.exerciseTarget!=null || g.quality in keys) 1.0 else 0.35) * (if(due != null && due in 0..21) 1.3 else 1.0) / (1 + (planned[g.id] ?: 0))
                }
                val specific = if(p.id.startsWith("custom-running-specific-")) 0.3 else 0.0
                val phase = served.sumOf {g -> CoachPeriodization.ranking(periodizationByGoal.getValue(g.id),p.steps.any {it.hard})}
                val fatigueOverlap = horizon.lastOrNull()?.qualities?.intersect(keys)?.size?.times(0.25) ?: 0.0
                val choice = if(slot == 0 && preference && p in preferred) 100.0 else 0.0
                return need + goalNeed + specific + phase + choice - (used[p.id] ?: 0) * 1.25 - fatigueOverlap
            }
            val plan = choices.sortedWith(compareByDescending<Plan>(::score).thenBy { it.id }).firstOrNull() ?: return@repeat
            val served = goals.filter { serves(pack,plan,it) }
            val keys = mainQualities(pack,plan)
            val priority = when {
                served.any { it.priority>1.0 || it.deadline?.let { due -> GoalDates.days(due, now, zone) in 0..21 }==true } ||
                    keys.any { rec.qualities[it]?.let { q -> q.urgency >= pack.policy.urgent || q.opportunities >= pack.policy.antiStarvation }==true } -> ProgrammingPriority.HIGH
                served.isNotEmpty() -> ProgrammingPriority.MEDIUM
                else -> ProgrammingPriority.LOW
            }
            val reasons = buildList {
                addAll(plan.reasons)
                if(slot == 0 && preference && plan in preferred) add("Choix personnel suivi parmi les prescriptions compatibles ; sécurité, récupération et matériel vérifiés avant ce classement.")
                served.forEach { g ->
                    add("Objectif ${g.name} · priorité ${ProgrammingPriority.from(g.priority).label}" + (g.deadline?.let { " · échéance dans ${GoalDates.days(it, now, zone)} jours" } ?: " · sans échéance"))
                    add("Périodisation ${periodizationByGoal.getValue(g.id).label.lowercase()} : ${periodizationByGoal.getValue(g.id).explanation}")
                }
                keys.sorted().forEach { key -> rec.qualities[key]?.let { q ->
                    val name=pack.qualities.first { it.id==key }.name
                    add("$name : " + (q.last?.let { "dernière exposition significative le ${GoalDates.display(it, zone)}" } ?: "aucune exposition significative établie") +
                        if(q.opportunities>=pack.policy.antiStarvation) " ; garde-fou contre l’oubli actif" else "")
                } }
                if(slot>0) add("Ordre conditionnel après les étapes précédentes ; récupération, réalisé et restrictions seront réévalués avant de commencer. Aucune date imposée.")
                if((used[plan.id] ?: 0)>0) add("Besoin récurrent : la dose sera recalculée depuis le réalisé, pas augmentée à l’avance.")
                if(plan.calibration) add("Repères à construire : cette proposition ne prouve aucune capacité actuelle.")
            }
            horizon += TrajectorySession(plan,priority,if(plan.steps.any { it.hard }) "Difficile" else if(plan.calibration || plan.sport=="mobility" || plan.id.contains("easy")) "Facile" else "Modérée",
                if(slot==0) "Prête à vérifier" else if(slot<3) "Probable" else "Prévisionnelle",estimateMinutes(plan),served,keys,reasons.distinct())
            served.forEach { planned[it.id]=(planned[it.id] ?: 0)+1 }
            used[plan.id]=(used[plan.id] ?: 0)+1
        }
        if(horizon.isEmpty()) notices += "Aucune séance compatible dans ce contexte. Les données ou contraintes manquantes restent visibles ; aucune prescription n’est inventée."
        val relations = goals.take(30).flatMapIndexed { index,a -> goals.take(30).drop(index+1).map { b ->
            val shared=pool.any { serves(pack,it,a) && serves(pack,it,b) }
            val datesClose=a.deadline?.let { x -> b.deadline?.let { y -> kotlin.math.abs(x-y)<7*DAY && x>=now && y>=now } }==true
            "${a.name} + ${b.name} : " + when {
                shared -> "synergie possible dans une même séance ; les performances restent suivies séparément."
                datesClose && a.priority>1.0 && b.priority>1.0 -> "échéances proches à arbitrer avec la récupération ; aucune incompatibilité certaine déduite."
                a.quality==b.quality -> "qualité commune, travail spécifique à préserver pour chaque objectif."
                else -> "besoins distincts, alternance dans une seule trajectoire."
            }
        } }
        val arbitrations=periodization.take(30).flatMapIndexed {index,a -> periodization.take(30).drop(index+1).map {b ->
            CoachPeriodization.arbitrate(a,b,pool.any {serves(pack,it,a.goal) && serves(pack,it,b.goal)})
        }}
        val coverage=CoachCoverage.review(pack,goals,pool)
        return CoachTrajectory(horizon,pool,rec.qualities,rec.excluded,notices.distinct(),relations,periodization,arbitrations,recovery,anatomy,coverage)
    }
}
