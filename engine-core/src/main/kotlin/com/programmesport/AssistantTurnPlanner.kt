package com.programmesport

import java.time.Instant
import java.time.ZoneId

/**
 * Tout ce que le moteur sait pour un tour. Pur transport : construit par app-ui depuis son
 * instantané, par les tests et par le banc depuis des profils de test.
 */
data class AssistantWorld(
    val pack: Pack,
    val input: Input,
    val goals: List<Goal>,
    val programs: List<GoalProgram> = emptyList(),
    val activities: List<Activity> = emptyList(),
    val observations: List<Observation> = emptyList(),
    val pain: List<Pain> = emptyList(),
    val tests: List<TestResult> = emptyList(),
    val settings: Settings = Settings(),
    val now: Long,
    val zone: ZoneId,
) {
    val sources: AthleteSources get() = AthleteSources(goals, programs, activities, observations, pain, tests, settings, pack.tests)
}

/** Ce que la demande réclame du moteur. Le libellé est celui des Diagnostics bêta. */
enum class AssistantTopic(val label: String) {
    SMALL_TALK("conversation"),
    THANKS("remerciement"),
    PACE_CALC("calcul distance, durée, allure"),
    GOAL_FOLLOW_UP("suivi d'un objectif"),
    RUNNING_GOAL("objectif de course"),
    PLAN_REQUEST("plan d'entraînement"),
    TODAY_ADVICE("séance du jour"),
    ADAPT_SESSION("adaptation de la séance"),
    PAIN("douleur signalée"),
    RECORD("déclaration à enregistrer"),
    CONFIRM("accord sur la proposition précédente"),
    DECLINE("refus de la proposition précédente"),
    OTHER("conversation libre"),
}

/**
 * Le travail du moteur pour un tour, avant que le modèle ne parle.
 *
 * [facts] est ce que le modèle reçoit sous « MOTEUR » et doit expliquer sans le refaire ; c'est
 * aussi ce que « Voir pourquoi » montre. [fallback] est ce que l'Assistant répond si le modèle
 * n'est pas là ou si sa réponse est écartée : une phrase du moteur, jamais une excuse vide.
 */
data class AssistantTurnPlan(
    val topic: AssistantTopic,
    val proposal: AssistantProposal,
    val facts: List<String>,
    val actions: List<AssistantAction>,
    val fallback: String,
    val navigation: AssistantNavigation? = null,
    /** L'action de la réponse précédente que la personne vient d'accepter, à exécuter tout de suite. */
    val accepted: AssistantAction? = null,
)

/** Les cartes possibles sous une réponse. Fermé : l'interface sait exécuter chacune. */
object AssistantActions {
    /** Ouvre la revue des écritures proposées par ce tour. Rien n'est écrit sans elle. */
    const val REVIEW = "review"
    const val OPEN_GOAL = "open_goal"
    const val OPEN_COACH = "open_coach"
    /** Envoie [AssistantAction.target] comme message suivant (« Préparer le plan », « Adapter »). */
    const val ASK = "ask"
    const val CONFIGURE = "configure"
    val kinds = setOf(REVIEW, OPEN_GOAL, OPEN_COACH, ASK, CONFIGURE)

    fun review(label: String) = AssistantAction(REVIEW, label)
    fun ask(label: String, message: String) = AssistantAction(ASK, label, message)
    fun openCoach(label: String = "Voir la séance") = AssistantAction(OPEN_COACH, label)
    fun openGoal(goal: Goal) = AssistantAction(OPEN_GOAL, "Voir l'objectif", goal.id)
}

/** Une séance du moteur dite en une ligne : blocs, exercices, allures, charges. */
object SessionDigest {
    private val blockLabel = mapOf(
        Block.WARMUP to "échauffement",
        Block.MAIN to "corps de séance",
        Block.CORE to "tronc",
        Block.MOBILITY to "mobilité",
        Block.COOLDOWN to "retour au calme",
    )

