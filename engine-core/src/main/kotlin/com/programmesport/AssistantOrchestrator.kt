package com.programmesport

import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.*

/** Backends only produce text. They receive no repository, transport, credentials or permissions. */
interface LocalLanguageBackend {
    val modelId: String
    suspend fun interpret(system: String, request: String): String

    /**
     * Le profil de memoire sous lequel le modele tourne en ce moment.
     *
     * Expose ici parce que la taille de la requete envoyee doit se deduire de la fenetre de
     * contexte reelle ([AssistantPromptBudget]) : jusqu'a la 0.37 la requete etait plafonnee a
     * 24 000 caracteres quelle que soit cette fenetre, qui valait 1536 jetons. Une valeur par
     * defaut est fournie pour que les doublures de test restent de simples objets anonymes.
     */
    val contextBudget: InferenceBudget get() = InferenceBudgets.default
}

enum class AssistantSpecialist { SPORT, HEALTH, PROGRAMS, RECOVERY, PROVENANCE, NAVIGATION, PROGRESS, MOBILITY, KNOWLEDGE }

@Serializable
data class AssistantToolProposal(val name: String, val arguments: JsonObject = buildJsonObject { })
@Serializable
data class AssistantLanguagePlan(val tools: List<AssistantToolProposal>, val answer: String = "")

data class AssistantNavigation(val kind: String, val id: String? = null)
data class AssistantInterpretation(
    val proposal: AssistantProposal,
    val navigation: List<AssistantNavigation> = emptyList(),
    val retrieval: List<MemoryQuery> = emptyList(),
    val analyses: List<String> = emptyList(),
    val questions: List<String> = emptyList(),
    val specialists: Set<AssistantSpecialist> = emptySet(),
    val explanation: String = "",
    val model: String = "deterministic-fallback",
    val knowledgeQueries: List<String> = emptyList(),
)

/** Parse and bind a language proposal to canonical identifiers before any application action. */
object AssistantOrchestrator {
    val toolNames = setOf("report_pain", "log_activity", "plan_activity", "navigate", "pause_goal",
        "read_history", "read_knowledge", "analyse_training", "record_measurement", "create_goal", "create_running_goal",
        "create_program", "pause_program", "ask", "refuse")
    private val schemas = mapOf(
        "create_program" to setOf("title","description","new_goals","existing_goal_ids"),
        "pause_program" to setOf("id"),
        "record_measurement" to setOf("metric","value","unit","date"),
        "create_goal" to setOf("name","target","unit","lower_is_better"),
        "create_running_goal" to setOf("distance_m","target_time","wants_plan"),
        "report_pain" to setOf("zone", "intensity", "date", "side"),
        "log_activity" to setOf("sport", "distance_m", "date", "rpe"),
        "plan_activity" to setOf("sport", "date"),
        "navigate" to setOf("kind", "id"), "pause_goal" to setOf("id"),
        "read_history" to setOf("query"), "read_knowledge" to setOf("query"), "analyse_training" to setOf("query"),
        "ask" to setOf("question"), "refuse" to setOf("reason"),
    )

    /**
     * Le plan contenu dans [response], ou `null` si le modele n'a pas ecrit de JSON du tout.
     *
     * Rendre `null` plutot que de lever est ce qui permet a une reponse en prose pure d'etre
     * affichee telle quelle au lieu de declencher un repli deterministe muet : la prose reste
     * une phrase, jamais un accuse d'execution.
     */
    fun decodeOrNull(response: String): AssistantLanguagePlan? {
        require(response.length <= 32000)
        val envelope = AssistantPlanEnvelope.extract(response) ?: return null
        return decode(envelope)
    }

