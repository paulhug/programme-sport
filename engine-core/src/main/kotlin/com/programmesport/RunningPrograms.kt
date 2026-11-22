package com.programmesport

import java.time.Clock
import kotlin.math.roundToInt

data class RunningProgramReport(
    val goal: Goal?,
    val protocol: TestProtocol?,
    val plans: List<Plan>,
    val blockers: List<String>,
    val reference: TestResult?,
)

/** Creates optional next sessions from explicit settings and dated facts. It owns no calendar. */
object RunningPrograms {
    private const val DAY = 86_400_000L

    /** D41 only. The legacy build and every non-ultra prescription remain unchanged. */
    fun buildUltra(pack: Pack, input: Input, tests: List<TestResult>, now: Long,
        goalId: String?, context: UltraRunning.Context?): UltraRunning.Report {
        val base = build(pack, input, tests, now, goalId)
        val facts = UltraRunning.actualRuns(input, now)
        val longest = UltraRunning.longest(input, now)
        val longestSeconds = longest?.let { ActiveDuration.admissibleSeconds(it) }
        val ceiling = UltraRunning.ceiling(context)
        fun report(stage: UltraRunning.Stage, plans: List<Plan>, blockers: List<String>, week: java.time.LocalDate? = null,
            longCap: Long? = null, totalCap: Long? = null, pair: Boolean = false) = UltraRunning.Report(
                base.copy(plans = plans, blockers = blockers), stage, longest, context, ceiling, week, longCap, totalCap, pair,
                UltraRunning.limitsFr)
        // D41 fallback is the ACTUAL pre-existing aerobic base, never a fabricated 90-minute outing.
        if (longestSeconds == null || longestSeconds < UltraRunning.LONG_MIN_SECONDS)
            return report(UltraRunning.Stage.BASE, base.plans, base.blockers +
                "La base aérobie actuelle précède l’ultra : aucune sortie réelle de 90 min dans les six dernières semaines.")
        val zone = runCatching { java.time.ZoneId.of(input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id) }.getOrNull()
            ?: return report(UltraRunning.Stage.UNKNOWN, emptyList(), listOf("Fuseau déclaré invalide."))
        val issues = UltraRunning.contextIssues(context, now, zone)
        if (issues.isNotEmpty()) return report(UltraRunning.Stage.UNKNOWN, emptyList(), issues)
        val run = pack.exercises.firstOrNull { it.id == "run" }
        val runStep = Step("ultra-restriction-probe", "run", Block.MAIN, 1, seconds = 60, rest = 0,
            instruction = "", purpose = "")
        if (RestrictionGate.redFlag(input.pain, now) || RestrictionGate.matching(runStep, run, input.pain, now).isNotEmpty() ||
            input.pain.any { RestrictionGate.isOpen(it, now) && BodyLocation.affects(it.zone, setOf("hanche", "genou", "cheville")) })
            return report(UltraRunning.Stage.UNKNOWN, emptyList(), listOf("Douleur active ou restriction de course : progression ultra arrêtée, relire RestrictionGate."))
        val easy = base.plans.firstOrNull { it.id.startsWith("custom-running-easy-") }
            ?: return report(UltraRunning.Stage.UNKNOWN, emptyList(), base.blockers)
        val goal = base.goal ?: return report(UltraRunning.Stage.UNKNOWN, emptyList(), base.blockers)
        val stage = UltraRunning.stage(requireNotNull(context), now, zone)
        val week = UltraRunning.week(now, zone)
        val referenceWeekSeconds = UltraRunning.bestPreviousWeeklySeconds(input, now, zone)
            ?: return report(UltraRunning.Stage.BASE, base.plans, base.blockers +
                "Aucune semaine réellement faite dans les trois semaines précédentes : la base aérobie existante est conservée.", week)
        val previous = facts.filter { UltraRunning.week(it.first.at, zone) == week.minusWeeks(1) }
        val current = facts.filter { UltraRunning.week(it.first.at, zone) == week }
        val currentIds = current.map { it.first.id }.toSet()
        if (input.activities.any { it.sport == "run" && ActivityFacts.isObserved(it) &&
                UltraRunning.week(it.at, zone) == week && it.id !in currentIds })
            return report(stage, emptyList(), listOf("Volume réellement couru cette semaine inconnu ou non vérifié : aucune marge supposée."), week)
        val future = input.activities.filter { ActivityFacts.isIntent(it) && it.sport == "run" && UltraRunning.week(it.at, zone) == week }
            .map { it to UltraRunning.plannedRunningSeconds(it) }
        if (future.any { it.second == null })
            return report(stage, emptyList(), listOf("Volume d’une course prévue inconnu : aucune marge hebdomadaire supposée."), week)
        val previousLong = previous.filter { UltraRunning.longRunVolume(it.first, it.second) }.sumOf { it.second }
        // D43 is Claude's prudence rule, not a physiological estimate or a caller-supplied allowance.
        val totalCap = if (stage == UltraRunning.Stage.DELOAD) previous.sumOf { it.second } * 70 / 100
            else referenceWeekSeconds * 110 / 100
        val progressionLongCap = if (stage == UltraRunning.Stage.DELOAD) previousLong * 70 / 100
            else previousLong + UltraRunning.WEEKLY_INCREMENT_SECONDS
        val longCap = minOf(progressionLongCap, totalCap * 40 / 100)
        val usedTotal = current.sumOf { it.second } + future.sumOf { it.second!! }
        val usedLong = current.filter { UltraRunning.longRunVolume(it.first, it.second) }.sumOf { it.second } +
            future.filter { UltraRunning.longRunVolume(it.first, it.second!!) }.sumOf { it.second!! }
        var dose = minOf(longestSeconds, UltraRunning.MAX_SECONDS.toLong())
        val recovery = CoachRecovery.review(pack, input, goal, now)
        if (stage == UltraRunning.Stage.DELOAD) dose = dose * 70 / 100
        else dose = minOf(dose + UltraRunning.WEEKLY_INCREMENT_SECONDS, UltraRunning.MAX_SECONDS.toLong())
        if (recovery.volumePercent?.let { it < 100 } == true) dose = minOf(dose, longestSeconds * recovery.volumePercent!! / 100)
        val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val yesterday = facts.filter { java.time.Instant.ofEpochMilli(it.first.at).atZone(zone).toLocalDate() == today.minusDays(1) &&
            it.second >= UltraRunning.BACK_TO_BACK_MIN_SECONDS && it.first.rpe?.let { r -> r in 1.0..6.0 } == true }
            .maxByOrNull { it.second }
        val priorPairs = facts.filter { (j2, j2Seconds) -> j2.targets.any { s -> UltraRunning.isSecondDayStep(s.id) } ||
            j2.rpe?.let { it in 1.0..6.0 } == true && facts.any { (j1, j1Seconds) ->
                val j2Date = java.time.Instant.ofEpochMilli(j2.at).atZone(zone).toLocalDate()
                val j1Date = java.time.Instant.ofEpochMilli(j1.at).atZone(zone).toLocalDate()
                j1Date.plusDays(1) == j2Date && j1Seconds >= UltraRunning.BACK_TO_BACK_MIN_SECONDS &&
                    j1.rpe?.let { it in 1.0..6.0 } == true && j2Seconds * 100 in j1Seconds * 50..j1Seconds * 60
            }
        }
        val cadenceOpen = priorPairs.all { now - it.first.at >= UltraRunning.BACK_TO_BACK_INTERVAL_DAYS * DAY } &&
            input.activities.none { ActivityFacts.isIntent(it) && it.targets.any { s -> UltraRunning.isSecondDayStep(s.id) } &&
                kotlin.math.abs(now - it.at) < UltraRunning.BACK_TO_BACK_INTERVAL_DAYS * DAY }
        val pair = yesterday != null && stage == UltraRunning.Stage.PROGRESSION && cadenceOpen
        if (pair) dose = yesterday!!.second * 55 / 100
        // The candidate must fit 40% of the week actually known (done + planned + itself).
        // x <= .4 * (used + x), hence x <= 2*used/3; future support runs are never invented.
        val knownWeekLongCap = usedTotal * 2 / 3
        dose = minOf(dose, longCap - usedLong, totalCap - usedTotal, knownWeekLongCap)
        val retainedWarmupAndCooldown = easy.steps.filter { it.exercise == "run" && it.block != Block.MAIN }
            .sumOf { (it.seconds ?: 0) * it.sets }
        if (dose < 600 || dose <= retainedWarmupAndCooldown ||
            pair && (dose * 100 < yesterday!!.second * 50 || dose * 100 > yesterday.second * 60))
            return report(stage, emptyList(), listOf("Les plafonds cumulés ou le volume de soutien réellement connu de la semaine ne permettent pas cette sortie longue (40 % au plus) ; aucune dette ni séance ajoutée."), week, longCap, totalCap)
        val plan = UltraRunning.resize(easy, dose.toInt(), if (pair) 2 else 1).let { p ->
            p.copy(steps = p.steps.map { s -> if (s.block == Block.MAIN && s.exercise == "run") s.copy(id = "ultra-j${if (pair) 2 else 1}-${goal.id}") else s })
        }
        val errors = Validator(pack).errors(plan, input.equipment)
        return report(stage, if (errors.isEmpty()) listOf(plan) else emptyList(), errors, week, longCap, totalCap, pair)
    }