    fun step(step: Step, pack: Pack): String {
        val name = pack.exercises.find { it.id == step.exercise }?.fr ?: step.exercise
        val distance = step.distanceM
        val seconds = step.seconds
        val volume = when {
            distance != null -> "${if (step.sets > 1) "${step.sets} × " else ""}${number(distance)} m"
            seconds != null && step.sets <= 1 -> minutes(seconds)
            seconds != null -> "${step.sets} × $seconds s"
            step.reps != null -> "${step.sets} × ${step.reps}${if (step.perSide) " par côté" else ""}"
            else -> "${step.sets} série(s)"
        }
        val pace = step.paceLow?.let { low -> " à ${pace(low).removeSuffix("/km")}-${pace(step.paceHigh ?: low)}" }.orEmpty()
        val load = if (step.load.kind == LoadKind.BODYWEIGHT) "" else " · ${step.load.label()}"
        val effort = step.rir?.let { " · RIR $it" }.orEmpty()
        return "$name $volume$pace$load$effort"
    }

    private fun minutes(seconds: Int): String =
        if (seconds % 60 == 0) "${seconds / 60} min" else "${seconds / 60} min ${"%02d".format(seconds % 60)}"

    fun describe(plan: Plan, pack: Pack, maxSteps: Int = 7): String {
        val parts = Block.entries.mapNotNull { block ->
            val steps = plan.steps.filter { it.block == block }
            if (steps.isEmpty()) null
            else blockLabel.getValue(block) + " : " + steps.take(maxSteps).joinToString(", ") { step(it, pack) }
        }
        return plan.name + " — " + parts.joinToString(" ; ")
    }
}

/**
 * Le planificateur de tour : ce que le moteur comprend, calcule et propose, AVANT le modèle.
 *
 * ## Pourquoi il existe
 *
 * Jusqu'à la 0.41, le modèle recevait 5 000 caractères d'instructions d'outils et devait rendre
 * un JSON que des `require` validaient — chaque tour pouvait donc finir en « réponse refusée »,
 * et un petit modèle sur processeur mettait plus d'une minute à lire ce qu'on lui envoyait. Le
 * travail est maintenant réparti comme la loi du projet le dit : le moteur comprend la demande
 * par classes de mots ([AssistantSignals]), calcule (allure, plan, séance du jour, adaptation),
 * propose les écritures, et le modèle n'a plus qu'à **expliquer** ce résultat en français.
 *
 * Un modèle à qui l'on donne la réponse chiffrée peut être beaucoup plus petit qu'un modèle à
 * qui l'on demande de la trouver. C'est ce qui rend l'Assistant rapide.
 *
 * ## Ce qu'il ne fait pas
 *
 * Il n'écrit rien. Ses propositions ([AssistantTurnPlan.proposal]) passent par la revue.
 */
object AssistantTurnPlanner {

    /** Identifiant de l'objectif hypothétique d'un aperçu : jamais enregistré sous ce nom. */
    const val PREVIEW_GOAL_ID = "assistant-apercu"

