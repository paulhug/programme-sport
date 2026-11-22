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
    /** Les engagements du planning (club, cours) : ce que « cette semaine » doit montrer. Vide = non fourni. */
    val engagements: List<SportEngagement> = emptyList(),
    val routes: List<RunningRoute> = emptyList(),
    val objectReader: AssistantObjectReader? = null,
    val journalRevisions: List<String> = emptyList(),
    val admittedGuideIds: Set<String>? = null,
    /** RAM-only proof for this exact canonical snapshot; domain input remains original. */
    val activityProvenance: CanonicalActivityProvenance.Context? = null,
) {
    val sources: AthleteSources get() = AthleteSources(goals, programs, activities, observations, pain, tests, settings, pack.tests, pack.exercises, activityProvenance)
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
    KNOWLEDGE("question de fond, à expliquer"),
    HISTORY("question sur l'historique"),
    INTEGRATE("intégrer un travail au programme"),
    ANALYSIS("analyse des données personnelles"),
    WHY("justification de la réponse précédente"),
    COMEBACK("reprise après une interruption"),
    RECALIBRATION("recalibrage série par série"),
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
    /** Le recalibrage en cours après ce tour : le tour suivant le reprend avec l'effort déclaré. */
    val recalibration: RecalibrationState? = null,
    /** Structured engine result for cards; no model-generated numeric payload. */
    val capability: CapabilityResult? = null,
    /** Itinéraires calculés par les outils, pour les cartes du fil (mémoire de session). */
    val routes: List<RouteProposal> = emptyList(),
)

/** Les cartes possibles sous une réponse. Fermé : l'interface sait exécuter chacune. */
object AssistantActions {
    /** Ouvre la revue des écritures proposées par ce tour. Rien n'est écrit sans elle. */
    const val REVIEW = "review"
    const val OPEN_GOAL = "open_goal"
    const val OPEN_COACH = "open_coach"
    const val OPEN_WEEKLY_BUDGET = "open_weekly_budget"
    const val OPEN_ON_DEMAND = "open_on_demand"
    const val OPEN_PROGRAM = "open_program"
    const val OPEN_ACTIVITY = "open_activity"
    const val OPEN_OBSERVATION = "open_observation"
    const val OPEN_PAIN = "open_pain"
    /** Envoie [AssistantAction.target] comme message suivant (« Préparer le plan », « Adapter »). */
    const val ASK = "ask"
    const val CONFIGURE = "configure"
    /** D-25 (IA-4) : ouvre Explorer sur les parcours que l'IA vient de faire calculer par le planificateur. */
    const val OPEN_ROUTES = "open_routes"
    /** V1.1 : ouvre l'atelier Ambition sur la phrase donnée en [AssistantAction.target]. */
    const val OPEN_AMBITION = "open_ambition"
    /** V1.1 : met la journée au repos (décision réversible, comme « Pas aujourd'hui »). */
    const val REST_TODAY = "rest_today"
    val savedDestinations = setOf(OPEN_PROGRAM,OPEN_ACTIVITY,OPEN_GOAL,OPEN_OBSERVATION,OPEN_PAIN)
    val kinds = setOf(OPEN_WEEKLY_BUDGET, REVIEW, OPEN_GOAL, OPEN_COACH, OPEN_ON_DEMAND, OPEN_PROGRAM, OPEN_ACTIVITY, OPEN_OBSERVATION, OPEN_PAIN, ASK, CONFIGURE, OPEN_ROUTES, OPEN_AMBITION, REST_TODAY)

