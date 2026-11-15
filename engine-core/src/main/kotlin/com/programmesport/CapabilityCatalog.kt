package com.programmesport

import kotlinx.serialization.json.*

/** Application-owned authority: never decoded from a model response. */
enum class CapabilityCaller { INTERFACE, COPILOT }
enum class CapabilityEffect { READ, CALCULATE, NAVIGATE, PREPARE }
enum class CapabilityError { UNKNOWN_CAPABILITY, INVALID_ARGUMENTS, CONSENT_REQUIRED, NOT_FOUND, AMBIGUOUS, UNAVAILABLE, REVIEW_REQUIRED }
data class CapabilityContract(val id:String, val arguments:Set<String>, val effect:CapabilityEffect,
    val preconditions:String, val permission:String, val result:String, val owner:String, val errors:Set<CapabilityError> = CapabilityError.entries.toSet())
sealed interface CapabilityRequest {
    data object WeekReview:CapabilityRequest
    data object AdoptWeek:CapabilityRequest
    data class ReplaceWeeklyBudget(val minutes:Map<Int,Int>?):CapabilityRequest
    data object Goals:CapabilityRequest
    data object Programs:CapabilityRequest
    data class Calculate(val question:String):CapabilityRequest
    data class ReadObject(val selection:AssistantContextSelection):CapabilityRequest
    data class History(val query:String):CapabilityRequest
    data class Navigate(val kind:String,val id:String?=null):CapabilityRequest
    data class PauseGoal(val id:String):CapabilityRequest
    data class CompleteGoal(val id:String):CapabilityRequest
    data class ExtendGoalDeadline(val id:String,val deadline:Long):CapabilityRequest
    data class CancelPlannedActivity(val id:String):CapabilityRequest
}
data class CapabilityContext(val world:AssistantWorld,val caller:CapabilityCaller,val userText:String,
    val previous:List<AssistantTurn> = emptyList())
data class CapabilityProvenance(val engine:String,val observedAt:Long,val entities:List<String>,val inputs:List<String>)
sealed interface CapabilityValue {
    data class WeekReview(val report:SundayChapterReport):CapabilityValue
    data class WeekPlan(val proposal:WeekAdoption):CapabilityValue
    data class WeeklyBudget(val before:Settings,val minutes:Map<Int,Int>?):CapabilityValue
    data class Goals(val rows:List<Goal>):CapabilityValue
    data class Programs(val rows:List<GoalProgram>):CapabilityValue
    data class Calculation(val answer:PaceQuestions.Answer):CapabilityValue
    data class ObjectCalculation(val reading:ObjectReading):CapabilityValue
    data class History(val summaries:Map<String,String>):CapabilityValue
    data class Destination(val navigation:AssistantNavigation):CapabilityValue
    data class Draft(val proposal:AssistantProposal):CapabilityValue
    data class PlannedCancellation(val activity:Activity):CapabilityValue
    data class GoalChange(val before:Goal,val after:Goal,val operation:String):CapabilityValue
}
data class CapabilityResult(val capability:String,val value:CapabilityValue?=null,val provenance:CapabilityProvenance?=null,
    val error:CapabilityError?=null,val message:String,val actions:List<AssistantAction> = emptyList()) {
    val succeeded:Boolean get()=error==null && value!=null && provenance!=null
    fun plan(text:String):AssistantTurnPlan {
        val proposal=(value as? CapabilityValue.Draft)?.proposal ?: AssistantProposal(text,emptyList(),emptyList())
        val topic=when(value) { is CapabilityValue.Calculation -> AssistantTopic.PACE_CALC
            is CapabilityValue.History -> AssistantTopic.HISTORY
            is CapabilityValue.Draft -> AssistantTopic.RECORD
            else -> AssistantTopic.ANALYSIS }
        val facts=when(value) {
            is CapabilityValue.Calculation -> listOf("Calcul exact : $message")
            is CapabilityValue.History -> value.summaries.values.map {"Recherche — $it"}
            else -> listOf(message)
        }+listOfNotNull(provenance?.let {"Provenance — ${it.engine} · instantané ${it.observedAt} · ${it.entities.joinToString()}"})
        return AssistantTurnPlan(topic,proposal,facts,actions,message,
            navigation=(value as? CapabilityValue.Destination)?.navigation,capability=this)
    }
}