    fun build(pack: Pack, input: Input, tests: List<TestResult>, now: Long, goalId: String? = null): RunningProgramReport {
        val goals = input.goals
            .filter { it.status in setOf(GoalStatus.ACTIVE, GoalStatus.MAINTAIN) }
            .mapNotNull { goal -> RunningGoals.protocol(pack, goal)?.let { Triple(goal, it, RunningGoals.review(pack, goal, tests, now)) } }
            .sortedWith(compareByDescending<Triple<Goal, TestProtocol, RunningGoals.Review>> { it.first.priority }
                .thenBy { it.first.deadline ?: Long.MAX_VALUE }.thenBy { it.first.id })
        val selected = if (goalId == null) goals.firstOrNull() else goals.find { it.first.id == goalId }
        val blockers = mutableListOf<String>()
        if (selected == null) blockers += "Définis au moins un objectif de course actif ou en entretien."
        val days = selected?.first?.deadline?.let { GoalDates.days(it,now,zone(input)) }
        if (days != null && days < 0) blockers += "Échéance dépassée : modifie-la, retire-la ou archive l’objectif pour reprendre les propositions."
        if (input.declined) blockers += "Repos choisi. Aucune séance à rattraper."
        if (input.live) blockers += "Termine ou interromps explicitement la séance en cours avant d’en préparer une autre."
        if (input.settings.availability["run"]?.let { it != "active" } == true) blockers += "La course est en pause ou indisponible dans tes préférences."
        if (input.settings.easyPace == null) blockers += "Ton allure facile n’est pas encore connue : fais une sortie de 20 min à une allure où tu peux parler, puis note-la dans Paramètres → Préférences et disponibilités (ou dis-la dans ton ambition, « je cours à 6:00/km »)."
        val activePain = input.pain.filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
        if (activePain.any { it.redFlag }) blockers += "Un signal d’alerte actif interdit toute proposition d’effort."
        if (activePain.any { "no_run" in it.rules || "no_impact" in it.rules || "zone" in it.rules && BodyLocation.affects(it.zone, setOf("hanche", "genou", "cheville")) })
            blockers += "Une restriction active concerne la course ou les membres inférieurs."
        if (blockers.isNotEmpty()) return RunningProgramReport(selected?.first, selected?.second, emptyList(), blockers.distinct(), selected?.third?.latest)

        val goal = selected!!.first
        val recovery = CoachRecovery.review(pack,input,goal,now)
        val protocol = selected.second
        val review = selected.third
        val pace = input.settings.easyPace!!
        val engine = Engine(pack, Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
        val state = engine.replay(input)
        val plans = mutableListOf<Plan>()
        fun accepted(plan: Plan, benchmarkReference: Boolean = false): Boolean {
            val errors = Validator(pack).errors(plan, input.equipment).toMutableList()
            plan.steps.forEach { step ->
                errors += engine.stepSafetyErrors(step, input, false, state).filterNot {
                    benchmarkReference && step.hard && it.startsWith("Référence spécifique à construire")
                }
            }
            return errors.isEmpty()
        }
        easyPlan(pack, goal, protocol, input, pace, now, recovery).takeIf(::accepted)?.let(plans::add)
        if (input.settings.availability["mobility"]?.let { it != "active" } != true)
            supportPlan(goal, protocol).takeIf(::accepted)?.let(plans::add)
        val recentTest = review.latest?.takeIf { now - it.at in 0 until 28 * DAY }
        // A fresh standardized test is itself a renewed sport-specific reference.
        // It may therefore unlock specific work even when no earlier completed run exists.
        val recoveryBlocksSpecific = recovery.blocksHardWork && recentTest == null
        recentTest?.takeIf { (days == null || days > 3) && !recoveryBlocksSpecific }?.let { result ->
            specificPlan(goal, protocol, result, pace, zone(input)).takeIf { accepted(it, true) }?.let(plans::add)
        }
        val extra = when {
            review.unavailableFr != null -> listOf(requireNotNull(review.unavailableFr))
            days != null && days <= 3 -> listOf("Échéance proche : travail spécifique suspendu, endurance raccourcie. Aucune séance à rattraper.")
            review.latest != null && recentTest == null -> listOf("Le dernier test est trop ancien (28 jours ou plus) pour prescrire une allure spécifique. Il reste visible dans l’historique ; un repère récent est nécessaire.")
            RunningGoals.customDistance(goal) != null -> listOf("Distance libre : endurance et soutien disponibles. Aucun test standardisé ni allure spécifique ne sont extrapolés depuis une autre distance.")
            review.latest == null -> listOf("Le travail spécifique attend un résultat standardisé de cette épreuve.")
            recovery.blocksHardWork -> listOf("${recovery.stage} : le travail spécifique attend une reprise confirmée par le réalisé. Aucune séance n’est rattrapée.")
            else -> emptyList()
        }
        return RunningProgramReport(goal, protocol, plans, extra, review.latest)
    }

    private fun commonPrefix(id: String, easy: Int) = listOf(
        Step("$id-walk", "walk", Block.WARMUP, 1, seconds=180, rest=0, instruction="Marcher progressivement, sans charge ajoutée.", purpose="Élever progressivement l’activité."),
        Step("$id-ankle", "ankle", Block.WARMUP, 1, reps=8, rest=15, perSide=true, instruction="Mobiliser chaque cheville sans décoller le talon.", purpose="Préparer chevilles et appuis."),
        Step("$id-jog", "run", Block.WARMUP, 1, seconds=420, rest=0, paceLow=easy+45, paceHigh=easy+65, instruction="Trottiner en gardant une conversation facile.", purpose="Préparer la course sans fatigue recherchée."),
    )
    private fun commonSuffix(id: String, easy: Int) = listOf(
        Step("$id-core", "dead_bug", Block.CORE, 2, reps=6, rest=30, perSide=true, tempo="3111", rir=4, instruction="Plaquer doucement le bas du dos et alterner sans précipitation.", purpose="Entretenir le contrôle du tronc."),
        Step("$id-mobility", "hip90", Block.MOBILITY, 1, seconds=240, rest=0, instruction="Mobilité douce des hanches et chevilles, sans forcer une amplitude.", purpose="Conserver la mobilité après la course.",perSide=true),
        Step("$id-cool", "run", Block.COOLDOWN, 1, seconds=300, rest=0, paceLow=easy+90, paceHigh=easy+120, instruction="Ralentir progressivement, respiration facile.", purpose="Faire redescendre l’effort."),
        Step("$id-breathe", "breathing", Block.COOLDOWN, 1, seconds=120, rest=0, instruction="Laisser la respiration ralentir naturellement.", purpose="Terminer calmement la séance."),
    )

    private fun easyPlan(pack: Pack, goal: Goal, protocol: TestProtocol, input: Input, easy: Int, now: Long, recovery: GoalRecovery): Plan {
        // Un footing non observé (annulé, prévu, proposé, commencé, abandonné) n'est pas
        // un réalisé facile. PARTIAL reste observé : il alimente le volume, pas le compteur
        // de séances réalisées. Sans ce filtre, Coach.build traitait une annulation comme
        // le dernier footing et retirait l'endurance facile de l'horizon.
        val eligible = input.activities.filter { ActivityFacts.isObserved(it) && it.sport=="run" && it.at in (now-28*DAY+1)..now && it.context=="normal" && it.rpe?.let { r -> r in 1.0..6.0 }==true &&
            it.carriedKg == null && it.sets.isEmpty() && it.targets.isEmpty() }
            .mapNotNull { activity -> ActiveDuration.admissibleSeconds(activity)?.takeIf { it in 1..86400 }?.let { activity to it } }
        val recent = eligible.maxWithOrNull(compareBy<Pair<Activity,Long>>{it.first.at}.thenBy{it.first.id})
        // A recorded continuous run includes all of its running time. Do not add the
        // jogging warmup/cooldown on top, nor round a short tolerated run up to 20 min.
        //
        // Plafond (progression longitudinale, 12/10/2026, SHA 525746d) : un objectif LONG
        // (protocole RUN_TIME >= 21 km — semi-marathon et au-delà) exige des sorties longues
        // réelles. Le réalisé retenu est alors la PLUS LONGUE durée démontrée dans la fenêtre
        // (l'intention « sortie la plus longue démontrée », pas la plus récente courte),
        // cap dur 150 min (2 h 30), JAMAIS extrapolé. Sous 21 km, le plafond reste 60 min
        // et le réalisé retenu reste le dernier footing exploitable.
        // Sans réalisé long, aucune sortie longue inventée : le réalisé seul plafonne.
        val longGoal = protocol.guided?.mode == BenchmarkMode.RUN_TIME &&
            (protocol.guided?.distanceM ?: 0.0) >= 21_000.0
        val cap = if (longGoal) 9_000L else 3_600L
        val basis = if (longGoal) eligible.maxByOrNull { it.second } ?: recent else recent
        val basisMin = basis?.second?.let { Math.round(it / 60.0) }
        val recentMin = recent?.second?.let { Math.round(it / 60.0) }
        val normal = (basis?.second ?: 1200L).coerceAtMost(cap).toInt()
        val near = goal.deadline?.let { GoalDates.days(it,now,zone(input)) in 0..3 } == true
        val returnPercent = recovery.volumePercent ?: 100
        val returned = (normal * returnPercent / 100).coerceAtLeast(1)
        val total = if (near) returned / 2 else returned
        val warmup = minOf(420, total / 5)
        val cooldown = minOf(300, total * 15 / 100)
        val main = total - warmup - cooldown
        val id="custom-running-easy-${goal.id}"
        return Plan(id,"Endurance facile · ${protocol.name}","run",
            commonPrefix(id,easy).map { if (it.exercise == "run") it.copy(seconds=warmup) else it }+
                Step("$id-main","run",Block.MAIN,1,seconds=main,rest=0,paceLow=easy,paceHigh=easy+20,instruction="Rester à l’allure facile actuelle ; ralentir si la conversation devient difficile.",purpose="Consolider le volume toléré sans accélération imposée.")+
                commonSuffix(id,easy).map { if (it.exercise == "run") it.copy(seconds=cooldown) else it },
            listOf(if(near) "Échéance dans trois jours ou moins : durée totale de course réduite de moitié." else if(basis==null) "Proposition de 20 minutes de course au total, échauffement couru et retour au calme inclus ; aucun réalisé facile récent exploitable. Ce n’est pas une capacité mesurée." else if (longGoal && recent != null && basis !== recent && basisMin != null && recentMin != null)
                "Objectif longue distance : durée totale de course limitée à la plus longue durée facile admissible dans les 28 jours ($basisMin min le ${dayLabel(basis.first.at, ActivityCivilTime.zone(basis.first, zone(input)))}, plafond ${cap / 60} min) — la plus récente ($recentMin min le ${dayLabel(recent.first.at, ActivityCivilTime.zone(recent.first, zone(input)))}) ne rabaisse jamais un fait plus long."
            else "Durée totale de course limitée à la durée d’effort admissible du dernier footing facile exploitable du ${dayLabel(basis!!.first.at, ActivityCivilTime.zone(basis.first, zone(input)))} (plafond ${cap / 60} min), échauffement couru et retour au calme inclus.","${recovery.stage} : ${if(returnPercent<100) "volume initial plafonné à $returnPercent % du dernier footing facile exploitable" else "aucune réduction supplémentaire appliquée"}.","La marche, le tronc et la mobilité s’ajoutent au temps de course indiqué.","Aucune séance manquée à rattraper."),engine=Versions.ENGINE,parameters=pack.policy.version,pack=pack.version)
    }

    private fun supportPlan(goal: Goal, protocol: TestProtocol): Plan {
        val id="custom-running-support-${goal.id}"
        return Plan(id,"Appuis, mollets, tronc et mobilité · ${protocol.name}","mobility",listOf(
            Step("$id-walk","walk",Block.WARMUP,1,seconds=300,rest=0,instruction="Marcher tranquillement et observer les appuis.",purpose="Échauffement général."),
            Step("$id-ankle","ankle",Block.WARMUP,2,reps=8,rest=20,perSide=true,instruction="Avancer le genou au-dessus du pied sans lever le talon.",purpose="Préparer les chevilles."),
            Step("$id-calf","calf",Block.MAIN,3,reps=10,rest=45,tempo="3111",rir=4,perSide=true,instruction="Monter et descendre avec contrôle, sans rebond.",purpose="Renforcement progressif du pied et du mollet."),
            Step("$id-core","dead_bug",Block.CORE,3,reps=6,rest=30,perSide=true,tempo="3111",rir=4,instruction="Garder le tronc stable et respirer régulièrement.",purpose="Renforcement prioritaire du tronc."),
            Step("$id-mobility","hip90",Block.MOBILITY,2,seconds=180,rest=20,instruction="Mobilité hanches et chevilles dans une amplitude confortable.",purpose="Développer la mobilité utile à la course.",perSide=true),
            Step("$id-breathe","breathing",Block.COOLDOWN,1,seconds=180,rest=0,instruction="Respiration calme, sans apnée imposée.",purpose="Retour au calme."),
        ),listOf("Séance de soutien sans allure rapide ni extrapolation de performance.","Elle reste optionnelle et ne crée aucune dette."))
    }

    private fun specificPlan(goal: Goal, p: TestProtocol, r: TestResult, easy: Int, zone: java.time.ZoneId): Plan {
        val pace = when(p.guided!!.mode) {
            BenchmarkMode.RUN_TIME -> (r.value*1000.0/p.guided!!.distanceM!!).roundToInt()
            BenchmarkMode.RUN_DISTANCE -> (r.seconds!!*1000.0/r.distanceM!!).roundToInt()
            BenchmarkMode.SHUTTLE -> (3600.0/ShuttleBenchmark.speed(r.shuttle!!.stage)).roundToInt()
            else -> error("Épreuve de course requise")
        }.coerceAtLeast(1)
        val (sets,seconds,distance,rest,label)=when(p.guided!!.mode) {
            BenchmarkMode.RUN_DISTANCE -> Specific(8,60,null,90,"8 × 60 s")
            BenchmarkMode.SHUTTLE -> Specific(6,null,40.0,45,"6 × 40 m (aller-retour 20 m)")
            BenchmarkMode.RUN_TIME -> when {
                p.guided!!.distanceM!!.toInt() in 0..10000 -> Specific(6,120,null,90,"6 × 2 min")
                p.guided!!.distanceM!!.toInt() in 10001..21000 || p.guided!!.distanceM == 21097.5 -> Specific(5,180,null,120,"5 × 3 min")
                else -> Specific(4,300,null,150,"4 × 5 min")
            }
            else -> error("Épreuve de course requise")
        }
        val id="custom-running-specific-${goal.id}-${r.id}"
        val main=Step("$id-main","run",Block.MAIN,sets,seconds=seconds,distanceM=distance,rest=rest,paceLow=pace,paceHigh=pace+20,instruction=if(p.guided!!.mode==BenchmarkMode.SHUTTLE) "Mesurer 20 m, faire un aller-retour contrôlé puis récupérer. Aucun bip officiel ni score de test." else "Répéter à l’allure issue du dernier test, sans chercher la cible future.",purpose="Travail spécifique fondé sur le résultat standardisé du ${dayLabel(r.at,zone)}.",hard=pace<easy)
        return Plan(id,"Spécifique ${p.name} · $label","run",commonPrefix(id,easy)+main+commonSuffix(id,easy),listOf("Allure calculée uniquement depuis le test standardisé daté du ${dayLabel(r.at,zone)}.","La cible de l’objectif ne sert pas à inventer une allure actuelle."))
    }
    // V1.1 lot 8 : jour civil local ; en UTC, une séance à 0 h 30 en France apparaissait la veille.
    private fun zone(input: Input): java.time.ZoneId = input.settings.timeZoneId?.let {
        runCatching { java.time.ZoneId.of(it) }.getOrNull()
    } ?: java.time.ZoneId.systemDefault()

    private fun dayLabel(at: Long, zone: java.time.ZoneId) = java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalDate().toString()
    private data class Specific(val sets:Int,val seconds:Int?,val distance:Double?,val rest:Int,val label:String)
}