    fun plan(text: String, world: AssistantWorld, previous: List<AssistantTurn> = emptyList()): AssistantTurnPlan {
        require(text.isNotBlank() && text.length <= 4000)
        val parsed = AssistantIntake.parse(text, world.now, world.zone, world.goals)
        val proposal = withoutNothingRecognised(parsed)

        // 1. Une réponse brève à la proposition du tour précédent.
        val last = previous.lastOrNull()
        if (last != null && last.actions.isNotEmpty() && proposal.intents.isEmpty()) {
            if (AssistantSignals.confirms(text)) return confirm(last, proposal)
            if (AssistantSignals.declines(text)) return decline(proposal)
        }

        val pains = PainPhrases.parse(text)
        val runningGoal = proposal.intents.filterIsInstance<AssistantIntent.RunningGoal>().firstOrNull()

        // 2. Une douleur, avec ou sans envie de s'entraîner.
        if (pains.mentions.isNotEmpty() && (pains.wantsToTrainAnyway || AssistantSignals.asksToAdapt(text))) {
            return adapt(text, world, proposal, pains)
        }

        // 3. Un objectif de course, avec ou sans demande de plan.
        if (runningGoal != null) {
            return if (runningGoal.planRequested || AssistantSignals.asksForPlan(text))
                planFor(PlanTarget.Hypothetical(runningGoal.request), world, proposal.copy(intents = proposal.intents.map {
                    if (it == runningGoal) runningGoal.copy(planRequested = true) else it
                }))
            else declaredGoal(runningGoal, world, proposal)
        }

        // 4. Un calcul exact entre distance, durée et allure.
        PaceQuestions.resolve(text)?.let { computed ->
            return AssistantTurnPlan(
                AssistantTopic.PACE_CALC, proposal,
                listOf("Calcul exact : ${computed.sentence}"),
                emptyList(), computed.sentence,
            )
        }

        // 5. Une question sur un objectif enregistré, à une allure donnée.
        FollowUpQueries.resolve(text, world.pack, world.goals)?.let { followUp ->
            val goal = followUp.goalId?.let { id -> world.goals.find { it.id == id } }
            return AssistantTurnPlan(
                AssistantTopic.GOAL_FOLLOW_UP, proposal, listOf("Calcul exact : ${followUp.sentence}"),
                listOfNotNull(goal?.let(AssistantActions::openGoal)), followUp.sentence,
            )
        }

        // 6. Adapter la séance, sans douleur nouvelle.
        if (AssistantSignals.asksToAdapt(text)) return adapt(text, world, proposal, pains)

        // 7. Un plan, pour l'objectif dont on vient de parler.
        if (AssistantSignals.asksForPlan(text)) {
            val target = resolvePlanTarget(world, previous)
            return when (target) {
                null -> AssistantTurnPlan(
                    AssistantTopic.PLAN_REQUEST, proposal,
                    listOf("Aucun objectif de course n'est connu, ni dans la conversation ni dans le journal : " +
                        "il faut une distance et un chrono visé pour construire un plan. Demande-les."),
                    emptyList(),
                    "Pour te préparer un plan, j'ai besoin d'un objectif : quelle distance, et en combien de temps ?",
                )
                is PlanTarget.Ambiguous -> AssistantTurnPlan(
                    AssistantTopic.PLAN_REQUEST, proposal,
                    listOf("Plusieurs objectifs de course sont actifs : ${target.goals.joinToString(", ") { it.name }}. " +
                        "Demande pour lequel préparer le plan."),
                    target.goals.take(3).map { AssistantActions.ask("Plan · ${it.name}", "Prépare-moi un plan pour ${it.name}") },
                    "Tu as plusieurs objectifs de course actifs : ${target.goals.joinToString(", ") { it.name }}. Pour lequel veux-tu le plan ?",
                )
                else -> planFor(target, world, if (target is PlanTarget.Hypothetical)
                    proposal.copy(intents = proposal.intents + AssistantIntent.RunningGoal(target.request, planRequested = true))
                else proposal)
            }
        }

        // 8. La séance du jour — ou de demain, quand c'est demain qui est demandé.
        if (AssistantSignals.asksForToday(text)) return today(world, proposal, AssistantSignals.dayOffset(text))

        // 9. Une douleur seule.
        if (pains.mentions.isNotEmpty()) {
            val zones = pains.mentions.joinToString(", ") { zoneLabel(it.zone, it.side) }
            return AssistantTurnPlan(
                AssistantTopic.PAIN, proposal,
                listOf("Douleur comprise, NON enregistrée (à confirmer) : $zones${pains.mentions.firstOrNull()?.intensity?.let { ", $it/10" }.orEmpty()}.",
                    "Une fois confirmée, les séances évitent les exercices qui chargent cette zone ; aucun diagnostic n'est posé."),
                listOf(AssistantActions.review(if (pains.mentions.size > 1) "Enregistrer les douleurs" else "Enregistrer la douleur"),
                    AssistantActions.ask("Adapter ma séance", "Adapte ma séance.")),
                AssistantReplyComposer.describe(AssistantInterpretation(proposal)),
            )
        }

        // 10. Ce que l'analyse déterministe a reconnu d'autre : séance réalisée, mesure, objectif.
        if (proposal.intents.isNotEmpty()) {
            return AssistantTurnPlan(
                AssistantTopic.RECORD, proposal,
                listOf("Compris, NON enregistré (à confirmer) : " + AssistantReplyComposer.describe(AssistantInterpretation(proposal))
                    .removeSuffix(AssistantReplyComposer.AWAITING_CONFIRMATION).trim()) +
                    proposal.issues.map { "À préciser : $it" },
                listOf(AssistantActions.review("Enregistrer")),
                AssistantReplyComposer.describe(AssistantInterpretation(proposal)),
            )
        }

        // 11. Une salutation, un remerciement, ou une conversation libre.
        if (AssistantSignals.thanks(text)) return AssistantTurnPlan(
            AssistantTopic.THANKS, proposal, emptyList(), emptyList(), AssistantIntake.greetingResponse(text))
        if (AssistantIntake.isGreetingOrHelp(text)) return AssistantTurnPlan(
            AssistantTopic.SMALL_TALK, proposal, emptyList(), emptyList(), AssistantIntake.greetingResponse(text))
        return AssistantTurnPlan(
            AssistantTopic.OTHER, proposal, emptyList(), emptyList(),
            "Je ne sais pas encore répondre à ça. Je peux te donner ta séance du jour, " +
                "adapter une séance, préparer un plan ou calculer une allure.",
        )
    }