/** Closed executable subset. It owns no database, network, approval callback or mutator. */
object CapabilityCatalog {
    val contracts=listOf(
        CapabilityContract("read_week",emptySet(),CapabilityEffect.CALCULATE,"journal courant", "consentements existants", "faits, inconnus, preuves et propositions", "SelfModel / SundayChapter"),
        CapabilityContract("accept_week",emptySet(),CapabilityEffect.PREPARE,"propositions datées par SportPlanner, charges et allures justifiées", "validation P4", "activités prévues, jamais réalisées", "SportPlanner / journal activity"),
        CapabilityContract("modify_weekly_budget",setOf("minutes"),CapabilityEffect.PREPARE,"jours et minutes explicitement choisis", "validation P4", "carte de disponibilités avant/après", "WeeklyBudgets / journal settings"),
        CapabilityContract("complete_goal",setOf("id"),CapabilityEffect.PREPARE,"objectif actif ou en maintien", "validation P4", "état exact avant/après", "Journal canonique"),
        CapabilityContract("extend_goal_deadline",setOf("id","deadline"),CapabilityEffect.PREPARE,"échéance existante, date ultérieure", "validation P4", "état exact avant/après", "Journal canonique"),
        CapabilityContract("calculate_object",setOf("kind","id","reading","from","until"),CapabilityEffect.CALCULATE,
            "objet réel et lecture déclarée", "instantané filtré par les consentements", "carte structurée et provenance", "AskComposer"),
        CapabilityContract("read_goals",emptySet(),CapabilityEffect.READ,"instantané courant","lecture locale","objectifs et états","AssistantAppInventory / journal goal"),
        CapabilityContract("read_programs",emptySet(),CapabilityEffect.READ,"instantané courant","lecture locale","programmes et états","AssistantAppInventory / journal goal_program"),
        CapabilityContract("calculate_pace",setOf("question"),CapabilityEffect.CALCULATE,"deux grandeurs valides","calcul local","distance, durée, allure et unités","PaceQuestions"),
        CapabilityContract("read_history",setOf("query"),CapabilityEffect.READ,"requête bornée ; instantané courant","consentement Santé pour mesures/douleurs ; sinon sport filtré","résumés datés et sources","JournalLookup / journal"),
        CapabilityContract("navigate",setOf("kind","id"),CapabilityEffect.NAVIGATE,"destination existante ; référence utilisateur liée pour le modèle","navigation locale","destination validée, pas un reçu d'ouverture","AssistantOrchestrator"),
        CapabilityContract("cancel_planned_activity",setOf("id"),CapabilityEffect.PREPARE,"activité planifiée existante ; référence explicite","revue requise","brouillon d’annulation, aucune écriture","Journal activity / AssistantGateway"),
        CapabilityContract("pause_goal",setOf("id"),CapabilityEffect.PREPARE,"objectif existant, actif ; demande liée","revue requise pour toute écriture","proposition existante ; zéro écriture","AssistantOrchestrator / AssistantGateway"),
    )
    private val byId=contracts.associateBy {it.id}
    fun id(request:CapabilityRequest):String=when(request) {
        CapabilityRequest.WeekReview -> "read_week"
        CapabilityRequest.AdoptWeek -> "accept_week"
        is CapabilityRequest.ReplaceWeeklyBudget -> "modify_weekly_budget"
        is CapabilityRequest.CompleteGoal->"complete_goal"
        is CapabilityRequest.ExtendGoalDeadline->"extend_goal_deadline"
        is CapabilityRequest.ReadObject->"calculate_object"
        CapabilityRequest.Goals->"read_goals";CapabilityRequest.Programs->"read_programs"
        is CapabilityRequest.Calculate->"calculate_pace";is CapabilityRequest.History->"read_history"
        is CapabilityRequest.Navigate->"navigate";is CapabilityRequest.PauseGoal->"pause_goal"
        is CapabilityRequest.CancelPlannedActivity->"cancel_planned_activity"
    }
    private val destinations=setOf("coach","progress","body","profile","programs","goal-projects","tests","routes","goal","program","exercise","session","activity","route","test","timeline","planning","pain-form","assistant-settings")
    fun execute(request:CapabilityRequest,context:CapabilityContext):CapabilityResult {
        val id=id(request)
        fun fail(error:CapabilityError,message:String)=CapabilityResult(id,error=error,message=message)
        val raw=context.world
        val world=AssistantModelPrivacy.world(raw)
        val contract=byId.getValue(id)
        val operation=when(contract.effect) {
            CapabilityEffect.READ->AssistantOperation.READ_LOCAL;CapabilityEffect.CALCULATE->AssistantOperation.ANALYSE_LOCAL
            CapabilityEffect.NAVIGATE->AssistantOperation.NAVIGATE;CapabilityEffect.PREPARE->AssistantOperation.WRITE_LOCAL
        }
        val gateway=AssistantGateway().inspect(GatewayRequest(operation,AssistantGateway.digest(request.toString().toByteArray()),DataSensitivity.PERSONAL))
        if(gateway!=GatewayDecision.ALLOW_LOCAL && !(contract.effect==CapabilityEffect.PREPARE && gateway==GatewayDecision.REQUIRE_REVIEW))
            return fail(CapabilityError.UNAVAILABLE,"Cette opération n’est pas autorisée.")
        fun success(value:CapabilityValue,message:String,entities:List<String> = emptyList(),inputs:List<String> = emptyList(),actions:List<AssistantAction> = emptyList()) =
            CapabilityResult(id,value,CapabilityProvenance(contract.owner,world.now,entities,inputs),message=message,actions=actions)
        return when(request) {
            CapabilityRequest.WeekReview -> {
                val report=WeekActions.review(world)
                success(CapabilityValue.WeekReview(report),listOfNotNull(WeekActions.describe(report),AssistantCalculationPrivacy.fact(world)).joinToString("\n"),
                    world.activities.filter { it.at in report.facts.periodFrom until report.facts.periodUntil }.map { "activity:${it.id}" },
                    actions=listOf(AssistantActions.ask("Préparer la semaine proposée","Prépare ma semaine proposée"),
                        AssistantActions.ask("Comparer deux hypothèses au planning","Ouvre le planning"),
                        AssistantAction(AssistantActions.OPEN_WEEKLY_BUDGET,"Modifier mes disponibilités")) + world.activities.filter { ActivityFacts.isObserved(it) && it.at in report.facts.periodFrom until report.facts.periodUntil }.take(5)
                        .map { AssistantAction(AssistantActions.OPEN_ACTIVITY,"Voir l’activité du ${java.time.Instant.ofEpochMilli(it.at).atZone(world.zone).toLocalDate()}",it.id) })
            }
            CapabilityRequest.AdoptWeek -> {
                if(context.caller==CapabilityCaller.COPILOT && context.userText !in setOf("Prépare ma semaine proposée","Adopte ma semaine proposée"))
                    return fail(CapabilityError.AMBIGUOUS,"Demande explicitement de préparer la semaine proposée ; rien n'est écrit.")
                val prepared=try { WeekActions.prepare(world) } catch(e:IllegalArgumentException) { return fail(CapabilityError.UNAVAILABLE,
                    listOfNotNull(e.message ?: "Proposition indisponible.",AssistantCalculationPrivacy.fact(world)).joinToString("\n")) }
                success(CapabilityValue.WeekPlan(prepared),listOfNotNull("${prepared.activities.size} séance(s) prévue(s) à vérifier. Rien n’est encore enregistré.",AssistantCalculationPrivacy.fact(world)).joinToString("\n"),
                    prepared.activities.map { "activity:${it.id}" }, prepared.reasons, listOf(AssistantActions.review("Vérifier la semaine")))
            }
            is CapabilityRequest.ReplaceWeeklyBudget -> {
                if(WeeklyBudgets.issues(request.minutes).isNotEmpty())
                    return fail(CapabilityError.INVALID_ARGUMENTS,"Choisis des jours et de 10 à 180 minutes par jour.")
                if(context.caller==CapabilityCaller.COPILOT && !WeekActions.budgetMatches(context.userText,request.minutes))
                    return fail(CapabilityError.AMBIGUOUS,"Les jours et durées doivent être explicitement choisis.")
                val change=WeeklyBudgets.replace(world.settings,request.minutes)
                if(!change.receipt.accepted || change.receipt.before==change.receipt.after)
                    return fail(CapabilityError.UNAVAILABLE,change.receipt.reason ?: "Les disponibilités sont déjà identiques.")
                success(CapabilityValue.WeeklyBudget(world.settings,request.minutes?.toMap()),"Disponibilités préparées, validation requise.",
                    listOf("settings:preferences"),actions=listOf(AssistantActions.review("Vérifier les disponibilités")))
            }

            is CapabilityRequest.CompleteGoal -> {
                val goal=world.goals.singleOrNull { it.id==request.id } ?: return fail(CapabilityError.NOT_FOUND,"Objectif introuvable.")
                if(goal.status !in setOf(GoalStatus.ACTIVE,GoalStatus.MAINTAIN)) return fail(CapabilityError.UNAVAILABLE,"Cet objectif n’est plus actif.")
                val after=goal.copy(status=GoalStatus.COMPLETE)
                if(context.caller==CapabilityCaller.COPILOT && !CapabilitySelection.goalChangeMatches(context.userText,request,world.zone))
                    return fail(CapabilityError.AMBIGUOUS,"Nomme l'identifiant exact et la modification souhaitée. Rien n'est écrit.")
                success(CapabilityValue.GoalChange(goal,after,id),"Modification préparée pour ${goal.name}. Rien n’est écrit avant validation.",listOf("goal:${goal.id}"),actions=listOf(AssistantActions.review("Vérifier la modification")))
            }
            is CapabilityRequest.ExtendGoalDeadline -> {
                val goal=world.goals.singleOrNull { it.id==request.id } ?: return fail(CapabilityError.NOT_FOUND,"Objectif introuvable.")
                if(goal.status !in setOf(GoalStatus.ACTIVE,GoalStatus.MAINTAIN)) return fail(CapabilityError.UNAVAILABLE,"Cet objectif n’est plus actif.")
                if(goal.deadline==null || request.deadline<=goal.deadline!! || request.deadline<=world.now)
                    return fail(CapabilityError.INVALID_ARGUMENTS,"Une prolongation demande une échéance existante et une date future ultérieure.")
                val after=goal.copy(deadline=request.deadline)
                if(context.caller==CapabilityCaller.COPILOT && !CapabilitySelection.goalChangeMatches(context.userText,request,world.zone))
                    return fail(CapabilityError.AMBIGUOUS,"Nomme l'identifiant exact et la modification souhaitée. Rien n'est écrit.")
                success(CapabilityValue.GoalChange(goal,after,id),"Modification préparée pour ${goal.name}. Rien n’est écrit avant validation.",listOf("goal:${goal.id}"),actions=listOf(AssistantActions.review("Vérifier la modification")))
            }
            is CapabilityRequest.ReadObject -> {
                if (request.selection.kind !in setOf("session","exercise","muscle","set","test","route","period"))
                    return fail(CapabilityError.INVALID_ARGUMENTS,"Objet non déclaré pour cette lecture.")
                val reading = world.objectReader?.read(request.selection,AssistantModelPrivacy.readerWorld(world))
                    ?: return fail(CapabilityError.NOT_FOUND,"Objet ou calcul indisponible dans l’instantané courant.")
                success(CapabilityValue.ObjectCalculation(reading),reading.text,reading.entities,reading.sources)
            }
            CapabilityRequest.Goals -> success(CapabilityValue.Goals(world.goals),
                AssistantAppInventory.read("Tous mes objectifs",world)!!.joinToString("\n"),world.goals.map {"goal:${it.id}"})
            CapabilityRequest.Programs -> success(CapabilityValue.Programs(world.programs),
                AssistantAppInventory.read("Tous mes programmes",world)!!.joinToString("\n"),world.programs.map {"goal_program:${it.id}"})
            is CapabilityRequest.Calculate -> {
                if(request.question.length !in 1..1000) return fail(CapabilityError.INVALID_ARGUMENTS,"Question de calcul invalide.")
                val answer=PaceQuestions.resolve(request.question) ?: return fail(CapabilityError.INVALID_ARGUMENTS,"Deux grandeurs valides sont nécessaires au calcul.")
                success(CapabilityValue.Calculation(answer),answer.sentence,inputs=listOf(request.question))
            }
            is CapabilityRequest.History -> {
                if(request.query.length !in 1..1000) return fail(CapabilityError.INVALID_ARGUMENTS,"Requête d’historique invalide.")
                val selections=JournalLookup.anticipate(request.query)
                if(!raw.settings.assistantHealthAccess && selections.any {it.first in setOf("mesures","douleurs")})
                    return fail(CapabilityError.CONSENT_REQUIRED,"L’accès Santé du Copilote est désactivé. Aucune donnée Santé n’a été consultée.")
                val rows=try {selections.associate {(theme,period)->JournalLookup.key(theme,period) to JournalLookup.read(theme,period,world)}}
                    catch(_:Exception) {return fail(CapabilityError.UNAVAILABLE,"La lecture du journal a échoué. Aucun résultat n’est disponible.")}
                success(CapabilityValue.History(rows),rows.values.joinToString("\n\n"),
                    // These are the source snapshot, not a claim that every row contributed to each aggregate.
                    world.activities.map {"activity:${it.id}"}+world.tests.map {"test_result:${it.id}"}+
                        (if(selections.any {it.first=="mesures"}) world.observations.map {"observation:${it.id}"} else emptyList())+
                        (if(selections.any {it.first=="douleurs"}) world.pain.map {"pain:${it.id}"} else emptyList()),
                    listOf(request.query)+rows.keys)
            }
            is CapabilityRequest.Navigate -> {
                if(request.kind !in destinations || (request.kind in setOf("goal","program","exercise","session","activity","route","test","timeline","pain-form"))!=(request.id!=null))
                    return fail(CapabilityError.INVALID_ARGUMENTS,"Destination non déclarée ou identifiant invalide.")
                if(request.kind=="goal" && world.goals.none {it.id==request.id} || request.kind=="program" && world.programs.none {it.id==request.id})
                    return fail(CapabilityError.NOT_FOUND,"Cet objet n’existe plus dans l’instantané courant.")
                val exists = when(request.kind) {
                    "exercise" -> world.pack.exercises.any { it.id == request.id }
                    "session" -> world.input.sessions.any { it.id == request.id }
                    "activity" -> world.activities.any { it.id == request.id }
                    "route" -> world.routes.any { it.id == request.id }
                    "test" -> world.tests.any { t -> t.id == request.id && world.pack.tests.any { it.id == t.protocol && it.guided != null } }
                    "timeline" -> runCatching { java.time.LocalDate.parse(request.id) }.isSuccess
                    "pain-form" -> request.id?.let { it.isNotBlank() && it.length <= 200 } == true
                    else -> true
                }
                if (!exists) return fail(CapabilityError.NOT_FOUND,"Cette destination ou sa donnée n’est plus disponible.")
                val nav=AssistantNavigation(request.kind,request.id)
                if(context.caller==CapabilityCaller.COPILOT) {
                    val bound=bind("navigate",buildJsonObject {put("kind",request.kind);request.id?.let {put("id",it)}},context)
                    if(bound.navigation.singleOrNull()!=nav && !CapabilitySelection.exactOpening(context.userText,request)) return fail(CapabilityError.AMBIGUOUS,"Précise la destination à ouvrir.")
                }
                success(CapabilityValue.Destination(nav),"Destination disponible : ${request.kind}.",listOfNotNull(request.id?.let {"${request.kind}:$it"}))
            }
            is CapabilityRequest.CancelPlannedActivity -> {
                val activity=world.activities.singleOrNull {it.id==request.id} ?: return fail(CapabilityError.NOT_FOUND,"Activité introuvable.")
                if(activity.state!=ActivityState.PLANNED)return fail(CapabilityError.UNAVAILABLE,"Cette activité n’est plus planifiée.")
                if(context.caller==CapabilityCaller.COPILOT && !CapabilitySelection.cancellationMatches(context.userText,request.id,world.activities))
                    return fail(CapabilityError.AMBIGUOUS,"Précise l'identifiant de l'activité à annuler.")
                success(CapabilityValue.PlannedCancellation(activity),"Annulation proposée : ${activity.sport} · ${activity.at}. Rien n’est modifié avant validation.",listOf("activity:${activity.id}"),actions=listOf(AssistantActions.review("Vérifier l’annulation")))
            }
            is CapabilityRequest.PauseGoal -> {
                val goal=world.goals.singleOrNull {it.id==request.id} ?: return fail(CapabilityError.NOT_FOUND,"Cet objectif n’existe plus.")
                if(goal.status !in setOf(GoalStatus.ACTIVE,GoalStatus.MAINTAIN))return fail(CapabilityError.UNAVAILABLE,"Cet objectif n’est pas actif ; aucune pause à préparer.")
                // An interface gesture names the goal by its exact id: a homonym never makes it ambiguous.
                val bindingContext=if(context.caller==CapabilityCaller.INTERFACE) context.copy(userText="Mets en pause l’objectif ${goal.name}",
                    world=context.world.copy(goals=context.world.goals.filter { it.id==goal.id || it.name!=goal.name })) else context
                val bound=bind("pause_goal",buildJsonObject {put("id",request.id)},bindingContext)
                if(bound.proposal.intents.singleOrNull() !is AssistantIntent.GoalIdUpdate || bound.proposal.issues.isNotEmpty())
                    return fail(CapabilityError.AMBIGUOUS,"Précise l'objectif à mettre en pause. Rien n'est modifié.")
                success(CapabilityValue.Draft(bound.proposal),"Mise en pause proposée pour ${goal.name}. Rien n’est modifié avant validation.",
                    listOf("goal:${goal.id}"),actions=listOf(AssistantActions.review("Vérifier la mise en pause")))
            }
        }
    }
    private fun bind(name:String,args:JsonObject,context:CapabilityContext)=AssistantOrchestrator.bind(context.userText,
        AssistantLanguagePlan(listOf(AssistantToolProposal(name,args))),context.world.now,context.world.zone,
        context.world.goals,context.world.programs,AssistantModelPrivacy.world(context.world).activities,"catalogue",context.previous)