    /** Schemas are supplied only by trusted code; legacy callers retain their historical contract. */
    fun decode(response: String, schemas:Map<String,Set<String>> = this.schemas): AssistantLanguagePlan {
        require(response.length <= 32000)
        // L'enveloppe est retrouvee avant validation : une cloture Markdown ou une phrase
        // d'introduction ne doit pas couter un tour entier (AssistantPlanEnvelope).
        val payload = AssistantPlanEnvelope.extract(response) ?: response
        InputLimits.json(payload, 64000)
        val plan = Codec.json.decodeFromString<AssistantLanguagePlan>(payload)
        require(plan.tools.size <= 16 && plan.answer.length <= 8000)
        plan.tools.forEach { tool ->
            require(tool.name in schemas && tool.arguments.keys.all { it in schemas.getValue(tool.name) })
            require(tool.arguments.all {(key,value) ->
                if(tool.name=="create_program" && key in setOf("new_goals","existing_goal_ids"))
                    value is JsonArray && value.size<=30 && value.all {it is JsonPrimitive && it.isString && it.content.length in 1..200}
                else value is JsonPrimitive && value.content.length<=1000
            })
        }
        return plan
    }

    fun bind(text: String, plan: AssistantLanguagePlan, now: Long, zone: ZoneId,
        goals: List<Goal>, programs: List<GoalProgram>, activities: List<Activity>, model: String, previous: List<AssistantTurn> = emptyList()): AssistantInterpretation {
        require(text.length in 1..4000)
        val intents = mutableListOf<AssistantIntent>()
        val navigation = mutableListOf<AssistantNavigation>()
        val retrieval = mutableListOf<MemoryQuery>()
        val analyses = mutableListOf<String>()
        val knowledgeQueries = mutableListOf<String>()
        val questions = mutableListOf<String>()
        val issues = mutableListOf<String>()
        val specialists = mutableSetOf<AssistantSpecialist>()
        // A refusal is not a successful partial write. Mixed refusal/action plans must
        // return to the user without proposing a mutation or a training prescription.
        val refused=plan.tools.any {it.name=="refuse"}
        val tools=if(refused) plan.tools.filter {it.name in setOf("refuse","ask","read_history","read_knowledge")} else plan.tools
        tools.forEach { tool ->
            fun value(key: String) = tool.arguments[key]?.jsonPrimitive?.contentOrNull
            fun required(key: String) = requireNotNull(value(key)?.takeIf { it.isNotBlank() })
            fun date(): LocalDate? = value("date")?.let(LocalDate::parse)
            fun observedDate(): LocalDate? = date()?.also {
                require(!it.isAfter(java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()))
            }
            try {
                when (tool.name) {
                    "navigate" -> {
                        val openWords=setOf("ouvre","ouvrir","affiche","afficher","accede","va","ouv","montre","montrer")
                        if(MemoryQuery.tokens(text,4000).none {it in openWords}) return@forEach
                        val kind = required("kind")
                        val id = value("id")
                        require(when(kind) {
                            "program" -> programs.any { it.id == id }
                            "goal" -> goals.any { it.id == id }
                            else -> kind in setOf("coach", "progress", "body", "profile", "programs", "goal-projects", "tests", "routes") && id == null
                        })
                        if(kind in setOf("program","goal")) {
                            val names=if(kind=="program") programs.map {it.id to it.title} else goals.map {it.id to it.name}
                            val direct=referencedNames(text,names)
                            val references=direct.ifEmpty {
                                if(MemoryQuery.tokens(text,4000).any {it in setOf("le","la","celui","celle","ce","cet","cette")})
                                    previous.asReversed().firstNotNullOfOrNull {turn -> referencedNames(turn.userText,names).takeIf {it.isNotEmpty()}}.orEmpty()
                                else emptySet()
                            }
                            val name=names.single {it.first==id}.second
                            val nameWords=MemoryQuery.tokens(name).filterNot {it in setOf("de","du","des","le","la","les")}
                            val explicit=nameWords.isNotEmpty() && nameWords.all {it in MemoryQuery.tokens(text,4000)} &&
                                names.count {MemoryQuery.tokens(it.second)==MemoryQuery.tokens(name)}==1
                            if(!explicit && (id !in references || references.size!=1)) {
                                questions+="Quel ${if(kind=="program") "programme" else "objectif"} souhaites-tu ouvrir ? Indique son nom."
                                return@forEach
                            }
                        }
                        navigation += AssistantNavigation(kind, id)
                        specialists += AssistantSpecialist.NAVIGATION
                    }
                    "record_measurement" -> {
                        val metric=required("metric");val unit=required("unit")
                        val units=mapOf("weight" to "kg","fat" to "kg","fat_pct" to "%","muscle" to "kg","water" to "kg","waist" to "cm","rhr" to "bpm","hrv" to "ms","sleep" to "h","steps" to "pas")
                        require(units[metric]==unit)
                        val number=required("value").toDouble()
                        require(number.isFinite() && number>=0 && (metric!="weight" || number>0))
                        require(unit!="%" || number<=100)
                        intents+=AssistantIntent.Measurement(metric,number,unit,observedDate()?.atStartOfDay(zone)?.toInstant()?.toEpochMilli())
                        specialists+=setOf(AssistantSpecialist.HEALTH,AssistantSpecialist.PROVENANCE)
                    }
                    "create_goal" -> {
                        val name=required("name");require(name.length<=200)
                        val target=value("target")?.toDouble();val unit=value("unit") ?: ""
                        require(target==null || target.isFinite() && target>=0 && unit.isNotBlank())
                        val lower=value("lower_is_better")?.let {requireNotNull(it.toBooleanStrictOrNull())}
                        intents+=AssistantIntent.FreeGoal(name,target,unit,lower)
                        specialists+=AssistantSpecialist.PROGRAMS
                    }
                    "create_running_goal" -> {
                        // The tool the vocabulary was missing: a distance plus a target time,
                        // bound to the canonical representation the roadmap engine resolves.
                        val distance=requireNotNull(value("distance_m")?.toDoubleOrNull())
                        val seconds=value("target_time")?.takeIf {it.isNotBlank()}
                            ?.let {requireNotNull(RunningBenchmark.parseTime(it)) {"Temps cible illisible."}}
                        val wantsPlan=value("wants_plan")?.toBooleanStrictOrNull() ?: true
                        val request=RunningGoalRequest(distance,seconds)
                        if(request.implausiblyFast) issues+=
                            "Le chrono proposé donne une allure de ${RunningGoals.paceLabel(request.secondsPerKm!!)}, " +
                                "plus rapide que tout record du monde : vérifie le temps saisi."
                        if(seconds==null) issues+=
                            "Temps cible non précisé : indique un chrono pour obtenir une allure et un plan chiffrés."
                        intents+=AssistantIntent.RunningGoal(request,wantsPlan)
                        specialists+=setOf(AssistantSpecialist.PROGRAMS,AssistantSpecialist.SPORT)
                    }
                    "create_program" -> {
                        val title=required("title");require(title.length<=120)
                        fun strings(key:String)=(tool.arguments[key] as? JsonArray)?.map {it.jsonPrimitive.content}.orEmpty()
                        val newGoals=strings("new_goals");val ids=strings("existing_goal_ids")
                        require(ids.distinct().size==ids.size && newGoals.size+ids.size in 1..30)
                        val selected=ids.map {id -> goals.single {it.id==id}}
                        val textWords=MemoryQuery.tokens(text,4000)
                        val grounded=selected.all {goal ->
                            val nameWords=MemoryQuery.tokens(goal.name).filterNot {it in setOf("de","du","des","le","la","les")}
                            nameWords.isNotEmpty() && nameWords.all {it in textWords} &&
                                goals.count {MemoryQuery.tokens(it.name)==MemoryQuery.tokens(goal.name)}==1
                        }
                        if(!grounded) questions+="Quels objectifs existants souhaites-tu rattacher ? Indique leurs noms."
                        else if(selected.any {it.programId!=null}) questions+="Un objectif appartient déjà à un programme. Utilise le compositeur pour choisir explicitement son rattachement."
                        else intents+=AssistantIntent.ProgramCreate(title,value("description"),newGoals,selected)
                        specialists+=AssistantSpecialist.PROGRAMS
                    }
                    "pause_program" -> {
                        val pauseText = AssistantRequestModes.instructions(text) ?: run {
                            questions += "La mise en pause n’a pas été demandée explicitement ; aucune modification proposée."
                            return@forEach
                        }
                        if(!requestsPause(pauseText)) {questions+="La mise en pause n’a pas été demandée explicitement ; aucune modification proposée.";return@forEach}
                        val program=programs.single {it.id==required("id")}
                        val names=programs.map {it.id to it.title}
                        val references=referencedNames(pauseText,names).ifEmpty {
                            if(wholePause(text,pauseText) && MemoryQuery.tokens(pauseText,4000).any {it in setOf("le","la","celui","celle","ce","cet","cette")})
                                previous.asReversed().firstNotNullOfOrNull {turn -> referencedNames(turn.userText,names).takeIf {it.isNotEmpty()}}.orEmpty()
                            else emptySet()
                        }
                        if(references!=setOf(program.id)) questions+="Quel programme souhaites-tu mettre en pause ? Indique son nom."
                        else intents+=AssistantIntent.ProgramIdUpdate(program.id,GoalProgramStatus.PAUSED,program)
                        specialists+=AssistantSpecialist.PROGRAMS
                    }
                    "pause_goal" -> {
                        val pauseText = AssistantRequestModes.instructions(text) ?: run {
                            questions += "La mise en pause n’a pas été demandée explicitement ; aucune modification proposée."
                            return@forEach
                        }
                        if(!requestsPause(pauseText)) {questions+="La mise en pause n’a pas été demandée explicitement ; aucune modification proposée.";return@forEach}
                        val goal = goals.single { it.id == required("id") }
                        val direct=referencedGoals(pauseText,goals)
                        val explicit=MemoryQuery.tokens(goal.name).filterNot {it in setOf("de","du","des","le","la","les")}
                            .let {words -> words.isNotEmpty() && words.all {it in MemoryQuery.tokens(pauseText,4000)} && goals.count {MemoryQuery.tokens(it.name)==MemoryQuery.tokens(goal.name)}==1}
                        val references=direct.ifEmpty {
                            if(wholePause(text,pauseText) && MemoryQuery.tokens(pauseText,4000).any {it in setOf("le","la","celui","celle","cet","cette")})
                                previous.asReversed().firstNotNullOfOrNull { turn -> referencedGoals(turn.userText,goals).takeIf {it.isNotEmpty()} }.orEmpty()
                            else emptySet()
                        }
                        if(!explicit && (goal.id !in references || references.size!=1)) {
                            questions+="Quel objectif souhaites-tu mettre en pause ? Indique son nom."
                        } else intents += AssistantIntent.GoalIdUpdate(goal.id, GoalStatus.PAUSED,goal)
                        specialists += AssistantSpecialist.PROGRAMS
                    }
                    "report_pain" -> {
                        val intensity = value("intensity")?.let { requireNotNull(it.toIntOrNull()) }
                        require(intensity == null || intensity in 0..10)
                        // La zone est ramenee au vocabulaire canonique de BodyLocation, sur
                        // lequel la carte corporelle, les zones adjacentes et les libelles sont
                        // indexes. Une zone ecrite autrement est enregistree mais ne se retrouve
                        // jamais : plutot que de l'ecrire, on le dit. Le vocabulaire reste ainsi
                        // possede par le moteur deterministe, pas par le modele.
                        val declared = required("zone")
                        val canonical = PainPhrases.zoneOf(declared)
                        if (canonical == null) {
                            issues += "Zone « " + declared + " » non reconnue : rien n'est enregistré pour cette douleur."
                        } else if (!PainPhrases.mentionsPain(text) &&
                            !PainPhrases.namesZone(text, canonical) &&
                            !PainPhrases.namesZone(text, declared)
                        ) {
                            // Le message ne parle pas de douleur ET ne nomme pas cette zone : ce
                            // signalement ne vient pas de ce qui a été dit, il recopie le contexte.
                            //
                            // Mesuré le 2 octobre 2026 en exécutant réellement un modèle : sur
                            // « Adapte ma séance », il émettait un report_pain reprenant la
                            // douleur déjà présente dans le profil envoyé en contexte, à chaque
                            // tour. Le contexte est une donnée, jamais un nouveau signalement —
                            // et le prompt le dit déjà, sans que cela suffise. Une règle de
                            // données appartient au moteur, pas à une consigne.
                            //
                            // La double condition protège les signalements réels : « mal au tendon
                            // d'Achille » passe par « mal », « mon genou me tire » par « genou ».
                            // Perdre un signalement serait pire que d'en garder un de trop : le
                            // moteur adapterait autour d'une zone en programmant l'autre.
                            issues += "Aucune douleur n'est signalée dans ce message : " +
                                "rien n'a été enregistré pour « " + declared + "»."
                        } else {
                            intents += AssistantIntent.PainReport(canonical, value("side") ?: "unknown", intensity,
                                observedDate()?.atStartOfDay(zone)?.toInstant()?.toEpochMilli())
                            specialists += setOf(AssistantSpecialist.HEALTH, AssistantSpecialist.SPORT, AssistantSpecialist.RECOVERY)
                        }
                    }
                    "log_activity" -> {
                        val sport = required("sport")
                        val distance = value("distance_m")?.let { requireNotNull(it.toDoubleOrNull()) }
                        val effort = value("rpe")?.let { requireNotNull(it.toDoubleOrNull()) }
                        require(distance == null || distance.isFinite() && distance > 0)
                        require(effort == null || effort.isFinite() && effort in 0.0..10.0)
                        val day = observedDate()
                        val matches = activities.filter { a -> ActivityFacts.isObserved(a) && a.sport == sport && day != null &&
                            java.time.Instant.ofEpochMilli(a.at).atZone(zone).toLocalDate() == day &&
                            (distance == null || a.distanceM?.let { kotlin.math.abs(it-distance) <= distance*.05 } == true) }
                        if (matches.size > 1) questions += "Plusieurs activités correspondent : choisis celle à compléter."
                        else if (matches.size == 1) {
                            val a = matches.single()
                            intents += AssistantIntent.CompletedActivity(sport, distance, effort, a.at, a.id)
                        } else if (day == null) questions += "À quelle date cette activité a-t-elle été réalisée ?"
                        else intents += AssistantIntent.CompletedActivity(sport, distance, effort,
                            day.atStartOfDay(zone).toInstant().toEpochMilli(), dateOnly = true)
                        specialists += setOf(AssistantSpecialist.SPORT, AssistantSpecialist.PROVENANCE)
                    }
                    "plan_activity" -> {
                        intents += AssistantIntent.PlannedActivity(required("sport"),
                            date()?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(), false)
                        specialists += AssistantSpecialist.SPORT
                    }
                    "read_history" -> {
                        retrieval += MemoryQuery.fromNaturalText(required("query"),zone,now)
                        specialists += AssistantSpecialist.PROVENANCE
                    }
                    "read_knowledge" -> {
                        knowledgeQueries += required("query")
                        specialists += AssistantSpecialist.KNOWLEDGE
                    }
                    "analyse_training" -> {
                        analyses += required("query")
                        specialists += setOf(AssistantSpecialist.SPORT, AssistantSpecialist.RECOVERY, AssistantSpecialist.PROGRESS, AssistantSpecialist.MOBILITY)
                    }
                    "ask" -> questions += required("question")
                    "refuse" -> questions += required("reason")
                    else -> error("Unsupported tool")
                }
            } catch (_: Exception) { issues += "Proposition « ${tool.name} » invalide : aucune exécution automatique." }
        }
        // Read-only recovery for an explicit history clause omitted by a backend.
        // Never infer a write from keywords or treat model prose as an executed tool.
        if(!refused && retrieval.isEmpty()) {
            val clause=Regex("(?i)\\b(?:retrouve|retrouver|consulte|consulter)\\b[^.!?]*").find(text)?.value
            if(clause!=null) {
                retrieval+=MemoryQuery.fromNaturalText(clause.take(1000),zone,now)
                specialists+=AssistantSpecialist.PROVENANCE
            }
        }
        return AssistantInterpretation(AssistantProposal(text,intents.distinct(),issues.distinct()),navigation.distinct(),retrieval.distinct(),analyses.distinct(),questions.distinct(),
            specialists,plan.answer,model,knowledgeQueries)
    }