    // ------------------------------------------------------------------------------------------
    // Réponses à une proposition
    // ------------------------------------------------------------------------------------------

    private fun confirm(last: AssistantTurn, proposal: AssistantProposal): AssistantTurnPlan {
        val action = last.actions.first()
        return AssistantTurnPlan(
            AssistantTopic.CONFIRM, proposal,
            listOf("La personne accepte la proposition « ${action.label} ». L'application l'ouvre maintenant ; " +
                "rien n'est enregistré sans la revue."),
            emptyList(), "D'accord, je m'en occupe.", accepted = action,
        )
    }

    private fun decline(proposal: AssistantProposal) = AssistantTurnPlan(
        AssistantTopic.DECLINE, proposal,
        listOf("La personne décline la proposition précédente : rien n'est enregistré, et rien n'est à rattraper."),
        emptyList(), "Pas de souci, rien n'est enregistré.",
    )

    // ------------------------------------------------------------------------------------------
    // Objectif déclaré
    // ------------------------------------------------------------------------------------------

    private fun declaredGoal(intent: AssistantIntent.RunningGoal, world: AssistantWorld, proposal: AssistantProposal): AssistantTurnPlan {
        val request = intent.request
        val facts = mutableListOf<String>()
        val km = km(request.distanceM)
        val target = request.targetSeconds
        facts += if (target != null)
            "Objectif compris, NON enregistré (à confirmer) : $km km en ${RunningGoals.durationLabel(target)}, " +
                "soit une allure moyenne de ${RunningGoals.paceLabel(request.secondsPerKm!!)}."
        else "Objectif compris, NON enregistré : $km km, sans chrono visé."
        facts += context(request, world)
        facts += proposal.issues.map { "À préciser : $it" }
        // Le plan d'abord : c'est la suite naturelle d'un objectif annoncé, et c'est ce qu'un
        // « oui » de la personne ouvrira. L'enregistrement reste à un bouton de distance.
        val actions = listOf(
            AssistantActions.ask("Préparer le plan", "Prépare-moi un plan pour cet objectif."),
            AssistantActions.review("Enregistrer l'objectif"),
        )
        return AssistantTurnPlan(AssistantTopic.RUNNING_GOAL, proposal, facts, actions,
            AssistantReplyComposer.describe(AssistantInterpretation(proposal)))
    }