    /** One closed selection, no prose execution, no extra authority, no partial batch success. */
    fun fromModel(raw:String,context:CapabilityContext):CapabilityResult {
        fun fail(error:CapabilityError)=CapabilityResult("selection",error=error,message="Sélection de capacité refusée ; aucune action exécutée.")
        if(raw.length>8000)return fail(CapabilityError.INVALID_ARGUMENTS)
        return try {
            val json=Json.parseToJsonElement(raw).jsonObject
            require(json.keys.all {it in setOf("tools","answer")} && (json["answer"]?.jsonPrimitive?.contentOrNull.orEmpty().isEmpty()))
            val tools=json.getValue("tools").jsonArray
            require(tools.size==1)
            val tool=tools.single().jsonObject
            require(tool.keys==setOf("name","arguments"))
            val name=tool.getValue("name").jsonPrimitive.also {require(it.isString)}.content
            val contract=byId[name] ?: return fail(CapabilityError.UNKNOWN_CAPABILITY)
            val args=tool.getValue("arguments").jsonObject
            require(args.keys.all {it in contract.arguments} && args.values.all {it is JsonPrimitive && it.isString})
            // Keep the existing orchestrator envelope validation as the shared first boundary.
            AssistantOrchestrator.decode(raw,contracts.associate {it.id to it.arguments})
            fun required(key:String)=args.getValue(key).jsonPrimitive.content.also {require(it.isNotBlank())}
            val request=when(name) {
                "calculate_object"->CapabilityRequest.ReadObject(AssistantContextSelection(required("kind"),args["id"]?.jsonPrimitive?.content,
                    args["from"]?.jsonPrimitive?.content?.toLong(),args["until"]?.jsonPrimitive?.content?.toLong(),reading=args["reading"]?.jsonPrimitive?.content))
                "read_week"->CapabilityRequest.WeekReview
                "accept_week"->CapabilityRequest.AdoptWeek
                "modify_weekly_budget"->CapabilityRequest.ReplaceWeeklyBudget(required("minutes").let { if(it=="clear") null else WeekActions.parseBudget(it) })
                "read_goals"->CapabilityRequest.Goals;"read_programs"->CapabilityRequest.Programs
                "calculate_pace"->CapabilityRequest.Calculate(required("question").also {require(it==context.userText)})
                "read_history"->CapabilityRequest.History(required("query"))
                "navigate"->CapabilityRequest.Navigate(required("kind"),args["id"]?.jsonPrimitive?.content)
                "complete_goal"->CapabilityRequest.CompleteGoal(required("id"))
                "extend_goal_deadline"->CapabilityRequest.ExtendGoalDeadline(required("id"),required("deadline").toLong())
                "pause_goal"->CapabilityRequest.PauseGoal(required("id"))
                "cancel_planned_activity"->CapabilityRequest.CancelPlannedActivity(required("id"))
                else->return fail(CapabilityError.UNKNOWN_CAPABILITY)
            }
            execute(request,context.copy(caller=CapabilityCaller.COPILOT))
        } catch(_:IllegalArgumentException) {fail(CapabilityError.INVALID_ARGUMENTS)} catch(_:NoSuchElementException) {fail(CapabilityError.INVALID_ARGUMENTS)}
    }

    fun modelInstruction():String = "Pour utiliser une capacité, réponds uniquement par {\"tools\":[{\"name\":\"identifiant\",\"arguments\":{}}]}. "+
        "Un seul appel ; arguments textuels. calculate_pace.question recopie exactement user. navigate.id est requis pour un objet et absent pour un écran. "+
        "calculate_object : kind (session, exercise, muscle, set, test, route, period) ; id requis sauf period (from et until en millisecondes inclusives), reading facultatif. "+
        "Lectures : session-compare, session-body, exercise-progress, exercise-muscles, muscle-why, muscle-exercises, set-record, set-load, test-trend, test-protocol, route-hard, route-profile, period-summary, period-compare. "+
        "Les autres arguments sont requis. Aucun champ supplémentaire ni réponse chiffrée inventée. Capacités : "+contracts.joinToString(" ; ") {"${it.id}(${it.arguments.joinToString()})"}+
        ". navigate.kind : ${destinations.joinToString()}. Aucun appel n’écrit ; les capacités PREPARE nécessitent une revue humaine. Sinon réponds en texte."
}