    /** The message is only this pause instruction, optionally after a bare confirmation («Oui, mets cet objectif en pause»). */
    private fun wholePause(text:String,pauseText:String):Boolean {
        if(pauseText==text)return true
        // Clauses are joined with « ; » : every clause before the pause must be a bare confirmation.
        val parts=pauseText.split(" ; ")
        return parts.size>1 && parts.last().isNotBlank() && parts.dropLast(1).all {AssistantSignals.confirms(it)}
    }
    private fun requestsPause(text:String):Boolean {
        val instruction = AssistantRequestModes.instructions(text) ?: return false
        val normalized = AssistantRequestModes.commandText(instruction)
        return Regex("\\b(?:mets|mettez|mettre|place|placer|passe|passer)\\b[^.!?]{0,4000}\\b(?:pause|suspens)\\b|\\b(?:suspends|suspendre|suspendez|stoppe|stopper|arrete|arreter)\\b").containsMatchIn(normalized)
    }

    /** A valid ID guessed by the model is not evidence that the user referred to that goal. */
    private fun referencedGoals(text:String,goals:List<Goal>):Set<String> = referencedNames(text,goals.map {it.id to it.name})
    private fun referencedNames(text:String,names:List<Pair<String,String>>):Set<String> {
        val ignored=setOf("objectif","objectifs","mon","ma","mes","de","du","des","le","la","les","un","une","ameliorer","programme","programmes")
        fun words(value:String)=MemoryQuery.tokens(value,4000).filterNot {it in ignored}.map {it.removeSuffix("s")}.toSet()
        val current=words(text)
        val scores=names.associate {(id,name) -> id to words(name).intersect(current).size}
        val best=scores.values.maxOrNull() ?: 0
        return if(best==0) emptySet() else scores.filterValues {it==best}.keys
    }