    /** Ce que le journal sait déjà de cette distance : objectif actif, dernier résultat, allure facile. */
    private fun context(request: RunningGoalRequest, world: AssistantWorld): List<String> {
        val facts = mutableListOf<String>()
        val pack = world.pack
        val sameDistance = world.goals.filter { Coach.active(it) && RunningGoals.protocol(pack, it) != null }
            .filter { goal -> runCatching { RunningGoals.protocol(pack, goal) == RunningGoals.protocolForDistance(pack, request.distanceM) }.getOrDefault(false) }
        sameDistance.forEach { goal ->
            facts += "Objectif déjà actif sur cette distance : ${goal.name}" +
                (goal.target?.takeIf { goal.unit == "s" }?.let { " (${RunningGoals.paceLabel(it / (request.distanceM / 1000.0))})" }.orEmpty()) + "."
        }
        val probe = runCatching { RunningGoals.timedGoal(pack, request, world.now, PREVIEW_GOAL_ID) }.getOrNull()
        probe?.let { RunningGoals.review(pack, it, world.tests, world.now).latest }?.let { latest ->
            facts += "Dernier résultat mesuré sur cette épreuve : ${RunningGoals.durationLabel(latest.value)} le ${day(latest.at, world.zone)}."
        }
        facts += world.settings.easyPace?.let { "Allure facile actuelle (profil) : ${pace(it)}." }
            ?: "Allure facile non renseignée dans le profil : sans elle, le travail spécifique n'est pas chiffré."
        return facts
    }

    // ------------------------------------------------------------------------------------------
    // Plan
    // ------------------------------------------------------------------------------------------

    sealed interface PlanTarget {
        data class Saved(val goal: Goal) : PlanTarget
        data class Hypothetical(val request: RunningGoalRequest) : PlanTarget
        data class Ambiguous(val goals: List<Goal>) : PlanTarget
    }

    /**
     * L'objectif que « alors prépare-moi un plan » désigne.
     *
     * Dans l'ordre : l'objectif de course nommé dans les tours précédents de CETTE conversation
     * (le plus récent d'abord) — c'est le référent de « alors » ; sinon l'unique objectif de
     * course actif du journal ; plusieurs, et la question est posée ; aucun, et le moteur le dit.
     */
    fun resolvePlanTarget(world: AssistantWorld, previous: List<AssistantTurn>): PlanTarget? {
        previous.asReversed().forEach { turn ->
            val request = RunningGoalPhrases.parse(turn.userText) ?: return@forEach
            val saved = world.goals.firstOrNull { goal ->
                Coach.active(goal) && goal.unit == "s" && goal.target == request.targetSeconds &&
                    runCatching { RunningGoals.protocol(world.pack, goal) == RunningGoals.protocolForDistance(world.pack, request.distanceM) }.getOrDefault(false)
            }
            return if (saved != null) PlanTarget.Saved(saved) else PlanTarget.Hypothetical(request)
        }
        val running = world.goals.filter { Coach.active(it) && RunningGoals.protocol(world.pack, it) != null }
        return when (running.size) {
            0 -> null
            1 -> PlanTarget.Saved(running.single())
            else -> PlanTarget.Ambiguous(running)
        }
    }