    fun review(label: String) = AssistantAction(REVIEW, label)
    fun ask(label: String, message: String) = AssistantAction(ASK, label, message)
    fun openCoach(label: String = "Voir la séance") = AssistantAction(OPEN_COACH, label)
    fun openGoal(goal: Goal) = AssistantAction(OPEN_GOAL, "Voir l'objectif", goal.id)
    fun openAmbition(phrase: String): AssistantAction {
        require(phrase.isNotBlank() && phrase.length <= 4000)
        return AssistantAction(OPEN_AMBITION, "Préparer ce programme", phrase)
    }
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
            seconds != null && step.sets <= 1 -> HumanDuration.seconds(seconds.toLong(), HumanDuration.Precision.SECONDS)
            seconds != null -> "${step.sets} × ${HumanDuration.seconds(seconds.toLong(), HumanDuration.Precision.SECONDS)}"
            step.reps != null -> "${step.sets} × ${step.reps}${if (step.perSide) " par côté" else ""}"
            else -> "${step.sets} série(s)"
        }
        val pace = step.paceLow?.let { low -> " à ${pace(low).removeSuffix("/km")}-${pace(step.paceHigh ?: low)}" }.orEmpty()
        val load = if (step.load.kind == LoadKind.BODYWEIGHT) "" else " · ${step.load.label()}"
        val effort = step.rir?.let { " · RIR $it" }.orEmpty()
        return "$name $volume$pace$load$effort"
    }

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
        val planned = AssistantAmbitionCreation.read(text,world)?.let(AssistantAmbitionCreation::plan)
            ?: AssistantOnDemand.plan(text, world, previous)
            ?: relevance(decide(text, world, previous), text, world, previous)
        // Un recalibrage en cours survit à un message qui parle d'autre chose : la série suivante
        // reprendra là où elle en était. Un message court qu'on n'a pas su lire est redemandé.
        val ongoing = previous.lastOrNull()?.recalibration?.takeIf { !it.done }
        if (ongoing == null || planned.recalibration != null || planned.topic == AssistantTopic.COMEBACK) return planned
        val short = text.trim().split(Regex("\\s+")).size <= 8
        return planned.copy(
            recalibration = ongoing,
            facts = if (short && AssistantSignals.aboutSport(text)) planned.facts + "Recalibrage en cours — série ${ongoing.set} à ${CapabilityStates.kg(ongoing.load)} kg × ${ongoing.reps} : " +
                "l'effort ressenti n'a pas été compris. Redemande-le (sur 10, ou combien de répétitions il restait en réserve)." else planned.facts,
        )
    }

    private fun decide(text: String, world: AssistantWorld, previous: List<AssistantTurn>): AssistantTurnPlan {
        val parsed = AssistantIntake.parse(text, world.now, world.zone, world.goals, world.pack)
        val proposal = withoutNothingRecognised(parsed)
        val last = previous.lastOrNull()

        // 0. Un recalibrage en cours : la personne dit comment s'est passée la série.
        last?.recalibration?.takeIf { !it.done }?.let { ongoing ->
            val effort = AssistantSignals.reportedEffort(text)
            val problem = AssistantSignals.reportsSetProblem(text)
            if (effort != null || problem) return recalibrationStep(ongoing, effort, problem, proposal)
        }

        // 1. « Pourquoi tu me dis ça ? » : ce sur quoi reposait la réponse précédente.
        if (last != null && AssistantSignals.asksWhy(text)) return why(last, world, proposal)

        // 1 bis. Une réponse brève à la proposition du tour précédent.
        if (last != null && last.actions.isNotEmpty() && proposal.intents.isEmpty()) {
            if (AssistantSignals.confirms(text)) return confirm(last, proposal)
            if (AssistantSignals.declines(text)) return decline(proposal)
        }

        val pains = PainPhrases.parse(text)
        val runningGoal = proposal.intents.filterIsInstance<AssistantIntent.RunningGoal>().firstOrNull()

        // 1 ter. Un signe thoracique ou cardiaque passe avant tout le reste.
        if (PainTriage.cardiacAlarm(text)) {
            val triage = PainTriage.assess(text, pains.mentions, world.pain, world.activities, world.now, world.zone)
            return painTriage(pains, triage, proposal)
        }

        // Explicit read-only inventory, before goal coaching or creation heuristics.
        AssistantAppInventory.read(text, world, previous)?.let { facts ->
            val kind=AssistantAppInventory.kind(text) ?: previous.lastOrNull()?.let {AssistantAppInventory.kind(it.userText)}
            val request=if(kind=="programmes")CapabilityRequest.Programs else CapabilityRequest.Goals
            return CapabilityCatalog.execute(request,CapabilityContext(world,CapabilityCaller.COPILOT,text,previous)).plan(text)
                .let { it.copy(facts=facts + it.facts.drop(1), fallback=facts.joinToString("\n")) }
        }

        CapabilitySelection.deterministic(text,world,previous)?.let { return it.plan(text) }

        ConversationUnderstanding.answer(text, world, previous)?.let { return it }

        // Les questions fréquentes sur le journal (semaine, dernière séance, record, sommeil,
        // sorties) : une lecture directe, sans proposition d'écriture.
        AssistantJournalReads.read(text, world, proposal)?.let { return it }

        // 1 ter bis. Une question sur le passé : chercher dans le journal, ne rien écrire. Avant le
        // cycle 0.43, « est-ce que j'ai déjà eu mal au genou ? » proposait d'enregistrer une douleur.
        if (AssistantSignals.asksHistory(text) && runningGoal == null && PaceQuestions.resolve(text) == null)
            return CapabilityCatalog.execute(CapabilityRequest.History(text),CapabilityContext(world,CapabilityCaller.COPILOT,text,previous)).plan(text)

        // 1 quater. La réponse aux questions du triage précédent, sans renommer la zone : le triage
        // reprend avec tout ce qui a été dit des deux côtés.
        if (pains.mentions.isEmpty() && last != null && last.engineFacts.any { it.startsWith("Consigne — niveau") } &&
            PainTriage.describesSymptoms(text)) {
            val earlier = PainPhrases.parse(last.userText)
            if (earlier.mentions.isNotEmpty()) {
                val triage = PainTriage.assess(last.userText + ". " + text, earlier.mentions, world.pain, world.activities, world.now, world.zone)
                return painTriage(earlier, triage, proposal)
            }
        }

        // 2. Une douleur, avec ou sans envie de s'entraîner.
        if (pains.mentions.isNotEmpty() && (pains.wantsToTrainAnyway || AssistantSignals.asksToAdapt(text))) {
            val triage = PainTriage.assess(text, pains.mentions, world.pain, world.activities, world.now, world.zone)
            // Une douleur qui doit faire consulter n'appelle pas une séance adaptée : elle appelle un avis.
            if (triage.level == TriageLevel.URGENT) return painTriage(pains, triage, proposal)
            val adapted = adapt(text, world, proposal, pains)
            return adapted.copy(facts = triage.facts.filterNot { it.startsWith("À demander") } + adapted.facts)
        }

        // 2 bis. « Tu penses que je peux viser un semi en 1 h 30 ? » : ce que les chronos réels en
        // disent — une question, pas une déclaration d'objectif à enregistrer.
        if (runningGoal == null && !AssistantSignals.asksForPlan(text)) RaceFeasibility.asks(text)?.let { request ->
            return AssistantTurnPlan(AssistantTopic.ANALYSIS, proposal, RaceFeasibility.facts(request, world), emptyList(),
                RaceFeasibility.facts(request, world).filter { it.startsWith("Calcul") || it.startsWith("Interprétation") }
                    .joinToString(" ") { it.substringAfter("— ") })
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
        PaceQuestions.resolve(text)?.let {
            return CapabilityCatalog.execute(CapabilityRequest.Calculate(text),CapabilityContext(world,CapabilityCaller.COPILOT,text,previous)).plan(text)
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

        // 6 ter. « Intègre-le dans mon programme » : l'écriture demandée n'existe pas encore — le dire.
        if (AssistantSignals.asksToIntegrate(text) && proposal.intents.isEmpty()) return AssistantTurnPlan(
            AssistantTopic.INTEGRATE, proposal,
            listOf(
                "Non disponible — l'application ne sait pas encore ajouter durablement un travail ciblé (foulée, mobilité, renforcement " +
                    "d'une zone) à un programme : rien n'est modifié.",
                "Consigne — commence par dire clairement que l'application ne peut pas encore l'ajouter à son programme, sans promettre de l'avoir fait. " +
                    "Rappelle ensuite en une phrase ce dont tu as parlé, et propose " +
                    "de le faire pour l'instant de façon libre (par exemple en fin d'échauffement), sans chiffrer de séries ni de charges.",
            ),
            // V1.1 : au lieu d'un refus sec, une séance ciblée tout de suite, préparée par le moteur sportif.
            run {
                val focus = com.programmesport.programme.CatalogMatch.find(text, world.pack.exercises)
                    ?.let { com.programmesport.programme.CatalogMatch.shortName(it).lowercase() } ?: "ce travail"
                // V1.1 : l'ajout durable passe par une ambition liée, validée par la personne dans l'atelier.
                listOf(AssistantAction(AssistantActions.OPEN_AMBITION, "L'ajouter à mon programme",
                    "Programme de musculation : ajouter $focus, 2 à 3 fois par semaine, en complément de mon programme actuel"),
                    AssistantActions.ask("Séance ciblée maintenant", "Fais-moi une séance de renforcement de 15 minutes pour $focus"))
            },
            "Je peux l'ajouter à ton programme : ouvre l'atelier, la demande est déjà écrite, tu valides. Ou je te prépare une séance ciblée maintenant.",
        )

        // 6 bis. Une reprise annoncée : ni départ de zéro, ni retour au dernier palier.
        if (AssistantSignals.announcesReturn(text)) return comeback(text, world, proposal)

        // 7. Un plan, pour l'objectif dont on vient de parler.
        if (AssistantSignals.asksForPlan(text)) {
            val target = resolvePlanTarget(world, previous)
            // V1.1 : un programme qui n'est pas de la course (musculation, perte de poids, cardio) part au Chemin,
            // au lieu de « quelle distance, en combien de temps ? ».
            if (target == null) otherProgram(text, world, proposal)?.let { return it }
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

        // 7 ter. V1.1 : malade ou épuisé — le programme s'adapte au lieu de répondre « sans connexion ».
        val flat = AssistantSignals.flatten(text)
        // Une douleur dite dans la même phrase garde son triage (étape 9) : la sécurité passe d'abord.
        if (pains.mentions.isEmpty() && Regex("\\b(malade|fievre|grippe|grippee|covid|rhume|enrhume|enrhumee|angine|gastro|bronchite|sinusite|otite|la creve|je tousse)\\b").containsMatchIn(flat))
            return AssistantTurnPlan(AssistantTopic.TODAY_ADVICE, proposal,
                listOf("La personne se dit malade. Règle : pas d'entraînement avec de la fièvre ou une infection ; repos, puis reprise progressive une fois guéri " +
                    "(première séance plus légère). Propose de mettre la journée au repos ; rien n'est modifié sans son accord."),
                listOf(AssistantAction(AssistantActions.REST_TODAY, "Repos aujourd'hui")),
                "Repose-toi : pas d'entraînement avec de la fièvre ou une infection. Je peux mettre aujourd'hui au repos ; à la reprise, la première séance sera plus légère.")
        if (pains.mentions.isEmpty() && Regex("\\b(je suis|je me sens|suis|me sens)\\s+(\\w+\\s+)?(creve|crevee|epuise|epuisee|lessive|lessivee|fatigue|fatiguee|vide|videe|ko|naze|hs|claque|claquee|a plat|mort|morte|vanne|vannee)\\b|\\b(mal dormi|pas dormi|peu dormi|nuit blanche|pas en forme|sans energie|plus d energie|aucune energie)\\b").containsMatchIn(flat) &&
            !AssistantSignals.asksForPlan(text))
            return AssistantTurnPlan(AssistantTopic.TODAY_ADVICE, proposal,
                listOf("La personne se dit fatiguée ou a mal dormi. Propose soit une séance allégée (mobilité ou endurance facile courte), soit le repos ; " +
                    "une seule mauvaise nuit ne compromet pas la progression. Rien n'est modifié sans son accord."),
                listOf(AssistantAction(AssistantActions.REST_TODAY, "Repos aujourd'hui"), AssistantActions.ask("Séance allégée", "Fais-moi une séance de mobilité de 20 minutes")),
                "Une nuit difficile ne compromet rien. Je te propose une séance allégée de 20 minutes, ou du repos aujourd'hui.")
        // « Je n'ai que mardi et samedi » : les disponibilités de la semaine, que le programme suit.
        if (Regex("\\b(je n ai que|seulement|uniquement|dispo|disponible|libre)\\b").containsMatchIn(flat) &&
            Regex("\\b(lundi|mardi|mercredi|jeudi|vendredi|samedi|dimanche)\\b").containsMatchIn(flat))
            return AssistantTurnPlan(AssistantTopic.PLAN_REQUEST, proposal,
                listOf("La personne indique ses jours disponibles. Le programme suit les disponibilités de la semaine : propose de les régler ; " +
                    "les séances seront placées sur ces jours."),
                listOf(AssistantAction(AssistantActions.OPEN_WEEKLY_BUDGET, "Régler mes jours disponibles")),
                "Noté : règle tes jours disponibles, et ton programme placera ses séances sur ces jours-là.")

        // 7 bis. V1.1 : un objectif chiffré dit sans le mot « programme » (« je veux passer de 5 tractions à 25 »)
        // est une ambition à préparer, pas une question hors sujet.
        if (Regex("(?i)\\b(je veux|je voudrais|j'aimerais|objectif|passer de|atteindre|arriver a|arriver à)\\b").containsMatchIn(text) &&
            com.programmesport.programme.ProgramSheet.parse(text, java.time.Instant.ofEpochMilli(world.now).atZone(world.zone).toLocalDate(), world.pack.exercises)
                .goals.any { it.targets.isNotEmpty() })
            otherProgram(text, world, proposal)?.let { return it }

        // 8. La séance du jour — ou de demain, quand c'est demain qui est demandé.
        if (AssistantSignals.asksForToday(text)) return today(world, proposal, AssistantSignals.dayOffset(text))

        // 9. Une douleur seule : un triage, pas un formulaire.
        if (pains.mentions.isNotEmpty()) {
            val triage = PainTriage.assess(text, pains.mentions, world.pain, world.activities, world.now, world.zone)
            return painTriage(pains, triage, proposal)
        }

        // 9 bis. Question de capacité : dire exactement quelles données sont accessibles,
        // sans détour vers un programme, un objectif ou un conseil santé.
        if (AssistantSignals.asksDataAccess(text)) {
            val health = if (world.settings.assistantHealthAccess)
                "activé : l'Assistant peut interroger à la demande des résumés locaux typés de l'archive Samsung/Health Connect"
            else
                "désactivé dans Paramètres : l'Assistant n'interroge pas l'archive Samsung/Health Connect"
            val fallback = if (world.settings.assistantHealthAccess)
                "Oui, en partie. J'ai accès au journal sportif et aux objectifs de l'application, et l'accès local aux résumés Samsung/Health Connect est activé pour les questions prises en charge. Je n'ai pas accès à la base santé brute, au GPS brut ni aux notes fournisseur, et rien n'est envoyé dans le cloud."
            else
                "Oui, au journal sportif et aux objectifs de l'application. En revanche, l'accès de l'Assistant aux archives Samsung/Health Connect est désactivé dans Paramètres ; je n'ai pas accès à la base santé brute, au GPS brut ni aux notes fournisseur."
            return AssistantTurnPlan(
                AssistantTopic.ANALYSIS, proposal,
                listOf(
                    "Capacité — journal sportif, objectifs et objets enregistrés de l'application : accessibles en lecture pour répondre à la conversation.",
                    "Capacité santé — $health.",
                    "Limite — jamais de SQL, GPS brut, note fournisseur ou base santé brute dans le contexte du modèle ; aucun envoi cloud implicite.",
                    "Consigne — réponds directement en deux à quatre phrases. Ne propose ni programme, ni séance, ni conseil santé : la question porte uniquement sur l'accès aux données.",
                ),
                emptyList(), fallback,
            )
        }

        // 9 ter. « Et moi, tu en penses quoi ? » : chercher dans les données, comparer, dire ce qui manque.
        if (AssistantSignals.asksPersonalAnalysis(text) || (AssistantSignals.asksToCompare(text) && JournalLookup.namesPeriod(text))) return AssistantTurnPlan(
            AssistantTopic.ANALYSIS, proposal,
            // Une période nommée (« cet été », « en juin ») : le moteur va chercher ses résumés datés,
            // au lieu de laisser le modèle comparer de mémoire ce qu'il a vu passer.
            (if (JournalLookup.namesPeriod(text)) JournalLookup.anticipate(text).map { (theme, period) ->
                "Recherche — " + (runCatching { JournalLookup.library(world)[JournalLookup.key(theme, period)] }.getOrNull().orEmpty())
                    .replace("\n- ", " ; ").replace("\n", " ")
            } else emptyList()) + PersonalAnalysis.facts(text, world, previous), emptyList(),
            "Voici ce que je trouve dans ton journal : " + PersonalAnalysis.facts(text, world, previous)
                .filter { it.startsWith("Observé") || it.startsWith("Non disponible") }.take(3)
                .joinToString(" ") { it.substringAfter("— ") },
        )

        // 9 ter. Une question de fond : expliquer, sans rien créer.
        if (AssistantSignals.asksExplanation(text) && proposal.intents.isEmpty()) return AssistantTurnPlan(
            AssistantTopic.KNOWLEDGE, proposal,
            // Une question hors sport n'a besoin d'aucune note : le modèle répond simplement.
            if (!AssistantSignals.aboutSport(text)) emptyList()
            else listOf("Consigne — question de fond : explique vraiment, à la mesure de la question (définition, mécanismes, repères généraux, " +
                "erreurs fréquentes ou moyens de progresser selon ce qui est demandé), avec des exemples si c'est utile. Rien n'est à enregistrer ni à planifier."),
            emptyList(),
            // Recette S21+ (D1) : une notion centrale (VMA, seuil…) a sa fiche locale ; le refus ne vaut que pour le reste.
            SportGlossary.lookup(text)?.let { "${it.titleFr} — ${it.textFr}" }
                ?: if (AssistantSignals.aboutSport(text)) "Pour une question de fond comme celle-ci, il me faut le modèle local, indisponible pour l'instant. " +
                "Sans lui, je peux calculer une allure, te donner ta séance du jour ou adapter une séance."
            // D-24 : une question hors sport n'est pas ramenée à l'entraînement.
            else "Je ne peux pas répondre à ça sans connexion.",
        )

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
            if (AssistantSignals.aboutSport(text)) "Sans le modèle local, je ne sais pas répondre à ça. Je peux te donner ta séance du jour, " +
                "adapter une séance, préparer un plan ou calculer une allure."
            else "Je ne peux pas répondre à ça sans connexion.",
        )
    }

    // ------------------------------------------------------------------------------------------
    // Pertinence (loi XI) : message › conversation › état actuel › données › objectifs › historique
    // ------------------------------------------------------------------------------------------

    /** Les sujets où un objectif enregistré n'est pas le sujet par défaut. */
    private val GENERAL_TOPICS = setOf(AssistantTopic.KNOWLEDGE, AssistantTopic.OTHER, AssistantTopic.ANALYSIS, AssistantTopic.PAIN, AssistantTopic.HISTORY)

    /** Les sujets où une décision d'entraînement est en jeu : une observation importante y remonte. */
    private val DECISION_TOPICS = setOf(AssistantTopic.TODAY_ADVICE, AssistantTopic.ADAPT_SESSION, AssistantTopic.PLAN_REQUEST,
        AssistantTopic.COMEBACK, AssistantTopic.RUNNING_GOAL)

    /**
     * Ce que le tour doit savoir de la PERTINENCE de ce que le modèle connaît déjà.
     *
     * La préface du modèle contient le profil, objectifs compris : c'est ce qui lui évite de tout
     * redemander. Mais connaître un objectif n'oblige pas à en parler. Au banc réel de la 0.42,
     * « je veux améliorer ma foulée, peu importe la distance » recevait « veux-tu préparer ton
     * 10 km en 35 minutes ? ». Une exclusion explicite du tour — ou d'un tour récent que ce
     * message prolonge — domine donc l'objectif enregistré, et le dit au modèle ; sur une question
     * générale, le modèle sait que l'objectif n'est pas le sujet.
     *
     * Les observations proactives sont ajoutées ici aussi, filtrées par [AssistantNotices.select].
     */
    internal fun relevance(plan: AssistantTurnPlan, text: String, world: AssistantWorld, previous: List<AssistantTurn>): AssistantTurnPlan {
        val facts = plan.facts.toMutableList()
        val active = world.goals.filter { Coach.active(it) }
        val excluded = AssistantSignals.excludesGoal(text) ||
            (!AssistantSignals.mentionsGoal(text) && previous.takeLast(2).any { AssistantSignals.excludesGoal(it.userText) })
        var actions = plan.actions
        if (active.isNotEmpty() && excluded) {
            facts.add(0, "Pertinence — la personne a écarté son objectif (${active.take(2).joinToString(", ") { "« ${it.name} »" }}) de cette question : " +
                "réponds sur le fond, sans le mentionner ni proposer de le préparer.")
            actions = actions.filterNot { it.kind == AssistantActions.ASK && it.target.orEmpty().contains("plan", ignoreCase = true) }
        } else if (active.isNotEmpty() && plan.topic in GENERAL_TOPICS && !AssistantSignals.mentionsGoal(text) && AssistantSignals.aboutSport(text)) {
            facts += "Pertinence — l'objectif enregistré n'est pas le sujet de ce message : n'en parle pas et ne propose pas de plan, sauf si la personne le relie explicitement à sa question."
        }
        // Une définition sûre du glossaire, quand la question en nomme une : au banc réel, E2B
        // développait « VMA » en « vitesse maximale sans alvéoles ». Le modèle explique ; la
        // définition, elle, vient d'un contenu relu.
        if (plan.topic in setOf(AssistantTopic.KNOWLEDGE, AssistantTopic.ANALYSIS, AssistantTopic.OTHER))
            glossary(text, world.pack, previous).forEach { facts += "Référence — ${it.term} : ${it.definition}" }
        val topics = AthleteContext.topics(text) + when (plan.topic) {
            AssistantTopic.PAIN, AssistantTopic.ADAPT_SESSION -> setOf(ContextTopic.PAIN)
            AssistantTopic.TODAY_ADVICE, AssistantTopic.PLAN_REQUEST, AssistantTopic.COMEBACK -> setOf(ContextTopic.PLANNING)
            else -> emptySet()
        }
        // Les observations proactives ne remontent que lorsqu'une décision d'entraînement est
        // réellement en jeu. Une conversation, une explication ou une question de capacité ne
        // doit pas se transformer spontanément en bilan santé ou en proposition de programme.
        if (plan.topic in DECISION_TOPICS) {
            val notices = runCatching { AssistantNotices.detect(world.pack, AssistantModelPrivacy.sources(world.sources), world.now, world.zone) }.getOrDefault(emptyList())
            AssistantNotices.select(notices, topics, previous, decision = true)
                .filterNot { n -> facts.any { it.contains(n.text) } }
                // Une reprise dit déjà l'interruption, avec ses chiffres.
                .filterNot { n -> plan.topic == AssistantTopic.COMEBACK && (n.key.startsWith("gap:") || n.key.startsWith("return:")) }
                .forEach { facts += AssistantNotices.fact(it) }
        }
        return if (facts == plan.facts && actions == plan.actions) plan else plan.copy(facts = facts, actions = actions)
    }

    /** Des termes trop courts ou trop courants pour être reconnus sans ambiguïté dans une phrase. */
    private val AMBIGUOUS_TERMS = setOf("box", "round", "power", "hang", "strict", "clean", "couplet", "triplet", "ladder", "for time",
        "rx", "scaled", "arch", "hollow", "flexion", "extension", "serie", "repetition", "allure", "amplitude", "isolation", "overhead",
        "benchmark", "chipper", "jerk", "snatch", "sled", "tare", "cluster", "wod")

    /**
     * Les termes nommés dans le message ; une relance explicite (« quelle différence entre les
     * deux ? ») peut reprendre ceux des deux derniers tours du même sujet. Au plus trois.
     */
    internal fun glossary(text: String, pack: Pack, previous: List<AssistantTurn>): List<GlossaryTerm> {
        fun found(t: String): List<GlossaryTerm> {
            val flat = " " + AssistantSignals.flatten(t).replace(Regex("[^a-z0-9 ]"), " ") + " "
            return pack.glossary.filter { term ->
                (listOf(term.term) + term.aliases).map { AssistantSignals.flatten(it).replace(Regex("[^a-z0-9 ]"), " ").trim() }
                    .any { key -> key.length >= 3 && key !in AMBIGUOUS_TERMS && flat.contains(" $key ") }
            }
        }
        fun refersBack(t: String): Boolean = AssistantBrevity.isContinuation(t) || Regex(
            """\b(ca|cela|ceci|celui|celle|ceux|celles|les deux|entre eux|l un et l autre)\b|^et\s+(pour|sur|avec|sans|en|si)\b"""
        ).containsMatchIn(AssistantSignals.flatten(t))
        val here = found(text)
        // A new question has its own notes. Only an explicit follow-up can inherit
        // definitions, and never across an intervening unrelated topic.
        val terms = if (here.isNotEmpty() || !refersBack(text)) here else previous.takeLast(2)
            .takeLastWhile { found(it.userText).isNotEmpty() || AssistantSignals.aboutSport(it.userText) || refersBack(it.userText) }
            .flatMap { found(it.userText) }
        return terms.distinctBy { it.id }.take(3)
    }

    // ------------------------------------------------------------------------------------------
    // Douleur, reprise, recalibrage, justification
    // ------------------------------------------------------------------------------------------

    private fun history(text: String, world: AssistantWorld, proposal: AssistantProposal): AssistantTurnPlan {
        val found = JournalLookup.anticipate(text).map { (theme, period) ->
            val summary = runCatching { JournalLookup.library(world)[JournalLookup.key(theme, period)] }.getOrNull().orEmpty()
            "Recherche — " + summary.replace("\n- ", " ; ").replace("\n", " ")
        }
        val facts = found + ("Consigne — la personne interroge son historique : réponds à partir de ces résultats datés, " +
            "dis-le si la donnée n'y est pas, et cherche plus loin avec l'outil si une autre période ou un autre thème est nécessaire. Rien n'est à enregistrer.")
        return AssistantTurnPlan(AssistantTopic.HISTORY, proposal.copy(intents = emptyList()), facts, emptyList(),
            // Le résumé et ses deux premières lignes, pas tout le tiroir : la suite se demande.
            found.firstOrNull()?.removePrefix("Recherche — ")?.split(" ; ")?.take(AssistantBrevity.MAX_ITEMS)?.joinToString(" ; ")?.take(400)
                ?: "Je n'ai rien trouvé dans ton journal à ce sujet.")
    }

    private fun painTriage(pains: PainStatement, triage: PainAssessment, proposal: AssistantProposal): AssistantTurnPlan {
        val zones = pains.mentions.joinToString(", ") { zoneLabel(it.zone, it.side) }.ifEmpty { "signes déclarés à l'effort" }
        val facts = (if (pains.mentions.isEmpty()) emptyList() else listOf("Compris — douleur : $zones${pains.mentions.firstOrNull()?.intensity?.let { ", $it/10" }.orEmpty()} " +
            "(non enregistrée : un bouton le propose).")) + triage.facts
        val actions = buildList {
            if (pains.mentions.isNotEmpty())
                add(AssistantActions.review(if (pains.mentions.size > 1) "Enregistrer les douleurs" else "Enregistrer la douleur"))
            if (triage.level <= TriageLevel.CAUTION) add(AssistantActions.ask("Adapter ma séance", "Adapte ma séance."))
        }
        val fallback = when (triage.level) {
            TriageLevel.URGENT -> "Arrête l'effort et consulte sans attendre : ${triage.signals.joinToString(", ")}. Si la douleur est dans la poitrine ou s'accompagne d'un malaise, appelle le 15."
            TriageLevel.CONSULT -> "Je te conseille d'arrêter ce qui déclenche cette douleur et de la faire examiner : ${triage.signals.joinToString(", ")}."
            else -> "Je note ta douleur ($zones). Pour t'aider, dis-m'en un peu plus : " + triage.missing.joinToString(", ") + " ?"
        }
        return AssistantTurnPlan(AssistantTopic.PAIN, proposal, facts, actions, fallback)
    }

    /**
     * Une reprise : les états par domaine disent ce qui a été démontré et depuis quand ; le moteur
     * propose un recalibrage sur le domaine de force interrompu le plus pratiqué, et rappelle pour
     * la course que l'ancien chrono est historique.
     */
    private fun comeback(text: String, world: AssistantWorld, proposal: AssistantProposal): AssistantTurnPlan {
        val states = runCatching { CapabilityStates.build(world.sources, world.now, world.zone) }.getOrDefault(emptyList())
        val flat = AssistantSignals.flatten(text)
        val wantsGym = Regex("\\b(?:salle|muscu|musculation|force|developpe|squat|fonte|halteres?|barre)\\b").containsMatchIn(flat)
        val wantsRun = Regex("\\b(?:courir|course|running|footing|piste|trail)\\b").containsMatchIn(flat)
        val facts = mutableListOf<String>()
        val strength = states.filter { it.preGapE1rm != null && it.interrupted }
        val pick = if (wantsRun && !wantsGym) null else strength.maxByOrNull { it.preGapE1rm!! }
        val recal = pick?.let { Recalibration.start(it, world.pack) }
        states.filter { it.interrupted || it.domain == pick?.domain }.take(4)
            .forEach { facts += "Observé — " + CapabilityStates.line(it, world.now, world.zone) + "." }
        if (states.none { it.interrupted }) facts += "Observé — aucune interruption de plus de ${CapabilityStates.INTERRUPTION_DAYS} jours dans le journal : " +
            "la reprise se fait sur les repères récents."
        if (recal != null) facts += Recalibration.facts(recal)
        else if (states.any { it.interrupted }) facts += "Interprétation — les anciens repères sont historiques : la première séance sert à " +
            "recalibrer, prudente mais pas artificiellement facile ; les nouvelles données remplaceront les estimations."
        if (wantsRun || (!wantsGym && states.any { it.domain == CapabilityDomain.SPEED && it.interrupted }))
            facts += "Interprétation — pour la course, l'ancien chrono dit ce qui a été réalisé, pas ce qui est possible aujourd'hui : " +
                "endurance et vitesse ne régressent pas au même rythme."
        if (states.isEmpty()) facts += "Non disponible — aucun historique de séance dans le journal : rien ne permet d'estimer un niveau ; " +
            "propose de commencer par une séance de repères prudente."
        val fallback = recal?.let { "Bonne reprise ! On recalibre : commence par ${CapabilityStates.kg(it.load)} kg × ${it.reps} en ${it.exerciseName.lowercase()}, puis dis-moi comment c'était (effort sur 10)." }
            ?: "Bonne reprise ! Tes anciens repères sont historiques : on recalibre prudemment plutôt que de reprendre l'ancienne progression."
        return AssistantTurnPlan(AssistantTopic.COMEBACK, proposal, facts,
            if (recal == null && states.isNotEmpty()) listOf(AssistantActions.openCoach("Voir la séance")) else emptyList(),
            fallback, recalibration = recal)
    }

    private fun recalibrationStep(ongoing: RecalibrationState, effort: Double?, problem: Boolean, proposal: AssistantProposal): AssistantTurnPlan {
        val next = Recalibration.next(ongoing, effort ?: 8.0, problem)
        val facts = Recalibration.facts(next, ongoing, effort, problem)
        val fallback = when {
            problem -> "On s'arrête là pour la charge : reste sous ${CapabilityStates.kg(ongoing.load)} kg aujourd'hui."
            !next.done -> "Série suivante : ${CapabilityStates.kg(next.load)} kg × ${next.reps}. Dis-moi ensuite comment c'était."
            next.currentE1rm != null -> "Recalibrage terminé : ta capacité du jour est estimée à environ ${CapabilityStates.kg(next.currentE1rm!!)} kg de 1RM."
            else -> "Recalibrage terminé."
        }
        return AssistantTurnPlan(AssistantTopic.RECALIBRATION, proposal, facts, emptyList(), fallback, recalibration = next)
    }

    /**
     * « Pourquoi tu me dis ça ? » : les faits du tour précédent, classés par nature. Le modèle
     * justifie avec des données identifiables, et dit ce qui n'était qu'une hypothèse.
     */
    private fun why(last: AssistantTurn, world: AssistantWorld, proposal: AssistantProposal): AssistantTurnPlan {
        val basis = last.engineFacts.filterNot { it.startsWith("Consigne") || it.startsWith("Pertinence") || it.startsWith("Boutons") }
        val facts = mutableListOf("Consigne — la personne demande sur quoi reposait ta réponse précédente. Appuie-toi sur les éléments ci-dessous, " +
            "en distinguant ce qui est observé dans son journal, ce que l'application a calculé, ce que tu en as déduit et ce qui reste incertain. " +
            "Si un élément de ta réponse ne venait d'aucune de ces données, dis-le franchement.")
        facts += if (basis.isEmpty()) listOf("Non disponible — ta réponse précédente ne s'appuyait sur aucune donnée du journal ni aucun calcul : " +
            "c'était une réponse générale.") else basis.map { "Base de la réponse précédente — $it" }
        val fallback = if (basis.isEmpty()) "Ma réponse précédente était générale : elle ne s'appuyait sur aucune donnée de ton journal."
        else "Je me suis appuyé sur : " + basis.take(3).joinToString(" ") { it.substringAfter("— ") }
        return AssistantTurnPlan(AssistantTopic.WHY, proposal, facts, emptyList(), fallback)
    }

    // ------------------------------------------------------------------------------------------
    // Réponses à une proposition
    // ------------------------------------------------------------------------------------------

    private fun otherProgram(text: String, world: AssistantWorld, proposal: AssistantProposal): AssistantTurnPlan? {
        val spec = com.programmesport.chemin.AmbitionUnderstanding.understand(text)
        val running = spec.archetypes.any { it.startsWith("road_") || it.startsWith("trail") || it.startsWith("ultra") }
        if (running || spec.archetypes.isEmpty() && spec.capacities.isEmpty()) return null
        val q = spec.qualification
        if (!q.proceeds) return AssistantTurnPlan(AssistantTopic.PLAN_REQUEST, proposal,
            listOf("La garde du Chemin ne construit pas ce programme : ${q.reasonFr} Dis-le simplement, avec ce que la personne peut faire à la place."),
            emptyList(), q.reasonFr ?: "Je ne peux pas construire ce programme tel quel.")
        val sheet = com.programmesport.programme.ProgramSheet.parse(text, java.time.Instant.ofEpochMilli(world.now).atZone(world.zone).toLocalDate(), world.pack.exercises)
        return AssistantTurnPlan(AssistantTopic.PLAN_REQUEST, proposal,
            listOf("La demande n'est pas un programme de course : l'atelier Ambition (Le Chemin) peut le préparer à partir de la phrase de la personne. " +
                "Ne demande ni distance ni chrono. Propose d'ouvrir l'atelier ; sans niveau connu, la première séance situe le niveau.") +
                (if (sheet.goals.isEmpty()) emptyList() else listOf("Fiche lue dans la phrase (reprends-la objectif par objectif, avec l'avis de réalisme, sans inventer d'autre chiffre) :\n" + sheet.summaryFr())) +
                com.programmesport.programme.ProgramReferences.questions(text, sheet).takeIf { it.isNotEmpty() }?.let { q ->
                    listOf("Pour personnaliser, pose en une seule fois ces questions courtes (« je ne sais pas » est une bonne réponse : " +
                        "les premières séances mesureront le niveau) : " + q.joinToString(" ; ") { it.textFr }) }.orEmpty(),
            listOf(AssistantActions.openAmbition(text)),
            "Je peux te préparer ce programme : ouvre l'atelier, je pars de ta phrase. Si ton niveau n'est pas encore connu, la première séance servira à le situer.")
    }

    private fun confirm(last: AssistantTurn, proposal: AssistantProposal): AssistantTurnPlan {
        val action = last.actions.first()
        return AssistantTurnPlan(
            AssistantTopic.CONFIRM, proposal,
            listOf("La personne accepte la proposition « ${action.label} ». L'application l'ouvre maintenant ; " +
                "rien n'est enregistré sans la revue."),
            emptyList(), "L’action proposée peut être ouverte ; cette réponse n’enregistre aucune modification.", accepted = action,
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
            AssistantCalculationPrivacy.fact(world)?.let { facts += it }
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
            // V1.1 lot 3 : jour civil, pas « maintenant + 24 h » (faux au changement d'heure). Même heure locale le jour demandé.
            val at = if (offset == 0) world.now else java.time.Instant.ofEpochMilli(world.now).atZone(world.zone)
                .plusDays(offset.toLong()).toInstant().toEpochMilli()
            AssistantCalculationPrivacy.fact(world, at)?.let { facts += it }
            val trajectory = Coach.build(world.pack, world.input, world.tests, at)
            val first = trajectory.sessions.firstOrNull()
            if (first != null) {
                hasSession = true
                facts += "Séance conseillée $day : ${sessionLabel(first.plan.name, world)}, environ ${PlanDurationPresentation.minutes(first.plan)} min, intensité ${first.intensity.lowercase()}." +
                    (if (offset > 0) " Calculée avec ce que le journal sait aujourd'hui : elle peut changer d'ici là." else "")
                facts += "Contenu : ${SessionDigest.describe(first.plan, world.pack)}."
                first.reasons.take(2).forEach { facts += "Pourquoi : $it" }
                fallback = "$Day, je te propose : ${first.plan.name}, environ ${PlanDurationPresentation.minutes(first.plan)} min."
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
            AssistantCalculationPrivacy.fact(world)?.let { facts += it }
            val trajectory = Coach.build(world.pack, input, world.tests, world.now)
            val ranked = trajectory.sessions
            val chosen = if (fatigue) ranked.firstOrNull { it.intensity != "Difficile" } else ranked.firstOrNull()
            if (fatigue && ranked.isNotEmpty() && chosen != ranked.first())
                facts += "Fatigue déclarée : les séances difficiles sont écartées aujourd'hui."
            if (chosen != null) {
                hasSession = true
                facts += "Séance adaptée proposée : ${sessionLabel(chosen.plan.name, world)}, environ ${PlanDurationPresentation.minutes(chosen.plan)} min, intensité ${chosen.intensity.lowercase()}."
                facts += "Contenu : ${SessionDigest.describe(chosen.plan, world.pack)}."
                fallback = "Avec ces contraintes, je te propose : ${chosen.plan.name}, environ ${PlanDurationPresentation.minutes(chosen.plan)} min."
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