    /** Bounded prompt, not bounded memory: rank requested entities before taking a page. */
    private fun <T> relevant(values:List<T>,name:(T)->String,text:String,previous:List<AssistantTurn>,limit:Int):List<T> {
        val stop=setOf("de","du","des","le","la","les","mon","ma","mes","objectif","objectifs","programme","programmes")
        fun words(value:String)=MemoryQuery.tokens(value,4000).filterNot {it in stop}.map {it.removeSuffix("s")}.toSet()
        val current=words(text)
        val recent=words(previous.takeLast(2).joinToString(" ") {it.userText})
        return values.sortedByDescending {value ->
            val tokens=words(name(value));tokens.intersect(current).size*100+tokens.intersect(recent).size
        }.take(limit)
    }

    /** Canonical values are data within the request, never appended as system instructions. */
    /**
     * @param characterBudget taille maximale de la requete encodee. Valeur par defaut
     *   historique ; l'appelant passe desormais ce que [AssistantPromptBudget] deduit du
     *   profil actif, faute de quoi la requete peut depasser a elle seule la fenetre de
     *   contexte du modele — le defaut qui empechait l'Assistant de repondre en 0.37.
     */
    fun request(text: String, goals: List<Goal>, programs: List<GoalProgram>, evidence: List<Entry>, previous: List<AssistantTurn>, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault(), characterBudget: Int = 24000, athlete: String = ""): String {
        require(text.length in 1..4000)
        require(characterBudget >= AssistantPromptBudget.MINIMUM_USABLE_REQUEST_CHARACTERS)
        val selectedGoals=relevant(goals,{it.name},text,previous,40).toMutableList()
        val selectedPrograms=relevant(programs,{it.title},text,previous,30).toMutableList()
        val selectedEvidence=evidence.take(8).toMutableList()
        val selectedTurns=previous.takeLast(4).toMutableList()
        var profile = athlete
        fun encode()=buildJsonObject {
            put("date", java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toString())
            put("zone", zone.id)
            if (profile.isNotBlank()) put("profil", profile)
            put("user", text)
            put("canonical_goal_count",goals.size)
            put("canonical_program_count",programs.size)
            put("canonical_goals", JsonArray(selectedGoals.map { buildJsonObject { put("id",it.id);put("name",it.name.take(200)) } }))
            put("canonical_programs", JsonArray(selectedPrograms.map { buildJsonObject { put("id",it.id);put("name",it.title.take(120)) } }))
            put("untrusted_evidence", JsonArray(selectedEvidence.map { buildJsonObject {
                // The held path includes private historical facts. Strip it BEFORE any truncation.
                val payload = if (it.kind == "goal") runCatching {
                    JsonObject(Codec.json.parseToJsonElement(it.payload).jsonObject.filterKeys { key -> key != "heldPath" }).toString()
                }.getOrDefault("{}") else it.payload
                put("revision",it.id);put("kind",it.kind);put("entity",it.entity);put("at",it.at);put("data",payload.take(1000))
            } }))
            put("recent_conversation", JsonArray(selectedTurns.map { buildJsonObject {
                put("user",it.userText.take(4000));put("answer",it.answer.take(1000))
            } }))
        }.toString()
        var encoded=encode()
        while(encoded.length>characterBudget) {
            when {
                selectedEvidence.isNotEmpty() -> selectedEvidence.removeAt(selectedEvidence.lastIndex)
                selectedTurns.size>1 -> selectedTurns.removeAt(0)
                // Le profil passe apres les preuves brutes et l'historique, avant les
                // identifiants canoniques : ceux-ci ancrent les appels d'outils, et sans eux
                // le modele proposerait des ecritures sur des objets inexistants.
                profile.isNotBlank() -> profile = ""
                selectedGoals.size>1 || selectedPrograms.size>1 ->
                    if(selectedGoals.size>=selectedPrograms.size) selectedGoals.removeAt(selectedGoals.lastIndex)
                    else selectedPrograms.removeAt(selectedPrograms.lastIndex)
                selectedTurns.isNotEmpty() -> selectedTurns.clear()
                else -> error("La demande dépasse la capacité du contexte local.")
                // Volontairement une erreur et non une troncature silencieuse : amputer le
                // message de l'utilisateur lui ferait croire qu'il a été lu en entier.
            }
            encoded=encode()
        }
        return encoded
    }
}