    private fun planFor(target: PlanTarget, world: AssistantWorld, proposal: AssistantProposal): AssistantTurnPlan {
        val pack = world.pack
        val (goal, hypothetical) = when (target) {
            is PlanTarget.Saved -> target.goal to false
            is PlanTarget.Hypothetical -> (runCatching { RunningGoals.timedGoal(pack, target.request, world.now, PREVIEW_GOAL_ID) }.getOrNull()
                ?: return AssistantTurnPlan(AssistantTopic.PLAN_REQUEST, proposal,
                    listOf("Le chrono visé est hors des valeurs possibles pour cette distance : aucun plan n'est construit."),
                    emptyList(), "Ce chrono me paraît hors des valeurs possibles pour cette distance : peux-tu le vérifier ?")) to true
            is PlanTarget.Ambiguous -> error("Cible ambiguë traitée par l'appelant")
        }
        val input = if (hypothetical) world.input.copy(goals = world.input.goals + goal) else world.input
        val facts = mutableListOf<String>()
        facts += if (hypothetical) "Plan préparé pour « ${goal.name} ». Objectif pas encore enregistré : il le sera avec son plan si la personne confirme."
        else "Plan de l'objectif enregistré « ${goal.name} »."
        if (hypothetical) (target as PlanTarget.Hypothetical).request.secondsPerKm?.let {
            facts += "Allure moyenne visée : ${RunningGoals.paceLabel(it)}."
        }
        runCatching {
            val trajectory = Coach.build(pack, input, world.tests, world.now)
            val roadmap = AdaptiveRoadmapEngine.buildForGoal(pack, goal, input, world.tests, world.observations, trajectory, world.now)
            if (roadmap.chapters.isNotEmpty()) facts += "Feuille de route en ${roadmap.chapters.size} étapes : " +
                roadmap.chapters.joinToString(" ; ") { "${it.title} (${it.estimatedDurationRange})" } + "."
            roadmap.nextMilestone?.let { facts += "Premier jalon : ${it.title} — ${it.criteria}." }
            val running = RunningPrograms.build(pack, input, world.tests, world.now, goal.id)
            running.plans.take(2).forEach { facts += "Séance proposée : ${SessionDigest.describe(it, pack)}." }
            running.blockers.take(3).forEach { facts += "À savoir : $it" }
            roadmap.missingOrUnreliableData.take(2).forEach { facts += "Donnée manquante : $it" }
        }.onFailure { facts += "La feuille de route n'a pas pu être construite : ${it.message ?: it.javaClass.simpleName}." }
        val actions = if (hypothetical) listOf(AssistantActions.review("Enregistrer l'objectif et son plan"), AssistantActions.openCoach("Voir les séances"))
        else listOf(AssistantActions.openGoal(goal), AssistantActions.openCoach("Voir les séances"))
        val fallback = if (hypothetical)
            "Voici le plan que je te prépare pour ${goal.name}. Confirme l'objectif pour l'enregistrer avec sa feuille de route."
        else "Voici ton plan pour ${goal.name} : la feuille de route complète est dans l'objectif."
        return AssistantTurnPlan(AssistantTopic.PLAN_REQUEST, proposal, facts, actions, fallback)
    }

    // ------------------------------------------------------------------------------------------
    // Séance du jour et adaptation
    // ------------------------------------------------------------------------------------------

    /**
     * La séance du jour, ou d'un jour proche : [offset] vaut 1 pour « demain ». Celle d'un jour
     * à venir est calculée avec ce que le journal sait AUJOURD'HUI, et le fait le dit.
     */
    private fun today(world: AssistantWorld, proposal: AssistantProposal, offset: Int = 0): AssistantTurnPlan {
        val facts = mutableListOf<String>()
        val day = when (offset) { 0 -> "aujourd'hui"; 1 -> "demain"; else -> "après-demain" }
        val Day = day.replaceFirstChar { it.uppercase() }
        var fallback = "Je n'ai pas de séance compatible à te proposer $day : le détail est dans Séances."
        // Au banc réel, « Aucune séance compatible demain » ne suffisait pas : le modèle répondait
        // « aujourd'hui ». Le jour demandé est donc dit en premier, et en toutes lettres.
        if (offset > 0) facts += "La personne demande pour $day, pas pour aujourd'hui : réponds pour $day."
        var hasSession = false
        runCatching {
            val at = world.now + offset * 86_400_000L
            val trajectory = Coach.build(world.pack, world.input, world.tests, at)
            val first = trajectory.sessions.firstOrNull()
            if (first != null) {
                hasSession = true
                facts += "Séance conseillée $day : ${sessionLabel(first.plan.name, world)}, environ ${first.estimatedMinutes} min, intensité ${first.intensity.lowercase()}." +
                    (if (offset > 0) " Calculée avec ce que le journal sait aujourd'hui : elle peut changer d'ici là." else "")
                facts += "Contenu : ${SessionDigest.describe(first.plan, world.pack)}."
                first.reasons.take(2).forEach { facts += "Pourquoi : $it" }
                fallback = "$Day, je te propose : ${first.plan.name}, environ ${first.estimatedMinutes} min."
            } else facts += "Aucune séance compatible $day : pas de séance à proposer."
            trajectory.notices.take(2).forEach { facts += "À savoir : $it" }
        }.onFailure { facts += "La séance n'a pas pu être calculée : ${it.message ?: it.javaClass.simpleName}." }
        facts += openConstraints(world)
        // Pas de séance, pas de bouton « Voir la séance » : il ouvrait un écran vide, et le
        // modèle, qui pose sa question sur le premier bouton, demandait « veux-tu voir la séance ? ».
        val actions = if (hasSession) listOf(AssistantActions.openCoach(), AssistantActions.ask("Adapter", "Adapte ma séance."))
        else emptyList()
        return AssistantTurnPlan(AssistantTopic.TODAY_ADVICE, proposal, facts, actions, fallback)
    }

    private fun adapt(text: String, world: AssistantWorld, proposal: AssistantProposal, pains: PainStatement): AssistantTurnPlan {
        val facts = mutableListOf<String>()
        val open = openPain(world)
        val fresh = pains.mentions.filter { m -> open.none { it.zone == AssistantIntake.canonicalPainZone(m.zone) && (it.side == m.side || m.side == "unknown") } }
        val known = pains.mentions - fresh.toSet()
        val fatigue = AssistantSignals.declaresFatigue(text)
        val minutes = AssistantSignals.availableMinutes(text)

        val constraints = buildList {
            fresh.forEach { add(zoneLabel(it.zone, it.side) + " (douleur déclarée maintenant, non enregistrée)") }
            known.forEach { add(zoneLabel(it.zone, it.side) + " (douleur déjà connue)") }
            open.filter { p -> pains.mentions.none { AssistantIntake.canonicalPainZone(it.zone) == p.zone } }
                .forEach { add(zoneLabel(it.zone, it.side) + " (douleur ouverte dans le journal${it.intensity?.let { i -> ", $i/10" }.orEmpty()})") }
            if (fatigue) add("fatigue déclarée")
            minutes?.let { add("$it min disponibles") }
        }
        facts += if (constraints.isEmpty()) "Aucune contrainte nouvelle : la séance prévue tient déjà compte de ce que le journal sait."
        else "Contraintes prises en compte : ${constraints.joinToString(", ")}."

        // Les douleurs annoncées mais pas encore confirmées entrent dans le calcul COMME HYPOTHÈSE :
        // la séance proposée les évite déjà, sans qu'aucune ne soit écrite au journal.
        val hypothetical = fresh.mapIndexed { i, m ->
            Pain("assistant-apercu-$i", AssistantIntake.canonicalPainZone(m.zone), m.side, m.intensity, world.now,
                "Déclarée à l'Assistant, non enregistrée", setOf("zone"))
        }
        val settings = minutes?.let { world.input.settings.copy(coachMaxMinutes = it) } ?: world.input.settings
        val input = world.input.copy(pain = world.input.pain + hypothetical, settings = settings)
        var fallback = "Je n'ai pas trouvé de séance compatible avec ces contraintes : repose-toi aujourd'hui, rien ne sera à rattraper."
        var hasSession = false
        runCatching {
            val trajectory = Coach.build(world.pack, input, world.tests, world.now)
            val ranked = trajectory.sessions
            val chosen = if (fatigue) ranked.firstOrNull { it.intensity != "Difficile" } else ranked.firstOrNull()
            if (fatigue && ranked.isNotEmpty() && chosen != ranked.first())
                facts += "Fatigue déclarée : les séances difficiles sont écartées aujourd'hui."
            if (chosen != null) {
                hasSession = true
                facts += "Séance adaptée proposée : ${sessionLabel(chosen.plan.name, world)}, environ ${chosen.estimatedMinutes} min, intensité ${chosen.intensity.lowercase()}."
                facts += "Contenu : ${SessionDigest.describe(chosen.plan, world.pack)}."
                fallback = "Avec ces contraintes, je te propose : ${chosen.plan.name}, environ ${chosen.estimatedMinutes} min."
            } else facts += "Aucune séance compatible avec ces contraintes aujourd'hui : repos conseillé, et rien ne sera à rattraper ensuite."
            trajectory.notices.take(2).forEach { facts += "À savoir : $it" }
        }.onFailure { facts += "La séance n'a pas pu être adaptée : ${it.message ?: it.javaClass.simpleName}." }
        facts += recovery(world)
        val actions = buildList {
            if (fresh.isNotEmpty()) add(AssistantActions.review(if (fresh.size > 1) "Enregistrer les douleurs" else "Enregistrer la douleur"))
            if (hasSession) add(AssistantActions.openCoach("Voir la séance"))
        }
        return AssistantTurnPlan(AssistantTopic.ADAPT_SESSION, proposal, facts, actions, fallback)
    }