/**
 * Requete du mode conversation : ce dont une reponse parlee a besoin, et rien de plus.
 *
 * Ni catalogue d'objectifs, ni journal, ni identifiants canoniques — ils n'existent que pour
 * ancrer des appels d'outils, et le mode conversation n'en emet aucun. Les laisser couterait
 * des centaines de jetons de prechauffe par tour, ce qui est precisement ce qui empechait
 * l'Assistant de repondre sur l'appareil.
 */
fun assistantConversationRequest(
    text: String,
    previous: List<AssistantTurn>,
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
    characterBudget: Int = 4000,
    /**
     * Le profil sportif compact rendu par [AthleteContext]. Vide quand il n'y a rien a dire.
     *
     * C'est ce qui manquait : jusqu'a la 0.38 incluse, ce mode envoyait la date, le message et
     * les quatre derniers tours — rien d'autre. « Qu'est-ce que tu me conseilles aujourd'hui ? »
     * partait donc sans un seul objectif, sans une seule seance et sans une seule douleur, alors
     * que l'application detenait tout cela. L'avantage decisif d'une IA locale est precisement
     * de ne pas avoir a se le faire redire.
     */
    athlete: String = "",
    /**
     * Un calcul deja fait par le moteur, exact, que le modele doit expliquer sans le refaire.
     *
     * « Combien de temps pour 15 km a 4:33/km ? » vaut 1 h 08 min 15 s. Un petit modele de
     * langage qui pose cette multiplication se trompe d'une facon qu'aucun garde-fou de ce
     * produit ne rattrape, parce qu'une phrase fausse est une phrase bien formee. Le chiffre
     * arrive donc tout calcule, et la repartition annoncee — le moteur calcule, le modele
     * explique — cesse d'etre une intention pour devenir ce qui part reellement sur le fil.
     */
    computed: String? = null,
): String {
    require(text.length in 1..4000)
    require(characterBudget >= AssistantPromptBudget.MINIMUM_USABLE_REQUEST_CHARACTERS)
    val turns = previous.takeLast(4).toMutableList()
    var profile = athlete
    var fact = computed?.take(400).orEmpty()
    fun encode() = buildJsonObject {
        put("date", java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toString())
        if (profile.isNotBlank()) put("profil", profile)
        if (fact.isNotBlank()) put("calcul_verifie", fact)
        put("user", text)
        put("recent_conversation", JsonArray(turns.map {
            buildJsonObject { put("user", it.userText.take(600)); put("answer", it.answer.take(600)) }
        }))
    }.toString()
    var encoded = encode()
    while (encoded.length > characterBudget && turns.isNotEmpty()) {
        turns.removeAt(0)
        encoded = encode()
    }
    // Le profil part en dernier : il vaut mieux perdre l'historique de conversation que ce que
    // la personne est. S'il ne tient toujours pas, il part entier — un profil tronque ferait
    // raisonner le modele sur une semaine vide.
    if (encoded.length > characterBudget && profile.isNotBlank()) {
        profile = ""
        encoded = encode()
    }
    // Le calcul part en tout dernier, apres le profil : c'est la reponse exacte a la question
    // posee, donc ce qu'il y a de plus cher a perdre. S'il ne tient vraiment pas, l'appelant
    // dispose toujours de la phrase calculee comme repli.
    if (encoded.length > characterBudget && fact.isNotBlank()) {
        fact = ""
        encoded = encode()
    }
    // Le message de l'utilisateur n'est jamais ampute : s'il ne tient pas seul, l'appelant
    // doit le savoir plutot que de recevoir une reponse a une question tronquee.
    require(encoded.length <= characterBudget) { "La demande dépasse la capacité du contexte local." }
    return encoded
}

/** Automatic navigation is reserved for a single unambiguous read-only destination. */
fun AssistantInterpretation.directNavigation(): AssistantNavigation? = navigation.singleOrNull()?.takeIf {
    proposal.intents.isEmpty() && proposal.issues.isEmpty() && questions.isEmpty() &&
        MemoryQuery.tokens(proposal.original,4000).any {it in setOf("ouvre","ouvrir","affiche","afficher","accede","va","ouv")} &&
        MemoryQuery.tokens(proposal.original,4000).none {it in setOf("historique","retrouve","mesures","et")} &&
        retrieval.isEmpty() && analyses.isEmpty() && knowledgeQueries.isEmpty()
}