    /**
     * « Endurance facile · Course · 10 km » est le nom d'une séance de 65 min qui PRÉPARE
     * l'objectif 10 km ; au banc réel, le modèle en faisait « une séance de 10 km ». Quand la fin
     * du nom désigne un objectif actif, elle est dite comme telle.
     */
    private fun sessionLabel(name: String, world: AssistantWorld): String {
        val head = name.substringBefore(" · ")
        val rest = name.substringAfter(" · ", "")
        if (rest.isBlank()) return name
        val goal = world.goals.firstOrNull { Coach.active(it) && it.name.startsWith(rest) } ?: return name
        return "$head (séance de préparation de l'objectif « ${goal.name} », pas une course de cette distance)"
    }

    private fun openPain(world: AssistantWorld): List<Pain> =
        world.input.pain.filter { p -> p.status != "resolved" && p.until.let { it == null || it > world.now } }

    private fun openConstraints(world: AssistantWorld): List<String> {
        val open = openPain(world)
        return open.take(3).map { "Douleur ouverte prise en compte : ${zoneLabel(it.zone, it.side)}${it.intensity?.let { i -> ", $i/10" }.orEmpty()}." } +
            recovery(world)
    }

    private fun recovery(world: AssistantWorld): List<String> =
        AthleteContext.build("récupération sommeil", world.sources, world.now, world.zone)
            .filter { it.id == "recovery" }.flatMap { it.lines }.take(2).map { "Récupération — $it" }

    // ------------------------------------------------------------------------------------------
    // Outils
    // ------------------------------------------------------------------------------------------

    private fun withoutNothingRecognised(parsed: AssistantProposal): AssistantProposal {
        val issues = parsed.issues.filterNot { it == AssistantIntake.NOTHING_RECOGNISED }
        return if (issues == parsed.issues) parsed else parsed.copy(issues = issues)
    }

    private fun zoneLabel(zone: String, side: String): String {
        val canonical = AssistantIntake.canonicalPainZone(zone)
        val label = (BodyLocation.zones[canonical] ?: canonical).lowercase()
        return label + if (side == "unknown" || side.isBlank()) "" else " $side"
    }

    private fun km(distanceM: Double) =
        java.math.BigDecimal.valueOf(distanceM / 1000).stripTrailingZeros().toPlainString().replace('.', ',')

    private fun day(at: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(at).atZone(zone).toLocalDate().let { "%02d/%02d/%d".format(it.dayOfMonth, it.monthValue, it.year) }
}
